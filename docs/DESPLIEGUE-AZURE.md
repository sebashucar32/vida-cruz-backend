# Despliegue en Azure (AKS)

Un clúster de AKS de un nodo con toda la plataforma y una única entrada pública con HTTPS. Comandos para
PowerShell, desde la raíz del repositorio. Decisión en [ADR-004](adr/ADR-004-despliegue-en-aks.md).

```
Internet ──HTTPS──► Caddy ──┬─ /triage/*    ─► msv-triage
                            └─ /asistente/* ─► msv-asistente-clinico
                     (PostgreSQL, Redis y Kafka solo son accesibles dentro del clúster)
```

## Requisitos

- Cuenta de Azure. Con el crédito gratuito basta: nodo, disco, balanceador y registro cuestan del orden de
  100 USD al mes encendidos (3 a 4 USD al día); comprobar el precio actual de la región.
- [Azure CLI](https://learn.microsoft.com/cli/azure/install-azure-cli-windows) y Docker Desktop en marcha.
- Archivo `.env` completo (`API_KEY`, `DB_PASSWORD` y `GEMINI_API_KEY`).

## 1. Preparar

```powershell
az login
az aks install-cli        # instala kubectl; abrir una terminal nueva si no lo encuentra

$RG     = "rg-vidacruz"
$REGION = "centralus"
$VM     = "Standard_D2as_v7"      # 2 vCPU y 8 GB
$SUFIJO = Get-Random -Minimum 10000 -Maximum 99999
$ACR    = "vidacruz$SUFIJO"      # nombre único en todo Azure
$DNS    = "vidacruz-$SUFIJO"

az provider register --namespace Microsoft.ContainerService --wait
az provider register --namespace Microsoft.ContainerRegistry --wait
az group create --name $RG --location $REGION
```

Las cuentas gratuitas tienen muchas máquinas bloqueadas, y cambian según la región. Comprobar que el tamaño
elegido aparece (sin resultado, no está disponible) y que su familia tiene al menos 2 vCPU de cupo:

```powershell
az vm list-skus --location $REGION --size $VM --resource-type virtualMachines --query "[].name" --output tsv
az vm list-usage --location $REGION --output table
```

Si no sirve, buscar otro de 2 vCPU y 8 GB con arquitectura x64, o probar otra región.

## 2. Publicar las imágenes

Se construyen en local porque Azure no permite `az acr build` con el crédito gratuito.

```powershell
az acr create --resource-group $RG --name $ACR --sku Basic
az acr login --name $ACR

docker build -t "$ACR.azurecr.io/msv-triage:1.0.0" msv_triage
docker build -t "$ACR.azurecr.io/msv-asistente-clinico:1.0.0" msv_asistente_clinico
docker push "$ACR.azurecr.io/msv-triage:1.0.0"
docker push "$ACR.azurecr.io/msv-asistente-clinico:1.0.0"
```

## 3. Crear el clúster (5 a 10 minutos)

```powershell
az aks create --resource-group $RG --name aks-vidacruz --tier free `
  --node-count 1 --node-vm-size $VM --node-osdisk-size 64 --attach-acr $ACR --generate-ssh-keys
az aks get-credentials --resource-group $RG --name aks-vidacruz
kubectl get nodes
```

## 4. Desplegar

Rellenar el registro y el dominio:

```powershell
$f = "k8s/azure/kustomization.yaml"
(Get-Content $f -Raw -Encoding UTF8).Replace("CAMBIAR-ACR", $ACR).Replace("CAMBIAR-DNS", $DNS).Replace("CAMBIAR-REGION", $REGION) |
  ForEach-Object { [IO.File]::WriteAllText((Resolve-Path $f), $_) }
```

Crear el secreto desde el `.env` (nunca se guarda en el repositorio) y aplicar:

```powershell
kubectl apply -f k8s/base/namespace.yaml
kubectl create secret generic vidacruz-secrets --namespace vidacruz --from-env-file=.env
kubectl apply -k k8s/azure
kubectl get pods --namespace vidacruz --watch
```

En unos minutos los 6 pods deben estar en `Running` y `1/1`. Salir con Ctrl+C.

## 5. Comprobar

```powershell
"https://$DNS.$REGION.cloudapp.azure.com"
```

Esa es la URL pública. En el navegador muestra `"estado":"disponible"`; el certificado puede tardar un par de
minutos. Las APIs usan las mismas rutas que en local y exigen `X-API-Key`:

- `POST /triage/pacientes`
- `GET /asistente/estado-urgencias`
- `POST /asistente/consulta`

Las métricas no son públicas. Para verlas:

```powershell
kubectl port-forward --namespace vidacruz service/msv-triage 9081:8081
# http://localhost:9081/actuator/prometheus
```

## Publicar una versión nueva

Construir y subir la imagen con otra etiqueta (por ejemplo `1.0.1`), cambiar `newTag` en
`k8s/azure/kustomization.yaml` y repetir `kubectl apply -k k8s/azure`. El cambio se hace sin corte.

## Problemas frecuentes

| Síntoma | Qué mirar |
|---|---|
| `ImagePullBackOff` | `az aks check-acr --resource-group $RG --name aks-vidacruz --acr "$ACR.azurecr.io"` |
| `Pending` | `kubectl describe pod <pod> -n vidacruz`: suele faltar CPU o memoria en el nodo |
| `CrashLoopBackOff` | `kubectl logs <pod> -n vidacruz --previous` |
| El navegador no carga la URL | `kubectl get service entrada-https -n vidacruz` debe mostrar una IP en `EXTERNAL-IP` |
| Aviso de certificado | `kubectl logs deployment/entrada-https -n vidacruz` |

## Controlar el gasto

Apagar el nodo cuando no se use (los datos se conservan; disco, IP y registro siguen costando algo):

```powershell
az aks stop  --resource-group $RG --name aks-vidacruz
az aks start --resource-group $RG --name aks-vidacruz
```

Al terminar la evaluación, borrar todo de forma definitiva, datos incluidos:

```powershell
az group delete --name $RG
```

## Probar los manifests sin Azure

Con el Kubernetes de Docker Desktop activado y las imágenes ya construidas con `docker compose build`:

```powershell
kubectl config use-context docker-desktop
kubectl apply -f k8s/base/namespace.yaml
kubectl create secret generic vidacruz-secrets --namespace vidacruz --from-env-file=.env
kubectl apply -k k8s/base
kubectl port-forward --namespace vidacruz service/msv-triage 9081:8081
```

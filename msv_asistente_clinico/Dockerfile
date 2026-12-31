
# ---------------------------------------------------------------
# Stage 1: Build
# ---------------------------------------------------------------
FROM maven:3.9.9-eclipse-temurin-17-alpine AS builder

WORKDIR /app

# Copiar el descriptor de dependencias
COPY pom.xml .

# Copiar código fuente
COPY src ./src

# Compilar y generar el JAR
RUN mvn clean package -DskipTests -B

# ---------------------------------------------------------------
# Stage 2: Runtime
# ---------------------------------------------------------------
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Usuario no-root por seguridad
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

USER appuser

# Copiar el JAR generado
COPY --from=builder /app/target/msv-asistente-clinico-*.jar app.jar

EXPOSE 8082

ENTRYPOINT ["java", "-jar", "app.jar"]

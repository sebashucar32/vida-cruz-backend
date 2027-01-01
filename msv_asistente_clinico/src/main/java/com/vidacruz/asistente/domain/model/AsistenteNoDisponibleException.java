package com.vidacruz.asistente.domain.model;

/** El proveedor de IA no responde o su circuito está abierto. Se traduce en HTTP 503. */
public class AsistenteNoDisponibleException extends RuntimeException {

    public AsistenteNoDisponibleException(Throwable causa) {
        super("El asistente clínico no está disponible en este momento. "
                + "Intente de nuevo en unos minutos.", causa);
    }
}

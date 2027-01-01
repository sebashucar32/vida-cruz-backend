package com.vidacruz.asistente.infrastructure.correlacion;

import java.util.UUID;
import java.util.regex.Pattern;

/** Identificador que enlaza los logs de una misma operación entre HTTP, Kafka y ambos servicios. */
public final class Correlacion {

    /** Cabecera HTTP y de Kafka. */
    public static final String CABECERA = "X-Correlation-Id";

    /** Clave en el contexto de Reactor y en el MDC de los logs. */
    public static final String CLAVE = "correlationId";

    private static final Pattern VALIDO = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    private Correlacion() {}

    public static String nueva() {
        return UUID.randomUUID().toString();
    }

    /** Conserva el valor recibido si es seguro para escribirlo en los logs; si no, genera uno. */
    public static String validaONueva(String recibida) {
        return recibida != null && VALIDO.matcher(recibida).matches() ? recibida : nueva();
    }
}

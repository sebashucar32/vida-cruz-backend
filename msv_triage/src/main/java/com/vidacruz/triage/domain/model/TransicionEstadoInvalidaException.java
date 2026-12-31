package com.vidacruz.triage.domain.model;

/**
 * Se lanza cuando se intenta una transición de estado no permitida.
 * El controlador la convierte en HTTP 409 Conflict.
 */
public class TransicionEstadoInvalidaException extends RuntimeException {

    public TransicionEstadoInvalidaException(String estadoActual, String estadoSolicitado) {
        super("Transición inválida: no se puede pasar de " + estadoActual + " a " + estadoSolicitado);
    }
}

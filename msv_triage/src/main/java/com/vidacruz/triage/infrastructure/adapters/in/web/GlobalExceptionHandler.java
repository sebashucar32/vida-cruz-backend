package com.vidacruz.triage.infrastructure.adapters.in.web;

import com.vidacruz.triage.domain.model.TransicionEstadoInvalidaException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Maneja excepciones de validación y de negocio, devolviendo
 * respuestas estructuradas con códigos HTTP apropiados.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 400 — campos fuera de rango (Bean Validation). */
    @ExceptionHandler(WebExchangeBindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Mono<Map<String, Object>> handleValidationErrors(WebExchangeBindException ex) {
        Map<String, String> errores = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .collect(Collectors.toMap(
                        FieldError::getField,
                        fe -> fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "Valor inválido",
                        (msg1, msg2) -> msg1
                ));

        return Mono.just(Map.of(
                "status", 400,
                "error", "Datos inválidos",
                "campos", errores
        ));
    }

    /** 400 — validación manual (ej. diastólica >= sistólica). */
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Mono<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        return Mono.just(Map.of(
                "status", 400,
                "error", ex.getMessage()
        ));
    }

    /** 409 — transición de estado no permitida. */
    @ExceptionHandler(TransicionEstadoInvalidaException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Mono<Map<String, Object>> handleTransicionInvalida(TransicionEstadoInvalidaException ex) {
        return Mono.just(Map.of(
                "status", 409,
                "error", ex.getMessage()
        ));
    }

    /** 400 — JSON mal formado, UUID o fecha con formato inválido, o parámetro faltante. */
    @ExceptionHandler(ServerWebInputException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Mono<Map<String, Object>> handleEntradaInvalida(ServerWebInputException ex) {
        String parametro = ex.getMethodParameter() != null
                ? ex.getMethodParameter().getParameterName() : null;
        String detalle = parametro != null && !"request".equals(parametro)
                ? "Parámetro faltante o con formato inválido: " + parametro
                : "El cuerpo de la petición no es un JSON válido o tiene un tipo de dato incorrecto";

        return Mono.just(Map.of(
                "status", 400,
                "error", detalle
        ));
    }

    /**
     * 404 / otros — ResponseStatusException lanzada desde los adaptadores de persistencia
     * (ej. "Paciente no encontrado"). Conserva el código HTTP de la excepción.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public Mono<ResponseEntity<Map<String, Object>>> handleResponseStatus(ResponseStatusException ex) {
        return Mono.just(ResponseEntity.status(ex.getStatusCode()).body(Map.of(
                "status", ex.getStatusCode().value(),
                "error", ex.getReason() != null ? ex.getReason() : ex.getMessage()
        )));
    }
}

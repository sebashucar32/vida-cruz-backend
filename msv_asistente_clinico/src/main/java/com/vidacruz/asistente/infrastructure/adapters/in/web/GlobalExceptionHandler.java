package com.vidacruz.asistente.infrastructure.adapters.in.web;

import com.vidacruz.asistente.domain.model.AsistenteNoDisponibleException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ServerWebInputException;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 503 — modo degradado: el proveedor de IA no está disponible. */
    @ExceptionHandler(AsistenteNoDisponibleException.class)
    public ResponseEntity<Map<String, Object>> handleNoDisponible(AsistenteNoDisponibleException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "30")
                .body(cuerpo(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage()));
    }

    /** 400 — pregunta vacía o demasiado larga. */
    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<Map<String, Object>> handleValidacion(WebExchangeBindException ex) {
        String detalle = ex.getFieldErrors().isEmpty()
                ? "Datos inválidos" : ex.getFieldErrors().get(0).getDefaultMessage();
        return ResponseEntity.badRequest().body(cuerpo(HttpStatus.BAD_REQUEST, detalle));
    }

    /** 400 — cuerpo ausente o JSON mal formado. */
    @ExceptionHandler(ServerWebInputException.class)
    public ResponseEntity<Map<String, Object>> handleEntradaInvalida(ServerWebInputException ex) {
        return ResponseEntity.badRequest()
                .body(cuerpo(HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es un JSON válido"));
    }

    private Map<String, Object> cuerpo(HttpStatus estado, String mensaje) {
        return Map.of("status", estado.value(), "error", String.valueOf(mensaje));
    }
}

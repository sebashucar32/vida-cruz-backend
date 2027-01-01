package com.vidacruz.asistente.domain.port.out;

import com.vidacruz.asistente.domain.model.ProtocoloSeccion;
import com.vidacruz.asistente.domain.model.RespuestaGenerada;
import reactor.core.publisher.Mono;

import java.util.List;

/** Puerto de salida: redacta una respuesta usando solo las secciones recibidas. */
public interface GenerarRespuestaPort {

    Mono<RespuestaGenerada> generar(String pregunta, List<ProtocoloSeccion> secciones);
}

package com.vidacruz.asistente.infrastructure.adapters.in.web;

import com.vidacruz.asistente.domain.port.in.ConsultarEstadoUrgenciasPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequestMapping("/asistente")
public class EstadoUrgenciasController {

    private final ConsultarEstadoUrgenciasPort consultarEstadoUrgenciasPort;

    public EstadoUrgenciasController(ConsultarEstadoUrgenciasPort consultarEstadoUrgenciasPort) {
        this.consultarEstadoUrgenciasPort = consultarEstadoUrgenciasPort;
    }

    @GetMapping("/estado-urgencias")
    public Mono<Map<String, Long>> consultar() {
        return consultarEstadoUrgenciasPort.consultar()
                .map(estado -> estado.porNivel());
    }
}

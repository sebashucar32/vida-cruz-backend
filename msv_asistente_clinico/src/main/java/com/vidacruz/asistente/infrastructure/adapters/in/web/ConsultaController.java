package com.vidacruz.asistente.infrastructure.adapters.in.web;

import com.vidacruz.asistente.domain.port.in.ConsultarProtocolosPort;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/asistente")
public class ConsultaController {

    private final ConsultarProtocolosPort consultarProtocolosPort;

    public ConsultaController(ConsultarProtocolosPort consultarProtocolosPort) {
        this.consultarProtocolosPort = consultarProtocolosPort;
    }

    @PostMapping("/consulta")
    public Mono<ConsultaResponse> consultar(@Valid @RequestBody ConsultaRequest request) {
        return consultarProtocolosPort.consultar(request.pregunta())
                .map(ConsultaResponse::from);
    }
}

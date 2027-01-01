package com.vidacruz.asistente.domain.usecase;

import com.vidacruz.asistente.domain.model.FuenteProtocolo;
import com.vidacruz.asistente.domain.model.ProtocoloSeccion;
import com.vidacruz.asistente.domain.model.RespuestaConsulta;
import com.vidacruz.asistente.domain.port.in.ConsultarProtocolosPort;
import com.vidacruz.asistente.domain.port.out.BuscarProtocolosPort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ConsultarProtocolosUseCase implements ConsultarProtocolosPort {

    public static final String SIN_PROTOCOLO =
            "No existe un protocolo disponible para la pregunta.";

    private final BuscarProtocolosPort buscarProtocolosPort;

    public ConsultarProtocolosUseCase(BuscarProtocolosPort buscarProtocolosPort) {
        this.buscarProtocolosPort = buscarProtocolosPort;
    }

    @Override
    public Mono<RespuestaConsulta> consultar(String pregunta) {
        return buscarProtocolosPort.buscarPorPregunta(pregunta)
                .collectList()
                .map(this::crearRespuesta);
    }

    private RespuestaConsulta crearRespuesta(List<ProtocoloSeccion> secciones) {
        if (secciones.isEmpty()) {
            return new RespuestaConsulta(SIN_PROTOCOLO, List.of());
        }

        String respuesta = secciones.stream()
                .map(ProtocoloSeccion::contenido)
                .collect(Collectors.joining("\n\n"));

        List<FuenteProtocolo> fuentes = secciones.stream()
                .map(seccion -> new FuenteProtocolo(seccion.protocolo(), seccion.seccion()))
                .distinct()
                .toList();

        return new RespuestaConsulta(respuesta, fuentes);
    }
}

package com.vidacruz.asistente.domain.usecase;

import com.vidacruz.asistente.domain.model.FuenteProtocolo;
import com.vidacruz.asistente.domain.model.ProtocoloSeccion;
import com.vidacruz.asistente.domain.model.RespuestaConsulta;
import com.vidacruz.asistente.domain.model.RespuestaGenerada;
import com.vidacruz.asistente.domain.port.in.ConsultarProtocolosPort;
import com.vidacruz.asistente.domain.port.out.BuscarProtocolosPort;
import com.vidacruz.asistente.domain.port.out.GenerarRespuestaPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Caso de uso: responder consultas clínicas con RAG sin alucinaciones (RN-05).
 *
 *  1. Recupera las secciones relevantes. Si no hay ninguna, responde SIN_PROTOCOLO sin llamar al LLM.
 *  2. El LLM redacta la respuesta usando solo esas secciones.
 *  3. La respuesta se valida antes de devolverla; no se confía en que el LLM obedezca:
 *     - sin fuentes, o con alguna que no estaba en las secciones entregadas → SIN_PROTOCOLO;
 *     - con una cifra que no aparece en las secciones citadas → texto literal del protocolo.
 */
@Service
public class ConsultarProtocolosUseCase implements ConsultarProtocolosPort {

    public static final String SIN_PROTOCOLO =
            "No existe un protocolo disponible para la pregunta.";

    private static final Logger log = LoggerFactory.getLogger(ConsultarProtocolosUseCase.class);
    private static final Pattern IDENTIFICADOR_PROTOCOLO = Pattern.compile("PROTO-\\d+");
    private static final Pattern CIFRA = Pattern.compile("\\d+(?:[.,]\\d+)?");

    private final BuscarProtocolosPort buscarProtocolosPort;
    private final GenerarRespuestaPort generarRespuestaPort;

    public ConsultarProtocolosUseCase(BuscarProtocolosPort buscarProtocolosPort,
                                      GenerarRespuestaPort generarRespuestaPort) {
        this.buscarProtocolosPort = buscarProtocolosPort;
        this.generarRespuestaPort = generarRespuestaPort;
    }

    @Override
    public Mono<RespuestaConsulta> consultar(String pregunta) {
        return buscarProtocolosPort.buscarPorPregunta(pregunta)
                .collectList()
                .flatMap(secciones -> secciones.isEmpty()
                        ? Mono.just(sinProtocolo())
                        : generarRespuestaPort.generar(pregunta, secciones)
                                .map(generada -> validar(generada, secciones)));
    }

    private RespuestaConsulta validar(RespuestaGenerada generada, List<ProtocoloSeccion> secciones) {
        if (!generada.hayProtocolo() || generada.respuesta() == null || generada.respuesta().isBlank()) {
            return sinProtocolo();
        }

        List<Optional<ProtocoloSeccion>> citas = generada.fuentes().stream()
                .map(fuente -> buscarSeccion(fuente, secciones))
                .toList();
        if (citas.isEmpty() || citas.stream().anyMatch(Optional::isEmpty)) {
            log.warn("Respuesta del LLM descartada: fuentes ausentes o ajenas al corpus {}", generada.fuentes());
            return sinProtocolo();
        }

        List<ProtocoloSeccion> citadas = citas.stream().flatMap(Optional::stream).distinct().toList();
        if (!cifrasRespaldadas(generada.respuesta(), citadas)) {
            log.warn("Respuesta del LLM con cifras sin respaldo en {}: se devuelve el texto literal",
                    generada.fuentes());
            return respuesta(textoLiteral(citadas), citadas);
        }
        return respuesta(generada.respuesta().trim(), citadas);
    }

    private Optional<ProtocoloSeccion> buscarSeccion(FuenteProtocolo fuente, List<ProtocoloSeccion> secciones) {
        return secciones.stream()
                .filter(seccion -> seccion.protocolo().equalsIgnoreCase(fuente.protocolo())
                        && seccion.seccion().equalsIgnoreCase(fuente.seccion()))
                .findFirst();
    }

    /** Una dosis o un plazo inventado es el error más peligroso: toda cifra debe estar en lo citado. */
    private boolean cifrasRespaldadas(String respuesta, List<ProtocoloSeccion> citadas) {
        return cifras(textoLiteral(citadas)).containsAll(cifras(respuesta));
    }

    private Set<String> cifras(String texto) {
        return CIFRA.matcher(IDENTIFICADOR_PROTOCOLO.matcher(texto).replaceAll(" "))
                .results()
                .map(MatchResult::group)
                .map(cifra -> cifra.replace(',', '.'))
                .collect(Collectors.toSet());
    }

    private String textoLiteral(List<ProtocoloSeccion> secciones) {
        return secciones.stream().map(ProtocoloSeccion::contenido).collect(Collectors.joining("\n\n"));
    }

    private RespuestaConsulta respuesta(String texto, List<ProtocoloSeccion> citadas) {
        return new RespuestaConsulta(texto, citadas.stream()
                .map(seccion -> new FuenteProtocolo(seccion.protocolo(), seccion.seccion()))
                .toList());
    }

    private RespuestaConsulta sinProtocolo() {
        return new RespuestaConsulta(SIN_PROTOCOLO, List.of());
    }
}

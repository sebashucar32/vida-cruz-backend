package com.vidacruz.asistente.domain.usecase;

import com.vidacruz.asistente.domain.model.FuenteProtocolo;
import com.vidacruz.asistente.domain.model.ProtocoloSeccion;
import com.vidacruz.asistente.domain.model.RespuestaConsulta;
import com.vidacruz.asistente.domain.model.RespuestaGenerada;
import com.vidacruz.asistente.domain.port.out.GenerarRespuestaPort;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** RN-05: el LLM se simula respondiendo mal a propósito para comprobar cada barrera. */
class ConsultarProtocolosUseCaseTest {

    private static final ProtocoloSeccion SEPSIS = new ProtocoloSeccion(
            "PROTO-002", "Sepsis", "Acciones iniciales",
            "Antibiótico en la primera hora. Fluidoterapia con 30 ml/kg de cristaloides si lactato ≥ 4.", List.of());
    private static final FuenteProtocolo CITA = new FuenteProtocolo("PROTO-002", "Acciones iniciales");

    private final GenerarRespuestaPort llm = mock(GenerarRespuestaPort.class);

    @Test
    void devuelveLaRespuestaDelLlmConSuCita() {
        RespuestaConsulta respuesta = consultar(
                new RespuestaGenerada(true, "Según PROTO-002, administre 30 ml/kg si hay lactato ≥ 4.", List.of(CITA)));

        assertEquals("Según PROTO-002, administre 30 ml/kg si hay lactato ≥ 4.", respuesta.respuesta());
        assertEquals(List.of(CITA), respuesta.fuentes());
    }

    @Test
    void noLlamaAlLlmSiNoHaySeccionesRelevantes() {
        var useCase = new ConsultarProtocolosUseCase(pregunta -> Flux.empty(), llm);

        assertSinProtocolo(useCase.consultar("¿Tratamiento de la diabetes tipo 2?").block());
        verifyNoInteractions(llm);
    }

    @Test
    void respetaQueElLlmDigaQueNoHayProtocolo() {
        assertSinProtocolo(consultar(new RespuestaGenerada(false, "Metformina", List.of(CITA))));
    }

    @Test
    void descartaUnaRespuestaSinFuentes() {
        assertSinProtocolo(consultar(new RespuestaGenerada(true, "Administre antibiótico.", null)));
    }

    @Test
    void descartaUnaRespuestaQueCitaUnaFuenteInexistente() {
        assertSinProtocolo(consultar(new RespuestaGenerada(true, "Administre antibiótico.",
                List.of(CITA, new FuenteProtocolo("PROTO-999", "Inventada")))));
    }

    @Test
    void sustituyePorElTextoLiteralSiElLlmInventaUnaCifra() {
        RespuestaConsulta respuesta = consultar(
                new RespuestaGenerada(true, "Administre 50 ml/kg de cristaloides.", List.of(CITA)));

        assertEquals(SEPSIS.contenido(), respuesta.respuesta());
        assertEquals(List.of(CITA), respuesta.fuentes());
    }

    private RespuestaConsulta consultar(RespuestaGenerada generada) {
        when(llm.generar(any(), any())).thenReturn(Mono.just(generada));
        return new ConsultarProtocolosUseCase(pregunta -> Flux.just(SEPSIS), llm).consultar("¿Qué hago?").block();
    }

    private void assertSinProtocolo(RespuestaConsulta respuesta) {
        assertEquals(ConsultarProtocolosUseCase.SIN_PROTOCOLO, respuesta.respuesta());
        assertEquals(List.of(), respuesta.fuentes());
    }
}

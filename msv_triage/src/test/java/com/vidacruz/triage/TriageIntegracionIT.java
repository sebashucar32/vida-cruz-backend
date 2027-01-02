package com.vidacruz.triage;

import com.vidacruz.triage.domain.model.NivelTriage;
import com.vidacruz.triage.domain.model.Paciente;
import com.vidacruz.triage.domain.port.in.MonitoreoSlaPort;
import com.vidacruz.triage.domain.port.out.PacienteRepositoryPort;
import com.vidacruz.triage.domain.port.out.TransaccionPort;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.ConfluentKafkaContainer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Servicio completo contra PostgreSQL y Kafka reales: peticiones HTTP, migraciones, transacciones,
 * SQL y mensajes. Necesita Docker; se ejecuta con "mvn verify".
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "API_KEY=" + TriageIntegracionIT.API_KEY,
        "app.sla.initial-delay-ms=86400000"   // las rondas de SLA las dispara cada test
})
class TriageIntegracionIT {

    static final String API_KEY = "key-para-tests-de-integracion";
    private static final String EVENTOS = "triaje.eventos";
    private static final String ALERTAS = "triaje.alertas";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static final ConfluentKafkaContainer KAFKA = new ConfluentKafkaContainer("confluentinc/cp-kafka:7.6.1");

    @LocalServerPort
    private int puerto;

    @Autowired
    private DatabaseClient db;

    @Autowired
    private MonitoreoSlaPort monitoreoSla;

    @Autowired
    private TransaccionPort transaccion;

    @Autowired
    private PacienteRepositoryPort pacientes;

    private WebTestClient api;

    @DynamicPropertySource
    static void conexiones(DynamicPropertyRegistry registry) {
        registry.add("spring.r2dbc.url", () -> "r2dbc:postgresql://" + POSTGRES.getHost() + ":"
                + POSTGRES.getFirstMappedPort() + "/" + POSTGRES.getDatabaseName());
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("DB_USERNAME", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    }

    @BeforeAll
    static void crearTopics() throws Exception {
        try (Admin admin = Admin.create(Map.of("bootstrap.servers", KAFKA.getBootstrapServers()))) {
            admin.createTopics(List.of(
                    new NewTopic(EVENTOS, 1, (short) 1), new NewTopic(ALERTAS, 1, (short) 1))).all().get();
        }
    }

    @BeforeEach
    void setUp() {
        api = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + puerto)
                .defaultHeader("X-API-Key", API_KEY)
                .responseTimeout(Duration.ofSeconds(30))
                .build();
    }

    @Test
    @DisplayName("RF-01 y RN-04: el registro se guarda, se audita y se publica con su correlationId")
    void registroCompleto() {
        String id = registrar(130, "Dolor torácico", "corr-registro");

        api.get().uri("/triage/pacientes/{id}", id).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.nivelTriage").isEqualTo("CRITICO")
                .jsonPath("$.temperatura").isEqualTo(36.8)
                .jsonPath("$.estado").isEqualTo("REGISTRADO")
                .jsonPath("$.escalado").isEqualTo(false);

        assertThat(auditoria(id)).containsExactly("null>REGISTRADO:paciente_registrado");

        List<ConsumerRecord<String, String>> eventos = mensajes(EVENTOS, id);
        assertThat(eventos).hasSize(1);
        assertThat(eventos.get(0).value())
                .contains("\"evento\": \"paciente_registrado\"", "\"nivelTriage\": \"CRITICO\"");
        assertThat(eventos.get(0).headers().lastHeader("X-Correlation-Id").value())
                .asString().isEqualTo("corr-registro");
    }

    @Test
    @DisplayName("RF-02: las transiciones válidas se auditan y publican; la inválida da 409 sin dejar rastro")
    void flujoDeEstados() {
        String id = registrar(72, "Herida por cortar", "corr-estados");

        cambiarEstado(id, "EN_CONSULTA").expectStatus().isOk();
        cambiarEstado(id, "ALTA").expectStatus().isOk();
        cambiarEstado(id, "EN_CONSULTA").expectStatus().isEqualTo(409);

        assertThat(auditoria(id)).containsExactly(
                "null>REGISTRADO:paciente_registrado",
                "REGISTRADO>EN_CONSULTA:paciente_en_consulta",
                "EN_CONSULTA>ALTA:paciente_alta");
        assertThat(tiposDeEvento(id)).containsExactly(
                "paciente_registrado", "paciente_en_consulta", "paciente_alta");
    }

    @Test
    @DisplayName("RF-03, RN-03 y RF-06: con rondas simultáneas se escala, audita, publica y alerta una sola vez")
    void escalamientoUnico() {
        String vencido = registrar(130, "Dolor torácico", "corr-sla");
        String dentroDelSla = registrar(72, "Herida por cortar", "corr-sla");
        String enConsulta = registrar(130, "Dolor torácico", "corr-sla");
        cambiarEstado(enConsulta, "EN_CONSULTA").expectStatus().isOk();
        List.of(vencido, dentroDelSla, enConsulta).forEach(id -> retrocederRegistro(id, 6));

        Flux.range(0, 5)
                .flatMap(ronda -> monitoreoSla.evaluarSlaVencidos().subscribeOn(Schedulers.parallel()))
                .blockLast(Duration.ofSeconds(30));

        assertThat(auditoria(vencido)).containsExactly(
                "null>REGISTRADO:paciente_registrado", "REGISTRADO>REGISTRADO:paciente_escalado");
        assertThat(tiposDeEvento(vencido)).containsExactly("paciente_registrado", "paciente_escalado");
        assertThat(mensajes(ALERTAS, vencido)).hasSize(1);
        api.get().uri("/triage/pacientes/{id}", vencido).exchange()
                .expectBody().jsonPath("$.escalado").isEqualTo(true);

        assertThat(tiposDeEvento(dentroDelSla)).doesNotContain("paciente_escalado");
        assertThat(tiposDeEvento(enConsulta)).doesNotContain("paciente_escalado");
    }

    @Test
    @DisplayName("RN-04: si falla un paso de la transacción, el paciente tampoco queda guardado")
    void transaccionAtomica() {
        Paciente paciente = new Paciente("Sin auditoria", 30, 80, 120, 70, 97, 37.0, 3, 15, "tos");
        paciente.setNivelTriage(NivelTriage.NO_URGENTE);

        StepVerifier.create(transaccion.ejecutar(pacientes.guardar(paciente)
                        .then(Mono.error(new IllegalStateException("falla la auditoría")))))
                .verifyError(IllegalStateException.class);

        api.get().uri("/triage/pacientes/{id}", paciente.getId()).exchange().expectStatus().isNotFound();
    }

    @Test
    @DisplayName("RF-05: el reporte agrupa por hora y calcula promedio y p95 en SQL")
    void reporteDeOperacion() {
        insertarAtendido("2020-01-01T10:05:00Z", "CRITICO", 10);
        insertarAtendido("2020-01-01T10:15:00Z", "CRITICO", 20);
        insertarAtendido("2020-01-01T10:25:00Z", "URGENTE", 30);
        insertarPaciente("2020-01-01T10:35:00Z", "NO_URGENTE");   // sin atender: cuenta, pero no promedia
        insertarAtendido("2020-01-01T11:00:00Z", "URGENTE", 5);
        insertarAtendido("2020-01-01T12:00:00Z", "URGENTE", 5);   // fuera del rango

        api.get().uri("/triage/reportes/operacion?desde=2020-01-01T10:00:00Z&hasta=2020-01-01T12:00:00Z")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].hora").isEqualTo("2020-01-01T10:00:00Z")
                .jsonPath("$[0].totalPacientes").isEqualTo(4)
                .jsonPath("$[0].conteoPorNivel.CRITICO").isEqualTo(2)
                .jsonPath("$[0].conteoPorNivel.URGENTE").isEqualTo(1)
                .jsonPath("$[0].conteoPorNivel.NO_URGENTE").isEqualTo(1)
                .jsonPath("$[0].tiempoPromedioEsperaMinutos").isEqualTo(20.0)
                .jsonPath("$[0].p95EsperaMinutos").isEqualTo(29.0)
                .jsonPath("$[1].totalPacientes").isEqualTo(1);
    }

    @Test
    @DisplayName("Seguridad: sin API key no se accede; los probes sí responden")
    void seguridadYProbes() {
        WebTestClient sinKey = WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto).build();

        sinKey.get().uri("/triage/pacientes/{id}", UUID.randomUUID()).exchange().expectStatus().isUnauthorized();
        sinKey.get().uri("/actuator/health/readiness").exchange().expectStatus().isOk();
    }

    // ---------------------------------------------------------------- HTTP

    private String registrar(int frecuenciaCardiaca, String queja, String correlationId) {
        Map<?, ?> respuesta = api.post().uri("/triage/pacientes")
                .header("X-Correlation-Id", correlationId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"nombreCompleto":"Paciente de prueba","edad":50,"frecuenciaCardiaca":%d,
                         "presionSistolica":120,"presionDiastolica":80,"spO2":99,"temperatura":36.8,
                         "dolor":2,"gcs":15,"quejaPrincipal":"%s"}""".formatted(frecuenciaCardiaca, queja))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(Map.class).returnResult().getResponseBody();
        return String.valueOf(respuesta.get("id"));
    }

    private WebTestClient.ResponseSpec cambiarEstado(String id, String estado) {
        return api.patch().uri("/triage/pacientes/{id}/estado", id)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"estado\":\"" + estado + "\"}")
                .exchange();
    }

    // ---------------------------------------------------------------- Base de datos

    private List<String> auditoria(String pacienteId) {
        return db.sql("""
                        SELECT COALESCE(estado_anterior, 'null') || '>' || estado_nuevo || ':' || tipo_evento AS linea
                        FROM auditoria_eventos WHERE paciente_id = :id ORDER BY timestamp""")
                .bind("id", UUID.fromString(pacienteId))
                .map(fila -> fila.get("linea", String.class))
                .all().collectList().block();
    }

    private void retrocederRegistro(String id, int minutos) {
        db.sql("UPDATE pacientes SET fecha_registro = fecha_registro - make_interval(mins => :minutos) WHERE id = :id")
                .bind("minutos", minutos).bind("id", UUID.fromString(id))
                .then().block();
    }

    private UUID insertarPaciente(String fechaRegistro, String nivel) {
        UUID id = UUID.randomUUID();
        db.sql("""
                        INSERT INTO pacientes (id, nombre_completo, edad, frecuencia_cardiaca, presion_sistolica,
                            presion_diastolica, spo2, temperatura, dolor, gcs, nivel_triage, estado, fecha_registro)
                        VALUES (:id, 'Reporte', 40, 80, 120, 80, 98, 36.5, 1, 15, :nivel, 'ALTA',
                            CAST(:fecha AS timestamptz))""")
                .bind("id", id).bind("nivel", nivel).bind("fecha", fechaRegistro)
                .then().block();
        return id;
    }

    private void insertarAtendido(String fechaRegistro, String nivel, int minutosDeEspera) {
        db.sql("""
                        INSERT INTO auditoria_eventos (id, paciente_id, estado_anterior, estado_nuevo, tipo_evento, timestamp)
                        SELECT gen_random_uuid(), id, 'REGISTRADO', 'EN_CONSULTA', 'paciente_en_consulta',
                               fecha_registro + make_interval(mins => :minutos)
                        FROM pacientes WHERE id = :id""")
                .bind("minutos", minutosDeEspera).bind("id", insertarPaciente(fechaRegistro, nivel))
                .then().block();
    }

    // ---------------------------------------------------------------- Kafka

    private List<String> tiposDeEvento(String pacienteId) {
        return mensajes(EVENTOS, pacienteId).stream()
                .map(mensaje -> mensaje.value().replaceAll("(?s).*\"evento\": \"(\\w+)\".*", "$1"))
                .toList();
    }

    /** Lee el topic de principio a fin: la API responde cuando Kafka ya confirmó, así que no hay que esperar. */
    private List<ConsumerRecord<String, String>> mensajes(String topic, String clave) {
        TopicPartition particion = new TopicPartition(topic, 0);
        List<ConsumerRecord<String, String>> encontrados = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(
                Map.of(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers()),
                new StringDeserializer(), new StringDeserializer())) {
            consumer.assign(List.of(particion));
            consumer.seekToBeginning(List.of(particion));
            long fin = consumer.endOffsets(List.of(particion)).get(particion);
            while (consumer.position(particion) < fin) {
                for (ConsumerRecord<String, String> mensaje : consumer.poll(Duration.ofMillis(500))) {
                    if (clave.equals(mensaje.key())) {
                        encontrados.add(mensaje);
                    }
                }
            }
        }
        return encontrados;
    }
}

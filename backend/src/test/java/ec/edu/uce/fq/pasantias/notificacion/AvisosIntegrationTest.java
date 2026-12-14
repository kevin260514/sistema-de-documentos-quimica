package ec.edu.uce.fq.pasantias.notificacion;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.fq.pasantias.aval.GenerarAval;
import ec.edu.uce.fq.pasantias.aval.ResolverAval;
import ec.edu.uce.fq.pasantias.pasantia.EnviarEtapa;
import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.revision.DecisionRevision;
import ec.edu.uce.fq.pasantias.revision.RevisarSolicitud;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;

/** Cada transición registra sus avisos en la misma transacción (SPEC-017). */
@TestPropertySource(properties = "app.storage.path=${java.io.tmpdir}/pasantias-avisos-pruebas")
class AvisosIntegrationTest extends JpaIntegrationTestSupport {

    private static final byte[] ESCANEO = "%PDF-1.7\nfirmado\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    @Autowired private EnviarEtapa enviar;
    @Autowired private RevisarSolicitud revisar;
    @Autowired private GenerarAval generarAval;
    @Autowired private ResolverAval resolverAval;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID estudiante;
    private UUID secretaria;
    private UUID secretariaInactiva;
    private UUID subdecano;
    private UUID tramite;

    @BeforeEach
    void prepararCuentas() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        estudiante = escenario.nuevoEstudiante();
        secretaria = escenario.nuevaCuenta("SECRETARIO");
        secretariaInactiva = escenario.nuevaCuenta("SECRETARIO");
        jdbc.update("update usuario set activo = false where id = ?", secretariaInactiva);
        subdecano = escenario.nuevaCuenta("SUBDECANO");
        tramite = escenario.borradorDe(estudiante);
    }

    @Test
    void elEnvioAvisaASecretariaYLaObservacionAlEstudiante() {
        escenario.completarBorrador(tramite);

        enviar.ejecutar(estudiante, tramite, Etapa.SOLICITUD, 0);

        assertThat(asuntos(secretaria)).containsExactly("Solicitud por revisar");
        assertThat(mensajes(secretaria)).singleElement().asString().endsWith("envió su solicitud de pasantía.");
        assertThat(asuntos(secretariaInactiva)).isEmpty();
        assertThat(asuntos(estudiante)).isEmpty();
        assertThat(rol(secretaria)).isEqualTo("SECRETARIO");

        revisar.ejecutar(secretaria, tramite, 1, DecisionRevision.OBSERVADO, "Falta la firma del tutor.");

        assertThat(asuntos(estudiante)).containsExactly("Solicitud observada");
        assertThat(rol(estudiante)).isEqualTo("ESTUDIANTE");
        assertThat(jdbc.queryForObject("select correo_estado from notificacion where usuario_id = ?", String.class,
            estudiante)).isEqualTo("PENDIENTE");
    }

    @Test
    void elAvalAvisaAlSubdecanatoASecretariaSiLoRechazaYAlEstudianteAlFirmarlo() {
        escenario.marcarEvidenciasAprobadas(tramite, secretaria);

        generarAval.ejecutar(secretaria, tramite, version());
        assertThat(asuntos(subdecano)).containsExactly("Aval por firmar");

        resolverAval.rechazar(subdecano, tramite, version(), "Falta el sello.");
        assertThat(asuntos(secretaria)).containsExactly("Aval rechazado");

        generarAval.ejecutar(secretaria, tramite, version());
        resolverAval.firmar(subdecano, tramite, version(), ESCANEO.length, new ByteArrayInputStream(ESCANEO));
        assertThat(asuntos(estudiante)).containsExactly("Aval firmado");
        assertThat(asuntos(subdecano)).hasSize(2).containsOnly("Aval por firmar");
    }

    private long version() {
        return jdbc.queryForObject("select version from pasantia where id = ?", Long.class, tramite);
    }

    private List<String> asuntos(UUID usuario) {
        return jdbc.queryForList("select asunto from notificacion where usuario_id = ? and pasantia_id = ?",
            String.class, usuario, tramite);
    }

    private List<String> mensajes(UUID usuario) {
        return jdbc.queryForList("select mensaje from notificacion where usuario_id = ? and pasantia_id = ?",
            String.class, usuario, tramite);
    }

    private String rol(UUID usuario) {
        return jdbc.queryForObject(
            "select rol_destinatario from notificacion where usuario_id = ? and pasantia_id = ? limit 1",
            String.class, usuario, tramite);
    }
}

package ec.edu.uce.fq.pasantias.pasantia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** T17 sobre PostgreSQL: el estudiante o Secretaría cancelan el trámite (SPEC-018). */
class CancelacionIntegrationTest extends JpaIntegrationTestSupport {

    @Autowired private CancelarTramite cancelar;
    @Autowired private CrearBorrador crearBorrador;
    @Autowired private ConsultaDetalleTramite consulta;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID estudiante;
    private UUID secretaria;
    private UUID tramite;

    @BeforeEach
    void prepararBorrador() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        estudiante = escenario.nuevoEstudiante();
        secretaria = escenario.nuevaCuenta("SECRETARIO");
        tramite = escenario.borradorDe(estudiante);
    }

    @Test
    void elEstudianteCancelaSuBorradorSinAvisarASecretariaYPuedeEmpezarOtro() {
        assertThat(detalle().cancelable()).isTrue();

        DetalleTramite cancelado = cancelar.porEstudiante(estudiante, tramite, 0, "  Cambié de entidad.  ");

        assertThat(cancelado.estado()).isEqualTo("CANCELADA");
        assertThat(cancelado.cancelable()).isFalse();
        assertThat(cancelado.cancelacion().motivo()).isEqualTo("Cambié de entidad.");
        assertThat(cancelado.cancelacion().porSecretaria()).isFalse();
        assertThat(acciones()).containsExactly("CANCELAR_TRAMITE");
        assertThat(avisosPara(secretaria)).isEmpty();
        assertThat(crearBorrador.ejecutar(estudiante)).isPresent();
    }

    @Test
    void siYaLoHabiaEnviadoSecretariaRecibeElAviso() {
        escenario.marcarEnviado(tramite);

        cancelar.porEstudiante(estudiante, tramite, 0, "Ya no haré la pasantía.");

        assertThat(avisosPara(secretaria)).containsExactly("Trámite cancelado");
    }

    @Test
    void secretariaCancelaUnTramiteEnviadoYElEstudianteVeElMotivo() {
        escenario.marcarEnviado(tramite);

        cancelar.porSecretaria(secretaria, tramite, 0, "El estudiante desistió por escrito.");

        DetalleTramite cancelado = detalle();
        assertThat(cancelado.estado()).isEqualTo("CANCELADA");
        assertThat(cancelado.cancelacion().porSecretaria()).isTrue();
        assertThat(cancelado.cancelacion().motivo()).isEqualTo("El estudiante desistió por escrito.");
        assertThat(avisosPara(estudiante)).containsExactly("Trámite cancelado");
        assertThat(jdbc.queryForObject("select rol_efectivo from auditoria where entidad_id = ?", String.class,
            tramite)).isEqualTo("SECRETARIO");
    }

    @Test
    void secretariaNoVeLosBorradoresNiSiquieraParaCancelarlos() {
        assertThatThrownBy(() -> cancelar.porSecretaria(secretaria, tramite, 0, "No corresponde."))
            .isInstanceOf(TramiteNoEncontradoException.class);
    }

    @Test
    void noSeCancelaConLasEvidenciasEnRevisionNiSinMotivoNiConOtraVersion() {
        assertThatThrownBy(() -> cancelar.porEstudiante(estudiante, tramite, 0, "   "))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> cancelar.porEstudiante(estudiante, tramite, 3, "Motivo."))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.VERSION_DESACTUALIZADA));

        escenario.marcarEvidenciasEnviadas(tramite, secretaria);

        assertThatThrownBy(() -> cancelar.porEstudiante(estudiante, tramite, 0, "Motivo."))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.TRAMITE_NO_CANCELABLE));
        assertThatThrownBy(() -> cancelar.porSecretaria(secretaria, tramite, 0, "Motivo."))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.TRAMITE_NO_CANCELABLE));
        assertThat(detalle().estado()).isEqualTo("EVIDENCIAS_ENVIADAS");
    }

    private DetalleTramite detalle() {
        return consulta.buscar(estudiante, tramite).orElseThrow();
    }

    private List<String> acciones() {
        return jdbc.queryForList("select accion from auditoria where entidad_id = ?", String.class, tramite);
    }

    private List<String> avisosPara(UUID usuario) {
        return jdbc.queryForList("select asunto from notificacion where usuario_id = ? and pasantia_id = ?",
            String.class, usuario, tramite);
    }
}

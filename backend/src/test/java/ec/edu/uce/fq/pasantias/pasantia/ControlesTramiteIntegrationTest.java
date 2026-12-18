package ec.edu.uce.fq.pasantias.pasantia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** SPEC-021 sobre PostgreSQL: lo declarado debe ser coherente antes de enviarse. */
class ControlesTramiteIntegrationTest extends JpaIntegrationTestSupport {

    private static final String HORAS_IMPOSIBLES = "Horas: como máximo 16 para 2 días de pasantía (8 por día)";

    @Autowired private ConsultaDetalleTramite consulta;
    @Autowired private EnviarEtapa enviar;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID estudiante;
    private UUID secretaria;
    private UUID tramite;

    @BeforeEach
    void prepararBorradorCompleto() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        estudiante = escenario.nuevoEstudiante();
        secretaria = escenario.nuevaCuenta("SECRETARIO");
        tramite = escenario.borradorDe(estudiante);
        escenario.completarBorrador(tramite);
    }

    @Test
    void lasHorasNoPuedenSuperarLasQueCabenEnLosDiasDeLaPasantia() {
        fechasYHoras(tramite, "current_date - 1", "current_date", 17);

        assertThat(faltantes()).containsExactly(HORAS_IMPOSIBLES);
        assertThatThrownBy(() -> enviar.ejecutar(estudiante, tramite, Etapa.SOLICITUD, 0))
            .isInstanceOfSatisfying(SolicitudIncompletaException.class,
                error -> assertThat(error.getFaltantes()).containsExactly(HORAS_IMPOSIBLES));

        // Pocas horas al día son normales para quien estudia a la vez: no hay mínimo.
        fechasYHoras(tramite, "current_date - 1", "current_date", 16);
        assertThat(faltantes()).isEmpty();
        fechasYHoras(tramite, "current_date - 60", "current_date", 1);
        assertThat(faltantes()).isEmpty();
    }

    @Test
    void lasFechasNoPuedenCruzarseConOtraPasantiaDelMismoEstudiante() {
        UUID anterior = finalizada("current_date - 120", "current_date - 61");

        assertThat(faltantes()).singleElement().asString()
            .startsWith("Las fechas se cruzan con tu pasantía del ").endsWith(" en Entidad de prueba");

        // Una pasantía cancelada no se realizó: sus fechas quedan libres.
        jdbc.update("""
            update pasantia set estado = 'CANCELADA', cancelada_en = now(), cancelada_por = ?,
                motivo_cancelacion = 'Prueba'
            where id = ?
            """, estudiante, anterior);
        assertThat(faltantes()).isEmpty();
    }

    @Test
    void lasFechasDeOtroEstudianteNoImportan() {
        UUID otro = escenario.borradorDe(escenario.nuevoEstudiante());
        escenario.completarBorrador(otro);
        jdbc.update("update pasantia set estado = 'FINALIZADA', enviada_en = now() where id = ?", otro);

        assertThat(faltantes()).isEmpty();
    }

    @Test
    void lasEvidenciasSoloSeEnvianCuandoTerminaLaPasantia() {
        // marcarAprobado completa el borrador por su cuenta: necesita un trámite que no se haya completado aún.
        estudiante = escenario.nuevoEstudiante();
        tramite = escenario.borradorDe(estudiante);
        escenario.marcarAprobado(tramite, secretaria);
        escenario.subirObligatorios(tramite, Etapa.EVIDENCIAS);
        jdbc.update("update pasantia set fecha_fin = current_date + 5 where id = ?", tramite);

        assertThat(faltantes()).singleElement().asString()
            .startsWith("Podrás enviar las evidencias desde el ").endsWith(", cuando termine la pasantía");
        assertThatThrownBy(() -> enviar.ejecutar(estudiante, tramite, Etapa.EVIDENCIAS, version()))
            .isInstanceOf(SolicitudIncompletaException.class);

        // Terminada la pasantía, se entregan. Ayer y no hoy: «hoy» es el de Guayaquil y la base puede ir en UTC.
        jdbc.update("update pasantia set fecha_fin = current_date - 1 where id = ?", tramite);
        assertThat(faltantes()).isEmpty();
        assertThat(enviar.ejecutar(estudiante, tramite, Etapa.EVIDENCIAS, version()).estado())
            .isEqualTo("EVIDENCIAS_ENVIADAS");
    }

    private List<String> faltantes() {
        return detalle().faltantesParaEnviar();
    }

    private long version() {
        return detalle().version();
    }

    private DetalleTramite detalle() {
        return consulta.buscar(estudiante, tramite).orElseThrow();
    }

    /** Las expresiones son SQL de fecha fijas de esta prueba, nunca datos externos. */
    private void fechasYHoras(UUID id, String inicio, String fin, int horas) {
        jdbc.update("update pasantia set fecha_inicio = %s, fecha_fin = %s, horas = ? where id = ?"
            .formatted(inicio, fin), horas, id);
    }

    /**
     * Otra pasantía ya terminada del mismo estudiante, con los datos del borrador salvo las fechas. Se inserta
     * directamente finalizada: un segundo borrador chocaría con la regla de un trámite activo por estudiante.
     */
    private UUID finalizada(String inicio, String fin) {
        return jdbc.queryForObject("""
            insert into pasantia (id, estudiante_id, periodo_id, estado, entidad_id, tutor_empresarial,
                                  fecha_inicio, fecha_fin, horas, enviada_en)
            select gen_random_uuid(), estudiante_id, periodo_id, 'FINALIZADA', entidad_id, tutor_empresarial,
                   %s, %s, 200, now()
            from pasantia where id = ?
            returning id
            """.formatted(inicio, fin), UUID.class, tramite);
    }
}

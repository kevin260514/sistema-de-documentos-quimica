package ec.edu.uce.fq.pasantias.academico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Reglas de SPEC-013 sobre PostgreSQL. Los nombres repetidos se prueban por HTTP: abortan la transacción. */
class DatosAcademicosIntegrationTest extends JpaIntegrationTestSupport {

    @Autowired private CatalogoCarreras carreras;
    @Autowired private PeriodosAcademicos periodos;
    @Autowired private FichasEstudiante fichas;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID administrador;

    @BeforeEach
    void prepararAdministrador() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        administrador = escenario.nuevaCuenta("ADMIN");
    }

    @Test
    void creaYRenombraCarrerasAuditandoCadaCambio() {
        Carrera creada = carreras.crear(administrador, "  Bioquímica " + UUID.randomUUID());

        Carrera renombrada = carreras.renombrar(administrador, creada.id(), "Química Farmacéutica " + creada.id());

        assertThat(creada.nombre()).startsWith("Bioquímica ");
        assertThat(carreras.listar()).contains(renombrada).doesNotContain(creada);
        assertThat(eventos(creada.id())).containsExactlyInAnyOrder("CREAR_CARRERA", "RENOMBRAR_CARRERA");
        assertThatThrownBy(() -> carreras.renombrar(administrador, UUID.randomUUID(), "Inexistente"))
            .isInstanceOf(DatoAcademicoNoEncontradoException.class);
    }

    @Test
    void activarUnPeriodoDesactivaElVigenteYNuncaHayDosActivos() {
        PeriodoAcademico nuevo = periodos.crear(administrador, "2027-1 " + UUID.randomUUID(),
            LocalDate.of(2027, 4, 1), LocalDate.of(2027, 8, 31));
        assertThat(nuevo.activo()).isFalse();

        var activos = periodos.cambiarActivo(administrador, nuevo.id(), true).stream()
            .filter(PeriodoAcademico::activo).toList();

        assertThat(activos).extracting(PeriodoAcademico::id).containsExactly(nuevo.id());
        assertThat(periodos.cambiarActivo(administrador, nuevo.id(), false)).noneMatch(PeriodoAcademico::activo);
        assertThat(eventos(nuevo.id()))
            .containsExactlyInAnyOrder("CREAR_PERIODO", "ACTIVAR_PERIODO", "DESACTIVAR_PERIODO");
        assertThatThrownBy(() -> periodos.cambiarActivo(administrador, UUID.randomUUID(), true))
            .isInstanceOf(DatoAcademicoNoEncontradoException.class);
    }

    @Test
    void guardaYCambiaLaFichaDeUnaCuentaDeEstudiante() {
        UUID estudiante = escenario.nuevaCuenta("ESTUDIANTE");
        Carrera carrera = carreras.crear(administrador, "Química " + UUID.randomUUID());
        assertThat(fichas.consultar(estudiante)).isEmpty();

        fichas.guardar(administrador, estudiante, carrera.id(), 5);
        FichaEstudiante cambiada = fichas.guardar(administrador, estudiante, carrera.id(), 7);

        assertThat(cambiada).isEqualTo(new FichaEstudiante(carrera.id(), carrera.nombre(), 7));
        assertThat(fichas.consultar(estudiante)).contains(cambiada);
        assertThat(jdbc.queryForObject("select count(*) from estudiante where usuario_id = ?", Integer.class,
            estudiante)).isEqualTo(1);
    }

    @Test
    void soloLasCuentasDeEstudianteTienenFicha() {
        UUID secretaria = escenario.nuevaCuenta("SECRETARIO");
        Carrera carrera = carreras.crear(administrador, "Química " + UUID.randomUUID());

        assertThat(fichas.consultar(secretaria)).isEmpty();
        assertThatThrownBy(() -> fichas.guardar(administrador, secretaria, carrera.id(), 3))
            .isInstanceOf(ConflictoAcademicoException.class);
        assertThatThrownBy(() -> fichas.consultar(UUID.randomUUID()))
            .isInstanceOf(DatoAcademicoNoEncontradoException.class);
        UUID estudiante = escenario.nuevaCuenta("ESTUDIANTE");
        assertThatThrownBy(() -> fichas.guardar(administrador, estudiante, UUID.randomUUID(), 3))
            .isInstanceOf(DatoAcademicoNoEncontradoException.class);
    }

    private List<String> eventos(UUID entidad) {
        return jdbc.queryForList("""
            select accion from auditoria where entidad_id = ? and rol_efectivo = 'ADMIN' and usuario_id = ?
            """, String.class, entidad, administrador);
    }
}

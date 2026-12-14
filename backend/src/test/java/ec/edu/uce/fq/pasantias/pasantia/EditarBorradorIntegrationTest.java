package ec.edu.uce.fq.pasantias.pasantia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Reglas de SPEC-009 sobre PostgreSQL: propiedad, versión, estado, entidad por identificación y auditoría. */
class EditarBorradorIntegrationTest extends JpaIntegrationTestSupport {

    private static final LocalDate INICIO = LocalDate.of(2026, 3, 2);
    private static final LocalDate FIN = LocalDate.of(2026, 6, 30);

    @Autowired private EditarBorrador editarBorrador;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID cuenta;
    private UUID borrador;

    @BeforeEach
    void prepararBorrador() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        cuenta = escenario.nuevoEstudiante();
        borrador = escenario.borradorDe(cuenta);
    }

    @Test
    void guardaLosDatosNormalizadosIncrementaLaVersionYConservaElEstado() {
        var entidad = new EntidadReceptora(escenario.rucUnico(), "  Laboratorio Andino ", null,
            "Ana Ruiz", "ana@andino.ec", "  ");

        DetalleTramite detalle = editarBorrador.ejecutar(cuenta, borrador, 0,
            new DatosBorrador(entidad, " Ing. Pérez ", "", INICIO, FIN, 240));

        assertThat(detalle.estado()).isEqualTo("BORRADOR");
        assertThat(detalle.editable()).isTrue();
        assertThat(detalle.version()).isEqualTo(1);
        assertThat(detalle.entidad().nombre()).isEqualTo("Laboratorio Andino");
        assertThat(detalle.entidad().contactoTelefono()).isNull();
        assertThat(detalle.tutorEmpresarial()).isEqualTo("Ing. Pérez");
        assertThat(detalle.tutorAcademico()).isNull();
        assertThat(detalle.fechaInicio()).isEqualTo(INICIO);
        assertThat(detalle.fechaFin()).isEqualTo(FIN);
        assertThat(detalle.horas()).isEqualTo(240);
        assertThat(eventosDeEdicion()).isEqualTo(1);
    }

    @Test
    void guardarSinCambiosNoIncrementaLaVersionNiAudita() {
        var datos = new DatosBorrador(null, "Tutor", null, INICIO, null, null);
        editarBorrador.ejecutar(cuenta, borrador, 0, datos);

        DetalleTramite repetido = editarBorrador.ejecutar(cuenta, borrador, 1, datos);

        assertThat(repetido.version()).isEqualTo(1);
        assertThat(eventosDeEdicion()).isEqualTo(1);
    }

    @Test
    void vaciarLosCamposDejaElBorradorIncompleto() {
        editarBorrador.ejecutar(cuenta, borrador, 0,
            new DatosBorrador(new EntidadReceptora(escenario.rucUnico(), "Entidad", null, null, null, null),
                "Tutor", null, INICIO, FIN, 120));

        DetalleTramite vacio = editarBorrador.ejecutar(cuenta, borrador, 1, sinDatos());

        assertThat(vacio.entidad()).isNull();
        assertThat(vacio.tutorEmpresarial()).isNull();
        assertThat(vacio.horas()).isNull();
        assertThat(vacio.version()).isEqualTo(2);
    }

    @Test
    void rechazaUnaVersionDesactualizadaSinCambiarDatos() {
        editarBorrador.ejecutar(cuenta, borrador, 0, new DatosBorrador(null, "Primero", null, null, null, null));

        assertThatThrownBy(() -> editarBorrador.ejecutar(cuenta, borrador, 0,
                new DatosBorrador(null, "Segundo", null, null, null, null)))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.VERSION_DESACTUALIZADA));
        assertThat(tutorEmpresarial()).isEqualTo("Primero");
    }

    @Test
    void rechazaEditarUnTramiteQueYaNoEsBorrador() {
        escenario.marcarEnviado(borrador);

        assertThatThrownBy(() -> editarBorrador.ejecutar(cuenta, borrador, 0, sinDatos()))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.TRAMITE_NO_EDITABLE));
    }

    @Test
    void otroEstudianteNoEncuentraElBorrador() {
        UUID otraCuenta = escenario.nuevoEstudiante();

        assertThatThrownBy(() -> editarBorrador.ejecutar(otraCuenta, borrador, 0, sinDatos()))
            .isInstanceOf(TramiteNoEncontradoException.class);
        assertThatThrownBy(() -> editarBorrador.ejecutar(cuenta, UUID.randomUUID(), 0, sinDatos()))
            .isInstanceOf(TramiteNoEncontradoException.class);
    }

    @Test
    void reutilizaLaEntidadConLaMismaIdentificacionSinModificarla() {
        String ruc = escenario.rucUnico();
        editarBorrador.ejecutar(cuenta, borrador, 0,
            new DatosBorrador(new EntidadReceptora(ruc, "Nombre registrado", null, null, null, null),
                null, null, null, null, null));
        UUID otraCuenta = escenario.nuevoEstudiante();
        UUID otroBorrador = escenario.borradorDe(otraCuenta);

        DetalleTramite otro = editarBorrador.ejecutar(otraCuenta, otroBorrador, 0,
            new DatosBorrador(new EntidadReceptora(ruc, "Nombre distinto", null, null, null, null),
                null, null, null, null, null));

        assertThat(otro.entidad().nombre()).isEqualTo("Nombre registrado");
        assertThat(jdbc.queryForObject("select count(*) from entidad_receptora where identificacion = ?", Integer.class, ruc))
            .isEqualTo(1);
    }

    private static DatosBorrador sinDatos() {
        return new DatosBorrador(null, null, null, null, null, null);
    }

    private String tutorEmpresarial() {
        return jdbc.queryForObject("select tutor_empresarial from pasantia where id = ?", String.class, borrador);
    }

    private int eventosDeEdicion() {
        return jdbc.queryForObject("""
            select count(*) from auditoria where entidad_id = ? and accion = 'EDITAR_BORRADOR'
            """, Integer.class, borrador);
    }
}

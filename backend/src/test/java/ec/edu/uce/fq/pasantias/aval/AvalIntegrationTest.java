package ec.edu.uce.fq.pasantias.aval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.fq.pasantias.documento.AlmacenDocumentos;
import ec.edu.uce.fq.pasantias.documento.ArchivoInvalidoException;
import ec.edu.uce.fq.pasantias.documento.DocumentoNoEncontradoException;
import ec.edu.uce.fq.pasantias.domain.workflow.EstadoAval;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.revision.BandejaSolicitudes;
import ec.edu.uce.fq.pasantias.revision.BandejaSolicitudes.Tarea;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;

/** T12, T13 y T14 sobre PostgreSQL: generar, firmar y rechazar el aval (SPEC-016). */
@TestPropertySource(properties = "app.storage.path=${java.io.tmpdir}/pasantias-aval-pruebas")
class AvalIntegrationTest extends JpaIntegrationTestSupport {

    private static final byte[] ESCANEO = "%PDF-1.7\naval firmado a mano\n%%EOF".getBytes(StandardCharsets.US_ASCII);

    @Autowired private GenerarAval generarAval;
    @Autowired private ResolverAval resolverAval;
    @Autowired private ConsultaAvales avales;
    @Autowired private BandejaAvales bandejaAvales;
    @Autowired private BandejaSolicitudes bandejaSecretaria;
    @Autowired private AlmacenDocumentos almacen;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID estudiante;
    private UUID secretaria;
    private UUID subdecano;
    private UUID tramite;

    @BeforeEach
    void prepararEvidenciasAprobadas() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        estudiante = escenario.nuevoEstudiante();
        secretaria = escenario.nuevaCuenta("SECRETARIO");
        subdecano = escenario.nuevaCuenta("SUBDECANO");
        tramite = escenario.borradorDe(estudiante);
        escenario.marcarEvidenciasAprobadas(tramite, secretaria);
    }

    @Test
    void secretariaGeneraElAvalYQuedaPendienteDeFirma() throws Exception {
        assertThat(bandejaSecretaria.pendientes(BandejaSolicitudes.Filtro.TODAS, 0, 50).solicitudes())
            .filteredOn(pendiente -> pendiente.id().equals(tramite))
            .singleElement()
            .satisfies(pendiente -> assertThat(pendiente.tarea()).isEqualTo(Tarea.GENERAR_AVAL));

        generarAval.ejecutar(secretaria, tramite, version());

        assertThat(estado()).isEqualTo("AVAL_PENDIENTE_FIRMA");
        AvalEmitido aval = avales.deTramite(tramite).getFirst();
        assertThat(aval.numero()).matches("AVAL-FQ-\\d{4}-\\d{3}");
        assertThat(aval.estado()).isEqualTo(EstadoAval.PENDIENTE_FIRMA);
        byte[] pdf = Files.readAllBytes(almacen.ubicar(avales.archivo(tramite, aval.id()).ruta()));
        String texto = new String(pdf, StandardCharsets.ISO_8859_1);
        assertThat(texto).startsWith("%PDF-").contains(aval.numero(), cedulaDelEstudiante());
        assertThat(avales.archivo(tramite, aval.id()).nombreOriginal()).isEqualTo(aval.numero() + ".pdf");
        assertThat(bandejaAvales.buscar(BandejaAvales.Filtro.PENDIENTES, 0, 50).avales()).anyMatch(pendiente -> pendiente.tramite().equals(tramite));
        assertThat(acciones()).contains("GENERAR_AVAL");
    }

    @Test
    void losNumerosSonConsecutivosEnElAnio() {
        UUID otro = escenario.borradorDe(escenario.nuevoEstudiante());
        escenario.marcarEvidenciasAprobadas(otro, secretaria);

        generarAval.ejecutar(secretaria, tramite, version());
        generarAval.ejecutar(secretaria, otro, version(otro));

        int primero = secuencia(tramite);
        assertThat(secuencia(otro)).isEqualTo(primero + 1);
    }

    @Test
    void secretariaFiltraSuBandejaPorTareaYTexto() {
        String cedula = cedulaDelEstudiante();

        BandejaSolicitudes.Pagina conTexto = bandejaSecretaria.pendientes(
            new BandejaSolicitudes.Filtro(Tarea.GENERAR_AVAL, cedula), 0, 50);
        assertThat(conTexto.solicitudes()).singleElement()
            .satisfies(pendiente -> assertThat(pendiente.id()).isEqualTo(tramite));
        assertThat(conTexto.totales()).containsEntry(Tarea.GENERAR_AVAL, 1L).containsEntry(Tarea.REVISAR_SOLICITUD, 0L);
        assertThat(bandejaSecretaria.pendientes(new BandejaSolicitudes.Filtro(Tarea.REVISAR_SOLICITUD, cedula), 0, 50)
            .solicitudes()).isEmpty();
    }

    @Test
    void elSubdecanatoBuscaAvalesPorNumeroYEstado() {
        generarAval.ejecutar(secretaria, tramite, version());
        String numero = avales.deTramite(tramite).getFirst().numero();

        BandejaAvales.Pagina pendientes = bandejaAvales.buscar(
            new BandejaAvales.Filtro(numero.toLowerCase(), EstadoAval.PENDIENTE_FIRMA), 0, 50);
        assertThat(pendientes.avales()).singleElement().satisfies(aval -> {
            assertThat(aval.tramite()).isEqualTo(tramite);
            assertThat(aval.estado()).isEqualTo(EstadoAval.PENDIENTE_FIRMA);
        });
        assertThat(pendientes.totales()).containsEntry(EstadoAval.PENDIENTE_FIRMA, 1L)
            .containsEntry(EstadoAval.FIRMADO, 0L);
        assertThat(bandejaAvales.buscar(new BandejaAvales.Filtro(numero, EstadoAval.FIRMADO), 0, 50).avales())
            .isEmpty();
    }

    @Test
    void soloSeGeneraConLasEvidenciasAprobadasYLaVersionVigente() {
        assertThatThrownBy(() -> generarAval.ejecutar(secretaria, tramite, version() + 1))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.VERSION_DESACTUALIZADA));

        generarAval.ejecutar(secretaria, tramite, version());

        assertThatThrownBy(() -> generarAval.ejecutar(secretaria, tramite, version()))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.AVAL_NO_GENERABLE));
        assertThat(avales.deTramite(tramite)).hasSize(1);
    }

    @Test
    void noCertificaUnaPasantiaQueAunNoTermina() {
        jdbc.update("update pasantia set fecha_fin = current_date + 5 where id = ?", tramite);

        assertThatThrownBy(() -> generarAval.ejecutar(secretaria, tramite, version()))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.PASANTIA_EN_CURSO));
        assertThat(estado()).isEqualTo("EVIDENCIAS_APROBADAS");
        assertThat(avales.deTramite(tramite)).isEmpty();
    }

    @Test
    void elSubdecanoFirmaYElTramiteTermina() {
        generarAval.ejecutar(secretaria, tramite, version());

        resolverAval.firmar(subdecano, tramite, version(), ESCANEO.length, new ByteArrayInputStream(ESCANEO));

        assertThat(estado()).isEqualTo("FINALIZADA");
        AvalEmitido aval = avales.deTramite(tramite).getFirst();
        assertThat(aval.estado()).isEqualTo(EstadoAval.FIRMADO);
        assertThat(aval.resueltoEn()).isNotNull();
        assertThat(avales.archivoFirmado(estudiante, tramite).nombreOriginal())
            .isEqualTo(aval.numero() + "-firmado.pdf");
        assertThat(bandejaAvales.buscar(BandejaAvales.Filtro.PENDIENTES, 0, 50).avales())
            .noneMatch(pendiente -> pendiente.tramite().equals(tramite));
        assertThat(acciones()).contains("FIRMAR_AVAL");
    }

    @Test
    void unArchivoQueNoEsPdfNoFirmaElAval() {
        generarAval.ejecutar(secretaria, tramite, version());
        byte[] imagen = "no es un pdf".getBytes(StandardCharsets.US_ASCII);

        assertThatThrownBy(() -> resolverAval.firmar(subdecano, tramite, version(), imagen.length,
            new ByteArrayInputStream(imagen))).isInstanceOf(ArchivoInvalidoException.class);
        assertThat(estado()).isEqualTo("AVAL_PENDIENTE_FIRMA");
    }

    @Test
    void elRechazoDevuelveElTramiteASecretariaQuePuedeGenerarOtroAval() {
        generarAval.ejecutar(secretaria, tramite, version());
        assertThatThrownBy(() -> resolverAval.rechazar(subdecano, tramite, version(), "  "))
            .isInstanceOf(IllegalArgumentException.class);

        resolverAval.rechazar(subdecano, tramite, version(), "Falta el sello de la Facultad.");

        assertThat(estado()).isEqualTo("EVIDENCIAS_APROBADAS");
        generarAval.ejecutar(secretaria, tramite, version());
        List<AvalEmitido> emitidos = avales.deTramite(tramite);
        assertThat(emitidos).extracting(AvalEmitido::estado)
            .containsExactlyInAnyOrder(EstadoAval.PENDIENTE_FIRMA, EstadoAval.RECHAZADO);
        assertThat(emitidos).filteredOn(aval -> aval.estado() == EstadoAval.RECHAZADO).singleElement()
            .satisfies(aval -> assertThat(aval.motivo()).isEqualTo("Falta el sello de la Facultad."));
        assertThat(acciones()).contains("RECHAZAR_AVAL");
    }

    @Test
    void secretariaAnulaElAvalEnFirmaYPuedeGenerarOtro() {
        generarAval.ejecutar(secretaria, tramite, version());

        resolverAval.anular(secretaria, tramite, version(), "El número de horas del aval es incorrecto.");

        assertThat(estado()).isEqualTo("EVIDENCIAS_APROBADAS");
        assertThat(avales.deTramite(tramite)).singleElement().satisfies(aval -> {
            assertThat(aval.estado()).isEqualTo(EstadoAval.ANULADO);
            assertThat(aval.motivo()).isEqualTo("El número de horas del aval es incorrecto.");
        });
        assertThat(acciones()).contains("ANULAR_AVAL");
        assertThat(jdbc.queryForList("select asunto from notificacion where usuario_id = ? and pasantia_id = ?",
            String.class, subdecano, tramite)).containsExactlyInAnyOrder("Aval por firmar", "Aval anulado");

        generarAval.ejecutar(secretaria, tramite, version());
        assertThat(estado()).isEqualTo("AVAL_PENDIENTE_FIRMA");
    }

    @Test
    void sinAvalPendienteNoSeFirmaNiSeRechaza() {
        assertThatThrownBy(() -> resolverAval.rechazar(subdecano, tramite, version(), "No corresponde."))
            .isInstanceOfSatisfying(EdicionRechazadaException.class,
                error -> assertThat(error.getMotivo()).isEqualTo(Motivo.AVAL_NO_PENDIENTE));
        assertThatThrownBy(() -> avales.archivoFirmado(estudiante, tramite))
            .isInstanceOf(DocumentoNoEncontradoException.class);
    }

    private long version() {
        return version(tramite);
    }

    private long version(UUID id) {
        return jdbc.queryForObject("select version from pasantia where id = ?", Long.class, id);
    }

    private String estado() {
        return jdbc.queryForObject("select estado from pasantia where id = ?", String.class, tramite);
    }

    private int secuencia(UUID id) {
        return jdbc.queryForObject("select secuencia from aval where pasantia_id = ?", Integer.class, id);
    }

    private String cedulaDelEstudiante() {
        return jdbc.queryForObject("select cedula from usuario where id = ?", String.class, estudiante);
    }

    private List<String> acciones() {
        return jdbc.queryForList("select accion from auditoria where entidad_id = ?", String.class, tramite);
    }
}

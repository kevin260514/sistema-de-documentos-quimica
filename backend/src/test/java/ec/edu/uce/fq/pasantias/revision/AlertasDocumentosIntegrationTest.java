package ec.edu.uce.fq.pasantias.revision;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import ec.edu.uce.fq.pasantias.revision.Expediente.Alerta;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** SPEC-021 sobre PostgreSQL: archivos repetidos que Secretaría ve en el expediente antes de decidir. */
class AlertasDocumentosIntegrationTest extends JpaIntegrationTestSupport {

    private static final String CARTA = "CARTA_ACEPTACION";
    private static final String PLAN = "PLAN_ACTIVIDADES";

    @Autowired private ConsultaExpediente expedientes;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private EscenarioDeTramites escenario;
    private UUID tramite;

    @BeforeEach
    void prepararSolicitudEnviada() {
        escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        tramite = enviadoDe(escenario.nuevoEstudiante());
    }

    @Test
    void sinArchivosRepetidosNoHayAlertas() {
        assertThat(expedientes.buscar(tramite).alertas()).isEmpty();
    }

    @Test
    void avisaSiElMismoArchivoSeSubioComoVariosDocumentos() {
        subir(tramite, CARTA, "mismo");
        subir(tramite, PLAN, "mismo");

        assertThat(expedientes.buscar(tramite).alertas()).containsExactly(new Alerta(Alerta.Tipo.MISMO_ARCHIVO,
            "Se subió el mismo archivo para: Carta de aceptación de la entidad receptora, "
                + "Plan de actividades de la pasantía."));
    }

    @Test
    void soloCuentaLaVersionVigenteDeCadaDocumento() {
        subir(tramite, CARTA, "mismo");
        subir(tramite, PLAN, "mismo");
        subir(tramite, PLAN, "corregido");

        assertThat(expedientes.buscar(tramite).alertas()).isEmpty();
    }

    @Test
    void avisaSiUnArchivoEsIdenticoAlDeOtroEstudiante() {
        UUID ajeno = enviadoDe(escenario.nuevoEstudiante());
        subir(ajeno, PLAN, "copiado");
        subir(tramite, PLAN, "copiado");

        assertThat(expedientes.buscar(tramite).alertas()).singleElement().satisfies(alerta -> {
            assertThat(alerta.tipo()).isEqualTo(Alerta.Tipo.ARCHIVO_DE_OTRO_ESTUDIANTE);
            assertThat(alerta.mensaje())
                .startsWith("«Plan de actividades de la pasantía» es idéntico a un documento del trámite de "
                    + "Usuario Prueba (");
        });
    }

    @Test
    void elBorradorDeOtroEstudianteSigueSiendoPrivado() {
        UUID borrador = escenario.borradorDe(escenario.nuevoEstudiante());
        escenario.completarBorrador(borrador);
        subir(borrador, PLAN, "copiado");
        subir(tramite, PLAN, "copiado");

        assertThat(expedientes.buscar(tramite).alertas()).isEmpty();
    }

    @Test
    void reenviarElArchivoDeUnTramiteAnteriorPropioNoEsFraude() {
        UUID estudiante = escenario.nuevoEstudiante();
        UUID anterior = enviadoDe(estudiante);
        subir(anterior, CARTA, "propio");
        jdbc.update("update pasantia set estado = 'VENCIDA' where id = ?", anterior);
        UUID nuevo = enviadoDe(estudiante);
        subir(nuevo, CARTA, "propio");

        assertThat(expedientes.buscar(nuevo).alertas()).isEmpty();
    }

    private UUID enviadoDe(UUID estudiante) {
        UUID id = escenario.borradorDe(estudiante);
        escenario.marcarEnviado(id);
        return id;
    }

    /** Nueva versión del documento cuyo contenido se identifica por {@code contenido}. */
    private void subir(UUID id, String tipo, String contenido) {
        jdbc.update("""
            insert into documento (id, pasantia_id, etapa, tipo, version, nombre_original, ruta, tipo_mime,
                                   tamano_bytes, hash_sha256, subido_por)
            select gen_random_uuid(), p.id, t.etapa, t.codigo,
                   (select max(version) + 1 from documento where pasantia_id = p.id and tipo = t.codigo),
                   t.codigo || '.pdf', p.id || '/' || gen_random_uuid() || '.pdf', 'application/pdf', 1,
                   encode(sha256(convert_to(?, 'UTF8')), 'hex'), s.usuario_id
            from pasantia p
            join estudiante s on s.id = p.estudiante_id
            join tipo_documento t on t.codigo = ?
            where p.id = ?
            """, contenido, tipo, id);
    }
}

package ec.edu.uce.fq.pasantias.aval;

import static ec.edu.uce.fq.pasantias.pasantia.CalendarioFacultad.fechaLarga;

import ec.edu.uce.fq.pasantias.aval.NumeracionAval.NumeroAval;
import ec.edu.uce.fq.pasantias.documento.AlmacenDocumentos;
import ec.edu.uce.fq.pasantias.documento.AlmacenDocumentos.ArchivoGuardado;
import ec.edu.uce.fq.pasantias.documento.pdf.PdfDeTexto;
import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import ec.edu.uce.fq.pasantias.pasantia.CalendarioFacultad;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.pasantia.GestionTramite;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * T12 y A01 (SPEC-016): Secretaría genera el aval en PDF de un trámite con las evidencias aprobadas y lo deja
 * pendiente de la firma del Subdecanato. Si la transacción no se confirma, el PDF ya escrito se descarta. El aval
 * certifica una pasantía realizada: no se genera antes de su fecha de fin (SPEC-021).
 */
@Service
public class GenerarAval {

    private final JdbcClient jdbc;
    private final GestionTramite gestion;
    private final NumeracionAval numeracion;
    private final PlantillaAval plantilla;
    private final AlmacenDocumentos almacen;
    private final AuditoriaTramites auditoria;
    private final TransactionTemplate transaccion;
    /** La fecha del aval y el año de su número son los de Quito, no los del servidor. */
    private final CalendarioFacultad calendario;

    public GenerarAval(JdbcClient jdbc, GestionTramite gestion, NumeracionAval numeracion, PlantillaAval plantilla,
                       AlmacenDocumentos almacen, AuditoriaTramites auditoria,
                       PlatformTransactionManager transacciones, CalendarioFacultad calendario) {
        this.jdbc = jdbc;
        this.gestion = gestion;
        this.numeracion = numeracion;
        this.plantilla = plantilla;
        this.almacen = almacen;
        this.auditoria = auditoria;
        this.transaccion = new TransactionTemplate(transacciones);
        this.calendario = calendario;
    }

    public void ejecutar(UUID secretario, UUID tramite, long version) {
        AtomicReference<String> pdfEscrito = new AtomicReference<>();
        try {
            transaccion.executeWithoutResult(estado -> {
                EstadoPasantia origen = gestion.bloquear(tramite, version,
                    Set.of(EstadoPasantia.EVIDENCIAS_APROBADAS), Motivo.AVAL_NO_GENERABLE);
                LocalDate hoy = calendario.hoy();
                exigirPasantiaTerminada(tramite, hoy);
                NumeroAval numero = numeracion.siguiente(hoy.getYear());
                byte[] pdf = PdfDeTexto.generar(
                    plantilla.componer("Aval de pasantía " + numero.numero(), valores(tramite, numero, hoy)));
                ArchivoGuardado archivo = almacen.guardarPdf(tramite, new ByteArrayInputStream(pdf));
                pdfEscrito.set(archivo.ruta());
                registrar(secretario, tramite, numero, archivo);
                gestion.pasarA(tramite, origen, EstadoPasantia.AVAL_PENDIENTE_FIRMA, RolOperativo.SECRETARIO);
                auditoria.registrar(secretario, RolOperativo.SECRETARIO, Accion.GENERAR_AVAL, tramite);
            });
        } catch (RuntimeException error) {
            if (pdfEscrito.get() != null) {
                almacen.descartar(pdfEscrito.get());
            }
            throw error;
        }
    }

    private void exigirPasantiaTerminada(UUID tramite, LocalDate hoy) {
        LocalDate fin = jdbc.sql("SELECT fecha_fin FROM pasantia WHERE id = :tramite")
            .param("tramite", tramite)
            .query(LocalDate.class)
            .single();
        if (fin.isAfter(hoy)) {
            throw new EdicionRechazadaException(Motivo.PASANTIA_EN_CURSO);
        }
    }

    /** Campos de la plantilla. Fuera de BORRADOR el trámite tiene todos sus datos (ck_pasantia_completa). */
    private Map<String, String> valores(UUID tramite, NumeroAval numero, LocalDate hoy) {
        return jdbc.sql("""
                SELECT u.nombres || ' ' || u.apellidos AS estudiante, u.cedula, c.nombre AS carrera, s.nivel,
                       e.nombre AS entidad, e.identificacion, p.fecha_inicio, p.fecha_fin, p.horas,
                       pa.nombre AS periodo
                FROM pasantia p
                JOIN estudiante s ON s.id = p.estudiante_id
                JOIN usuario u ON u.id = s.usuario_id
                JOIN carrera c ON c.id = s.carrera_id
                JOIN periodo_academico pa ON pa.id = p.periodo_id
                JOIN entidad_receptora e ON e.id = p.entidad_id
                WHERE p.id = :tramite
                """)
            .param("tramite", tramite)
            .query((rs, fila) -> Map.ofEntries(
                Map.entry("numero", numero.numero()),
                Map.entry("fecha", fechaLarga(hoy)),
                Map.entry("estudiante", rs.getString("estudiante")),
                Map.entry("cedula", rs.getString("cedula")),
                Map.entry("carrera", rs.getString("carrera")),
                Map.entry("entidad", rs.getString("entidad")),
                Map.entry("identificacion_entidad", rs.getString("identificacion")),
                Map.entry("fecha_inicio", fechaLarga(rs.getObject("fecha_inicio", LocalDate.class))),
                Map.entry("fecha_fin", fechaLarga(rs.getObject("fecha_fin", LocalDate.class))),
                Map.entry("horas", String.valueOf(rs.getInt("horas"))),
                Map.entry("periodo", rs.getString("periodo")),
                Map.entry("semestre", Semestre.enPalabras(rs.getInt("nivel")))))
            .single();
    }

    private void registrar(UUID secretario, UUID tramite, NumeroAval numero, ArchivoGuardado archivo) {
        jdbc.sql("""
                INSERT INTO aval (id, pasantia_id, anio, secuencia, numero, estado, ruta_borrador, hash_borrador,
                                  creado_por)
                VALUES (gen_random_uuid(), :tramite, :anio, :secuencia, :numero, 'PENDIENTE_FIRMA', :ruta, :hash,
                        :secretario)
                """)
            .param("tramite", tramite)
            .param("anio", numero.anio())
            .param("secuencia", numero.secuencia())
            .param("numero", numero.numero())
            .param("ruta", archivo.ruta())
            .param("hash", archivo.hashSha256())
            .param("secretario", secretario)
            .update();
    }
}

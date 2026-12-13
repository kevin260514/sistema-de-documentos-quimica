package ec.edu.uce.fq.pasantias.documento;

import ec.edu.uce.fq.pasantias.config.AppProperties;
import ec.edu.uce.fq.pasantias.documento.AlmacenDocumentos.ArchivoGuardado;
import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import ec.edu.uce.fq.pasantias.pasantia.BloqueoTramiteEditable;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sube un documento de la etapa editable del trámite (SPEC-010, SPEC-015). El archivo se escribe antes de la
 * transacción y se descarta si la fila no llega a guardarse, de modo que nunca quede una fila sin archivo.
 */
@Service
public class CargaDocumentos {

    private static final int MAX_NOMBRE = 255;

    private final JdbcClient jdbc;
    private final AlmacenDocumentos almacen;
    private final AuditoriaTramites auditoria;
    private final BloqueoTramiteEditable bloqueo;
    private final TransactionTemplate transaccion;
    private final int maximoMb;

    public CargaDocumentos(JdbcClient jdbc, AlmacenDocumentos almacen, AuditoriaTramites auditoria,
                           BloqueoTramiteEditable bloqueo, PlatformTransactionManager transacciones,
                           AppProperties propiedades) {
        this.jdbc = jdbc;
        this.almacen = almacen;
        this.auditoria = auditoria;
        this.bloqueo = bloqueo;
        this.transaccion = new TransactionTemplate(transacciones);
        this.maximoMb = propiedades.storage().maxArchivoMb();
    }

    public DocumentoSubido subir(UUID usuario, UUID tramite, String tipo, String nombreOriginal, long tamano,
                                 InputStream contenido) {
        if (tamano > maximoMb * 1024L * 1024L) {
            throw new ArchivoDemasiadoGrandeException(maximoMb);
        }
        Etapa etapa = etapaDelTipo(tipo);
        // Comprobación previa para no escribir archivos de solicitudes que serán rechazadas;
        // la transacción la repite con el trámite bloqueado.
        bloqueo.comprobar(usuario, tramite, etapa);

        ArchivoGuardado archivo = almacen.guardarPdf(tramite, contenido);
        try {
            return transaccion.execute(estado -> {
                bloqueo.bloquear(usuario, tramite, etapa, null);
                DocumentoSubido documento =
                    insertar(usuario, tramite, etapa, tipo, nombreSeguro(nombreOriginal), archivo);
                auditoria.registrar(usuario, RolOperativo.ESTUDIANTE, Accion.SUBIR_DOCUMENTO, tramite);
                return documento;
            });
        } catch (RuntimeException error) {
            almacen.descartar(archivo.ruta());
            throw error;
        }
    }

    /** Un tipo inexistente o inactivo no se distingue de un documento inexistente. */
    private Etapa etapaDelTipo(String tipo) {
        return jdbc.sql("SELECT etapa FROM tipo_documento WHERE codigo = :tipo AND activo")
            .param("tipo", tipo)
            .query((rs, fila) -> Etapa.valueOf(rs.getString("etapa")))
            .optional()
            .orElseThrow(DocumentoNoEncontradoException::new);
    }

    /** El trámite está bloqueado: la versión siguiente no puede repetirse por cargas concurrentes. */
    private DocumentoSubido insertar(UUID usuario, UUID tramite, Etapa etapa, String tipo, String nombre,
                                     ArchivoGuardado archivo) {
        return jdbc.sql("""
                INSERT INTO documento (id, pasantia_id, etapa, tipo, nombre_original, ruta, tipo_mime,
                                       tamano_bytes, hash_sha256, version, subido_por)
                SELECT gen_random_uuid(), :tramite, :etapa, :tipo, :nombre, :ruta, 'application/pdf',
                       :tamano, :hash, COALESCE(MAX(version), 0) + 1, :usuario
                FROM documento
                WHERE pasantia_id = :tramite AND tipo = :tipo
                RETURNING id, nombre_original, tamano_bytes, version, subido_en
                """)
            .param("tramite", tramite)
            .param("etapa", etapa.name())
            .param("tipo", tipo)
            .param("nombre", nombre)
            .param("ruta", archivo.ruta())
            .param("tamano", archivo.tamanoBytes())
            .param("hash", archivo.hashSha256())
            .param("usuario", usuario)
            .query((rs, fila) -> new DocumentoSubido(rs.getObject("id", UUID.class), rs.getString("nombre_original"),
                rs.getLong("tamano_bytes"), rs.getInt("version"), rs.getObject("subido_en", OffsetDateTime.class)))
            .single();
    }

    /** Conserva solo el nombre final (algunos navegadores envían la ruta completa) sin caracteres de control. */
    static String nombreSeguro(String nombreOriginal) {
        String nombre = nombreOriginal == null ? "" : nombreOriginal;
        nombre = nombre.substring(Math.max(nombre.lastIndexOf('/'), nombre.lastIndexOf('\\')) + 1);
        nombre = nombre.replaceAll("\\p{Cntrl}", "").strip();
        if (nombre.isEmpty()) {
            nombre = "documento.pdf";
        }
        return nombre.length() <= MAX_NOMBRE ? nombre : nombre.substring(nombre.length() - MAX_NOMBRE);
    }
}

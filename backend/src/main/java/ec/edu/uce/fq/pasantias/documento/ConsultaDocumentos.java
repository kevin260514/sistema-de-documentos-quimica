package ec.edu.uce.fq.pasantias.documento;

import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import ec.edu.uce.fq.pasantias.pasantia.TramiteNoEncontradoException;
import ec.edu.uce.fq.pasantias.pasantia.TramitesEnviados;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Consultas de documentos filtradas siempre por el dueño del trámite (RN3). */
@Service
public class ConsultaDocumentos {

    private final JdbcClient jdbc;

    public ConsultaDocumentos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Requisitos de una etapa del trámite propio del estudiante. */
    public List<Requisito> requisitos(UUID usuario, UUID tramite, Etapa etapa) {
        verificarDueno(usuario, tramite);
        return requisitos(tramite, etapa);
    }

    /**
     * Requisitos activos de la etapa con la versión vigente de cada documento.
     * Quien llama ya comprobó el acceso al trámite.
     */
    public List<Requisito> requisitos(UUID tramite, Etapa etapa) {
        return jdbc.sql("""
                SELECT t.codigo, t.nombre, t.obligatorio,
                       d.id, d.nombre_original, d.tamano_bytes, d.version, d.subido_en
                FROM tipo_documento t
                LEFT JOIN LATERAL (
                    SELECT v.id, v.nombre_original, v.tamano_bytes, v.version, v.subido_en
                    FROM documento v
                    WHERE v.pasantia_id = :tramite AND v.tipo = t.codigo
                    ORDER BY v.version DESC
                    LIMIT 1
                ) d ON TRUE
                WHERE t.etapa = :etapa AND t.activo
                ORDER BY t.orden, t.codigo
                """)
            .param("tramite", tramite)
            .param("etapa", etapa.name())
            .query((rs, fila) -> new Requisito(rs.getString("codigo"), rs.getString("nombre"),
                rs.getBoolean("obligatorio"), leerDocumento(rs)))
            .list();
    }

    /** Cualquier versión de un documento del trámite propio del estudiante. */
    public ArchivoDeDocumento archivo(UUID usuario, UUID tramite, UUID documento) {
        return archivo("s.usuario_id = :usuario", tramite, documento, Map.of("usuario", usuario));
    }

    /** Cualquier versión de un documento de un trámite enviado alguna vez ({@link TramitesEnviados}). */
    public ArchivoDeDocumento archivoDeTramiteEnviado(UUID tramite, UUID documento) {
        return archivo(TramitesEnviados.CONDICION, tramite, documento, Map.of());
    }

    private ArchivoDeDocumento archivo(String condicion, UUID tramite, UUID documento, Map<String, ?> parametros) {
        return jdbc.sql("""
                SELECT d.nombre_original, d.ruta
                FROM documento d
                JOIN pasantia p ON p.id = d.pasantia_id
                JOIN estudiante s ON s.id = p.estudiante_id
                WHERE d.id = :documento AND d.pasantia_id = :tramite AND\s
                """ + condicion)
            .param("documento", documento)
            .param("tramite", tramite)
            .params(parametros)
            .query((rs, fila) -> new ArchivoDeDocumento(rs.getString("nombre_original"), rs.getString("ruta")))
            .optional()
            .orElseThrow(DocumentoNoEncontradoException::new);
    }

    private void verificarDueno(UUID usuario, UUID tramite) {
        boolean propio = jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM pasantia p JOIN estudiante s ON s.id = p.estudiante_id
                    WHERE p.id = :tramite AND s.usuario_id = :usuario
                )
                """)
            .param("tramite", tramite)
            .param("usuario", usuario)
            .query(Boolean.class)
            .single();
        if (!propio) {
            throw new TramiteNoEncontradoException();
        }
    }

    private static DocumentoSubido leerDocumento(ResultSet rs) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        if (id == null) {
            return null;
        }
        return new DocumentoSubido(id, rs.getString("nombre_original"), rs.getLong("tamano_bytes"),
            rs.getInt("version"), rs.getObject("subido_en", OffsetDateTime.class));
    }

    public record ArchivoDeDocumento(String nombreOriginal, String ruta) {}
}

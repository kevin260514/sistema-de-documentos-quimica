package ec.edu.uce.fq.pasantias.aval;

import ec.edu.uce.fq.pasantias.documento.ConsultaDocumentos.ArchivoDeDocumento;
import ec.edu.uce.fq.pasantias.documento.DocumentoNoEncontradoException;
import ec.edu.uce.fq.pasantias.domain.workflow.EstadoAval;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Avales de un trámite y sus archivos (SPEC-016). */
@Service
public class ConsultaAvales {

    private final JdbcClient jdbc;

    public ConsultaAvales(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Todos los avales del trámite, el más reciente primero: los rechazos explican por qué se generó otro. */
    public List<AvalEmitido> deTramite(UUID tramite) {
        return jdbc.sql("""
                SELECT id, numero, estado, creado_en, resuelto_en, motivo
                FROM aval
                WHERE pasantia_id = :tramite
                ORDER BY creado_en DESC, numero DESC
                """)
            .param("tramite", tramite)
            .query((rs, fila) -> new AvalEmitido(rs.getObject("id", UUID.class), rs.getString("numero"),
                EstadoAval.valueOf(rs.getString("estado")), rs.getObject("creado_en", OffsetDateTime.class),
                rs.getObject("resuelto_en", OffsetDateTime.class), rs.getString("motivo")))
            .list();
    }

    public boolean tieneAvales(UUID tramite) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM aval WHERE pasantia_id = :tramite)")
            .param("tramite", tramite)
            .query(Boolean.class)
            .single();
    }

    /** El escaneo firmado si existe; si no, el PDF generado por el sistema. */
    public ArchivoDeDocumento archivo(UUID tramite, UUID aval) {
        return jdbc.sql("""
                SELECT numero, ruta_firmado IS NOT NULL AS firmado, COALESCE(ruta_firmado, ruta_borrador) AS ruta
                FROM aval
                WHERE id = :aval AND pasantia_id = :tramite
                """)
            .param("aval", aval)
            .param("tramite", tramite)
            .query((rs, fila) -> archivo(rs.getString("numero"), rs.getBoolean("firmado"), rs.getString("ruta")))
            .optional()
            .orElseThrow(DocumentoNoEncontradoException::new);
    }

    /** El aval firmado del trámite propio del estudiante (RN3). */
    public ArchivoDeDocumento archivoFirmado(UUID usuario, UUID tramite) {
        return jdbc.sql("""
                SELECT a.numero, a.ruta_firmado AS ruta
                FROM aval a
                JOIN pasantia p ON p.id = a.pasantia_id
                JOIN estudiante s ON s.id = p.estudiante_id
                WHERE a.pasantia_id = :tramite AND s.usuario_id = :usuario AND a.estado = 'FIRMADO'
                """)
            .param("tramite", tramite)
            .param("usuario", usuario)
            .query((rs, fila) -> archivo(rs.getString("numero"), true, rs.getString("ruta")))
            .optional()
            .orElseThrow(DocumentoNoEncontradoException::new);
    }

    private static ArchivoDeDocumento archivo(String numero, boolean firmado, String ruta) {
        return new ArchivoDeDocumento(numero + (firmado ? "-firmado" : "") + ".pdf", ruta);
    }
}

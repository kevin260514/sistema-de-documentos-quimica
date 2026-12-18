package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.pasantia.TramitesEnviados;
import ec.edu.uce.fq.pasantias.revision.Expediente.Alerta;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Señales de posible fraude en los documentos de un trámite, para que Secretaría las revise antes de decidir
 * (SPEC-021). No bloquean nada: un archivo idéntico se detecta por su SHA-256, pero solo una persona puede juzgar si
 * hay una explicación. Solo se mira la versión vigente de cada documento del trámite, y solo se compara con trámites
 * enviados de otros estudiantes: un borrador ajeno sigue siendo privado.
 */
@Component
class AlertasDocumentos {

    private static final String VIGENTES = """
        WITH vigentes AS (
            SELECT DISTINCT ON (d.tipo) d.tipo, d.hash_sha256, t.nombre, t.orden
            FROM documento d
            JOIN tipo_documento t ON t.codigo = d.tipo
            WHERE d.pasantia_id = :tramite
            ORDER BY d.tipo, d.version DESC
        )
        """;

    private final JdbcClient jdbc;

    AlertasDocumentos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Alerta> de(UUID tramite) {
        List<Alerta> alertas = new ArrayList<>(mismoArchivoEnVariosDocumentos(tramite));
        alertas.addAll(archivoDeOtroEstudiante(tramite));
        return List.copyOf(alertas);
    }

    /** Un mismo PDF presentado como dos o más documentos distintos del trámite. */
    private List<Alerta> mismoArchivoEnVariosDocumentos(UUID tramite) {
        return jdbc.sql(VIGENTES + """
                SELECT string_agg(nombre, ', ' ORDER BY orden, nombre) AS documentos
                FROM vigentes
                GROUP BY hash_sha256
                HAVING count(*) > 1
                ORDER BY min(orden)
                """)
            .param("tramite", tramite)
            .query((rs, fila) -> new Alerta(Alerta.Tipo.MISMO_ARCHIVO,
                "Se subió el mismo archivo para: " + rs.getString("documentos") + "."))
            .list();
    }

    /** Un documento idéntico a uno del trámite enviado de otro estudiante. */
    private List<Alerta> archivoDeOtroEstudiante(UUID tramite) {
        return jdbc.sql(VIGENTES + """
                SELECT DISTINCT v.nombre AS documento, v.orden, u.nombres || ' ' || u.apellidos AS estudiante,
                       pa.nombre AS periodo
                FROM vigentes v
                JOIN documento d ON d.hash_sha256 = v.hash_sha256 AND d.pasantia_id <> :tramite
                JOIN pasantia p ON p.id = d.pasantia_id
                JOIN estudiante s ON s.id = p.estudiante_id
                JOIN usuario u ON u.id = s.usuario_id
                JOIN periodo_academico pa ON pa.id = p.periodo_id
                WHERE %s
                  AND p.estudiante_id <> (SELECT estudiante_id FROM pasantia WHERE id = :tramite)
                ORDER BY v.orden, estudiante
                """.formatted(TramitesEnviados.CONDICION))
            .param("tramite", tramite)
            .query((rs, fila) -> new Alerta(Alerta.Tipo.ARCHIVO_DE_OTRO_ESTUDIANTE,
                "«%s» es idéntico a un documento del trámite de %s (%s).".formatted(
                    rs.getString("documento"), rs.getString("estudiante"), rs.getString("periodo"))))
            .list();
    }
}

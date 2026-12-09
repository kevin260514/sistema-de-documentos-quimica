package ec.edu.uce.fq.pasantias.pasantia;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class ConsultaMisTramites {
    private final JdbcClient jdbc;

    public ConsultaMisTramites(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina listar(UUID usuario, int pagina, int tamano) {
        var resultados = jdbc.sql("""
                SELECT p.id, pa.nombre AS periodo, e.nombre AS entidad, p.estado, p.actualizado_en,
                       (
                           SELECT r.comentario
                           FROM revision r
                           WHERE r.pasantia_id = p.id AND r.decision = 'OBSERVADO'
                             AND r.etapa = CASE p.estado
                                 WHEN 'OBSERVADA' THEN 'SOLICITUD'
                                 WHEN 'EVIDENCIAS_OBSERVADAS' THEN 'EVIDENCIAS'
                             END
                           ORDER BY r.fecha DESC, r.id DESC
                           LIMIT 1
                       ) AS observacion
                FROM pasantia p
                JOIN estudiante s ON s.id = p.estudiante_id
                JOIN periodo_academico pa ON pa.id = p.periodo_id
                LEFT JOIN entidad_receptora e ON e.id = p.entidad_id
                WHERE s.usuario_id = :usuario
                ORDER BY p.creado_en DESC, p.id DESC
                LIMIT :limite OFFSET :offset
                """)
            .param("usuario", usuario)
            .param("limite", tamano + 1)
            .param("offset", (long) pagina * tamano)
            .query((rs, fila) -> new Resumen(
                rs.getObject("id", UUID.class), rs.getString("periodo"), rs.getString("entidad"),
                rs.getString("estado"), rs.getObject("actualizado_en", OffsetDateTime.class),
                rs.getString("observacion")))
            .list();

        boolean haySiguiente = resultados.size() > tamano;
        return new Pagina(haySiguiente ? List.copyOf(resultados.subList(0, tamano)) : resultados,
            pagina, haySiguiente);
    }

    public record Resumen(UUID id, String periodo, String entidad, String estado,
                          OffsetDateTime actualizadoEn, String observacion) {}

    public record Pagina(List<Resumen> tramites, int pagina, boolean haySiguiente) {}
}

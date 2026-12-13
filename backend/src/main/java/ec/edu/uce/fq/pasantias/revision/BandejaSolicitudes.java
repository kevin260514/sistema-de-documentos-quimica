package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Trámites con una etapa enviada que espera la decisión de Secretaría (solicitud o evidencias), el envío más antiguo
 * primero (SPEC-012, SPEC-015).
 */
@Service
public class BandejaSolicitudes {

    private final JdbcClient jdbc;

    public BandejaSolicitudes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina pendientes(int pagina, int tamano) {
        List<SolicitudPendiente> filas = jdbc.sql("""
                SELECT p.id, p.estado, u.nombres || ' ' || u.apellidos AS estudiante, u.cedula, c.nombre AS carrera,
                       pa.nombre AS periodo, e.nombre AS entidad, envio.fecha AS enviada_en
                FROM pasantia p
                CROSS JOIN LATERAL (
                    SELECT CASE p.estado
                        WHEN 'EVIDENCIAS_ENVIADAS' THEN p.evidencias_enviadas_en
                        ELSE p.enviada_en
                    END AS fecha
                ) envio
                JOIN estudiante s ON s.id = p.estudiante_id
                JOIN usuario u ON u.id = s.usuario_id
                JOIN carrera c ON c.id = s.carrera_id
                JOIN periodo_academico pa ON pa.id = p.periodo_id
                LEFT JOIN entidad_receptora e ON e.id = p.entidad_id
                WHERE p.estado IN ('ENVIADA', 'EVIDENCIAS_ENVIADAS')
                ORDER BY envio.fecha, p.id
                LIMIT :limite OFFSET :desde
                """)
            .param("limite", tamano + 1)
            .param("desde", (long) pagina * tamano)
            .query((rs, fila) -> new SolicitudPendiente(rs.getObject("id", UUID.class),
                EstadoPasantia.valueOf(rs.getString("estado")).etapaEnRevision().orElseThrow(),
                rs.getString("estudiante"), rs.getString("cedula"), rs.getString("carrera"), rs.getString("periodo"),
                rs.getString("entidad"), rs.getObject("enviada_en", OffsetDateTime.class)))
            .list();
        boolean haySiguiente = filas.size() > tamano;
        return new Pagina(haySiguiente ? List.copyOf(filas.subList(0, tamano)) : filas, pagina, haySiguiente);
    }

    /** {@code enviadaEn} es la fecha del último envío de la etapa en revisión. */
    public record SolicitudPendiente(UUID id, Etapa etapa, String estudiante, String cedula, String carrera,
                                     String periodo, String entidad, OffsetDateTime enviadaEn) {}

    public record Pagina(List<SolicitudPendiente> solicitudes, int pagina, boolean haySiguiente) {}
}

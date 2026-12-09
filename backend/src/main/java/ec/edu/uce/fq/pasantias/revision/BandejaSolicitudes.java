package ec.edu.uce.fq.pasantias.revision;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Solicitudes enviadas que esperan la decisión de Secretaría, la más antigua primero. */
@Service
public class BandejaSolicitudes {

    private final JdbcClient jdbc;

    public BandejaSolicitudes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina pendientes(int pagina, int tamano) {
        List<SolicitudPendiente> filas = jdbc.sql("""
                SELECT p.id, u.nombres || ' ' || u.apellidos AS estudiante, u.cedula, c.nombre AS carrera,
                       pa.nombre AS periodo, e.nombre AS entidad, p.enviada_en
                FROM pasantia p
                JOIN estudiante s ON s.id = p.estudiante_id
                JOIN usuario u ON u.id = s.usuario_id
                JOIN carrera c ON c.id = s.carrera_id
                JOIN periodo_academico pa ON pa.id = p.periodo_id
                LEFT JOIN entidad_receptora e ON e.id = p.entidad_id
                WHERE p.estado = 'ENVIADA'
                ORDER BY p.enviada_en, p.id
                LIMIT :limite OFFSET :desde
                """)
            .param("limite", tamano + 1)
            .param("desde", (long) pagina * tamano)
            .query((rs, fila) -> new SolicitudPendiente(rs.getObject("id", UUID.class), rs.getString("estudiante"),
                rs.getString("cedula"), rs.getString("carrera"), rs.getString("periodo"), rs.getString("entidad"),
                rs.getObject("enviada_en", OffsetDateTime.class)))
            .list();
        boolean haySiguiente = filas.size() > tamano;
        return new Pagina(haySiguiente ? List.copyOf(filas.subList(0, tamano)) : filas, pagina, haySiguiente);
    }

    public record SolicitudPendiente(UUID id, String estudiante, String cedula, String carrera, String periodo,
                                     String entidad, OffsetDateTime enviadaEn) {}

    public record Pagina(List<SolicitudPendiente> solicitudes, int pagina, boolean haySiguiente) {}
}

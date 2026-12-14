package ec.edu.uce.fq.pasantias.aval;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Avales que esperan la firma del Subdecanato, el más antiguo primero (SPEC-016). */
@Service
public class BandejaAvales {

    private final JdbcClient jdbc;

    public BandejaAvales(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina pendientes(int pagina, int tamano) {
        List<AvalPendiente> filas = jdbc.sql("""
                SELECT p.id AS tramite, a.numero, u.nombres || ' ' || u.apellidos AS estudiante, u.cedula,
                       c.nombre AS carrera, e.nombre AS entidad, a.creado_en
                FROM aval a
                JOIN pasantia p ON p.id = a.pasantia_id
                JOIN estudiante s ON s.id = p.estudiante_id
                JOIN usuario u ON u.id = s.usuario_id
                JOIN carrera c ON c.id = s.carrera_id
                JOIN entidad_receptora e ON e.id = p.entidad_id
                WHERE a.estado = 'PENDIENTE_FIRMA'
                ORDER BY a.creado_en, a.numero
                LIMIT :limite OFFSET :desde
                """)
            .param("limite", tamano + 1)
            .param("desde", (long) pagina * tamano)
            .query((rs, fila) -> new AvalPendiente(rs.getObject("tramite", UUID.class), rs.getString("numero"),
                rs.getString("estudiante"), rs.getString("cedula"), rs.getString("carrera"), rs.getString("entidad"),
                rs.getObject("creado_en", OffsetDateTime.class)))
            .list();
        boolean haySiguiente = filas.size() > tamano;
        return new Pagina(haySiguiente ? List.copyOf(filas.subList(0, tamano)) : filas, pagina, haySiguiente);
    }

    public record AvalPendiente(UUID tramite, String numero, String estudiante, String cedula, String carrera,
                                String entidad, OffsetDateTime generadoEn) {}

    public record Pagina(List<AvalPendiente> avales, int pagina, boolean haySiguiente) {}
}

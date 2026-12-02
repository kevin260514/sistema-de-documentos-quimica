package ec.edu.uce.fq.pasantias.usuario;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditoriaUsuarios {

    private final JdbcTemplate jdbc;

    public AuditoriaUsuarios(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(UUID actorId, UUID usuarioId, Accion accion) {
        jdbc.update("""
            INSERT INTO auditoria (id, usuario_id, accion, entidad, entidad_id, rol_efectivo)
            VALUES (?, ?, ?, 'USUARIO', ?, 'ADMIN')
            """, UUID.randomUUID(), actorId, accion.name(), usuarioId);
    }

    @Transactional(readOnly = true)
    public Pagina listar(UUID usuarioId, int pagina, int tamano) {
        List<Evento> eventos = jdbc.query("""
            SELECT id, usuario_id, rol_efectivo, accion, fecha
            FROM auditoria
            WHERE entidad = 'USUARIO' AND entidad_id = ? AND rol_efectivo = 'ADMIN'
            ORDER BY fecha DESC, id DESC
            LIMIT ? OFFSET ?
            """, (fila, numero) -> new Evento(
                fila.getObject("id", UUID.class),
                fila.getObject("usuario_id", UUID.class),
                fila.getString("rol_efectivo"),
                fila.getString("accion"),
                fila.getObject("fecha", OffsetDateTime.class).toInstant()
            ), usuarioId, tamano + 1, (long) pagina * tamano);
        boolean haySiguiente = eventos.size() > tamano;
        return new Pagina(List.copyOf(haySiguiente ? eventos.subList(0, tamano) : eventos),
            pagina, haySiguiente);
    }

    public enum Accion {
        CUENTA_CREADA, DATOS_PERSONALES_EDITADOS, ROLES_MODIFICADOS,
        CUENTA_DESACTIVADA, CUENTA_REACTIVADA, CONTRASENA_RESTABLECIDA
    }

    public record Evento(UUID id, UUID actorId, String rolEfectivo, String accion, Instant fecha) {}

    public record Pagina(List<Evento> eventos, int pagina, boolean haySiguiente) {}
}

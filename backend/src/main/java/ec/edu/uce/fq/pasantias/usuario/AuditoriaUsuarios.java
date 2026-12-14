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

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarRechazo(UUID actorId, UUID usuarioId, Operacion operacion, Motivo motivo) {
        jdbc.update("""
            INSERT INTO auditoria (id, usuario_id, accion, entidad, entidad_id, rol_efectivo, motivo_rechazo)
            VALUES (?, ?, ?, 'USUARIO', ?, 'ADMIN', ?)
            """, UUID.randomUUID(), actorId, operacion.name(), usuarioId, motivo.name());
    }

    @Transactional(readOnly = true)
    public Pagina listar(UUID usuarioId, int pagina, int tamano) {
        return listar("entidad_id = ?", pagina, tamano, usuarioId);
    }

    @Transactional(readOnly = true)
    public Pagina listarRechazos(int pagina, int tamano) {
        return listar("motivo_rechazo IS NOT NULL", pagina, tamano);
    }

    private Pagina listar(String condicion, int pagina, int tamano, Object... filtros) {
        Object[] parametros = java.util.Arrays.copyOf(filtros, filtros.length + 2);
        parametros[filtros.length] = tamano + 1;
        parametros[filtros.length + 1] = (long) pagina * tamano;
        List<Evento> eventos = jdbc.query("""
            SELECT id, usuario_id, entidad_id, rol_efectivo, accion, fecha, motivo_rechazo
            FROM auditoria
            WHERE entidad = 'USUARIO' AND rol_efectivo = 'ADMIN' AND %s
            ORDER BY fecha DESC, id DESC
            LIMIT ? OFFSET ?
            """.formatted(condicion), (fila, numero) -> new Evento(
                fila.getObject("id", UUID.class),
                fila.getObject("usuario_id", UUID.class),
                fila.getObject("entidad_id", UUID.class),
                fila.getString("rol_efectivo"),
                fila.getString("accion"),
                fila.getObject("fecha", OffsetDateTime.class).toInstant(),
                fila.getString("motivo_rechazo")
            ), parametros);
        boolean haySiguiente = eventos.size() > tamano;
        return new Pagina(List.copyOf(haySiguiente ? eventos.subList(0, tamano) : eventos),
            pagina, haySiguiente);
    }

    public enum Accion {
        CUENTA_CREADA, DATOS_PERSONALES_EDITADOS, ROLES_MODIFICADOS,
        CUENTA_DESACTIVADA, CUENTA_REACTIVADA, CONTRASENA_RESTABLECIDA
    }

    public enum Operacion {
        ALTA_CUENTA, EDICION_DATOS_PERSONALES, CAMBIO_ESTADO, CAMBIO_ROLES, RESTABLECIMIENTO_CONTRASENA
    }

    public enum Motivo {
        DATOS_INVALIDOS, CUENTA_PROTEGIDA, CUENTA_NO_ENCONTRADA, DATOS_DUPLICADOS
    }

    public record Evento(UUID id, UUID actorId, UUID usuarioId, String rolEfectivo,
                         String accion, Instant fecha, String motivoRechazo) {}

    public record Pagina(List<Evento> eventos, int pagina, boolean haySiguiente) {}
}

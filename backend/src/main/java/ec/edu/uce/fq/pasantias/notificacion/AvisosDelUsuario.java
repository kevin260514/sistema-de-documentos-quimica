package ec.edu.uce.fq.pasantias.notificacion;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Los avisos de un usuario: siempre filtrados por su cuenta (SPEC-017). */
@Service
public class AvisosDelUsuario {

    private final JdbcClient jdbc;

    public AvisosDelUsuario(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina listar(UUID usuario, int pagina, int tamano) {
        List<AvisoRecibido> filas = jdbc.sql("""
                SELECT id, asunto, mensaje, pasantia_id, rol_destinatario, leida, creada_en
                FROM notificacion
                WHERE usuario_id = :usuario
                ORDER BY creada_en DESC, id
                LIMIT :limite OFFSET :inicio
                """)
            .param("usuario", usuario)
            .param("limite", tamano + 1)
            .param("inicio", (long) pagina * tamano)
            .query((rs, fila) -> new AvisoRecibido(rs.getObject("id", UUID.class), rs.getString("asunto"),
                rs.getString("mensaje"), rs.getObject("pasantia_id", UUID.class), rs.getString("rol_destinatario"),
                rs.getBoolean("leida"), rs.getObject("creada_en", OffsetDateTime.class)))
            .list();
        boolean haySiguiente = filas.size() > tamano;
        return new Pagina(haySiguiente ? List.copyOf(filas.subList(0, tamano)) : filas, noLeidas(usuario), pagina,
            haySiguiente);
    }

    public long noLeidas(UUID usuario) {
        return jdbc.sql("SELECT count(*) FROM notificacion WHERE usuario_id = :usuario AND NOT leida")
            .param("usuario", usuario)
            .query(Long.class)
            .single();
    }

    /** {@code false} si el aviso no existe o es de otro usuario. Marcarlo dos veces no cambia la fecha de lectura. */
    @Transactional
    public boolean marcarLeido(UUID usuario, UUID aviso) {
        return jdbc.sql("""
                UPDATE notificacion SET leida = TRUE, leida_en = COALESCE(leida_en, now())
                WHERE id = :aviso AND usuario_id = :usuario
                """)
            .param("aviso", aviso)
            .param("usuario", usuario)
            .update() == 1;
    }

    @Transactional
    public void marcarTodosLeidos(UUID usuario) {
        jdbc.sql("UPDATE notificacion SET leida = TRUE, leida_en = now() WHERE usuario_id = :usuario AND NOT leida")
            .param("usuario", usuario)
            .update();
    }

    /** {@code tramite} y {@code rol} indican qué pantalla abrir; pueden ser {@code null} en avisos generales. */
    public record AvisoRecibido(UUID id, String asunto, String mensaje, UUID tramite, String rol, boolean leida,
                                OffsetDateTime creadaEn) {}

    public record Pagina(List<AvisoRecibido> notificaciones, long noLeidas, int pagina, boolean haySiguiente) {}
}

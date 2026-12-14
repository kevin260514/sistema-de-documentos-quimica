package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Trámites que esperan una acción de Secretaría, el que espera desde hace más tiempo primero: revisar la solicitud o
 * las evidencias enviadas (SPEC-012, SPEC-015) o generar el aval (SPEC-016).
 */
@Service
public class BandejaSolicitudes {

    /** Cada tarea corresponde a un estado y se ordena por la fecha en que el trámite llegó a él. */
    public enum Tarea {
        REVISAR_SOLICITUD(EstadoPasantia.ENVIADA, "p.enviada_en"),
        REVISAR_EVIDENCIAS(EstadoPasantia.EVIDENCIAS_ENVIADAS, "p.evidencias_enviadas_en"),
        GENERAR_AVAL(EstadoPasantia.EVIDENCIAS_APROBADAS, "p.actualizado_en");

        private final EstadoPasantia estado;
        private final String columnaFecha;

        Tarea(EstadoPasantia estado, String columnaFecha) {
            this.estado = estado;
            this.columnaFecha = columnaFecha;
        }

        static Tarea de(EstadoPasantia estado) {
            return Arrays.stream(values()).filter(tarea -> tarea.estado == estado).findFirst().orElseThrow();
        }
    }

    // Se arma con las constantes de Tarea, nunca con datos de la petición.
    private static final String CONSULTA = """
        SELECT p.id, p.estado, u.nombres || ' ' || u.apellidos AS estudiante, u.cedula, c.nombre AS carrera,
               pa.nombre AS periodo, e.nombre AS entidad, %s AS desde
        FROM pasantia p
        JOIN estudiante s ON s.id = p.estudiante_id
        JOIN usuario u ON u.id = s.usuario_id
        JOIN carrera c ON c.id = s.carrera_id
        JOIN periodo_academico pa ON pa.id = p.periodo_id
        LEFT JOIN entidad_receptora e ON e.id = p.entidad_id
        WHERE p.estado IN (%s)
        ORDER BY desde, p.id
        LIMIT :limite OFFSET :inicio
        """.formatted(
            Arrays.stream(Tarea.values())
                .map(tarea -> "WHEN '%s' THEN %s".formatted(tarea.estado.name(), tarea.columnaFecha))
                .collect(Collectors.joining(" ", "CASE p.estado ", " END")),
            Arrays.stream(Tarea.values())
                .map(tarea -> "'" + tarea.estado.name() + "'")
                .collect(Collectors.joining(", ")));

    private final JdbcClient jdbc;

    public BandejaSolicitudes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina pendientes(int pagina, int tamano) {
        List<SolicitudPendiente> filas = jdbc.sql(CONSULTA)
            .param("limite", tamano + 1)
            .param("inicio", (long) pagina * tamano)
            .query((rs, fila) -> new SolicitudPendiente(rs.getObject("id", UUID.class),
                Tarea.de(EstadoPasantia.valueOf(rs.getString("estado"))),
                rs.getString("estudiante"), rs.getString("cedula"), rs.getString("carrera"), rs.getString("periodo"),
                rs.getString("entidad"), rs.getObject("desde", OffsetDateTime.class)))
            .list();
        boolean haySiguiente = filas.size() > tamano;
        return new Pagina(haySiguiente ? List.copyOf(filas.subList(0, tamano)) : filas, pagina, haySiguiente);
    }

    /** {@code desde}: cuándo llegó el trámite a la tarea (envío de la etapa o aprobación de las evidencias). */
    public record SolicitudPendiente(UUID id, Tarea tarea, String estudiante, String cedula, String carrera,
                                     String periodo, String entidad, OffsetDateTime desde) {}

    public record Pagina(List<SolicitudPendiente> solicitudes, int pagina, boolean haySiguiente) {}
}

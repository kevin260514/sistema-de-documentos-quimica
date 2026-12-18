package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.common.BusquedaTexto;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Trámites que esperan una acción de Secretaría, el que espera desde hace más tiempo primero: revisar la solicitud o
 * las evidencias enviadas (SPEC-012, SPEC-015) o generar el aval (SPEC-016). Se filtran por tarea y por texto
 * (cédula, estudiante o entidad), y cada página trae cuántos pendientes hay de cada tarea con ese texto (SPEC-022).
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

    // Se arma con las constantes de Tarea y nombres de columnas fijos, nunca con datos de la petición.
    private static final String DESDE = """
        FROM pasantia p
        JOIN estudiante s ON s.id = p.estudiante_id
        JOIN usuario u ON u.id = s.usuario_id
        JOIN carrera c ON c.id = s.carrera_id
        JOIN periodo_academico pa ON pa.id = p.periodo_id
        LEFT JOIN entidad_receptora e ON e.id = p.entidad_id
        WHERE p.estado IN (%s)
          AND %s
        """.formatted(
            Arrays.stream(Tarea.values())
                .map(tarea -> "'" + tarea.estado.name() + "'")
                .collect(Collectors.joining(", ")),
            BusquedaTexto.condicion("u.cedula", "u.nombres || ' ' || u.apellidos", "e.nombre"));

    private static final String CONSULTA = """
        SELECT p.id, p.estado, u.nombres || ' ' || u.apellidos AS estudiante, u.cedula, c.nombre AS carrera, s.nivel,
               pa.nombre AS periodo, e.nombre AS entidad, %s AS desde
        """.formatted(Arrays.stream(Tarea.values())
                .map(tarea -> "WHEN '%s' THEN %s".formatted(tarea.estado.name(), tarea.columnaFecha))
                .collect(Collectors.joining(" ", "CASE p.estado ", " END")))
        + DESDE + """
          AND (CAST(:estado AS VARCHAR) IS NULL OR p.estado = :estado)
        ORDER BY desde, p.id
        LIMIT :limite OFFSET :inicio
        """;

    private static final String TOTALES = "SELECT p.estado, count(*) AS cantidad " + DESDE + " GROUP BY p.estado";

    private final JdbcClient jdbc;

    public BandejaSolicitudes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina pendientes(Filtro filtro, int pagina, int tamano) {
        String patron = BusquedaTexto.patron(filtro.texto());
        List<SolicitudPendiente> filas = jdbc.sql(CONSULTA)
            .param("patron", patron)
            .param("estado", filtro.tarea() == null ? null : filtro.tarea().estado.name())
            .param("limite", tamano + 1)
            .param("inicio", (long) pagina * tamano)
            .query((rs, fila) -> new SolicitudPendiente(rs.getObject("id", UUID.class),
                Tarea.de(EstadoPasantia.valueOf(rs.getString("estado"))),
                rs.getString("estudiante"), rs.getString("cedula"), rs.getString("carrera"), rs.getInt("nivel"),
                rs.getString("periodo"),
                rs.getString("entidad"), rs.getObject("desde", OffsetDateTime.class)))
            .list();
        boolean haySiguiente = filas.size() > tamano;
        return new Pagina(haySiguiente ? List.copyOf(filas.subList(0, tamano)) : filas, pagina, haySiguiente,
            totales(patron));
    }

    /** Pendientes de cada tarea con el texto buscado; todas aparecen, con cero si no hay ninguno. */
    private Map<Tarea, Long> totales(String patron) {
        Map<Tarea, Long> totales = new EnumMap<>(Tarea.class);
        for (Tarea tarea : Tarea.values()) {
            totales.put(tarea, 0L);
        }
        jdbc.sql(TOTALES).param("patron", patron)
            .query((rs, fila) -> totales.put(Tarea.de(EstadoPasantia.valueOf(rs.getString("estado"))),
                rs.getLong("cantidad")))
            .list();
        return totales;
    }

    /** Ambos campos son opcionales: null o vacío no filtra. */
    public record Filtro(Tarea tarea, String texto) {

        public static final Filtro TODAS = new Filtro(null, null);
    }

    /**
     * {@code semestre}: nivel de la ficha del estudiante. {@code desde}: cuándo llegó el trámite a la tarea (envío de la
     * etapa o aprobación de las evidencias).
     */
    public record SolicitudPendiente(UUID id, Tarea tarea, String estudiante, String cedula, String carrera,
                                     int semestre, String periodo, String entidad, OffsetDateTime desde) {}

    public record Pagina(List<SolicitudPendiente> solicitudes, int pagina, boolean haySiguiente,
                         Map<Tarea, Long> totales) {}
}

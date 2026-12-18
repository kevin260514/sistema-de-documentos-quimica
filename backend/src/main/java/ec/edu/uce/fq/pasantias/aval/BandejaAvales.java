package ec.edu.uce.fq.pasantias.aval;

import ec.edu.uce.fq.pasantias.common.BusquedaTexto;
import ec.edu.uce.fq.pasantias.domain.workflow.EstadoAval;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Avales para el Subdecanato (SPEC-016, SPEC-022): los que esperan su firma primero, el más antiguo antes; después los
 * ya resueltos, el más reciente antes. Se filtran por estado y por texto (cédula, estudiante, entidad o número), y
 * cada página trae cuántos avales hay de cada estado con ese texto.
 */
@Service
public class BandejaAvales {

    private static final String DESDE = """
        FROM aval a
        JOIN pasantia p ON p.id = a.pasantia_id
        JOIN estudiante s ON s.id = p.estudiante_id
        JOIN usuario u ON u.id = s.usuario_id
        JOIN carrera c ON c.id = s.carrera_id
        JOIN entidad_receptora e ON e.id = p.entidad_id
        WHERE %s
        """.formatted(BusquedaTexto.condicion("u.cedula", "u.nombres || ' ' || u.apellidos", "e.nombre", "a.numero"));

    private static final String CONSULTA = """
        SELECT a.id, p.id AS tramite, a.numero, a.estado, u.nombres || ' ' || u.apellidos AS estudiante, u.cedula,
               c.nombre AS carrera, s.nivel, e.nombre AS entidad, a.creado_en, a.resuelto_en
        """ + DESDE + """
          AND (CAST(:estado AS VARCHAR) IS NULL OR a.estado = :estado)
        ORDER BY a.estado = 'PENDIENTE_FIRMA' DESC,
                 CASE WHEN a.estado = 'PENDIENTE_FIRMA' THEN a.creado_en END,
                 coalesce(a.resuelto_en, a.creado_en) DESC, a.numero
        LIMIT :limite OFFSET :inicio
        """;

    private static final String TOTALES = "SELECT a.estado, count(*) AS cantidad " + DESDE + " GROUP BY a.estado";

    private final JdbcClient jdbc;

    public BandejaAvales(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina buscar(Filtro filtro, int pagina, int tamano) {
        String patron = BusquedaTexto.patron(filtro.texto());
        List<AvalListado> filas = jdbc.sql(CONSULTA)
            .param("patron", patron)
            .param("estado", filtro.estado() == null ? null : filtro.estado().name())
            .param("limite", tamano + 1)
            .param("inicio", (long) pagina * tamano)
            .query((rs, fila) -> new AvalListado(rs.getObject("id", UUID.class), rs.getObject("tramite", UUID.class),
                rs.getString("numero"), EstadoAval.valueOf(rs.getString("estado")), rs.getString("estudiante"),
                rs.getString("cedula"), rs.getString("carrera"), rs.getInt("nivel"), rs.getString("entidad"),
                rs.getObject("creado_en", OffsetDateTime.class), rs.getObject("resuelto_en", OffsetDateTime.class)))
            .list();
        boolean haySiguiente = filas.size() > tamano;
        return new Pagina(haySiguiente ? List.copyOf(filas.subList(0, tamano)) : filas, pagina, haySiguiente,
            totales(patron));
    }

    /** Todos los estados aparecen, con cero si no hay avales en él. */
    private Map<EstadoAval, Long> totales(String patron) {
        Map<EstadoAval, Long> totales = new EnumMap<>(EstadoAval.class);
        for (EstadoAval estado : EstadoAval.values()) {
            totales.put(estado, 0L);
        }
        jdbc.sql(TOTALES).param("patron", patron)
            .query((rs, fila) -> totales.put(EstadoAval.valueOf(rs.getString("estado")), rs.getLong("cantidad")))
            .list();
        return totales;
    }

    /** Ambos campos son opcionales: null o vacío no filtra. */
    public record Filtro(String texto, EstadoAval estado) {

        public static final Filtro PENDIENTES = new Filtro(null, EstadoAval.PENDIENTE_FIRMA);
    }

    /**
     * {@code semestre}: nivel de la ficha del estudiante. {@code resueltoEn}: cuándo se firmó, rechazó o anuló; null
     * mientras espera la firma.
     */
    public record AvalListado(UUID id, UUID tramite, String numero, EstadoAval estado, String estudiante, String cedula,
                              String carrera, int semestre, String entidad, OffsetDateTime generadoEn,
                              OffsetDateTime resueltoEn) {}

    public record Pagina(List<AvalListado> avales, int pagina, boolean haySiguiente, Map<EstadoAval, Long> totales) {}
}

package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.common.BusquedaTexto;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.pasantia.TramitesEnviados;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Todos los trámites enviados, en cualquier estado, para que Secretaría los encuentre aunque ya no esperen una acción
 * suya: el más reciente primero, con filtros opcionales (SPEC-019).
 */
@Service
public class ConsultaTramites {

    // Cada filtro se anula a sí mismo cuando su parámetro es NULL, así la consulta es una sola y no se arma con datos.
    private static final String CONSULTA = """
        SELECT p.id, p.estado, u.nombres || ' ' || u.apellidos AS estudiante, u.cedula, c.nombre AS carrera,
               pa.nombre AS periodo, e.nombre AS entidad, p.enviada_en, p.actualizado_en
        FROM pasantia p
        JOIN estudiante s ON s.id = p.estudiante_id
        JOIN usuario u ON u.id = s.usuario_id
        JOIN carrera c ON c.id = s.carrera_id
        JOIN periodo_academico pa ON pa.id = p.periodo_id
        LEFT JOIN entidad_receptora e ON e.id = p.entidad_id
        WHERE %1$s
          AND (CAST(:estado AS VARCHAR) IS NULL OR p.estado = :estado)
          AND (CAST(:periodo AS UUID) IS NULL OR p.periodo_id = :periodo)
          AND %2$s
        ORDER BY p.actualizado_en DESC, p.id
        LIMIT :limite OFFSET :inicio
        """.formatted(TramitesEnviados.CONDICION,
            BusquedaTexto.condicion("u.cedula", "u.nombres || ' ' || u.apellidos", "e.nombre"));

    private final JdbcClient jdbc;

    public ConsultaTramites(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Pagina buscar(Filtro filtro, int pagina, int tamano) {
        List<TramiteEncontrado> filas = jdbc.sql(CONSULTA)
            .param("estado", filtro.estado() == null ? null : filtro.estado().name())
            .param("periodo", filtro.periodo())
            .param("patron", BusquedaTexto.patron(filtro.texto()))
            .param("limite", tamano + 1)
            .param("inicio", (long) pagina * tamano)
            .query((rs, fila) -> new TramiteEncontrado(rs.getObject("id", UUID.class),
                EstadoPasantia.valueOf(rs.getString("estado")), rs.getString("estudiante"), rs.getString("cedula"),
                rs.getString("carrera"), rs.getString("periodo"), rs.getString("entidad"),
                rs.getObject("enviada_en", OffsetDateTime.class), rs.getObject("actualizado_en", OffsetDateTime.class)))
            .list();
        boolean haySiguiente = filas.size() > tamano;
        return new Pagina(haySiguiente ? List.copyOf(filas.subList(0, tamano)) : filas, pagina, haySiguiente);
    }

    /** Todos los campos son opcionales: null o vacío no filtra. */
    public record Filtro(String texto, EstadoPasantia estado, UUID periodo) {}

    public record TramiteEncontrado(UUID id, EstadoPasantia estado, String estudiante, String cedula, String carrera,
                                    String periodo, String entidad, OffsetDateTime enviadaEn,
                                    OffsetDateTime actualizadoEn) {}

    public record Pagina(List<TramiteEncontrado> tramites, int pagina, boolean haySiguiente) {}
}

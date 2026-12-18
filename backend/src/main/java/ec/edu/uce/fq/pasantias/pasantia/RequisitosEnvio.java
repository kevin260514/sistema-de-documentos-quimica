package ec.edu.uce.fq.pasantias.pasantia;

import static ec.edu.uce.fq.pasantias.pasantia.CalendarioFacultad.fechaLarga;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Regla única de lo que falta para enviar una etapa (SPEC-011, SPEC-015). La usan el detalle, para informar,
 * y el envío, para decidir. Además de los datos y documentos, exige que lo declarado sea coherente (SPEC-021):
 * horas posibles para la duración, fechas que no se cruzan con otra pasantía y evidencias solo al terminar.
 */
@Component
public class RequisitosEnvio {

    private final JdbcClient jdbc;
    private final CalendarioFacultad calendario;
    private final PropiedadesTramite propiedades;

    public RequisitosEnvio(JdbcClient jdbc, CalendarioFacultad calendario, PropiedadesTramite propiedades) {
        this.jdbc = jdbc;
        this.calendario = calendario;
        this.propiedades = propiedades;
    }

    /** Textos para el estudiante, en el orden del formulario. Vacía si la etapa puede enviarse. */
    public List<String> faltantes(UUID tramite, Etapa etapa) {
        DatosRegistrados datos = datosRegistrados(tramite);
        List<String> faltantes = new ArrayList<>();
        if (etapa == Etapa.EVIDENCIAS) {
            // Las evidencias se entregan al terminar la pasantía: no dependen del período activo.
            faltantes.addAll(documentosObligatoriosPendientes(tramite, etapa));
            agregarSi(datos.fechaFin().isAfter(calendario.hoy()),
                "Podrás enviar las evidencias desde el " + fechaLarga(datos.fechaFin()) + ", cuando termine la pasantía",
                faltantes);
            return List.copyOf(faltantes);
        }
        faltantes.addAll(datosFaltantes(datos.entidad(), datos.tutorEmpresarial(), datos.fechaInicio() != null,
            datos.fechaFin() != null, datos.horas() != null));
        if (datos.fechaInicio() != null && datos.fechaFin() != null) {
            horasImposibles(datos).ifPresent(faltantes::add);
            cruceConOtraPasantia(tramite).ifPresent(faltantes::add);
        }
        faltantes.addAll(documentosObligatoriosPendientes(tramite, etapa));
        agregarSi(!datos.periodoActivo(), "El período académico del trámite ya no está activo", faltantes);
        return List.copyOf(faltantes);
    }

    /** Datos obligatorios ausentes de unos datos que aún no se guardan; misma regla y textos que el envío. */
    static List<String> datosFaltantes(DatosBorrador datos) {
        return datosFaltantes(datos.entidad() != null, datos.tutorEmpresarial() != null, datos.fechaInicio() != null,
            datos.fechaFin() != null, datos.horas() != null);
    }

    private static List<String> datosFaltantes(boolean entidad, boolean tutorEmpresarial, boolean fechaInicio,
                                               boolean fechaFin, boolean horas) {
        List<String> faltantes = new ArrayList<>();
        agregarSi(!entidad, "Entidad receptora", faltantes);
        agregarSi(!tutorEmpresarial, "Tutor empresarial", faltantes);
        agregarSi(!fechaInicio, "Fecha de inicio", faltantes);
        agregarSi(!fechaFin, "Fecha de fin", faltantes);
        agregarSi(!horas, "Horas", faltantes);
        return faltantes;
    }

    /** Más horas de las que caben en los días de la pasantía, contando ambos extremos. Sin mínimo (SPEC-021). */
    private Optional<String> horasImposibles(DatosRegistrados datos) {
        if (datos.horas() == null) {
            return Optional.empty();
        }
        long dias = ChronoUnit.DAYS.between(datos.fechaInicio(), datos.fechaFin()) + 1;
        long maximo = dias * propiedades.maxHorasDiarias();
        if (datos.horas() <= maximo) {
            return Optional.empty();
        }
        return Optional.of("Horas: como máximo %d para %d días de pasantía (%d por día)"
            .formatted(maximo, dias, propiedades.maxHorasDiarias()));
    }

    /**
     * Otra pasantía del mismo estudiante, enviada y no anulada (cancelada o vencida), que comparte algún día con esta:
     * las mismas horas no se declaran dos veces (SPEC-021).
     */
    private Optional<String> cruceConOtraPasantia(UUID tramite) {
        return jdbc.sql("""
                SELECT o.fecha_inicio, o.fecha_fin, e.nombre AS entidad
                FROM pasantia p
                JOIN pasantia o ON o.estudiante_id = p.estudiante_id AND o.id <> p.id
                LEFT JOIN entidad_receptora e ON e.id = o.entidad_id
                WHERE p.id = :tramite
                  AND o.estado NOT IN ('BORRADOR', 'CANCELADA', 'VENCIDA')
                  AND o.fecha_inicio <= p.fecha_fin AND o.fecha_fin >= p.fecha_inicio
                ORDER BY o.fecha_inicio
                LIMIT 1
                """)
            .param("tramite", tramite)
            .query((rs, fila) -> "Las fechas se cruzan con tu pasantía del %s al %s en %s".formatted(
                fechaLarga(rs.getObject("fecha_inicio", LocalDate.class)),
                fechaLarga(rs.getObject("fecha_fin", LocalDate.class)),
                rs.getString("entidad") == null ? "otra entidad" : rs.getString("entidad")))
            .optional();
    }

    private DatosRegistrados datosRegistrados(UUID tramite) {
        return jdbc.sql("""
                SELECT p.entidad_id IS NOT NULL AS entidad, p.tutor_empresarial IS NOT NULL AS tutor,
                       p.fecha_inicio, p.fecha_fin, p.horas, pa.activo AS periodo_activo
                FROM pasantia p
                JOIN periodo_academico pa ON pa.id = p.periodo_id
                WHERE p.id = :tramite
                """)
            .param("tramite", tramite)
            .query((rs, fila) -> new DatosRegistrados(rs.getBoolean("entidad"), rs.getBoolean("tutor"),
                rs.getObject("fecha_inicio", LocalDate.class), rs.getObject("fecha_fin", LocalDate.class),
                rs.getObject("horas", Integer.class), rs.getBoolean("periodo_activo")))
            .optional()
            .orElseThrow(TramiteNoEncontradoException::new);
    }

    private List<String> documentosObligatoriosPendientes(UUID tramite, Etapa etapa) {
        return jdbc.sql("""
                SELECT t.nombre
                FROM tipo_documento t
                WHERE t.etapa = :etapa AND t.activo AND t.obligatorio
                  AND NOT EXISTS (SELECT 1 FROM documento d WHERE d.pasantia_id = :tramite AND d.tipo = t.codigo)
                ORDER BY t.orden, t.codigo
                """)
            .param("tramite", tramite)
            .param("etapa", etapa.name())
            .query(String.class)
            .list();
    }

    private static void agregarSi(boolean falta, String requisito, List<String> faltantes) {
        if (falta) {
            faltantes.add(requisito);
        }
    }

    /** Lo registrado del trámite. Fuera de BORRADOR las fechas y las horas existen (ck_pasantia_completa). */
    private record DatosRegistrados(
        boolean entidad, boolean tutorEmpresarial, LocalDate fechaInicio, LocalDate fechaFin, Integer horas,
        boolean periodoActivo
    ) {}
}

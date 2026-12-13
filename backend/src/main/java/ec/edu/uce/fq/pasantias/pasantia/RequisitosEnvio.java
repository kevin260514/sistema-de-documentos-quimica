package ec.edu.uce.fq.pasantias.pasantia;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Regla única de lo que falta para enviar una etapa (SPEC-011, SPEC-015). La usan el detalle, para informar,
 * y el envío, para decidir.
 */
@Component
public class RequisitosEnvio {

    private final JdbcClient jdbc;

    public RequisitosEnvio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Textos para el estudiante, en el orden del formulario. Vacía si la etapa puede enviarse. */
    public List<String> faltantes(UUID tramite, Etapa etapa) {
        if (etapa == Etapa.EVIDENCIAS) {
            // Las evidencias se entregan al terminar la pasantía: no dependen del período activo.
            return documentosObligatoriosPendientes(tramite, etapa);
        }
        DatosRegistrados datos = datosRegistrados(tramite);
        List<String> faltantes = new ArrayList<>(datosFaltantes(datos.entidad(), datos.tutorEmpresarial(),
            datos.fechaInicio(), datos.fechaFin(), datos.horas()));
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

    private DatosRegistrados datosRegistrados(UUID tramite) {
        return jdbc.sql("""
                SELECT p.entidad_id IS NOT NULL AS entidad, p.tutor_empresarial IS NOT NULL AS tutor,
                       p.fecha_inicio IS NOT NULL AS inicio, p.fecha_fin IS NOT NULL AS fin,
                       p.horas IS NOT NULL AS horas, pa.activo AS periodo_activo
                FROM pasantia p
                JOIN periodo_academico pa ON pa.id = p.periodo_id
                WHERE p.id = :tramite
                """)
            .param("tramite", tramite)
            .query((rs, fila) -> new DatosRegistrados(rs.getBoolean("entidad"), rs.getBoolean("tutor"),
                rs.getBoolean("inicio"), rs.getBoolean("fin"), rs.getBoolean("horas"), rs.getBoolean("periodo_activo")))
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

    private record DatosRegistrados(
        boolean entidad, boolean tutorEmpresarial, boolean fechaInicio, boolean fechaFin, boolean horas,
        boolean periodoActivo
    ) {}
}

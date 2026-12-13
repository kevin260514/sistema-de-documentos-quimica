package ec.edu.uce.fq.pasantias.pasantia;

/**
 * Subconsulta única del comentario de la última observación de la etapa actual del trámite {@code p}.
 * Es {@code NULL} cuando el trámite no está observado. La usan el listado y el detalle del estudiante.
 */
final class ObservacionVigente {

    static final String SUBCONSULTA = """
        (
            SELECT r.comentario
            FROM revision r
            WHERE r.pasantia_id = p.id AND r.decision = 'OBSERVADO'
              AND r.etapa = CASE p.estado
                  WHEN 'OBSERVADA' THEN 'SOLICITUD'
                  WHEN 'EVIDENCIAS_OBSERVADAS' THEN 'EVIDENCIAS'
              END
            ORDER BY r.fecha DESC, r.id DESC
            LIMIT 1
        )""";

    private ObservacionVigente() {}
}

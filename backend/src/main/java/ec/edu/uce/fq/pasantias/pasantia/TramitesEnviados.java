package ec.edu.uce.fq.pasantias.pasantia;

/**
 * Qué trámites ven Secretaría y el Subdecanato: los que el estudiante envió alguna vez. Un borrador, incluso
 * cancelado sin enviarse, es privado del estudiante (SPEC-012, SPEC-018).
 */
public final class TramitesEnviados {

    /** Condición SQL sobre la tabla {@code pasantia} con el alias {@code p}. */
    public static final String CONDICION = "p.enviada_en IS NOT NULL";

    private TramitesEnviados() {}
}

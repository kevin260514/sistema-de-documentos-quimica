package ec.edu.uce.fq.pasantias.pasantia;

/**
 * Etapa del trámite con documentos, envío y revisión propios (SPEC-015). Coincide con {@code documento.etapa},
 * {@code tipo_documento.etapa} y {@code revision.etapa}.
 */
public enum Etapa {
    SOLICITUD,
    EVIDENCIAS;

    /** Estado en que el estudiante prepara la etapa por primera vez. */
    public EstadoPasantia inicial() {
        return switch (this) {
            case SOLICITUD -> EstadoPasantia.BORRADOR;
            case EVIDENCIAS -> EstadoPasantia.APROBADA;
        };
    }

    /** Estado en que la etapa espera la decisión de Secretaría. */
    public EstadoPasantia enviada() {
        return switch (this) {
            case SOLICITUD -> EstadoPasantia.ENVIADA;
            case EVIDENCIAS -> EstadoPasantia.EVIDENCIAS_ENVIADAS;
        };
    }

    public EstadoPasantia observada() {
        return switch (this) {
            case SOLICITUD -> EstadoPasantia.OBSERVADA;
            case EVIDENCIAS -> EstadoPasantia.EVIDENCIAS_OBSERVADAS;
        };
    }

    public EstadoPasantia aprobada() {
        return switch (this) {
            case SOLICITUD -> EstadoPasantia.APROBADA;
            case EVIDENCIAS -> EstadoPasantia.EVIDENCIAS_APROBADAS;
        };
    }

    /** Estados en que la etapa está en curso: preparándose, en revisión u observada. */
    public boolean enCurso(EstadoPasantia estado) {
        return estado == inicial() || estado == enviada() || estado == observada();
    }
}

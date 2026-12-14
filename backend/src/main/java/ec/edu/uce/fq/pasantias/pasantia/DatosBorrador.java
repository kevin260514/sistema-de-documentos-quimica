package ec.edu.uce.fq.pasantias.pasantia;

import static ec.edu.uce.fq.pasantias.pasantia.Textos.normalizar;

import java.time.LocalDate;

/** Campos editables del borrador. Pueden estar vacíos mientras el trámite es BORRADOR (RN9). */
public record DatosBorrador(
    EntidadReceptora entidad,
    String tutorEmpresarial,
    String tutorAcademico,
    LocalDate fechaInicio,
    LocalDate fechaFin,
    Integer horas
) {
    public DatosBorrador {
        tutorEmpresarial = normalizar(tutorEmpresarial);
        tutorAcademico = normalizar(tutorAcademico);
    }
}

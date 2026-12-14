package ec.edu.uce.fq.pasantias.academico;

import java.time.LocalDate;
import java.util.UUID;

public record PeriodoAcademico(UUID id, String nombre, LocalDate fechaInicio, LocalDate fechaFin, boolean activo) {}

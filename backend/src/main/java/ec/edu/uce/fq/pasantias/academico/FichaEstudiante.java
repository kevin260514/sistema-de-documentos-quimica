package ec.edu.uce.fq.pasantias.academico;

import java.util.UUID;

/** Datos académicos que habilitan a un estudiante para iniciar trámites. */
public record FichaEstudiante(UUID carreraId, String carrera, int nivel) {}

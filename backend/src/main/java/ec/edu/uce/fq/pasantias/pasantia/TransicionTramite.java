package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import java.util.UUID;

/**
 * Evento que se publica dentro de la transacción que cambia el estado del trámite, para que otros módulos reaccionen
 * (avisos, SPEC-017) sin que el trámite dependa de ellos. {@code actor} es el rol con el que se hizo el cambio.
 */
public record TransicionTramite(UUID tramite, EstadoPasantia origen, EstadoPasantia destino, RolOperativo actor) {}

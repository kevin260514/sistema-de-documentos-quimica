package ec.edu.uce.fq.pasantias.pasantia;

import java.util.UUID;

/**
 * Evento que se publica dentro de la transacción que cambia el estado del trámite, para que otros módulos reaccionen
 * (avisos, SPEC-017) sin que el trámite dependa de ellos.
 */
public record TransicionTramite(UUID tramite, EstadoPasantia origen, EstadoPasantia destino) {}

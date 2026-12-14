package ec.edu.uce.fq.pasantias.common;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de las acciones que deshacen o devuelven algo y deben explicarse: cancelar un trámite, anular o rechazar un
 * aval. {@code version} es la del trámite que vio el usuario.
 */
public record SolicitudConMotivo(
    @NotNull @PositiveOrZero Long version,
    @NotBlank(message = "Escribe el motivo.") @Size(max = 2000) String motivo
) {}

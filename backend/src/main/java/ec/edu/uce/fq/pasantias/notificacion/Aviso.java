package ec.edu.uce.fq.pasantias.notificacion;

import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.AVAL_PENDIENTE_FIRMA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.BORRADOR;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.EVIDENCIAS_OBSERVADAS;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.OBSERVADA;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;

/**
 * Qué se avisa en cada transición y a quién (SPEC-017, SPEC-018, SPEC-020). Quien hizo el cambio no recibe el aviso. Los
 * mensajes de Secretaría y del Subdecanato nombran al estudiante con {@code %s}.
 */
record Aviso(Destinatario destinatario, String asunto, String mensaje) {

    private static final ZoneId ZONA = ZoneId.of("America/Guayaquil");
    private static final DateTimeFormatter FECHA_Y_HORA =
        DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy 'a las' HH:mm", Locale.forLanguageTag("es-EC"));

    static Optional<Aviso> para(EstadoPasantia origen, EstadoPasantia destino, RolOperativo actor) {
        Aviso aviso = switch (destino) {
            case ENVIADA -> new Aviso(Destinatario.SECRETARIO, "Solicitud por revisar",
                "%s " + (origen == OBSERVADA ? "corrigió y reenvió" : "envió") + " su solicitud de pasantía.");
            case APROBADA -> new Aviso(Destinatario.ESTUDIANTE, "Solicitud aprobada",
                "Secretaría aprobó tu solicitud de pasantía. Al terminarla, sube tus evidencias.");
            case OBSERVADA -> new Aviso(Destinatario.ESTUDIANTE, "Solicitud observada",
                "Secretaría observó tu solicitud de pasantía. Revisa la observación, corrígela y reenvíala antes de la "
                    + "fecha límite que verás en el trámite.");
            case EVIDENCIAS_ENVIADAS -> new Aviso(Destinatario.SECRETARIO, "Evidencias por revisar",
                "%s " + (origen == EVIDENCIAS_OBSERVADAS ? "corrigió y reenvió" : "envió")
                    + " las evidencias de su pasantía.");
            case EVIDENCIAS_APROBADAS -> origen != AVAL_PENDIENTE_FIRMA
                ? new Aviso(Destinatario.ESTUDIANTE, "Evidencias aprobadas",
                    "Secretaría aprobó tus evidencias. Ahora se genera tu aval.")
                : actor == RolOperativo.SECRETARIO
                    ? new Aviso(Destinatario.SUBDECANO, "Aval anulado",
                        "Secretaría anuló el aval de %s; ya no necesita tu firma. Recibirás el aval corregido.")
                    : new Aviso(Destinatario.SECRETARIO, "Aval rechazado",
                        "El Subdecanato rechazó el aval de %s. Revisa el motivo y genera uno nuevo.");
            case EVIDENCIAS_OBSERVADAS -> new Aviso(Destinatario.ESTUDIANTE, "Evidencias observadas",
                "Secretaría observó tus evidencias. Revisa la observación, corrígelas y reenvíalas antes de la fecha "
                    + "límite que verás en el trámite.");
            case AVAL_PENDIENTE_FIRMA -> new Aviso(Destinatario.SUBDECANO, "Aval por firmar",
                "El aval de pasantía de %s está listo para tu firma.");
            case FINALIZADA -> new Aviso(Destinatario.ESTUDIANTE, "Aval firmado",
                "El Subdecanato firmó tu aval de pasantía. Ya puedes descargarlo.");
            case CANCELADA -> actor == RolOperativo.SECRETARIO
                ? new Aviso(Destinatario.ESTUDIANTE, "Trámite cancelado",
                    "Secretaría canceló tu trámite de pasantía. Revisa el motivo en el detalle.")
                // Un borrador nunca enviado no le concierne a Secretaría.
                : origen == BORRADOR ? null : new Aviso(Destinatario.SECRETARIO, "Trámite cancelado",
                    "%s canceló su trámite de pasantía.");
            case VENCIDA -> new Aviso(Destinatario.ESTUDIANTE, "Trámite vencido",
                "Venció el plazo para corregir tu trámite de pasantía. Si aún necesitas el aval, crea un trámite nuevo.");
            default -> null;
        };
        return Optional.ofNullable(aviso);
    }

    /** Al estudiante cuyo plazo para corregir está por vencer (SPEC-020). */
    static Aviso plazoPorVencer(OffsetDateTime plazo) {
        return new Aviso(Destinatario.ESTUDIANTE, "Plazo por vencer",
            "Tu trámite de pasantía sigue observado y el plazo para corregirlo vence el "
                + FECHA_Y_HORA.format(plazo.atZoneSameInstant(ZONA)) + ". Si no lo reenvías antes, el trámite vencerá.");
    }

    /** El mensaje con el nombre del estudiante, si lo lleva. */
    String mensajeSobre(String estudiante) {
        return mensaje.formatted(estudiante);
    }
}

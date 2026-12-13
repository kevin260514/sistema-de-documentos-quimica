package ec.edu.uce.fq.pasantias.notificacion;

import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.AVAL_PENDIENTE_FIRMA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.EVIDENCIAS_OBSERVADAS;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.OBSERVADA;

import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import java.util.Optional;

/**
 * Qué se avisa en cada transición y a quién (SPEC-017). Los mensajes de Secretaría y del Subdecanato nombran al
 * estudiante con {@code %s}.
 */
record Aviso(Destinatario destinatario, String asunto, String mensaje) {

    static Optional<Aviso> para(EstadoPasantia origen, EstadoPasantia destino) {
        Aviso aviso = switch (destino) {
            case ENVIADA -> new Aviso(Destinatario.SECRETARIO, "Solicitud por revisar",
                "%s " + (origen == OBSERVADA ? "corrigió y reenvió" : "envió") + " su solicitud de pasantía.");
            case APROBADA -> new Aviso(Destinatario.ESTUDIANTE, "Solicitud aprobada",
                "Secretaría aprobó tu solicitud de pasantía. Al terminarla, sube tus evidencias.");
            case OBSERVADA -> new Aviso(Destinatario.ESTUDIANTE, "Solicitud observada",
                "Secretaría observó tu solicitud de pasantía. Revisa la observación, corrígela y reenvíala.");
            case EVIDENCIAS_ENVIADAS -> new Aviso(Destinatario.SECRETARIO, "Evidencias por revisar",
                "%s " + (origen == EVIDENCIAS_OBSERVADAS ? "corrigió y reenvió" : "envió")
                    + " las evidencias de su pasantía.");
            case EVIDENCIAS_APROBADAS -> origen == AVAL_PENDIENTE_FIRMA
                ? new Aviso(Destinatario.SECRETARIO, "Aval rechazado",
                    "El Subdecanato rechazó el aval de %s. Revisa el motivo y genera uno nuevo.")
                : new Aviso(Destinatario.ESTUDIANTE, "Evidencias aprobadas",
                    "Secretaría aprobó tus evidencias. Ahora se genera tu aval.");
            case EVIDENCIAS_OBSERVADAS -> new Aviso(Destinatario.ESTUDIANTE, "Evidencias observadas",
                "Secretaría observó tus evidencias. Revisa la observación, corrígelas y reenvíalas.");
            case AVAL_PENDIENTE_FIRMA -> new Aviso(Destinatario.SUBDECANO, "Aval por firmar",
                "El aval de pasantía de %s está listo para tu firma.");
            case FINALIZADA -> new Aviso(Destinatario.ESTUDIANTE, "Aval firmado",
                "El Subdecanato firmó tu aval de pasantía. Ya puedes descargarlo.");
            default -> null;
        };
        return Optional.ofNullable(aviso);
    }

    /** El mensaje con el nombre del estudiante, si lo lleva. */
    String mensajeSobre(String estudiante) {
        return mensaje.formatted(estudiante);
    }
}

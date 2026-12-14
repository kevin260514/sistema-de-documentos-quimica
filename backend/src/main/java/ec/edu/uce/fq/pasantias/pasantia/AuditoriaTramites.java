package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.common.RegistroAuditoria;
import ec.edu.uce.fq.pasantias.common.RegistroAuditoria.Entidad;
import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Acciones auditables sobre un trámite. Delega la escritura en {@link RegistroAuditoria}. */
@Component
public class AuditoriaTramites {

    public enum Accion {
        CREAR_BORRADOR, EDITAR_BORRADOR, SUBIR_DOCUMENTO, ENVIAR_SOLICITUD, REENVIAR_SOLICITUD, APROBAR_SOLICITUD,
        OBSERVAR_SOLICITUD, ENVIAR_EVIDENCIAS, REENVIAR_EVIDENCIAS, APROBAR_EVIDENCIAS, OBSERVAR_EVIDENCIAS,
        GENERAR_AVAL, FIRMAR_AVAL, RECHAZAR_AVAL, ANULAR_AVAL, CANCELAR_TRAMITE, VENCER_TRAMITE
    }

    private final RegistroAuditoria registro;

    public AuditoriaTramites(RegistroAuditoria registro) {
        this.registro = registro;
    }

    /** Debe ejecutarse dentro de la transacción que modifica el trámite. */
    public void registrar(UUID usuario, RolOperativo rol, Accion accion, UUID tramite) {
        registro.registrar(usuario, rol, accion, Entidad.PASANTIA, tramite);
    }
}

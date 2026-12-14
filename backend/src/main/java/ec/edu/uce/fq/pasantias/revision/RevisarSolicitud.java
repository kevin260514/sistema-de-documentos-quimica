package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import ec.edu.uce.fq.pasantias.pasantia.GestionTramite;
import ec.edu.uce.fq.pasantias.pasantia.Textos;
import ec.edu.uce.fq.pasantias.plazo.PlazosDeCorreccion;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Secretaría aprueba u observa la etapa en revisión del trámite: la solicitud (T02/T03, SPEC-012) o las evidencias
 * (T08/T09, SPEC-015). Al observar, abre el plazo para corregir (SPEC-020).
 */
@Service
public class RevisarSolicitud {

    /** Estados en que alguna etapa espera la decisión de Secretaría. */
    private static final Set<EstadoPasantia> EN_REVISION = Arrays.stream(Etapa.values())
        .map(Etapa::enviada)
        .collect(Collectors.toUnmodifiableSet());

    private final JdbcClient jdbc;
    private final GestionTramite gestion;
    private final AuditoriaTramites auditoria;
    private final ConsultaExpediente expedientes;
    private final PlazosDeCorreccion plazos;

    public RevisarSolicitud(JdbcClient jdbc, GestionTramite gestion, AuditoriaTramites auditoria,
                            ConsultaExpediente expedientes, PlazosDeCorreccion plazos) {
        this.jdbc = jdbc;
        this.gestion = gestion;
        this.auditoria = auditoria;
        this.expedientes = expedientes;
        this.plazos = plazos;
    }

    @Transactional
    public Expediente ejecutar(UUID revisor, UUID tramite, long version, DecisionRevision decision, String comentario) {
        String texto = Textos.normalizar(comentario);
        if (decision.exigeComentario() && texto == null) {
            throw new IllegalArgumentException("Una observación necesita un comentario.");
        }
        EstadoPasantia origen = gestion.bloquear(tramite, version, EN_REVISION, Motivo.SOLICITUD_YA_REVISADA);
        Etapa etapa = origen.etapaEnRevision().orElseThrow();
        registrarRevision(revisor, tramite, etapa, decision, texto);
        EstadoPasantia destino = decision.destino(etapa);
        if (destino.esperaCorreccion()) {
            gestion.observar(tramite, origen, destino, RolOperativo.SECRETARIO, plazos.diasCorreccion());
        } else {
            gestion.pasarA(tramite, origen, destino, RolOperativo.SECRETARIO);
        }
        auditoria.registrar(revisor, RolOperativo.SECRETARIO, decision.accion(etapa), tramite);
        return expedientes.buscar(tramite);
    }

    private void registrarRevision(UUID revisor, UUID tramite, Etapa etapa, DecisionRevision decision,
                                   String comentario) {
        jdbc.sql("""
                INSERT INTO revision (id, pasantia_id, etapa, revisor_id, decision, comentario)
                VALUES (gen_random_uuid(), :tramite, :etapa, :revisor, :decision, :comentario)
                """)
            .param("tramite", tramite)
            .param("etapa", etapa.name())
            .param("revisor", revisor)
            .param("decision", decision.name())
            .param("comentario", comentario)
            .update();
    }
}

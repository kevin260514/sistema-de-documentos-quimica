package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import ec.edu.uce.fq.pasantias.pasantia.Textos;
import ec.edu.uce.fq.pasantias.pasantia.TramiteNoEncontradoException;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Secretaría aprueba u observa la etapa en revisión del trámite: la solicitud (T02/T03, SPEC-012) o las evidencias
 * (T08/T09, SPEC-015).
 */
@Service
public class RevisarSolicitud {

    private final JdbcClient jdbc;
    private final AuditoriaTramites auditoria;
    private final ConsultaExpediente expedientes;

    public RevisarSolicitud(JdbcClient jdbc, AuditoriaTramites auditoria, ConsultaExpediente expedientes) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
        this.expedientes = expedientes;
    }

    @Transactional
    public Expediente ejecutar(UUID revisor, UUID tramite, long version, DecisionRevision decision, String comentario) {
        String texto = Textos.normalizar(comentario);
        if (decision.exigeComentario() && texto == null) {
            throw new IllegalArgumentException("Una observación necesita un comentario.");
        }
        Etapa etapa = bloquearEtapaEnRevision(tramite, version);
        registrarRevision(revisor, tramite, etapa, decision, texto);
        jdbc.sql("""
                UPDATE pasantia
                SET estado = :destino, version = version + 1, actualizado_en = now()
                WHERE id = :tramite
                """)
            .param("destino", decision.destino(etapa).name())
            .param("tramite", tramite)
            .update();
        auditoria.registrar(revisor, RolOperativo.SECRETARIO, decision.accion(etapa), tramite);
        return expedientes.buscar(tramite);
    }

    private Etapa bloquearEtapaEnRevision(UUID tramite, long versionEsperada) {
        var actual = jdbc.sql("SELECT estado, version FROM pasantia WHERE id = :tramite FOR UPDATE")
            .param("tramite", tramite)
            .query((rs, fila) -> new EstadoYVersion(EstadoPasantia.valueOf(rs.getString("estado")), rs.getLong("version")))
            .optional()
            .filter(fila -> fila.estado() != EstadoPasantia.BORRADOR)
            .orElseThrow(TramiteNoEncontradoException::new);
        Etapa etapa = actual.estado().etapaEnRevision()
            .orElseThrow(() -> new EdicionRechazadaException(Motivo.SOLICITUD_YA_REVISADA));
        if (actual.version() != versionEsperada) {
            throw new EdicionRechazadaException(Motivo.VERSION_DESACTUALIZADA);
        }
        return etapa;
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

    private record EstadoYVersion(EstadoPasantia estado, long version) {}
}

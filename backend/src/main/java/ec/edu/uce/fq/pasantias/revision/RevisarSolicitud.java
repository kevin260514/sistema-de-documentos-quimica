package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.pasantia.Textos;
import ec.edu.uce.fq.pasantias.pasantia.TramiteNoEncontradoException;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Transiciones T02 y T03: Secretaría aprueba u observa una solicitud enviada (SPEC-012). */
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
        bloquearSolicitudEnviada(tramite, version);
        registrarRevision(revisor, tramite, decision, texto);
        jdbc.sql("""
                UPDATE pasantia
                SET estado = :destino, version = version + 1, actualizado_en = now()
                WHERE id = :tramite
                """)
            .param("destino", decision.destino().name())
            .param("tramite", tramite)
            .update();
        auditoria.registrar(revisor, RolOperativo.SECRETARIO, decision.accion(), tramite);
        return expedientes.buscar(tramite);
    }

    private void bloquearSolicitudEnviada(UUID tramite, long versionEsperada) {
        var actual = jdbc.sql("SELECT estado, version FROM pasantia WHERE id = :tramite FOR UPDATE")
            .param("tramite", tramite)
            .query((rs, fila) -> new EstadoYVersion(EstadoPasantia.valueOf(rs.getString("estado")), rs.getLong("version")))
            .optional()
            .filter(fila -> fila.estado() != EstadoPasantia.BORRADOR)
            .orElseThrow(TramiteNoEncontradoException::new);
        if (actual.estado() != EstadoPasantia.ENVIADA) {
            throw new EdicionRechazadaException(Motivo.SOLICITUD_YA_REVISADA);
        }
        if (actual.version() != versionEsperada) {
            throw new EdicionRechazadaException(Motivo.VERSION_DESACTUALIZADA);
        }
    }

    private void registrarRevision(UUID revisor, UUID tramite, DecisionRevision decision, String comentario) {
        jdbc.sql("""
                INSERT INTO revision (id, pasantia_id, etapa, revisor_id, decision, comentario)
                VALUES (gen_random_uuid(), :tramite, 'SOLICITUD', :revisor, :decision, :comentario)
                """)
            .param("tramite", tramite)
            .param("revisor", revisor)
            .param("decision", decision.name())
            .param("comentario", comentario)
            .update();
    }

    private record EstadoYVersion(EstadoPasantia estado, long version) {}
}

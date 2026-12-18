package ec.edu.uce.fq.pasantias.revision;

import ec.edu.uce.fq.pasantias.aval.ConsultaAvales;
import ec.edu.uce.fq.pasantias.documento.ConsultaDocumentos;
import ec.edu.uce.fq.pasantias.documento.Requisito;
import ec.edu.uce.fq.pasantias.pasantia.ConsultaDetalleTramite;
import ec.edu.uce.fq.pasantias.pasantia.DetalleTramite;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import ec.edu.uce.fq.pasantias.pasantia.TramiteNoEncontradoException;
import ec.edu.uce.fq.pasantias.revision.Expediente.Estudiante;
import ec.edu.uce.fq.pasantias.revision.Expediente.RevisionRegistrada;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Expediente de un trámite enviado. Los borradores no se encuentran (SPEC-012, SPEC-015, SPEC-016). */
@Service
public class ConsultaExpediente {

    private final JdbcClient jdbc;
    private final ConsultaDetalleTramite detalles;
    private final ConsultaDocumentos documentos;
    private final ConsultaAvales avales;
    private final AlertasDocumentos alertas;

    public ConsultaExpediente(JdbcClient jdbc, ConsultaDetalleTramite detalles, ConsultaDocumentos documentos,
                              ConsultaAvales avales, AlertasDocumentos alertas) {
        this.jdbc = jdbc;
        this.detalles = detalles;
        this.documentos = documentos;
        this.avales = avales;
        this.alertas = alertas;
    }

    public Expediente buscar(UUID tramite) {
        DetalleTramite detalle = detalles.buscarEnviado(tramite).orElseThrow(TramiteNoEncontradoException::new);
        EstadoPasantia estado = EstadoPasantia.valueOf(detalle.estado());
        List<Requisito> evidencias = documentos.requisitos(tramite, Etapa.EVIDENCIAS);
        // Se muestran si hay alguna subida o si el trámite sigue vivo después de la etapa de solicitud.
        boolean conEvidencias = evidencias.stream().anyMatch(requisito -> requisito.documento() != null)
            || (!Etapa.SOLICITUD.enCurso(estado) && !estado.esFinal());
        return new Expediente(detalle, estado.etapaEnRevision().orElse(null), estudiante(tramite),
            documentos.requisitos(tramite, Etapa.SOLICITUD), conEvidencias ? evidencias : List.of(),
            revisiones(tramite), avales.deTramite(tramite), alertas.de(tramite));
    }

    private Estudiante estudiante(UUID tramite) {
        return jdbc.sql("""
                SELECT u.nombres, u.apellidos, u.cedula, u.correo, c.nombre AS carrera, s.nivel
                FROM pasantia p
                JOIN estudiante s ON s.id = p.estudiante_id
                JOIN usuario u ON u.id = s.usuario_id
                JOIN carrera c ON c.id = s.carrera_id
                WHERE p.id = :tramite
                """)
            .param("tramite", tramite)
            .query((rs, fila) -> new Estudiante(rs.getString("nombres"), rs.getString("apellidos"),
                rs.getString("cedula"), rs.getString("correo"), rs.getString("carrera"), rs.getInt("nivel")))
            .single();
    }

    private List<RevisionRegistrada> revisiones(UUID tramite) {
        return jdbc.sql("""
                SELECT r.etapa, r.decision, r.comentario, r.fecha, u.nombres || ' ' || u.apellidos AS revisor
                FROM revision r
                JOIN usuario u ON u.id = r.revisor_id
                WHERE r.pasantia_id = :tramite
                ORDER BY r.fecha DESC, r.id DESC
                """)
            .param("tramite", tramite)
            .query((rs, fila) -> new RevisionRegistrada(rs.getString("etapa"), rs.getString("decision"),
                rs.getString("comentario"), rs.getObject("fecha", OffsetDateTime.class), rs.getString("revisor")))
            .list();
    }
}

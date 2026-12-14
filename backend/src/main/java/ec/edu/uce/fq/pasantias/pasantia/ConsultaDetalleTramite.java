package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.pasantia.DetalleTramite.Cancelacion;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Consulta un trámite filtrando siempre por su dueño (RN3). */
@Service
public class ConsultaDetalleTramite {

    private final JdbcClient jdbc;
    private final RequisitosEnvio requisitosEnvio;

    public ConsultaDetalleTramite(JdbcClient jdbc, RequisitosEnvio requisitosEnvio) {
        this.jdbc = jdbc;
        this.requisitosEnvio = requisitosEnvio;
    }

    /** Trámite del estudiante, en cualquier estado (RN3). */
    public Optional<DetalleTramite> buscar(UUID usuario, UUID tramite) {
        return consultar("s.usuario_id = :usuario", tramite, Map.of("usuario", usuario));
    }

    /** Trámite para Secretaría y el Subdecanato: solo los que se enviaron alguna vez ({@link TramitesEnviados}). */
    public Optional<DetalleTramite> buscarEnviado(UUID tramite) {
        return consultar(TramitesEnviados.CONDICION, tramite, Map.of());
    }

    private Optional<DetalleTramite> consultar(String condicion, UUID tramite, Map<String, ?> parametros) {
        return jdbc.sql("""
                SELECT p.id, p.estado, p.version, pa.nombre AS periodo, p.entidad_id,
                       e.identificacion, e.nombre, e.direccion, e.contacto_nombre, e.contacto_correo, e.contacto_telefono,
                       p.tutor_empresarial, p.tutor_academico, p.fecha_inicio, p.fecha_fin, p.horas,
                       p.enviada_en, p.actualizado_en, %s AS observacion,
                       p.motivo_cancelacion, p.cancelada_en, p.cancelada_por <> s.usuario_id AS cancelada_por_secretaria,
                       p.plazo_correccion
                FROM pasantia p
                JOIN estudiante s ON s.id = p.estudiante_id
                JOIN periodo_academico pa ON pa.id = p.periodo_id
                LEFT JOIN entidad_receptora e ON e.id = p.entidad_id
                WHERE p.id = :tramite AND\s
                """.formatted(ObservacionVigente.SUBCONSULTA) + condicion)
            .param("tramite", tramite)
            .params(parametros)
            .query((rs, fila) -> leer(rs))
            .optional()
            .map(detalle -> detalle.etapaEditable() == null
                ? detalle
                : detalle.conFaltantes(requisitosEnvio.faltantes(detalle.id(), detalle.etapaEditable())));
    }

    private static DetalleTramite leer(ResultSet rs) throws SQLException {
        EstadoPasantia estado = EstadoPasantia.valueOf(rs.getString("estado"));
        Etapa etapaEditable = estado.etapaEditable().orElse(null);
        return new DetalleTramite(
            rs.getObject("id", UUID.class),
            estado.name(),
            etapaEditable == Etapa.SOLICITUD,
            etapaEditable,
            rs.getLong("version"),
            rs.getString("periodo"),
            leerEntidad(rs),
            rs.getString("tutor_empresarial"),
            rs.getString("tutor_academico"),
            rs.getObject("fecha_inicio", LocalDate.class),
            rs.getObject("fecha_fin", LocalDate.class),
            rs.getObject("horas", Integer.class),
            rs.getObject("enviada_en", OffsetDateTime.class),
            rs.getObject("actualizado_en", OffsetDateTime.class),
            rs.getString("observacion"),
            List.of(),
            estado.admiteCancelacion(),
            leerCancelacion(rs),
            rs.getObject("plazo_correccion", OffsetDateTime.class));
    }

    private static Cancelacion leerCancelacion(ResultSet rs) throws SQLException {
        OffsetDateTime canceladaEn = rs.getObject("cancelada_en", OffsetDateTime.class);
        return canceladaEn == null ? null : new Cancelacion(rs.getString("motivo_cancelacion"), canceladaEn,
            rs.getBoolean("cancelada_por_secretaria"));
    }

    private static EntidadReceptora leerEntidad(ResultSet rs) throws SQLException {
        if (rs.getObject("entidad_id") == null) {
            return null;
        }
        return new EntidadReceptora(rs.getString("identificacion"), rs.getString("nombre"), rs.getString("direccion"),
            rs.getString("contacto_nombre"), rs.getString("contacto_correo"), rs.getString("contacto_telefono"));
    }
}

package ec.edu.uce.fq.pasantias.plazo;

import static java.util.stream.Collectors.joining;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.pasantia.Etapa;
import ec.edu.uce.fq.pasantias.pasantia.GestionTramite;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Plazo para corregir un trámite observado (SPEC-020): se abre al observar, se avisa unos días antes y, si el
 * estudiante no reenvía a tiempo, el trámite vence (T05 para la solicitud, T11 para las evidencias). Avisar y vencer
 * toman las filas con SKIP LOCKED: dos instancias del backend no procesan el mismo trámite.
 */
@Component
public class PlazosDeCorreccion {

    /** Estados observados como lista SQL; sale del enum, nunca de una petición. */
    private static final String OBSERVADOS = Arrays.stream(Etapa.values())
        .map(etapa -> "'" + etapa.observada().name() + "'")
        .collect(joining(", ", "(", ")"));

    private final JdbcClient jdbc;
    private final GestionTramite gestion;
    private final AuditoriaTramites auditoria;
    private final ApplicationEventPublisher eventos;
    private final PropiedadesPlazos propiedades;

    public PlazosDeCorreccion(JdbcClient jdbc, GestionTramite gestion, AuditoriaTramites auditoria,
                              ApplicationEventPublisher eventos, PropiedadesPlazos propiedades) {
        this.jdbc = jdbc;
        this.gestion = gestion;
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.propiedades = propiedades;
    }

    /** Fija el plazo de un trámite que se acaba de observar. El plazo no cambia si después cambia la configuración. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void abrir(UUID tramite) {
        jdbc.sql("""
                UPDATE pasantia
                SET plazo_correccion = now() + make_interval(days => :dias), plazo_avisado_en = NULL
                WHERE id = :tramite
                """)
            .param("dias", propiedades.diasCorreccion())
            .param("tramite", tramite)
            .update();
    }

    /** Avisa una sola vez a cada trámite al que le quedan {@code diasAviso} días o menos. Devuelve cuántos avisó. */
    @Transactional
    public int avisarProximos() {
        List<PlazoPorVencer> proximos = jdbc.sql("""
                UPDATE pasantia SET plazo_avisado_en = now()
                WHERE id IN (
                    SELECT id FROM pasantia
                    WHERE estado IN %s AND plazo_avisado_en IS NULL
                      AND plazo_correccion > now() AND plazo_correccion <= now() + make_interval(days => :dias)
                    ORDER BY plazo_correccion
                    LIMIT :lote
                    FOR UPDATE SKIP LOCKED)
                RETURNING id, plazo_correccion
                """.formatted(OBSERVADOS))
            .param("dias", propiedades.diasAviso())
            .param("lote", propiedades.lote())
            .query((rs, fila) ->
                new PlazoPorVencer(rs.getObject("id", UUID.class), rs.getObject("plazo_correccion", OffsetDateTime.class)))
            .list();
        proximos.forEach(eventos::publishEvent);
        return proximos.size();
    }

    /** Vence un lote de trámites con el plazo cumplido. Devuelve cuántos venció: si es el lote, puede haber más. */
    @Transactional
    public int vencerCumplidos() {
        List<Cumplido> cumplidos = jdbc.sql("""
                SELECT id, estado FROM pasantia
                WHERE estado IN %s AND plazo_correccion <= now()
                ORDER BY plazo_correccion
                LIMIT :lote
                FOR UPDATE SKIP LOCKED
                """.formatted(OBSERVADOS))
            .param("lote", propiedades.lote())
            .query((rs, fila) ->
                new Cumplido(rs.getObject("id", UUID.class), EstadoPasantia.valueOf(rs.getString("estado"))))
            .list();
        for (Cumplido cumplido : cumplidos) {
            cumplido.estado().validarTransicion(EstadoPasantia.VENCIDA);
            gestion.pasarA(cumplido.id(), cumplido.estado(), EstadoPasantia.VENCIDA, RolOperativo.SISTEMA);
            // Sin usuario: lo hace el sistema al cumplirse el plazo.
            auditoria.registrar(null, RolOperativo.SISTEMA, Accion.VENCER_TRAMITE, cumplido.id());
        }
        return cumplidos.size();
    }

    int lote() {
        return propiedades.lote();
    }

    private record Cumplido(UUID id, EstadoPasantia estado) {}
}

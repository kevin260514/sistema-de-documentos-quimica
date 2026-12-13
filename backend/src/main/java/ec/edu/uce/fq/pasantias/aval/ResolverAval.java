package ec.edu.uce.fq.pasantias.aval;

import ec.edu.uce.fq.pasantias.documento.AlmacenDocumentos;
import ec.edu.uce.fq.pasantias.documento.AlmacenDocumentos.ArchivoGuardado;
import ec.edu.uce.fq.pasantias.domain.workflow.EstadoAval;
import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites;
import ec.edu.uce.fq.pasantias.pasantia.AuditoriaTramites.Accion;
import ec.edu.uce.fq.pasantias.pasantia.EdicionRechazadaException.Motivo;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import ec.edu.uce.fq.pasantias.pasantia.GestionTramite;
import ec.edu.uce.fq.pasantias.pasantia.Textos;
import java.io.InputStream;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * El Subdecanato resuelve el aval pendiente (SPEC-016): lo firma a mano y sube el escaneo, con lo que el trámite
 * termina (T13 y A02), o lo rechaza con un motivo y vuelve a Secretaría (T14 y A03).
 */
@Service
public class ResolverAval {

    private static final Set<EstadoPasantia> CON_AVAL_EN_FIRMA = Set.of(EstadoPasantia.AVAL_PENDIENTE_FIRMA);

    private final JdbcClient jdbc;
    private final GestionTramite gestion;
    private final AlmacenDocumentos almacen;
    private final AuditoriaTramites auditoria;
    private final TransactionTemplate transaccion;

    public ResolverAval(JdbcClient jdbc, GestionTramite gestion, AlmacenDocumentos almacen,
                        AuditoriaTramites auditoria, PlatformTransactionManager transacciones) {
        this.jdbc = jdbc;
        this.gestion = gestion;
        this.almacen = almacen;
        this.auditoria = auditoria;
        this.transaccion = new TransactionTemplate(transacciones);
    }

    /** El escaneo se guarda antes de la transacción y se descarta si el aval no llega a marcarse como firmado. */
    public void firmar(UUID subdecano, UUID tramite, long version, long tamano, InputStream escaneo) {
        almacen.verificarTamano(tamano);
        ArchivoGuardado firmado = almacen.guardarPdf(tramite, escaneo);
        try {
            transaccion.executeWithoutResult(estado -> {
                EstadoPasantia origen = gestion.bloquear(tramite, version, CON_AVAL_EN_FIRMA, Motivo.AVAL_NO_PENDIENTE);
                cerrarAval(tramite, subdecano, EstadoAval.FIRMADO, null, firmado);
                gestion.pasarA(tramite, origen, EstadoPasantia.FINALIZADA);
                auditoria.registrar(subdecano, RolOperativo.SUBDECANO, Accion.FIRMAR_AVAL, tramite);
            });
        } catch (RuntimeException error) {
            almacen.descartar(firmado.ruta());
            throw error;
        }
    }

    @Transactional
    public void rechazar(UUID subdecano, UUID tramite, long version, String motivo) {
        String texto = Textos.normalizar(motivo);
        if (texto == null) {
            throw new IllegalArgumentException("Para rechazar el aval escribe el motivo.");
        }
        EstadoPasantia origen = gestion.bloquear(tramite, version, CON_AVAL_EN_FIRMA, Motivo.AVAL_NO_PENDIENTE);
        cerrarAval(tramite, subdecano, EstadoAval.RECHAZADO, texto, null);
        gestion.pasarA(tramite, origen, EstadoPasantia.EVIDENCIAS_APROBADAS);
        auditoria.registrar(subdecano, RolOperativo.SUBDECANO, Accion.RECHAZAR_AVAL, tramite);
    }

    /** Con el trámite bloqueado en AVAL_PENDIENTE_FIRMA existe exactamente un aval pendiente (ux_aval_uno_vigente). */
    private void cerrarAval(UUID tramite, UUID subdecano, EstadoAval destino, String motivo, ArchivoGuardado firmado) {
        int actualizados = jdbc.sql("""
                UPDATE aval
                SET estado = :estado, motivo = :motivo, ruta_firmado = :ruta, hash_firmado = :hash,
                    resuelto_por = :subdecano, resuelto_en = now()
                WHERE pasantia_id = :tramite AND estado = 'PENDIENTE_FIRMA'
                """)
            .param("estado", destino.name())
            .param("motivo", motivo)
            .param("ruta", firmado == null ? null : firmado.ruta())
            .param("hash", firmado == null ? null : firmado.hashSha256())
            .param("subdecano", subdecano)
            .param("tramite", tramite)
            .update();
        if (actualizados != 1) {
            throw new IllegalStateException("El trámite en firma no tiene un único aval pendiente.");
        }
    }
}

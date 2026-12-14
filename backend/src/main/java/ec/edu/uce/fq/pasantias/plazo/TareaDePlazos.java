package ec.edu.uce.fq.pasantias.plazo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Pasada periódica de SPEC-020: primero avisa los plazos próximos y luego vence los cumplidos, lote a lote. */
@Component
class TareaDePlazos {

    private static final Logger LOG = LoggerFactory.getLogger(TareaDePlazos.class);

    private final PlazosDeCorreccion plazos;

    TareaDePlazos(PlazosDeCorreccion plazos) {
        this.plazos = plazos;
    }

    @Scheduled(cron = "${app.plazos.cron:0 5 * * * *}", zone = "America/Guayaquil")
    void ejecutar() {
        int avisados = plazos.avisarProximos();
        int vencidos = 0;
        int lote;
        do {
            lote = plazos.vencerCumplidos();
            vencidos += lote;
        } while (lote == plazos.lote());
        if (avisados + vencidos > 0) {
            LOG.info("Plazos de corrección: {} avisados, {} vencidos", avisados, vencidos);
        }
    }
}

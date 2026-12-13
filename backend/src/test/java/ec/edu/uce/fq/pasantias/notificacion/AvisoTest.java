package ec.edu.uce.fq.pasantias.notificacion;

import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.APROBADA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.AVAL_PENDIENTE_FIRMA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.BORRADOR;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.ENVIADA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.EVIDENCIAS_APROBADAS;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.EVIDENCIAS_ENVIADAS;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.FINALIZADA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.OBSERVADA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.VENCIDA;
import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import org.junit.jupiter.api.Test;

class AvisoTest {

    @Test
    void cadaTransicionAvisaAQuienDebeActuar() {
        assertThat(destinatario(BORRADOR, ENVIADA)).isEqualTo(Destinatario.SECRETARIO);
        assertThat(destinatario(ENVIADA, OBSERVADA)).isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(destinatario(ENVIADA, APROBADA)).isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(destinatario(APROBADA, EVIDENCIAS_ENVIADAS)).isEqualTo(Destinatario.SECRETARIO);
        assertThat(destinatario(EVIDENCIAS_ENVIADAS, EVIDENCIAS_APROBADAS)).isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(destinatario(EVIDENCIAS_APROBADAS, AVAL_PENDIENTE_FIRMA)).isEqualTo(Destinatario.SUBDECANO);
        assertThat(destinatario(AVAL_PENDIENTE_FIRMA, EVIDENCIAS_APROBADAS)).isEqualTo(Destinatario.SECRETARIO);
        assertThat(destinatario(AVAL_PENDIENTE_FIRMA, FINALIZADA)).isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(Aviso.para(OBSERVADA, VENCIDA)).isEmpty();
    }

    @Test
    void distingueElReenvioYNombraAlEstudiante() {
        assertThat(Aviso.para(BORRADOR, ENVIADA).orElseThrow().mensajeSobre("Ana Ruiz"))
            .isEqualTo("Ana Ruiz envió su solicitud de pasantía.");
        assertThat(Aviso.para(OBSERVADA, ENVIADA).orElseThrow().mensajeSobre("Ana Ruiz"))
            .isEqualTo("Ana Ruiz corrigió y reenvió su solicitud de pasantía.");
        assertThat(Aviso.para(ENVIADA, APROBADA).orElseThrow().mensajeSobre("Ana Ruiz")).doesNotContain("Ana Ruiz");
    }

    private static Destinatario destinatario(EstadoPasantia origen, EstadoPasantia destino) {
        return Aviso.para(origen, destino).orElseThrow().destinatario();
    }
}

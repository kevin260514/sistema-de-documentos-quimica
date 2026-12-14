package ec.edu.uce.fq.pasantias.notificacion;

import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.APROBADA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.AVAL_PENDIENTE_FIRMA;
import static ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo.ESTUDIANTE;
import static ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo.SECRETARIO;
import static ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo.SISTEMA;
import static ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo.SUBDECANO;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.BORRADOR;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.CANCELADA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.ENVIADA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.EVIDENCIAS_APROBADAS;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.EVIDENCIAS_ENVIADAS;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.FINALIZADA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.OBSERVADA;
import static ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia.VENCIDA;
import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.fq.pasantias.domain.workflow.RolOperativo;
import ec.edu.uce.fq.pasantias.pasantia.EstadoPasantia;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class AvisoTest {

    @Test
    void cadaTransicionAvisaAQuienDebeActuar() {
        assertThat(destinatario(BORRADOR, ENVIADA, ESTUDIANTE)).isEqualTo(Destinatario.SECRETARIO);
        assertThat(destinatario(ENVIADA, OBSERVADA, SECRETARIO)).isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(destinatario(ENVIADA, APROBADA, SECRETARIO)).isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(destinatario(APROBADA, EVIDENCIAS_ENVIADAS, ESTUDIANTE)).isEqualTo(Destinatario.SECRETARIO);
        assertThat(destinatario(EVIDENCIAS_ENVIADAS, EVIDENCIAS_APROBADAS, SECRETARIO))
            .isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(destinatario(EVIDENCIAS_APROBADAS, AVAL_PENDIENTE_FIRMA, SECRETARIO))
            .isEqualTo(Destinatario.SUBDECANO);
        assertThat(destinatario(AVAL_PENDIENTE_FIRMA, FINALIZADA, SUBDECANO)).isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(destinatario(OBSERVADA, VENCIDA, SISTEMA)).isEqualTo(Destinatario.ESTUDIANTE);
    }

    @Test
    void elAvisoDePlazoPorVencerDiceLaFechaEnHoraDeEcuador() {
        Aviso aviso = Aviso.plazoPorVencer(OffsetDateTime.parse("2027-01-05T03:30:00Z"));

        assertThat(aviso.destinatario()).isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(aviso.mensajeSobre("Ana Ruiz")).contains("4 de enero de 2027 a las 22:30").doesNotContain("Ana Ruiz");
    }

    @Test
    void quienDevuelveElAvalDecideAQuienSeAvisa() {
        assertThat(Aviso.para(AVAL_PENDIENTE_FIRMA, EVIDENCIAS_APROBADAS, SUBDECANO).orElseThrow())
            .satisfies(aviso -> {
                assertThat(aviso.destinatario()).isEqualTo(Destinatario.SECRETARIO);
                assertThat(aviso.asunto()).isEqualTo("Aval rechazado");
            });
        assertThat(Aviso.para(AVAL_PENDIENTE_FIRMA, EVIDENCIAS_APROBADAS, SECRETARIO).orElseThrow())
            .satisfies(aviso -> {
                assertThat(aviso.destinatario()).isEqualTo(Destinatario.SUBDECANO);
                assertThat(aviso.asunto()).isEqualTo("Aval anulado");
            });
    }

    @Test
    void laCancelacionAvisaALaOtraParteSalvoEnUnBorrador() {
        assertThat(destinatario(ENVIADA, CANCELADA, ESTUDIANTE)).isEqualTo(Destinatario.SECRETARIO);
        assertThat(destinatario(ENVIADA, CANCELADA, SECRETARIO)).isEqualTo(Destinatario.ESTUDIANTE);
        assertThat(Aviso.para(BORRADOR, CANCELADA, ESTUDIANTE)).isEmpty();
    }

    @Test
    void distingueElReenvioYNombraAlEstudiante() {
        assertThat(Aviso.para(BORRADOR, ENVIADA, ESTUDIANTE).orElseThrow().mensajeSobre("Ana Ruiz"))
            .isEqualTo("Ana Ruiz envió su solicitud de pasantía.");
        assertThat(Aviso.para(OBSERVADA, ENVIADA, ESTUDIANTE).orElseThrow().mensajeSobre("Ana Ruiz"))
            .isEqualTo("Ana Ruiz corrigió y reenvió su solicitud de pasantía.");
        assertThat(Aviso.para(ENVIADA, APROBADA, SECRETARIO).orElseThrow().mensajeSobre("Ana Ruiz"))
            .doesNotContain("Ana Ruiz");
    }

    private static Destinatario destinatario(EstadoPasantia origen, EstadoPasantia destino, RolOperativo actor) {
        return Aviso.para(origen, destino, actor).orElseThrow().destinatario();
    }
}

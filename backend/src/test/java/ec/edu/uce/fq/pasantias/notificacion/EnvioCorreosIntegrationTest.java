package ec.edu.uce.fq.pasantias.notificacion;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.fq.pasantias.pasantia.EscenarioDeTramites;
import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Bandeja de salida de los avisos con un canal de correo falso (SPEC-017). */
class EnvioCorreosIntegrationTest extends JpaIntegrationTestSupport {

    private static final PropiedadesNotificaciones PROPIEDADES =
        new PropiedadesNotificaciones("https://pasantias.example.com", "no-responder@example.com", 2, 500);

    @Autowired private JdbcClient jdbcClient;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    private UUID usuario;
    private String correo;
    private UUID aviso;

    @BeforeEach
    void prepararAviso() {
        EscenarioDeTramites escenario = new EscenarioDeTramites(jdbc, passwordEncoder);
        usuario = escenario.nuevaCuenta("SECRETARIO");
        correo = escenario.correo(usuario);
        aviso = jdbc.queryForObject("""
            insert into notificacion (id, usuario_id, asunto, mensaje, rol_destinatario)
            values (gen_random_uuid(), ?, 'Solicitud por revisar', 'Ana Ruiz envió su solicitud.', 'SECRETARIO')
            returning id
            """, UUID.class, usuario);
    }

    @Test
    void enviaLosPendientesYLosMarcaEnviados() {
        List<String[]> enviados = new ArrayList<>();
        EnvioCorreos envio = new EnvioCorreos(jdbcClient,
            (para, asunto, cuerpo) -> enviados.add(new String[] {para, asunto, cuerpo}), PROPIEDADES);

        envio.enviarPendientes();

        assertThat(enviados).filteredOn(enviado -> enviado[0].equals(correo)).singleElement().satisfies(enviado -> {
            assertThat(enviado[1]).isEqualTo("Pasantías FQ: Solicitud por revisar");
            assertThat(enviado[2]).startsWith("Ana Ruiz envió su solicitud.").contains("https://pasantias.example.com");
        });
        assertThat(estado()).isEqualTo("ENVIADO");
        envio.enviarPendientes();
        assertThat(enviados).filteredOn(enviado -> enviado[0].equals(correo)).hasSize(1);
    }

    @Test
    void unFalloSeReintentaYAlAgotarLosIntentosQuedaFallido() {
        EnvioCorreos envio = new EnvioCorreos(jdbcClient, (para, asunto, cuerpo) -> {
            throw new IllegalStateException("servidor de correo caído");
        }, PROPIEDADES);

        envio.enviarPendientes();
        assertThat(estado()).isEqualTo("PENDIENTE");
        assertThat(intentos()).isEqualTo(1);

        envio.enviarPendientes();
        assertThat(estado()).isEqualTo("FALLIDO");
        assertThat(intentos()).isEqualTo(2);
    }

    private String estado() {
        return jdbc.queryForObject("select correo_estado from notificacion where id = ?", String.class, aviso);
    }

    private int intentos() {
        return jdbc.queryForObject("select correo_intentos from notificacion where id = ?", Integer.class, aviso);
    }
}

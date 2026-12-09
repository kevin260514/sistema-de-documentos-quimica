package ec.edu.uce.fq.pasantias.pasantia;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Datos de prueba para trámites: una carrera, un período activo y las cuentas de estudiante que se pidan.
 * Las pruebas sin transacción deben llamar a {@link #limpiar()} al terminar.
 */
public final class EscenarioDeTramites {

    public static final String PASSWORD = "Escenario-tramites-2026";

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final UUID carrera = UUID.randomUUID();
    private final UUID periodo = UUID.randomUUID();
    private final List<UUID> cuentas = new ArrayList<>();
    private final List<String> rucs = new ArrayList<>();

    public EscenarioDeTramites(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        jdbc.update("insert into carrera (id, nombre) values (?, ?)", carrera, "Química " + carrera);
        jdbc.update("""
            insert into periodo_academico (id, nombre, fecha_inicio, fecha_fin, activo)
            values (?, ?, current_date - 1, current_date + 90, true)
            """, periodo, "Periodo " + periodo);
    }

    /** Cuenta activa con rol ESTUDIANTE, contraseña actualizada y ficha de estudiante. */
    public UUID nuevoEstudiante() {
        UUID cuenta = UUID.randomUUID();
        jdbc.update("""
            insert into usuario (id, cedula, nombres, apellidos, correo, password_hash, debe_cambiar_password)
            values (?, ?, 'Estudiante', 'Prueba', ?, ?, false)
            """, cuenta, digitos(10), correo(cuenta), passwordEncoder.encode(PASSWORD));
        jdbc.update("insert into usuario_rol (usuario_id, rol) values (?, 'ESTUDIANTE')", cuenta);
        jdbc.update("insert into estudiante (id, usuario_id, carrera_id, nivel) values (?, ?, ?, 6)",
            UUID.randomUUID(), cuenta, carrera);
        cuentas.add(cuenta);
        return cuenta;
    }

    public UUID borradorDe(UUID cuenta) {
        return jdbc.queryForObject("""
            insert into pasantia (id, estudiante_id, periodo_id, estado)
            select gen_random_uuid(), e.id, ?, 'BORRADOR' from estudiante e where e.usuario_id = ?
            returning id
            """, UUID.class, periodo, cuenta);
    }

    /** Completa los datos obligatorios y pasa el trámite a ENVIADA, como lo hará T01. */
    public void marcarEnviado(UUID tramite) {
        String ruc = rucUnico();
        UUID entidad = jdbc.queryForObject("""
            insert into entidad_receptora (id, ruc, nombre) values (gen_random_uuid(), ?, 'Entidad enviada')
            returning id
            """, UUID.class, ruc);
        jdbc.update("""
            update pasantia set estado = 'ENVIADA', entidad_id = ?, tutor_empresarial = 'Tutor',
                fecha_inicio = current_date, fecha_fin = current_date + 60, horas = 240
            where id = ?
            """, entidad, tramite);
    }

    /** RUC válido y único para esta prueba; se elimina en {@link #limpiar()}. */
    public String rucUnico() {
        String ruc = digitos(13);
        rucs.add(ruc);
        return ruc;
    }

    public String correo(UUID cuenta) {
        return "tramites-" + cuenta + "@example.com";
    }

    public void limpiar() {
        // auditoria y documento son de solo inserción: TRUNCATE es la única forma de limpiar la base desechable.
        jdbc.execute("TRUNCATE TABLE auditoria, documento");
        jdbc.update("delete from pasantia where periodo_id = ?", periodo);
        for (String ruc : rucs) {
            jdbc.update("delete from entidad_receptora where ruc = ?", ruc);
        }
        for (UUID cuenta : cuentas) {
            jdbc.update("delete from estudiante where usuario_id = ?", cuenta);
            jdbc.update("delete from refresh_token where usuario_id = ?", cuenta);
            jdbc.update("delete from usuario_rol where usuario_id = ?", cuenta);
            jdbc.update("delete from usuario where id = ?", cuenta);
        }
        jdbc.update("delete from periodo_academico where id = ?", periodo);
        jdbc.update("delete from carrera where id = ?", carrera);
    }

    private static String digitos(int cantidad) {
        StringBuilder texto = new StringBuilder(cantidad);
        for (int i = 0; i < cantidad; i++) {
            texto.append(ThreadLocalRandom.current().nextInt(10));
        }
        return texto.toString();
    }
}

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
    private final List<String> identificaciones = new ArrayList<>();

    public EscenarioDeTramites(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        jdbc.update("insert into carrera (id, nombre) values (?, ?)", carrera, "Química " + carrera);
        jdbc.update("""
            insert into periodo_academico (id, nombre, fecha_inicio, fecha_fin, activo)
            values (?, ?, current_date - 1, current_date + 90, true)
            """, periodo, "Periodo " + periodo);
    }

    /** Período activo del escenario: sirve para aislar sus trámites de los que dejan otras pruebas. */
    public UUID periodo() {
        return periodo;
    }

    /** Cuenta activa con rol ESTUDIANTE, contraseña actualizada y ficha de estudiante. */
    public UUID nuevoEstudiante() {
        UUID cuenta = nuevaCuenta("ESTUDIANTE");
        jdbc.update("insert into estudiante (id, usuario_id, carrera_id, nivel) values (?, ?, ?, 6)",
            UUID.randomUUID(), cuenta, carrera);
        return cuenta;
    }

    /** Cuenta activa con el rol indicado y la contraseña {@link #PASSWORD} ya actualizada. */
    public UUID nuevaCuenta(String rol) {
        UUID cuenta = UUID.randomUUID();
        jdbc.update("""
            insert into usuario (id, cedula, nombres, apellidos, correo, password_hash, debe_cambiar_password)
            values (?, ?, 'Usuario', 'Prueba', ?, ?, false)
            """, cuenta, digitos(10), correo(cuenta), passwordEncoder.encode(PASSWORD));
        jdbc.update("insert into usuario_rol (usuario_id, rol) values (?, ?)", cuenta, rol);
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

    /**
     * Registra los datos y los documentos obligatorios que exige el envío (SPEC-011), sin enviarlo. La pasantía ya
     * terminó (ayer), así que sus evidencias pueden enviarse y su aval generarse (SPEC-021).
     */
    public void completarBorrador(UUID tramite) {
        UUID entidad = jdbc.queryForObject("""
            insert into entidad_receptora (id, identificacion, nombre) values (gen_random_uuid(), ?, 'Entidad de prueba')
            returning id
            """, UUID.class, rucUnico());
        jdbc.update("""
            update pasantia set entidad_id = ?, tutor_empresarial = 'Tutor',
                fecha_inicio = current_date - 61, fecha_fin = current_date - 1, horas = 240
            where id = ?
            """, entidad, tramite);
        subirObligatorios(tramite, Etapa.SOLICITUD);
    }

    /**
     * Registra los documentos obligatorios de la etapa como si el estudiante los hubiera subido, cada uno con un
     * contenido propio: archivos repetidos dispararían las alertas de SPEC-021.
     */
    public void subirObligatorios(UUID tramite, Etapa etapa) {
        jdbc.update("""
            insert into documento (id, pasantia_id, etapa, tipo, nombre_original, ruta, tipo_mime,
                                   tamano_bytes, hash_sha256, subido_por)
            select gen_random_uuid(), p.id, t.etapa, t.codigo, t.codigo || '.pdf', p.id || '/' || t.codigo || '.pdf',
                   'application/pdf', 1, encode(sha256(convert_to(p.id || t.codigo, 'UTF8')), 'hex'), s.usuario_id
            from pasantia p
            join estudiante s on s.id = p.estudiante_id
            cross join tipo_documento t
            where p.id = ? and t.etapa = ? and t.activo and t.obligatorio
            """, tramite, etapa.name());
    }

    /** Deja el trámite en ENVIADA como si hubiera pasado T01. */
    public void marcarEnviado(UUID tramite) {
        completarBorrador(tramite);
        jdbc.update("update pasantia set estado = 'ENVIADA', enviada_en = now() where id = ?", tramite);
    }

    /**
     * Deja el trámite como si Secretaría lo hubiera observado (T03) un día después de enviarlo, con el plazo de 15 días
     * para corregir (SPEC-020).
     */
    public void marcarObservado(UUID tramite, UUID revisor, String comentario) {
        completarBorrador(tramite);
        jdbc.update("""
            update pasantia
            set estado = 'OBSERVADA', enviada_en = now() - interval '1 day', plazo_correccion = now() + interval '14 days'
            where id = ?
            """, tramite);
        registrarRevision(tramite, revisor, Etapa.SOLICITUD, "OBSERVADO", comentario);
    }

    private void registrarRevision(UUID tramite, UUID revisor, Etapa etapa, String decision, String comentario) {
        jdbc.update("""
            insert into revision (id, pasantia_id, etapa, revisor_id, decision, comentario)
            values (gen_random_uuid(), ?, ?, ?, ?, ?)
            """, tramite, etapa.name(), revisor, decision, comentario);
    }

    /** Deja el trámite como si Secretaría hubiera aprobado la solicitud (T02): empieza la etapa de evidencias. */
    public void marcarAprobado(UUID tramite, UUID revisor) {
        completarBorrador(tramite);
        jdbc.update("update pasantia set estado = 'APROBADA', enviada_en = now() - interval '1 day' where id = ?",
            tramite);
        registrarRevision(tramite, revisor, Etapa.SOLICITUD, "APROBADO", null);
    }

    /** Deja las evidencias enviadas (T06) con sus documentos obligatorios. */
    public void marcarEvidenciasEnviadas(UUID tramite, UUID revisor) {
        marcarAprobado(tramite, revisor);
        subirObligatorios(tramite, Etapa.EVIDENCIAS);
        jdbc.update("update pasantia set estado = 'EVIDENCIAS_ENVIADAS', evidencias_enviadas_en = now() where id = ?",
            tramite);
    }

    /** Deja las evidencias aprobadas (T08): el trámite espera que Secretaría genere el aval. */
    public void marcarEvidenciasAprobadas(UUID tramite, UUID revisor) {
        marcarEvidenciasEnviadas(tramite, revisor);
        jdbc.update("update pasantia set estado = 'EVIDENCIAS_APROBADAS' where id = ?", tramite);
        registrarRevision(tramite, revisor, Etapa.EVIDENCIAS, "APROBADO", null);
    }

    public void desactivarPeriodo() {
        jdbc.update("update periodo_academico set activo = false where id = ?", periodo);
    }

    /** RUC de sociedad válido y único para esta prueba; su entidad se elimina en {@link #limpiar()}. */
    public String rucUnico() {
        return registrar("179" + digitos(7) + "001");
    }

    /** Cédula válida (dígito verificador módulo 10) y única para esta prueba. */
    public String cedulaUnica() {
        String base = "17" + ThreadLocalRandom.current().nextInt(6) + digitos(6);
        int suma = 0;
        for (int i = 0; i < base.length(); i++) {
            int producto = (base.charAt(i) - '0') * (i % 2 == 0 ? 2 : 1);
            suma += producto > 9 ? producto - 9 : producto;
        }
        return registrar(base + (10 - suma % 10) % 10);
    }

    private String registrar(String identificacion) {
        identificaciones.add(identificacion);
        return identificacion;
    }

    public String correo(UUID cuenta) {
        return "tramites-" + cuenta + "@example.com";
    }

    public void limpiar() {
        // Tablas de solo inserción: TRUNCATE es la única forma de limpiar la base desechable de pruebas.
        jdbc.execute("TRUNCATE TABLE auditoria, documento, revision");
        jdbc.update("delete from aval where pasantia_id in (select id from pasantia where periodo_id = ?)", periodo);
        jdbc.update("delete from notificacion where pasantia_id in (select id from pasantia where periodo_id = ?)",
            periodo);
        jdbc.update("delete from pasantia where periodo_id = ?", periodo);
        for (String identificacion : identificaciones) {
            jdbc.update("delete from entidad_receptora where identificacion = ?", identificacion);
        }
        for (UUID cuenta : cuentas) {
            jdbc.update("delete from notificacion where usuario_id = ?", cuenta);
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

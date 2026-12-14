package ec.edu.uce.fq.pasantias.pasantia;

import ec.edu.uce.fq.pasantias.persistence.JpaIntegrationTestSupport;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

class ConsultaMisTramitesIntegrationTest extends JpaIntegrationTestSupport {
    @Autowired private ConsultaMisTramites consulta;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CrearBorrador crearBorrador;

    @Test
    void creaUnSoloBorradorEnElPeriodoActivoYRegistraAuditoria() {
        UUID carrera = UUID.randomUUID();
        UUID periodo = UUID.randomUUID();
        UUID estudiante = UUID.randomUUID();

        jdbc.update("insert into carrera (id, nombre) values (?, ?)", carrera, "Química de borrador");
        jdbc.update("""
            insert into periodo_academico (id, nombre, fecha_inicio, fecha_fin, activo)
            values (?, 'Periodo de borrador', date '2026-01-01', date '2026-06-30', true)
            """, periodo);
        crearEstudiante(estudiante, carrera, "0000000003");

        UUID borrador = crearBorrador.ejecutar(estudiante).orElseThrow();
        assertThat(crearBorrador.ejecutar(estudiante)).isEmpty();
        assertThat(crearBorrador.ejecutar(UUID.randomUUID())).isEmpty();
        assertThat(consulta.listar(estudiante, 0, 20).tramites()).singleElement()
            .satisfies(tramite -> {
                assertThat(tramite.id()).isEqualTo(borrador);
                assertThat(tramite.estado()).isEqualTo("BORRADOR");
            });
        assertThat(jdbc.queryForObject("""
            select count(*) from auditoria where entidad_id = ? and accion = 'CREAR_BORRADOR'
            """, Integer.class, borrador)).isEqualTo(1);
    }

    @Test
    void listaSoloTramitesPropiosConLaObservacionDeLaEtapaActual() {
        UUID carrera = UUID.randomUUID();
        UUID periodo = UUID.randomUUID();
        UUID entidad = UUID.randomUUID();
        UUID estudiante = UUID.randomUUID();
        UUID otroEstudiante = UUID.randomUUID();
        UUID observado = UUID.randomUUID();

        jdbc.update("insert into carrera (id, nombre) values (?, ?)", carrera, "Química de prueba");
        jdbc.update("""
            insert into periodo_academico (id, nombre, fecha_inicio, fecha_fin)
            values (?, 'Periodo de prueba', date '2026-01-01', date '2026-06-30')
            """, periodo);
        jdbc.update("insert into entidad_receptora (id, nombre) values (?, 'Laboratorio de prueba')", entidad);
        UUID fichaEstudiante = crearEstudiante(estudiante, carrera, "0000000001");
        UUID otraFicha = crearEstudiante(otroEstudiante, carrera, "0000000002");

        jdbc.update("""
            insert into pasantia (id, estudiante_id, periodo_id, entidad_id, tutor_empresarial,
              fecha_inicio, fecha_fin, horas, estado, creado_en, enviada_en, plazo_correccion)
            values (?, ?, ?, ?, 'Tutor', date '2026-02-01', date '2026-02-28', 80, 'OBSERVADA',
              timestamptz '2026-02-01 12:00:00Z', timestamptz '2026-02-01 12:00:00Z', now() + interval '14 days')
            """, observado, fichaEstudiante, periodo, entidad);
        jdbc.update("""
            insert into pasantia (id, estudiante_id, periodo_id, entidad_id, tutor_empresarial,
              fecha_inicio, fecha_fin, horas, estado, creado_en, enviada_en)
            values (gen_random_uuid(), ?, ?, ?, 'Tutor', date '2026-01-02', date '2026-01-31', 80, 'FINALIZADA',
              timestamptz '2026-01-01 12:00:00Z', timestamptz '2026-01-01 12:00:00Z')
            """,
            fichaEstudiante, periodo, entidad);
        jdbc.update("insert into pasantia (id, estudiante_id, periodo_id) values (gen_random_uuid(), ?, ?)", otraFicha, periodo);
        jdbc.update("""
            insert into revision (id, pasantia_id, etapa, revisor_id, decision, comentario, fecha)
            values (gen_random_uuid(), ?, 'SOLICITUD', ?, 'OBSERVADO', 'Completa la solicitud', now() - interval '1 day'),
                   (gen_random_uuid(), ?, 'EVIDENCIAS', ?, 'OBSERVADO', 'Otra etapa', now())
            """, observado, otroEstudiante, observado, otroEstudiante);

        var primera = consulta.listar(estudiante, 0, 1);
        assertThat(primera.haySiguiente()).isTrue();
        assertThat(primera.tramites()).singleElement().satisfies(tramite -> {
            assertThat(tramite.id()).isEqualTo(observado);
            assertThat(tramite.observacion()).isEqualTo("Completa la solicitud");
        });
        assertThat(consulta.listar(estudiante, 1, 1).tramites()).singleElement()
            .satisfies(tramite -> assertThat(tramite.estado()).isEqualTo("FINALIZADA"));
        assertThat(consulta.listar(estudiante, 2, 1).tramites()).isEmpty();
    }

    private UUID crearEstudiante(UUID usuario, UUID carrera, String cedula) {
        jdbc.update("""
            insert into usuario (id, cedula, nombres, apellidos, correo, password_hash)
            values (?, ?, 'Cuenta', 'Prueba', ?, 'hash-de-prueba')
            """, usuario, cedula, usuario + "@example.com");
        UUID id = UUID.randomUUID();
        jdbc.update("insert into estudiante (id, usuario_id, carrera_id, nivel) values (?, ?, ?, 5)", id, usuario, carrera);
        return id;
    }
}

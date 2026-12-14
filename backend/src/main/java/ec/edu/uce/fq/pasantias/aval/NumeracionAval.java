package ec.edu.uce.fq.pasantias.aval;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Número único del aval por año: AVAL-FQ-2026-001. Incrementar el contador bloquea la fila del año hasta el fin de
 * la transacción, así que dos avales simultáneos no repiten número y un rollback no deja huecos.
 */
@Component
class NumeracionAval {

    private final JdbcClient jdbc;

    NumeracionAval(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    NumeroAval siguiente(int anio) {
        int secuencia = jdbc.sql("""
                INSERT INTO contador_aval (anio, ultimo) VALUES (:anio, 1)
                ON CONFLICT (anio) DO UPDATE SET ultimo = contador_aval.ultimo + 1
                RETURNING ultimo
                """)
            .param("anio", anio)
            .query(Integer.class)
            .single();
        return new NumeroAval(anio, secuencia, "AVAL-FQ-%d-%03d".formatted(anio, secuencia));
    }

    record NumeroAval(int anio, int secuencia, String numero) {}
}


package ec.edu.uce.fq.pasantias.usuario;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository
        extends JpaRepository<Usuario, UUID> {

    Optional<Usuario> findByCedula(String cedula);

    boolean existsByCedula(String cedula);

    @Query("""
        SELECT u
        FROM Usuario u
        WHERE LOWER(u.correo) = LOWER(:correo)
        """)
    Optional<Usuario> findByCorreoIgnoreCase(
        @Param("correo") String correo
    );

    @Query("""
        SELECT COUNT(u) > 0
        FROM Usuario u
        WHERE LOWER(u.correo) = LOWER(:correo)
        """)
    boolean existsByCorreoIgnoreCase(
        @Param("correo") String correo
    );

    @EntityGraph(attributePaths = "roles")
    @Query("""
        SELECT u
        FROM Usuario u
        WHERE LOWER(u.correo) = LOWER(:correo)
        """)
    Optional<Usuario> findByCorreoWithRoles(
        @Param("correo") String correo
    );

    @EntityGraph(attributePaths = "roles")
    @Query("""
        SELECT u
        FROM Usuario u
        WHERE u.id = :id
        """)
    Optional<Usuario> findByIdWithRoles(
        @Param("id") UUID id
    );

    /**
     * Recupera un usuario y adquiere un bloqueo
     * pesimista de escritura sobre su registro.
     *
     * Debe ejecutarse dentro de una transaccion activa.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u
        FROM Usuario u
        WHERE LOWER(u.correo) = LOWER(:correo)
        """)
    Optional<Usuario> findByCorreoForUpdate(
        @Param("correo") String correo
    );

    /**
     * Recupera un usuario mediante su identificador
     * y adquiere un bloqueo pesimista de escritura.
     *
     * Debe ejecutarse dentro de una transaccion activa.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u
        FROM Usuario u
        WHERE u.id = :id
        """)
    Optional<Usuario> findByIdForUpdate(
        @Param("id") UUID id
    );
}

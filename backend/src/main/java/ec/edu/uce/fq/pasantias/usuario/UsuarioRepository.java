
package ec.edu.uce.fq.pasantias.usuario;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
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
}

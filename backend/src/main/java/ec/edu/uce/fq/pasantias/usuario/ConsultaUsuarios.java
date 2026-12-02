package ec.edu.uce.fq.pasantias.usuario;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ConsultaUsuarios {

    private static final Sort ORDEN = Sort.by("apellidos", "nombres", "id");

    private final UsuarioRepository usuarios;

    public ConsultaUsuarios(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    public Pagina listar(int pagina, int tamano) {
        var resultado = usuarios.findAll(PageRequest.of(pagina, tamano, ORDEN))
            .map(Resumen::desde);
        return new Pagina(resultado.getContent(), resultado.getNumber(), resultado.hasNext());
    }

    public Optional<Detalle> consultar(UUID id) {
        return usuarios.findByIdWithRoles(id).map(usuario -> new Detalle(
            Resumen.desde(usuario),
            usuario.getRoles().stream().sorted().toList(),
            usuario.isDebeCambiarPassword()
        ));
    }

    public record Pagina(List<Resumen> usuarios, int pagina, boolean haySiguiente) {}

    public record Resumen(UUID id, String nombres, String apellidos, String correo, boolean activo) {
        private static Resumen desde(Usuario usuario) {
            return new Resumen(usuario.getId(), usuario.getNombres(), usuario.getApellidos(),
                usuario.getCorreo(), usuario.isActivo());
        }
    }

    public record Detalle(Resumen usuario, List<Rol> roles, boolean debeCambiarPassword) {}
}

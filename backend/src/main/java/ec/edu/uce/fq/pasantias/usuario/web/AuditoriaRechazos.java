package ec.edu.uce.fq.pasantias.usuario.web;

import ec.edu.uce.fq.pasantias.usuario.AuditoriaUsuarios;
import ec.edu.uce.fq.pasantias.usuario.AuditoriaUsuarios.Motivo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.TransactionException;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class AuditoriaRechazos implements WebMvcConfigurer, HandlerInterceptor {

    private static final Logger LOG = LoggerFactory.getLogger(AuditoriaRechazos.class);
    private final AuditoriaUsuarios auditoria;

    AuditoriaRechazos(AuditoriaUsuarios auditoria) {
        this.auditoria = auditoria;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/admin/usuarios/**");
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception exception) {
        if (!(handler instanceof HandlerMethod metodo)) {
            return;
        }
        AuditarRechazo operacion = metodo.getMethodAnnotation(AuditarRechazo.class);
        Motivo motivo = switch (response.getStatus()) {
            case 400 -> Motivo.DATOS_INVALIDOS;
            case 403 -> Motivo.CUENTA_PROTEGIDA;
            case 404 -> Motivo.CUENTA_NO_ENCONTRADA;
            case 409 -> Motivo.DATOS_DUPLICADOS;
            default -> null;
        };
        if (operacion == null || motivo == null
            || !(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt)
            || jwt.getAuthorities().stream().noneMatch(autoridad -> "ROLE_ADMIN".equals(autoridad.getAuthority()))) {
            return;
        }
        try {
            auditoria.registrarRechazo(UUID.fromString(jwt.getToken().getSubject()),
                usuarioObjetivo(request), operacion.value(), motivo);
        } catch (DataAccessException | TransactionException error) {
            LOG.error("No se pudo registrar un rechazo administrativo. Operación: {}, motivo: {}.",
                operacion.value(), motivo);
        }
    }

    private UUID usuarioObjetivo(HttpServletRequest request) {
        if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables
            && variables.get("id") instanceof String texto) {
            try {
                UUID id = UUID.fromString(texto);
                return id.toString().equalsIgnoreCase(texto) ? id : null;
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        return null;
    }
}

package ec.edu.uce.fq.pasantias.auth.web;

import ec.edu.uce.fq.pasantias.auth.cookie.RefreshTokenCookieService;
import ec.edu.uce.fq.pasantias.auth.exception.InvalidCredentialsException;
import ec.edu.uce.fq.pasantias.auth.exception.InvalidRefreshTokenException;
import ec.edu.uce.fq.pasantias.auth.exception.InvalidPasswordException;
import ec.edu.uce.fq.pasantias.auth.jwt.JwtClaims;
import ec.edu.uce.fq.pasantias.auth.model.AuthCredentials;
import ec.edu.uce.fq.pasantias.auth.model.SessionResult;
import ec.edu.uce.fq.pasantias.auth.service.SessionService;
import ec.edu.uce.fq.pasantias.auth.service.PasswordChangeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {
    private final SessionService sessions;
    private final PasswordChangeService passwords;
    private final RefreshTokenCookieService cookies;

    public AuthenticationController(SessionService sessions, PasswordChangeService passwords,
                                    RefreshTokenCookieService cookies) {
        this.sessions = sessions;
        this.passwords = passwords;
        this.cookies = cookies;
    }

    @ModelAttribute
    public void disableCaching(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(@RequestAttribute("_csrf") CsrfToken csrf) {
        return Map.of("headerName", csrf.getHeaderName(), "token", csrf.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<SessionResponse> login(@Valid @RequestBody LoginRequest body,
                                                 HttpServletRequest request) {
        return sessionResponse(sessions.iniciarSesion(
            new AuthCredentials(body.correo(), body.password()), request.getRemoteAddr()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<SessionResponse> refresh(HttpServletRequest request) {
        return sessionResponse(sessions.renovarSesion(cookies.extraerToken(request), request.getRemoteAddr()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Jwt jwt) {
        sessions.cerrarSesion(userId(jwt), familyId(jwt));
        return cleared();
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal Jwt jwt) {
        sessions.cerrarTodasLasSesiones(userId(jwt));
        return cleared();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal Jwt jwt,
                                               @Valid @RequestBody PasswordRequest body) {
        if (!passwords.cambiar(userId(jwt), familyId(jwt), body.actual(), body.nueva())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return cleared();
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("usuarioId", userId(jwt), "roles", jwt.getClaimAsStringList(JwtClaims.ROLES),
            "debeCambiarPassword", jwt.getClaimAsBoolean(JwtClaims.PASSWORD_CHANGE_REQUIRED));
    }

    @ExceptionHandler({InvalidCredentialsException.class, InvalidRefreshTokenException.class})
    public ResponseEntity<Map<String, String>> invalidCredentials() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(Map.of("detail", "Credenciales o sesion invalidas"));
    }

    @ExceptionHandler(InvalidPasswordException.class)
    public ResponseEntity<Map<String, String>> invalidPassword() {
        return ResponseEntity.badRequest().body(Map.of("detail", "La contrasena no cumple la politica"));
    }

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> invalidRequest() {
        return ResponseEntity.badRequest().body(Map.of("detail", "Solicitud invalida"));
    }

    private ResponseEntity<SessionResponse> sessionResponse(SessionResult result) {
        var access = result.accessToken();
        var auth = result.authentication();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE,
            cookies.crearCookie(result.refreshToken()).toString())
            .body(new SessionResponse(access.tokenValue(), access.tokenType(), access.expiresAt(),
                auth.usuarioId(), auth.roles().stream().map(Enum::name).sorted().toList(),
                auth.debeCambiarPassword()));
    }

    private ResponseEntity<Void> cleared() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE,
            cookies.eliminarCookie().toString()).build();
    }

    private static UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }
    private static UUID familyId(Jwt jwt) { return UUID.fromString(jwt.getClaimAsString(JwtClaims.SESSION_ID)); }

    public record LoginRequest(@NotBlank @Size(max=150) String correo,
                               @NotBlank @Size(max=256) String password) {
        @Override public String toString() { return "LoginRequest[REDACTED]"; }
    }
    public record PasswordRequest(@NotBlank @Size(max=256) String actual,
                                  @NotBlank @Size(max=256) String nueva) {
        @Override public String toString() { return "PasswordRequest[REDACTED]"; }
    }
    public record SessionResponse(String accessToken, String tokenType, Instant expiresAt,
                                  UUID usuarioId, List<String> roles, boolean debeCambiarPassword) {
        @Override public String toString() { return "SessionResponse[REDACTED]"; }
    }
}

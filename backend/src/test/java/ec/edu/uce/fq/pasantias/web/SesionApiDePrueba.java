package ec.edu.uce.fq.pasantias.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Inicia sesión por la API real (CSRF + login) para probar endpoints protegidos con un JWT válido.
 * Las clases de prueba que la usen deben declarar {@link #ORIGEN} en {@code app.security.allowed-origins}.
 */
public final class SesionApiDePrueba {

    public static final String ORIGEN = "https://localhost:8443";

    private static final String COOKIE_CSRF = "__Secure-auth_csrf";

    private SesionApiDePrueba() {}

    /** Devuelve el access token de la cuenta indicada. */
    public static String iniciar(MockMvc mvc, String correo, String password) throws Exception {
        MvcResult csrf = mvc.perform(get("/api/auth/csrf").secure(true))
            .andExpect(status().isOk())
            .andReturn();
        String cuerpoCsrf = csrf.getResponse().getContentAsString();
        Cookie cookieCsrf = csrf.getResponse().getCookie(COOKIE_CSRF);

        MvcResult login = mvc.perform(post("/api/auth/login").secure(true)
                .cookie(cookieCsrf)
                .header(JsonPath.read(cuerpoCsrf, "$.headerName"), (String) JsonPath.read(cuerpoCsrf, "$.token"))
                .header(HttpHeaders.ORIGIN, ORIGEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"correo": "%s", "password": "%s"}
                    """.formatted(correo, password)))
            .andExpect(status().isOk())
            .andReturn();
        return JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
    }

    public static String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }
}

package com.eventoitch.asistencia.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Firma tokens como ms-autenticacion y comprueba que la cadena de seguridad los acepte o rechace.
 * Usa un slice web con un controlador de prueba: no abre conexión a la base de datos.
 */
@WebMvcTest(controllers = RecursoPruebaController.class)
@Import({SecurityConfig.class, ManejadorErroresSeguridad.class,
        com.eventoitch.asistencia.exception.GlobalExceptionHandler.class})
@TestPropertySource(properties = "seguridad.jwt.secreto=secreto-de-pruebas-con-al-menos-treinta-y-dos-caracteres")
class SeguridadJwtTest {

    private static final String RECURSO = "/api/v1/prueba";
    private static final String INTERNO = "/api/v1/interno/prueba";

    @Autowired
    private MockMvc mvc;
    @Value("${seguridad.jwt.secreto}")
    private String secreto;

    @Test
    void sinTokenResponde401ConFormatoComun() throws Exception {
        mvc.perform(get(RECURSO))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.ruta").value(RECURSO));
    }

    @Test
    void accessValidoEntraYExponeUsuarioId() throws Exception {
        mvc.perform(get(RECURSO).header(HttpHeaders.AUTHORIZATION, bearer("ACCESS", "ESTUDIANTE", 60)))
                .andExpect(status().isOk())
                .andExpect(content().string("7"));
    }

    @Test
    void refreshResponde401() throws Exception {
        mvc.perform(get(RECURSO).header(HttpHeaders.AUTHORIZATION, bearer("REFRESH", null, 60)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenExpiradoResponde401() throws Exception {
        mvc.perform(get(RECURSO).header(HttpHeaders.AUTHORIZATION, bearer("ACCESS", "ESTUDIANTE", -120)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void firmaConOtroSecretoResponde401() throws Exception {
        String token = Jwts.builder().subject("ana@itch.edu.mx").claim("tipo", "ACCESS")
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor("otro-secreto-distinto-de-al-menos-32-bytes".getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
        mvc.perform(get(RECURSO).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rolSinPermisoResponde403() throws Exception {
        mvc.perform(post(RECURSO).header(HttpHeaders.AUTHORIZATION, bearer("ACCESS", "ESTUDIANTE", 60)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void rolConPermisoEntra() throws Exception {
        mvc.perform(post(RECURSO).header(HttpHeaders.AUTHORIZATION, bearer("ACCESS", "ORGANIZADOR", 60)))
                .andExpect(status().isOk());
    }

    @Test
    void internoSoloAceptaTokenServicio() throws Exception {
        mvc.perform(get(INTERNO).header(HttpHeaders.AUTHORIZATION, bearer("ACCESS", "ADMINISTRADOR", 60)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(INTERNO).header(HttpHeaders.AUTHORIZATION, bearer("SERVICIO", null, 60)))
                .andExpect(status().isOk());
    }

    @Test
    void tokenServicioNoEntraARecursos() throws Exception {
        mvc.perform(get(RECURSO).header(HttpHeaders.AUTHORIZATION, bearer("SERVICIO", null, 60)))
                .andExpect(status().isUnauthorized());
    }

    private String bearer(String tipo, String rol, long segundos) {
        var builder = Jwts.builder().subject("ana@itch.edu.mx").claim("tipo", tipo).id(UUID.randomUUID().toString())
                .issuedAt(new Date()).expiration(Date.from(Instant.now().plusSeconds(segundos)));
        if (!"SERVICIO".equals(tipo)) {
            builder.claim("usuarioId", 7L);
        }
        if (rol != null) {
            builder.claim("rol", rol);
        }
        return "Bearer " + builder.signWith(Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256).compact();
    }
}

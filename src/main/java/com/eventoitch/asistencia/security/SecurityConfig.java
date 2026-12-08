package com.eventoitch.asistencia.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Valida el JWT que emite ms-autenticacion (HS256, secreto compartido JWT_SECRET). Hay dos cadenas:
 * {@code /api/v1/interno/**} solo acepta tokens {@code SERVICIO} y el resto solo tokens {@code ACCESS}.
 * El claim {@code rol} se convierte en la autoridad {@code ROLE_<rol>} para usar {@code hasRole(...)}.
 * Escribir en {@code /api/asistencia/**} exige rol DOCENTE, ORGANIZADOR, ADMINISTRADOR; consultar un
 * registro o los de un evento, tambien.
 * Ver eventoitch-docs/guias/validacion-jwt.md.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String RUTAS_INTERNAS = "/api/v1/interno/**";

    private static final String RECURSOS = "/api/asistencia/**";
    private static final String[] PUEDEN_ESCRIBIR = {"ORGANIZADOR", "ADMINISTRADOR"};
    private static final String[] PUEDEN_CONSULTAR = {"DOCENTE", "ORGANIZADOR", "ADMINISTRADOR"};

    private final SecretKey clave;
    private final ManejadorErroresSeguridad manejadorErrores;

    public SecurityConfig(@Value("${seguridad.jwt.secreto}") String secreto,
                          ManejadorErroresSeguridad manejadorErrores) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 bytes (256 bits)");
        }
        this.clave = new SecretKeySpec(bytes, "HmacSHA256");
        this.manejadorErrores = manejadorErrores;
    }

    /**
     * Endpoints entre servicios: solo tokens SERVICIO. El gateway no los enruta.
     */
    @Bean
    @Order(1)
    SecurityFilterChain cadenaInterna(HttpSecurity http) throws Exception {
        return base(http.securityMatcher(RUTAS_INTERNAS), decoder("SERVICIO"))
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .build();
    }

    /**
     * Endpoints de recursos: solo access tokens de usuario.
     */
    @Bean
    @Order(2)
    SecurityFilterChain cadenaRecursos(HttpSecurity http) throws Exception {
        return base(http, decoder("ACCESS"))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/error").permitAll()
                        .requestMatchers(HttpMethod.POST, RECURSOS).hasAnyRole(PUEDEN_ESCRIBIR)
                        .requestMatchers(HttpMethod.PUT, RECURSOS).hasAnyRole(PUEDEN_ESCRIBIR)
                        .requestMatchers(HttpMethod.PATCH, RECURSOS).hasAnyRole(PUEDEN_ESCRIBIR)
                        .requestMatchers(HttpMethod.DELETE, RECURSOS).hasAnyRole(PUEDEN_ESCRIBIR)
                        // registros por id y por evento; /estudiante/{id} queda para cualquier sesion
                        .requestMatchers("/api/asistencia/{idAsistencia}", "/api/asistencia/evento/**")
                        .hasAnyRole(PUEDEN_CONSULTAR)
                        .anyRequest().authenticated())
                .build();
    }

    private HttpSecurity base(HttpSecurity http, JwtDecoder decoder) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(o -> o
                        .jwt(jwt -> jwt.decoder(decoder).jwtAuthenticationConverter(convertidorRoles()))
                        .authenticationEntryPoint(manejadorErrores)
                        .accessDeniedHandler(manejadorErrores))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(manejadorErrores)
                        .accessDeniedHandler(manejadorErrores));
    }

    private JwtDecoder decoder(String tipo) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(), new TipoTokenValidator(tipo)));
        return decoder;
    }

    private static JwtAuthenticationConverter convertidorRoles() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("rol");
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(roles);
        return convertidor;
    }
}

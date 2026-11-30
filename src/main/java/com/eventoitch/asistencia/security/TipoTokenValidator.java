package com.eventoitch.asistencia.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Acepta solo tokens cuyo claim {@code tipo} sea el esperado. Evita que un refresh (7 días) o un token
 * de servicio se usen como access token, y al revés.
 */
public class TipoTokenValidator implements OAuth2TokenValidator<Jwt> {

    private final String tipoEsperado;

    public TipoTokenValidator(String tipoEsperado) {
        this.tipoEsperado = tipoEsperado;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        if (tipoEsperado.equals(jwt.getClaimAsString("tipo"))) {
            return OAuth2TokenValidatorResult.success();
        }
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "El token no es de tipo " + tipoEsperado, null));
    }
}

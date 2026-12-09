package cl.duoc.pedidos360.mensajeria.security;

import java.util.List;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Los access tokens de Cognito traen el cliente en "client_id", no en "aud".
 * Se acepta si alguno coincide con un client id permitido.
 */
public class CognitoAudienceValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error INVALID_AUDIENCE = new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN,
            "El token no fue emitido para esta aplicacion (audience/client_id invalido)", null);

    private final List<String> allowedClientIds;

    public CognitoAudienceValidator(List<String> allowedClientIds) {
        this.allowedClientIds = List.copyOf(allowedClientIds);
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        String clientId = jwt.getClaimAsString("client_id");
        List<String> audience = jwt.getAudience();
        boolean valid = (clientId != null && allowedClientIds.contains(clientId))
                || (audience != null && audience.stream().anyMatch(allowedClientIds::contains));
        return valid ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(INVALID_AUDIENCE);
    }
}

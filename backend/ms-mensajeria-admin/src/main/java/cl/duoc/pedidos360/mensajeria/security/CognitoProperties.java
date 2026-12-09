package cl.duoc.pedidos360.mensajeria.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración de Cognito para validar los access tokens.
 *
 * @param issuerUri   issuer del user pool
 * @param clientIds   app clients que pueden llamar a esta API
 * @param defaultRole rol cuando el usuario no tiene grupo en Cognito
 */
@ConfigurationProperties("app.security.cognito")
public record CognitoProperties(String issuerUri, List<String> clientIds, String defaultRole) {
}

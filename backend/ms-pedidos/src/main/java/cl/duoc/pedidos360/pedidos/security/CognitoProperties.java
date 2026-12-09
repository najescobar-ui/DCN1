package cl.duoc.pedidos360.pedidos.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración de Cognito para validar access tokens.
 *
 * @param issuerUri   issuer del user pool
 * @param clientIds   clientes permitidos (audience del access token)
 * @param defaultRole rol para usuarios sin grupo en Cognito
 */
@ConfigurationProperties("app.security.cognito")
public record CognitoProperties(String issuerUri, List<String> clientIds, String defaultRole) {
}

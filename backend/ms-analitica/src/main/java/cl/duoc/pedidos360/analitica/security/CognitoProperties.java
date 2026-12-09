package cl.duoc.pedidos360.analitica.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Datos de Cognito para validar los access tokens.
 * clientIds: app clients permitidos; defaultRole: rol de usuarios sin grupo.
 */
@ConfigurationProperties("app.security.cognito")
public record CognitoProperties(String issuerUri, List<String> clientIds, String defaultRole) {
}

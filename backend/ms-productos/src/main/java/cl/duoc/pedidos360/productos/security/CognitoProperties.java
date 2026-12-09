package cl.duoc.pedidos360.productos.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuración de Cognito: issuer del user pool, app clients permitidos y rol para usuarios sin grupo. */
@ConfigurationProperties("app.security.cognito")
public record CognitoProperties(String issuerUri, List<String> clientIds, String defaultRole) {
}

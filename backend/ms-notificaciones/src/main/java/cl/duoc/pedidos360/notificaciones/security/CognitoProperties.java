package cl.duoc.pedidos360.notificaciones.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Datos de Cognito para validar tokens: issuer, clientes permitidos y rol por defecto sin grupo. */
@ConfigurationProperties("app.security.cognito")
public record CognitoProperties(String issuerUri, List<String> clientIds, String defaultRole) {
}

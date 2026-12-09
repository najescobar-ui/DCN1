package cl.duoc.pedidos360.bff.dto;

import java.time.Instant;
import java.util.List;

/** Lo que el backend leyó del access token: claims, roles y scopes. */
public record UsuarioResponse(String sub, String username, String clientId, String issuer, List<String> roles,
        List<String> scopes, Instant emitidoEn, Instant expiraEn) {
}

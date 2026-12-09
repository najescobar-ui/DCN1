const env = import.meta.env

export const config = {
  /** URL base de API Gateway; vacía en local (proxy de Vite). */
  apiUrl: env.VITE_API_URL ?? '',
  /** Token público de Mapbox (pk.*), opcional; sin él se usa OpenStreetMap. */
  mapboxToken: env.VITE_MAPBOX_TOKEN ?? '',
  cognito: {
    /** Issuer del user pool; el discovery OIDC está en {authority}/.well-known/openid-configuration. */
    authority: env.VITE_COGNITO_AUTHORITY,
    /** Dominio del hosted UI, para registro y logout. */
    domain: env.VITE_COGNITO_DOMAIN,
    clientId: env.VITE_COGNITO_CLIENT_ID,
    scope: env.VITE_COGNITO_SCOPE,
  },
}

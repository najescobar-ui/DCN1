import { UserManager, WebStorageStateStore, type UserManagerSettings } from 'oidc-client-ts'
import { config } from '../config'

const { authority, domain, clientId, scope } = config.cognito

/** Authorization Code + PKCE (S256); oidc-client-ts valida state, nonce e ID token. */
const settings: UserManagerSettings = {
  authority,
  client_id: clientId,
  redirect_uri: `${window.location.origin}/callback`,
  post_logout_redirect_uri: window.location.origin,
  response_type: 'code',
  scope,
  // Renueva el access token con el refresh token antes de que expire.
  automaticSilentRenew: true,
  userStore: new WebStorageStateStore({ store: window.sessionStorage }),
}

export const userManager = new UserManager(settings)

/** Mismo cliente y flujo PKCE, pero hacia la página de registro del hosted UI. */
export const signupManager = new UserManager({
  ...settings,
  metadata: {
    issuer: authority,
    authorization_endpoint: `${domain}/signup`,
    token_endpoint: `${domain}/oauth2/token`,
    userinfo_endpoint: `${domain}/oauth2/userInfo`,
    jwks_uri: `${authority}/.well-known/jwks.json`,
  },
})

/** Valor aleatorio para el nonce OIDC (32 bytes en hex). */
export function nuevoNonce(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(32))
  return Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('')
}

/** Fuerza el envío del nonce para validarlo en el ID token (anti-replay). */
export const signinArgs = (returnTo?: string) => ({ state: { returnTo }, nonce: nuevoNonce() })

/** Activo durante el logout, para que las guardas no inicien otro login antes de ir a /logout. */
let signingOut = false
export const isSigningOut = () => signingOut

export async function signOut(): Promise<void> {
  signingOut = true
  await userManager.removeUser()
  window.location.assign(cognitoLogoutUrl())
}

/** Cognito no publica end_session_endpoint: se llama a /logout directo. */
export function cognitoLogoutUrl(): string {
  const params = new URLSearchParams({ client_id: clientId, logout_uri: window.location.origin })
  return `${domain}/logout?${params}`
}

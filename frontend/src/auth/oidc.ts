import { UserManager, WebStorageStateStore } from 'oidc-client-ts'

/**
 * Staff sign in with the salon's identity provider (Keycloak locally) using the authorization-code
 * flow with PKCE. Tokens are kept in sessionStorage, so closing the tab signs the person out.
 */
export function createUserManager() {
  const origin = window.location.origin
  return new UserManager({
    authority: import.meta.env.VITE_OIDC_AUTHORITY ?? 'http://localhost:8180/realms/salon',
    client_id: import.meta.env.VITE_OIDC_CLIENT_ID ?? 'salon-web',
    redirect_uri: `${origin}/`,
    post_logout_redirect_uri: `${origin}/`,
    scope: 'openid profile email',
    automaticSilentRenew: true,
    userStore: new WebStorageStateStore({ store: window.sessionStorage }),
  })
}

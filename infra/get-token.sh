#!/usr/bin/env bash
# Obtiene un access token con Authorization Code + PKCE en la hosted UI de Cognito.
# Uso: [SCOPE="openid ..."] ./get-token.sh <usuario> <clave>   -> imprime el token
source "$(dirname "$0")/lib.sh" >/dev/null
USERNAME=${1:?username}; PASSWORD=${2:?password}
REDIRECT="http://localhost:4200/callback"
SCOPE=${SCOPE:-"openid email profile pedidos360/productos.read pedidos360/productos.write pedidos360/pedidos.read pedidos360/pedidos.write"}

b64url() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }
VERIFIER=$(openssl rand 32 | b64url)
CHALLENGE=$(printf '%s' "$VERIFIER" | openssl dgst -sha256 -binary | b64url)
STATE=$(openssl rand -hex 16)
JAR=$(mktemp)
trap 'rm -f "$JAR"' EXIT

QUERY=$(python3 -c 'import sys,urllib.parse as u;print(u.urlencode(dict(response_type="code",client_id=sys.argv[1],redirect_uri=sys.argv[2],scope=sys.argv[3],state=sys.argv[4],code_challenge=sys.argv[5],code_challenge_method="S256")))' \
  "$COGNITO_CLIENT_ID" "$REDIRECT" "$SCOPE" "$STATE" "$CHALLENGE")

# 1) authorize -> página de login (deja la cookie XSRF)
curl -s -c "$JAR" -b "$JAR" -L -o /dev/null "$COGNITO_DOMAIN/oauth2/authorize?$QUERY"
CSRF=$(awk '$6=="XSRF-TOKEN"{print $7}' "$JAR")

# 2) envía credenciales -> 302 a redirect_uri?code=...&state=...
LOCATION=$(curl -s -c "$JAR" -b "$JAR" -o /dev/null -w '%{redirect_url}' \
  --data-urlencode "_csrf=$CSRF" --data-urlencode "username=$USERNAME" --data-urlencode "password=$PASSWORD" \
  "$COGNITO_DOMAIN/login?$QUERY")
CODE=$(python3 -c 'import sys,urllib.parse as u;q=u.parse_qs(u.urlparse(sys.argv[1]).query);assert q.get("state",[""])[0]==sys.argv[2],"state mismatch";print(q["code"][0])' "$LOCATION" "$STATE") \
  || { echo "Login fallido (redirect: $LOCATION)" >&2; exit 1; }

# 3) canjea code + code_verifier por tokens
curl -s "$COGNITO_DOMAIN/oauth2/token" \
  --data-urlencode grant_type=authorization_code --data-urlencode "client_id=$COGNITO_CLIENT_ID" \
  --data-urlencode "code=$CODE" --data-urlencode "redirect_uri=$REDIRECT" --data-urlencode "code_verifier=$VERIFIER" \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["access_token"])'

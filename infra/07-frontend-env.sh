#!/usr/bin/env bash
# Genera los .env del frontend con Cognito y API Gateway desde state.env.
# Correr después de 02 y 04, o si cambia el user pool o la API.
source "$(dirname "$0")/lib.sh"
FRONT="$INFRA_DIR/../frontend"
SCOPE="openid email profile pedidos360/productos.read pedidos360/productos.write pedidos360/pedidos.read pedidos360/pedidos.write pedidos360/mensajeria.admin pedidos360/streaming.admin"

escribir() {  # archivo comentario
  cat > "$FRONT/$1" <<ENV
# $2
VITE_API_URL=$API_URL
VITE_COGNITO_AUTHORITY=$COGNITO_ISSUER_URI
VITE_COGNITO_DOMAIN=$COGNITO_DOMAIN
VITE_COGNITO_CLIENT_ID=$COGNITO_CLIENT_ID
VITE_COGNITO_SCOPE=$SCOPE
ENV
  echo "  $1"
}

log "Variables del frontend"
escribir .env.production "Configuración pública del cliente (sin secretos). Build de producción."
escribir .env.development "Configuración pública del cliente (sin secretos). Desarrollo local contra la API de AWS."
echo "El token de Mapbox (opcional) va aparte en frontend/.env.production.local y .env.development.local: VITE_MAPBOX_TOKEN=pk...."

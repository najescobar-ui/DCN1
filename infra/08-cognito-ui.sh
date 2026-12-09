#!/usr/bin/env bash
# Aplica colores y logo de Pedidos360 a la hosted UI de Cognito.
source "$(dirname "$0")/lib.sh"
log "Hosted UI customization"
aws cognito-idp set-ui-customization --user-pool-id "$USER_POOL_ID" --client-id "$COGNITO_CLIENT_ID" \
  --css "$(tr '\n' ' ' < "$INFRA_DIR/cognito-ui/hosted-ui.css")" \
  --image-file "fileb://$INFRA_DIR/cognito-ui/logo.png" --query 'UICustomization.LastModifiedDate' --output text

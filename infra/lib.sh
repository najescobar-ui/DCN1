#!/usr/bin/env bash
# Helpers comunes: perfil AWS y state.env con los ids de los recursos creados.
set -euo pipefail

# Perfil AWS del lab por defecto; AWS_ENV_FILE permite usar otra cuenta.
AWS_ENV_FILE=${AWS_ENV_FILE:-$HOME/.aws/dce1-env.sh}
if [ -f "$AWS_ENV_FILE" ]; then
  # shellcheck disable=SC1090
  source "$AWS_ENV_FILE"
fi
export AWS_REGION=${AWS_REGION:-us-east-1}
INFRA_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
STATE_FILE="$INFRA_DIR/state.env"   # ignorado por git: ids y clave de la BD
PROJECT=pedidos360
touch "$STATE_FILE"
# shellcheck disable=SC1090
source "$STATE_FILE"

save() {  # save CLAVE VALOR
  grep -v "^$1=" "$STATE_FILE" > "$STATE_FILE.tmp" || true
  printf '%s=%q\n' "$1" "$2" >> "$STATE_FILE.tmp"
  mv "$STATE_FILE.tmp" "$STATE_FILE"
  export "$1=$2"
}

log() { printf '\n== %s\n' "$*"; }

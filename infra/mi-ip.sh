#!/usr/bin/env bash
# Autoriza la IP pública actual en los tres security groups:
#   backend     (EC2_SG_ID)   -> 22 (SSH para desplegar)
#   mensajería  (MQ_SG_ID)    -> 22 y 15672-15673 (consola RabbitMQ)
#   streaming   (KAFKA_SG_ID) -> 22 y 8090 (Kafka UI)
# Idempotente; usar al cambiar de red. --limpiar revoca las /32 anteriores.
source "$(dirname "$0")/lib.sh"

LIMPIAR=0
[ "${1:-}" = "--limpiar" ] && LIMPIAR=1

MI_IP=$(curl -s -m 10 https://checkip.amazonaws.com | tr -d '[:space:]')
[[ $MI_IP =~ ^[0-9]+(\.[0-9]+){3}$ ]] || { echo "No se pudo obtener la IP pública" >&2; exit 1; }
log "Tu IP pública: $MI_IP"

# grupo|desde|hasta|descripción
REGLAS=(
  "${EC2_SG_ID:-}|22|22|SSH backend"
  "${MQ_SG_ID:-}|22|22|SSH mensajería"
  "${MQ_SG_ID:-}|15672|15673|Consola RabbitMQ"
  "${KAFKA_SG_ID:-}|22|22|SSH streaming"
  "${KAFKA_SG_ID:-}|8090|8090|Kafka UI"
)

for r in "${REGLAS[@]}"; do
  IFS='|' read -r sg desde hasta desc <<< "$r"
  if [ -z "$sg" ]; then
    echo "  ! $desc: el security group no está en state.env (¿falta correr su script?)"
    continue
  fi
  permiso="IpProtocol=tcp,FromPort=$desde,ToPort=$hasta,IpRanges=[{CidrIp=$MI_IP/32,Description=mi-ip}]"
  if aws ec2 authorize-security-group-ingress --group-id "$sg" --ip-permissions "$permiso" >/dev/null 2>&1; then
    echo "  + $desc ($desde-$hasta) desde $MI_IP"
  else
    echo "  = $desc ($desde-$hasta) ya permitía $MI_IP"
  fi

  if [ "$LIMPIAR" = 1 ]; then
    # Solo /32 distintos de la IP actual; no toca 0.0.0.0/0 ni reglas entre SG.
    viejas=$(aws ec2 describe-security-groups --group-ids "$sg" \
      --query "SecurityGroups[0].IpPermissions[?FromPort==\`$desde\` && ToPort==\`$hasta\`].IpRanges[].CidrIp" \
      --output text | tr '\t' '\n' | grep '/32$' | grep -v "^$MI_IP/32$" || true)
    for cidr in $viejas; do
      aws ec2 revoke-security-group-ingress --group-id "$sg" --protocol tcp --port "$desde-$hasta" --cidr "$cidr" >/dev/null \
        && echo "    - revocada $cidr"
    done
  fi
done

log "Listo. Consolas:"
[ -n "${MQ_IP:-}" ] && echo "  RabbitMQ: http://$MQ_IP:15672"
[ -n "${KAFKA_IP:-}" ] && echo "  Kafka UI: http://$KAFKA_IP:8090"

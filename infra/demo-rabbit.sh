#!/usr/bin/env bash
# Demo de la mensajería para la grabación de EP4. Cada prueba cubre un punto de la pauta.
#
# Uso: ./demo-rabbit.sh <prueba> [cantidad] [ruta]
#
#   cluster              docker compose ps + clúster de 2 nodos (SSH a la EC2 de mensajería)
#   topologia            exchanges direct/topic, colas con su DLQ y bindings (vía API Gateway)
#   ok        [N] [ruta] publica N eventos válidos           -> ACK
#   invalido  [N] [ruta] publica N mensajes con JSON roto     -> NACK directo a la DLQ (sin reintento)
#   reintento [N] [ruta] publica N eventos con fallo simulado -> NACK con reencolado x3 -> DLQ
#   admin                CRUD con la API admin: crea exchange, cola con DLQ y binding; luego los borra
#   validacion           la API admin rechaza nombres vacíos/ inválidos (400) y peticiones sin JWT (401)
#   contadores           totales acumulados por cola (publish, deliver, ack, redelivered): no vuelven a 0
#   todo      [N]        todas las anteriores en orden
#
#   ruta: notificaciones  pedidos.eventos  (topic)  pedido.creado       -> notificaciones + auditoría
#         comprobantes    pedidos.comandos (direct) comprobante.generar -> comprobantes
#         auditoria       pedidos.eventos  (topic)  inventario.ajuste   -> solo auditoría (patrón #)
#   N por defecto: 20 (se publican en paralelo para que el pico se vea en la consola de RabbitMQ). Ruta por defecto: notificaciones.
source "$(dirname "$0")/lib.sh" >/dev/null
DIR="$(dirname "$0")"
PRUEBA=${1:-}
N=${2:-20}
RUTA=${3:-notificaciones}
SSH=(ssh -i "$KEY_FILE" -o StrictHostKeyChecking=accept-new -o LogLevel=ERROR -o ConnectTimeout=8 "ec2-user@$MQ_IP")
RABBIT=pedidos360-mq-rabbit1-1

# Colores solo si la salida es una terminal
if [ -t 1 ]; then V=$'\e[32m'; R=$'\e[31m'; A=$'\e[33m'; C=$'\e[36m'; N0=$'\e[0m'; else V= R= A= C= N0=; fi
titulo() { printf '\n%s━━ %s%s\n' "$C" "$*" "$N0"; }
nota()   { printf '%s   %s%s\n' "$A" "$*" "$N0"; }

uso() { sed -n '2,20p' "$0" | sed 's/^# \{0,1\}//'; exit 1; }

token() {
  [ -n "${TOKEN:-}" ] && return
  TOKEN=$(SCOPE="openid pedidos360/mensajeria.admin pedidos360/pedidos.read" "$DIR/get-token.sh" admin "$ADMIN_PASSWORD")
  export TOKEN
}

api() {  # método ruta [body] -> imprime "HTTP <código>  <body>"
  local args=(-s -w '\n%{http_code}' -X "$1" "$API_URL$2" -H "Authorization: Bearer $TOKEN")
  [ -n "${3:-}" ] && args+=(-H 'Content-Type: application/json' -d "$3")
  local salida; salida=$(curl "${args[@]}")
  local code; code=$(tail -n1 <<<"$salida")
  local color=$V; [ "${code:0:1}" != 2 ] && color=$R
  printf '%sHTTP %s%s  %s\n' "$color" "$code" "$N0" "$(sed '$d' <<<"$salida" | head -c 220)"
}

ruta() {  # define EXCHANGE, RK y TIPO según la ruta
  case "$RUTA" in
    notificaciones) EXCHANGE=pedidos.eventos;  RK=pedido.creado;       TIPO=PEDIDO_CREADO ;;
    comprobantes)   EXCHANGE=pedidos.comandos; RK=comprobante.generar; TIPO=PAGO_APROBADO ;;
    auditoria)      EXCHANGE=pedidos.eventos;  RK=inventario.ajuste;   TIPO=ESTADO_CAMBIADO ;;
    *) echo "ruta desconocida: $RUTA (notificaciones | comprobantes | auditoria)"; exit 1 ;;
  esac
}

publicar() {  # modo(valido|invalido) headers_json -> publica N en paralelo y cuenta códigos HTTP
  python3 - "$1" "$2" "$N" "$EXCHANGE" "$RK" "$TIPO" "$API_URL" "$TOKEN" <<'PY'
import json, sys, uuid, random, datetime, urllib.request, urllib.error
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
modo, hdr, n, exchange, rk, tipo, api, token = sys.argv[1:9]
headers = json.loads(hdr)

def cuerpo(i):
    if modo == "invalido":
        return f"esto no es un evento {i}"
    return json.dumps({"eventoId": str(uuid.uuid4()), "tipo": tipo, "pedidoId": 90000 + random.randint(0, 9999),
        "clienteId": "demo", "clienteUsername": "cliente1", "estado": "PENDIENTE", "estadoPago": "APROBADO",
        "metodoPago": "WEBPAY", "total": 15990 + i,
        "ocurridoEn": datetime.datetime.now(datetime.timezone.utc).isoformat()})

def enviar(i):
    data = json.dumps({"exchange": exchange, "routingKey": rk, "cuerpo": cuerpo(i), "headers": headers}).encode()
    req = urllib.request.Request(f"{api}/api/mensajeria/messages", data=data, method="POST",
        headers={"Authorization": f"Bearer {token}", "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status
    except urllib.error.HTTPError as e:
        return e.code
    except Exception:
        return "error"

with ThreadPoolExecutor(max_workers=8) as pool:
    codigos = Counter(pool.map(enviar, range(1, int(n) + 1)))
for code, cant in sorted(codigos.items(), key=str):
    print(f"   publicados: {cant} x HTTP {code}")
PY
}

colas() {  # tabla de colas del sistema con contadores
  curl -s "$API_URL/api/mensajeria/queues" -H "Authorization: Bearer $TOKEN" | python3 -c '
import sys, json
qs = [q for q in json.load(sys.stdin) if not q["nombre"].startswith("amq.")]
fmt = "   %-30s %-8s %8s %12s  %s"
print(fmt % ("cola", "tipo", "mensajes", "consumidores", "dlx"))
for q in sorted(qs, key=lambda q: q["nombre"]):
    a = q.get("argumentos") or {}
    print(fmt % (q["nombre"], q["tipo"], q["mensajes"], q["consumidores"], a.get("x-dead-letter-exchange", "")))'
}

fallidos() {  # mensajes pendientes por DLQ
  curl -s "$API_URL/api/mensajes-fallidos" -H "Authorization: Bearer $TOKEN" | python3 -c '
import sys, json
from collections import Counter
c = Counter(f["dlq"] for f in json.load(sys.stdin) if not f.get("reprocesadoEn"))
print("   registrados en DLQ (tabla mensaje_fallido): " + (", ".join(f"{k}={v}" for k, v in sorted(c.items())) or "ninguno"))'
}

logs() {  # segundos -> líneas ACK/NACK/DLQ de ms-notificaciones
  nota "Logs de ms-notificaciones (ConfirmadorMensajes / RegistradorDlq):"
  local lineas
  if ! lineas=$("${SSH[@]}" "cd /opt/pedidos360-mq && docker compose logs --no-log-prefix --since ${1}s ms-notificaciones" 2>/dev/null \
      | grep -E 'ACK|NACK|dlq\]' | sed -E 's/^.*(\[[a-z-]+\] )/\1/'); then
    nota "(sin SSH: corre ./10-rabbitmq-ec2.sh para autorizar tu IP)"; return
  fi
  # Resumen por consumidor y decisión, más una muestra
  python3 -c '
import sys, re
from collections import Counter
c = Counter()
for l in sys.stdin.read().splitlines():
    m = re.match(r"\[([a-z-]+)\] (.*)", l)
    if not m: continue
    q, t = m.groups()
    if t.startswith("Mensaje no entregado"): d = "registrado desde la DLQ"
    elif t.startswith("ACK"): d = "ACK"
    elif "reencolado" in t: d = "NACK con reencolado (reintento)"
    elif t.startswith("NACK a DLQ (agot"): d = "NACK a DLQ (agotó intentos)"
    elif t.startswith("NACK a DLQ"): d = "NACK a DLQ (mensaje inválido)"
    else: d = t[:40]
    c[(q, d)] += 1
for (q, d), n in sorted(c.items()):
    print(f"   {n:>4} x [{q}] {d}")' <<<"$lineas"
  nota "últimas líneas:"
  tail -n 6 <<<"$lineas" | cut -c1-150 | sed 's/^/   /'
}

contadores() {  # contadores acumulados por cola (no vuelven a 0)
  "${SSH[@]}" "curl -s -u '$MQ_USER:$MQ_PASSWORD' 'http://localhost:15672/api/queues/%2F?columns=name,messages,message_stats'" | python3 -c '
import sys, json
fmt = "   %-28s %8s %8s %8s %11s %7s"
print(fmt % ("cola", "publish", "deliver", "ack", "redelivered", "en cola"))
for q in sorted(json.load(sys.stdin), key=lambda q: q["name"]):
    s = q.get("message_stats", {})
    print(fmt % (q["name"], s.get("publish", "-"), s.get("deliver", "-"), s.get("ack", "-"), s.get("redeliver", "-"), q.get("messages", 0)))'
  nota "publish = llegó a la cola, ack = procesado OK; en las colas principales: publish = ack + lo que se fue a su DLQ"
}

envio() {  # etiqueta headers_json modo_body
  ruta; token
  titulo "$1: $N mensajes  ->  $EXCHANGE ($RK)"
  local desde; desde=$(date +%s)
  publicar "$3" "$2"
  local espera=6; [ "$2" != null ] && espera=15
  nota "esperando ${espera}s a que los consumidores procesen..."
  sleep "$espera"
  logs $(( $(date +%s) - desde + 2 ))
  fallidos
}

case "$PRUEBA" in
cluster)
  titulo "docker compose en la EC2 de mensajería ($MQ_IP)"
  "${SSH[@]}" 'cd /opt/pedidos360-mq && docker compose ps --format "table {{.Service}}\t{{.Image}}\t{{.Status}}\t{{.Ports}}"'
  titulo "Clúster RabbitMQ"
  "${SSH[@]}" "docker exec $RABBIT rabbitmqctl cluster_status" | grep -E '^Cluster name|^rabbit@|^Running Nodes' | uniq
  ;;
topologia)
  token
  titulo "Clúster según la API admin"
  api GET /api/mensajeria/cluster
  titulo "Exchanges del sistema"
  curl -s "$API_URL/api/mensajeria/exchanges" -H "Authorization: Bearer $TOKEN" | python3 -c '
import sys, json
for e in json.load(sys.stdin):
    if e["nombre"].startswith("pedidos."): print("   %-20s %-8s durable=%s" % (e["nombre"], e["tipo"], e["durable"]))'
  titulo "Colas (3 de trabajo + 3 DLQ)"
  colas
  titulo "Bindings"
  curl -s "$API_URL/api/mensajeria/bindings" -H "Authorization: Bearer $TOKEN" | python3 -c '
import sys, json
for b in json.load(sys.stdin):
    if b["exchange"]: print("   %-18s --%s--> %s" % (b["exchange"], (" " + b["routingKey"] + " ").ljust(28, "-"), b["destino"]))'
  ;;
ok)        envio "Eventos válidos (esperado: ACK)" null valido ;;
invalido)  envio "JSON inválido (esperado: NACK sin reintento -> DLQ)" null invalido ;;
reintento) envio "Fallo recuperable simulado (esperado: 3 intentos -> DLQ)" '{"x-simular-fallo":"demo"}' valido ;;
admin)
  token
  titulo "API admin: crear y eliminar topología (RabbitAdminService)"
  echo "   POST   /exchanges          $(api POST /api/mensajeria/exchanges '{"nombre":"demo.directo","tipo":"DIRECT"}')"
  echo "   POST   /queues             $(api POST /api/mensajeria/queues '{"nombre":"demo.cola","tipo":"QUORUM","conDlq":true}')"
  echo "   POST   /bindings           $(api POST /api/mensajeria/bindings '{"exchange":"demo.directo","cola":"demo.cola","routingKey":"demo"}')"
  echo "   POST   /messages           $(api POST /api/mensajeria/messages '{"exchange":"demo.directo","routingKey":"demo","cuerpo":"{\"hola\":1}"}')"
  sleep 5
  echo "   GET    /queues/demo.cola   $(api GET /api/mensajeria/queues/demo.cola)"
  nota "eliminar una cola del sistema está prohibido:"
  echo "   DELETE /queues/notificaciones.pedidos  $(api DELETE /api/mensajeria/queues/notificaciones.pedidos)"
  nota "limpieza:"
  echo "   DELETE /bindings           $(api DELETE /api/mensajeria/bindings '{"exchange":"demo.directo","cola":"demo.cola","routingKey":"demo"}')"
  echo "   DELETE /queues/demo.cola   $(api DELETE '/api/mensajeria/queues/demo.cola?soloSiVacia=false')"
  echo "   DELETE /queues/demo.cola.dlq $(api DELETE /api/mensajeria/queues/demo.cola.dlq)"
  echo "   DELETE /exchanges/demo.directo $(api DELETE /api/mensajeria/exchanges/demo.directo)"
  ;;
contadores)
  titulo "Contadores acumulados por cola (API de management de RabbitMQ)"
  contadores
  ;;
validacion)
  token
  titulo "Validación de entrada en la API admin (esperado: 400 o 409 con mensaje claro)"
  echo "   nombre vacío          $(api POST /api/mensajeria/queues '{"nombre":"","tipo":"QUORUM"}')"
  echo "   nombre con espacios   $(api POST /api/mensajeria/queues '{"nombre":"mi cola!","tipo":"QUORUM"}')"
  echo "   sin tipo              $(api POST /api/mensajeria/queues '{"nombre":"demo.x"}')"
  echo "   ttl de 5 ms           $(api POST /api/mensajeria/queues '{"nombre":"demo.x","tipo":"QUORUM","ttlMs":5}')"
  echo "   prefijo reservado amq $(api POST /api/mensajeria/exchanges '{"nombre":"amq.mio","tipo":"TOPIC"}')"
  titulo "JWT (esperado: 401 sin token o con token alterado)"
  printf '   sin token             HTTP %s\n' "$(curl -s -o /dev/null -w '%{http_code}' "$API_URL/api/mensajeria/queues")"
  printf '   token alterado        HTTP %s\n' "$(curl -s -o /dev/null -w '%{http_code}' "$API_URL/api/mensajeria/queues" -H "Authorization: Bearer ${TOKEN%?????}xxxxx")"
  ;;
todo)
  "$0" cluster
  "$0" topologia
  "$0" ok "$N" notificaciones
  "$0" ok "$N" comprobantes
  "$0" invalido "$N" notificaciones
  "$0" reintento 5 comprobantes
  "$0" contadores
  "$0" admin
  "$0" validacion
  ;;
*) uso ;;
esac

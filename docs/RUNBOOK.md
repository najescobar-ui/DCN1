# Runbook · Pedidos360

Cómo operar y desplegar Pedidos360 en AWS con los scripts de `infra/`, y qué cambiar para montarlo en otro Learner Lab u otra cuenta.

Todos los scripts se ejecutan **a mano, desde la raíz del repositorio o desde `infra/`**. No hay despliegue automático: se publica solo cuando alguien corre el script.

---

## 1. Requisitos en tu computador

| Herramienta | Versión | Para qué |
|---|---|---|
| AWS CLI | v2 | Todos los scripts |
| JDK | 21 o superior | Compilar el backend (`05`) |
| Node.js y npm | 22 o superior | Compilar el frontend (`06`) |
| bash, curl, zip, ssh, scp, openssl, python3 | las del sistema | Scripts, llaves y pruebas |

Si `java -version` no muestra 21 o superior, indica dónde está el JDK antes de desplegar el backend:

```bash
export JAVA_HOME=/ruta/al/jdk-21      # en macOS con Homebrew: /opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home
```

---

## 2. Credenciales del Learner Lab

Los scripts usan un **perfil propio** (`dce1`) en archivos separados, para no tocar `~/.aws/config` ni `~/.aws/credentials`.

**Una sola vez**, crea estos tres archivos:

`~/.aws/config_aws_dce1`
```ini
[profile dce1]
region = us-east-1
output = json
```

`~/.aws/dce1-env.sh`
```bash
export AWS_CONFIG_FILE="$HOME/.aws/config_aws_dce1"
export AWS_SHARED_CREDENTIALS_FILE="$HOME/.aws/credentials_aws_dce1"
export AWS_PROFILE=dce1
export AWS_REGION=us-east-1
```

`~/.aws/credentials_aws_dce1`: se llena en cada sesión (siguiente paso).

**En cada sesión del lab** (las credenciales duran unas 4 horas):

1. AWS Academy → Learner Lab → **Start Lab**. Espera a que el círculo junto a "AWS" esté verde.
2. **AWS Details → Show** (AWS CLI). Copia el bloque.
3. Pégalo en `~/.aws/credentials_aws_dce1` y cambia la primera línea `[default]` por **`[dce1]`**.
4. Comprueba:
   ```bash
   source ~/.aws/dce1-env.sh && aws sts get-caller-identity
   ```

> Si un comando responde `explicit deny ... voc-cancel-cred`, la sesión del lab venció: repite los pasos 1 a 3.

---

## 3. El estado: `infra/state.env`

Cada script guarda lo que crea (IDs, URLs, claves) en `infra/state.env`, y los siguientes scripts lo leen. **No se sube a git** porque incluye la clave de la base de datos y las de los usuarios de prueba.

| Clave | Qué es | La crea |
|---|---|---|
| `VPC_ID`, `EC2_SG_ID`, `RDS_SG_ID` | Red y security groups | `01` |
| `DB_USER`, `DB_PASSWORD`, `RDS_HOST` | Base de datos | `01` y `05` |
| `AMPLIFY_APP_ID`, `FRONTEND_URL` | Hosting del frontend | `02` |
| `USER_POOL_ID`, `COGNITO_CLIENT_ID`, `COGNITO_DOMAIN`, `COGNITO_ISSUER_URI` | Cognito | `02` |
| `ADMIN_PASSWORD`, `CLIENTE_PASSWORD` | Claves de los usuarios de prueba | `02` |
| `KEY_FILE`, `EC2_INSTANCE_ID`, `EC2_EIP_ALLOC`, `EC2_IP` | EC2, su llave SSH y su IP elástica | `03` |
| `API_ID`, `API_URL`, `AUTHORIZER_ID`, `INTEG_*` | API Gateway | `04` |
| `POST_CONFIRMATION_LAMBDA` | Lambda del registro | `09` |

Los scripts son **idempotentes**: si la clave ya existe, no vuelven a crear el recurso, solo lo actualizan. Por eso se pueden correr de nuevo sin miedo.

> **Respáldalo.** Si pierdes `state.env`, los scripts creen que no hay nada y duplican recursos. Guárdalo fuera del repositorio (por ejemplo, en un gestor de contraseñas).

---

## 4. Operación diaria

### 4.1 Encender todo después de iniciar el lab

Al terminar cada sesión, el lab apaga la EC2 y RDS. Cognito, API Gateway y Amplify siguen funcionando, pero la API responde 503 hasta que se encienda el backend.

```bash
infra/encender.sh
```

Enciende RDS y las dos EC2 (backend y mensajería) si están apagadas y espera a que los cinco servicios respondan `UP`. Los de la EC2 backend arrancan con systemd y los de mensajería con Docker (`restart: unless-stopped`); las IPs elásticas no cambian. Como solo el BFF (8080) está expuesto, la salud de cada servicio se revisa por SSH dentro de cada EC2: si cambiaste de red, corre antes `infra/mi-ip.sh`.

### 4.2 Verificar que todo funciona

```bash
infra/smoke-test.sh
```

Debe terminar con **`Resultado: 55 OK, 0 con diferencias`** (29 de la API, 11 de mensajería y 15 de streaming). Obtiene tokens reales con el flujo PKCE y prueba cada ruta con y sin token. También cierra cualquier pedido en curso de `cliente1` que haya quedado de antes.

### 4.3 Si cambiaste de red (casa, Duoc, celular)

Las tres EC2 solo aceptan SSH, la consola de RabbitMQ (15672) y Kafka UI (8090) desde las IPs autorizadas. Si un despliegue se queda pegado en SSH, dice "Operation timed out" o las consolas no cargan:

```bash
infra/mi-ip.sh             # agrega tu IP actual en los tres security groups
infra/mi-ip.sh --limpiar   # además revoca las IPs anteriores en esos puertos
```

### 4.4 Mensajería (RabbitMQ)

Corre en la EC2 `pedidos360-mensajeria` (`MQ_IP` en `state.env`), dentro de `/opt/pedidos360-mq` con docker compose: `rabbit1`, `rabbit2`, `ms-notificaciones` y `ms-mensajeria-admin`.

```bash
ssh -i ~/.ssh/pedidos360-dce1.pem ec2-user@<MQ_IP>   # MQ_IP está en infra/state.env
cd /opt/pedidos360-mq
docker compose ps                                                  # los 4 contenedores
docker exec pedidos360-mq-rabbit1-1 rabbitmqctl cluster_status     # Running Nodes: rabbit1 y rabbit2
docker exec pedidos360-mq-rabbit1-1 rabbitmqctl list_queues name type messages consumers
docker compose logs -f ms-notificaciones | grep -E "ACK|NACK"      # decisiones de los consumidores
```

Consola web de RabbitMQ: `http://<MQ_IP>:15672` (nodo 1) y `:15673` (nodo 2), usuario `MQ_USER` y clave `MQ_PASSWORD` de `state.env`. Solo se abre desde la IP que corrió `10-rabbitmq-ec2.sh`; si cambiaste de red vuelve a correrlo (no recrea nada, solo agrega la regla).

Para mostrar los reintentos y la DLQ, en el sitio: **Admin → Mensajería → Probar las rutas** (evento válido, mensaje inválido, fallo transitorio). Cada DLQ tiene un listener en ms-notificaciones que registra el mensaje en el log (`[comprobantes-dlq] Mensaje no entregado registrado ...`) y en la tabla **Mensajes no entregados**, donde está el botón **Reprocesar**. Los contadores de la API de management se actualizan cada 5 segundos.

```bash
docker compose logs -f ms-notificaciones | grep -E "ACK|NACK|-dlq"   # consumidores y listeners de DLQ
```

**Retención y limpieza.** Las colas principales tienen TTL de 24 h y largo máximo de 10.000 mensajes (lo que vence o desborda pasa a su DLQ); las DLQ, 7 días y 1.000 (lo que vence se elimina). Se configuran en `mensajeria.retencion` de `backend/ms-notificaciones/src/main/resources/application.yml`. Para ver los argumentos aplicados:

```bash
docker exec pedidos360-mq-rabbit1-1 rabbitmqctl list_queues name arguments
```

Demostración de la expiración con el administrador (o desde **Admin → Mensajería → Nueva cola** con TTL 5000 y DLQ): crear `demo.ttl` con `{"nombre":"demo.ttl","tipo":"QUORUM","conDlq":true,"ttlMs":5000}`, enlazarla a `pedidos.comandos` con la routing key `demo.ttl`, publicar un mensaje con esa routing key y esperar 5 segundos: pasa de `demo.ttl` a `demo.ttl.dlq`. Al terminar, eliminar el binding y las dos colas.

### 4.5 Streaming (Kafka)

Corre en la EC2 `pedidos360-streaming` (`KAFKA_IP` en `state.env`), dentro de `/opt/pedidos360-kafka`: `zookeeper1..3`, `kafka1..3`, `kafka-ui`, `ms-analitica` y `ms-streaming-admin`. Al encender la instancia todo arranca solo, en orden: los brokers esperan a los tres Zookeeper y los microservicios a los tres brokers (un par de minutos).

```bash
ssh -i ~/.ssh/pedidos360-dce1.pem ec2-user@<KAFKA_IP>   # KAFKA_IP está en infra/state.env
cd /opt/pedidos360-kafka
docker compose ps                                                        # los 9 contenedores
docker exec pedidos360-kafka-kafka1-1 kafka-topics --bootstrap-server kafka1:29092 --describe --topic pedidos.actividad
docker exec pedidos360-kafka-kafka1-1 kafka-consumer-groups --bootstrap-server kafka1:29092 --describe --group analitica-ventas
docker compose logs -f ms-analitica | grep -E "\[analitica\]|\[seguimiento\]|Intento|DLT"   # consumidores, reintentos y DLT
```

Kafka UI: `http://<KAFKA_IP>:8090`, usuario `KAFKA_UI_USER` y clave `KAFKA_UI_PASSWORD` de `state.env`. Solo se abre desde la IP que corrió `12-kafka-ec2.sh`; si cambiaste de red vuelve a correrlo (no recrea nada, solo agrega las reglas).

Demo completa de la guía (misma key, grupos independientes, lag, rebalance, caída de un broker, retención):

```bash
infra/demo-kafka.sh            # todos los pasos
PAUSA=1 infra/demo-kafka.sh    # espera Enter entre pasos (para presentar)
infra/demo-kafka.sh 5 7        # solo el consumidor detenido y la caída de un broker
```

El paso 7 detiene `kafka2` y lo vuelve a encender; termina cuando la réplica vuelve al ISR. Desde el sitio, **Admin → Streaming** tiene los mismos controles: eventos de prueba, consumidores de 0 a 3 por grupo y reset de offsets.

### 4.6 Pruebas de carga

`infra/carga-colas.sh` tiene tres modos. Ninguno toca los datos de los pedidos.

```bash
infra/carga-colas.sh perftest 60 500   # PerfTest: 60 s, 2 productores x 500 msg/s, 2 consumidores
infra/carga-colas.sh api 200 10        # 200 mensajes por API Gateway, 10 en paralelo
infra/carga-colas.sh dlq 20            # 20 mensajes inválidos a las DLQ reales (para la demo)
```

- **`perftest`** corre la imagen `pivotalrabbitmq/perf-test` en la EC2 de mensajería, dentro de la red de docker compose, conectada a los dos nodos. Usa su propia cola quorum y su propio exchange (`carga.perftest`) y los borra al terminar. Mientras corre, la consola de RabbitMQ (Overview) muestra la tasa en vivo. Resultado de referencia: ~600 msg/s confirmados, 0 rechazados, latencia mediana ~6 ms.
- **`api`** recorre el camino completo con un token real de `admin`: crea con la API el exchange `carga.directo`, la cola `carga.api` con su DLQ y el binding, publica los mensajes, muestra cuántos llegaron y elimina todo.
- **`dlq`** publica mensajes inválidos en `pedidos.eventos`; los consumidores de notificaciones y auditoría los mandan a sus DLQ y los listeners de DLQ los registran. Quedan en **Admin → Mensajería → Mensajes no entregados**.

Si una corrida se corta a la mitad, puede quedar la topología de prueba (`carga.*`). Se borra desde **Admin → Mensajería** o volviendo a correr el modo, que la recrea y la elimina al final.

### 4.7 Colección de Postman

`tools/postman/Pedidos360-Mensajeria.postman_collection.json` (Postman → Import).

1. En la colección, pestaña **Authorization** → **Get New Access Token**. Abre el login de Cognito (Authorization Code + PKCE); entrar como `admin` → **Use Token**. Las variables `baseUrl`, `cognitoDomain` y `clientId` ya tienen los valores del lab actual.
2. Correr las carpetas en orden: **1 Clúster**, **2 Crear topología de prueba**, **3 Validación** (deben dar 400, 401 y 409), **4 Carga**, **5 Verificar**, **6 Limpieza**.
3. La carpeta **4 Carga** se corre con el **Collection Runner** (por ejemplo 200 iteraciones). **5 Verificar** espera 10 s antes de leer la cola porque los contadores de RabbitMQ van atrasados.

Desde la terminal, con Newman (necesita un token en la colección, porque el login PKCE es interactivo):

```bash
npx newman run tools/postman/Pedidos360-Mensajeria.postman_collection.json
```

---

## 5. Publicar cambios

Flujo: rama `feature/*` → PR a `dev` → PR a `main` → tag → desplegar **desde `main`**.

```bash
git checkout main && git pull
```

### 5.1 Backend (EC2)

```bash
infra/05-deploy-backend.sh
```

Compila los tres servicios con Maven, copia los `.jar` a `/opt/pedidos360/` en la EC2, reescribe `/opt/pedidos360/pedidos360.env` con las variables (Cognito, base de datos, Webpay) y reinicia los servicios. Termina mostrando el estado `UP` de cada uno. Tarda unos 3 minutos.

### 5.2 Mensajería (EC2 de RabbitMQ)

```bash
infra/11-deploy-mensajeria.sh
```

Compila `ms-notificaciones` y `ms-mensajeria-admin`, copia el compose, escribe `/opt/pedidos360-mq/.env` y la cookie de Erlang (fuera de git) y ejecuta `docker compose up -d --build`. Termina mostrando los nodos del clúster y el estado de los contenedores.

Si cambiaron los argumentos de las colas (TTL, largo máximo, DLX), RabbitMQ no deja redeclararlas: hay que borrarlas para que ms-notificaciones las cree de nuevo. Se pierden los mensajes que tengan.

```bash
RECREAR_COLAS=1 infra/11-deploy-mensajeria.sh
```

### 5.3 Streaming (EC2 de Kafka)

```bash
infra/13-deploy-streaming.sh
```

Compila `ms-analitica` y `ms-streaming-admin`, copia el compose, escribe `/opt/pedidos360-kafka/.env` (IP que anuncian los brokers y credenciales de Kafka UI, fuera de git) y ejecuta `docker compose up -d --build`. Termina mostrando los brokers registrados en Zookeeper (`[1, 2, 3]`) y el estado de los contenedores. Los tópicos los crea o corrige `ms-analitica` al arrancar, según `streaming.topicos` de su `application.yml`.

### 5.4 Frontend (Amplify)

```bash
BRANCH=main infra/06-deploy-frontend.sh       # producción: https://main.<AMPLIFY_APP_ID>.amplifyapp.com
BRANCH=preview infra/06-deploy-frontend.sh    # revisión:   https://preview.<AMPLIFY_APP_ID>.amplifyapp.com
```

Compila React con Vite, arma un zip y lo publica con la API de Amplify (despliegue manual, sin conexión a GitHub). Termina con `Job N: SUCCEED`.

### 5.5 Probar en el preview o en local

El CORS de producción solo acepta el sitio principal. Para probar en el preview o en `localhost:4200`, ábrelo mientras pruebas y ciérralo al terminar:

```bash
CORS_DEV=1 infra/04-apigw.sh    # agrega preview y localhost
infra/04-apigw.sh               # vuelve a dejar solo el sitio principal
```

---

## 6. Montar todo desde cero (otro lab u otra cuenta)

Tiempo total: unos 30 minutos, casi todo esperando a RDS.

### 6.1 Antes de empezar

1. Configura las credenciales (sección 2).
2. Deja el estado del lab anterior fuera del camino:
   ```bash
   mv infra/state.env infra/state.env.lab-anterior    # si existe
   ```
3. Si ya tienes una llave `~/.ssh/pedidos360-dce1.pem` de otro lab, renómbrala: `03` crea una nueva con ese nombre.

### 6.2 Crear la infraestructura, en este orden

| Paso | Comando | Qué crea | Notas |
|---|---|---|---|
| 1 | `infra/01-network-rds.sh` | Security groups y RDS PostgreSQL privado | RDS tarda 5 a 10 minutos en estar disponible; puedes seguir con el paso 2 |
| 2 | `infra/02-amplify-cognito.sh` | App de Amplify, user pool, grupos, scopes, app client, dominio del Hosted UI y usuarios `admin` y `cliente1` | Muestra las URLs nuevas; las claves quedan en `state.env` |
| 3 | `infra/03-ec2.sh` | EC2 con Java 21, llave SSH e IP elástica | Espera 2 minutos después, para que termine de instalar Java |
| 4 | `infra/10-rabbitmq-ec2.sh` | EC2 de mensajería con Docker, su security group, IP elástica y credenciales de RabbitMQ | Va antes de 04 y 05: ellos usan `MQ_IP` y `MQ_PRIVATE_IP` |
| 5 | `infra/12-kafka-ec2.sh` | EC2 de streaming (t3.large) con Docker, su security group, IP elástica y credenciales de Kafka UI | Va antes de 05: usa `KAFKA_PRIVATE_IP` |
| 6 | `infra/04-apigw.sh` | HTTP API, CORS, authorizer JWT, integración con el BFF y 52 rutas | Necesita la IP de la EC2 backend y los datos de Cognito |
| 7 | `infra/05-deploy-backend.sh` | Base `pedidos`, variables en la EC2 (incluidas las conexiones a RabbitMQ y Kafka) y los tres servicios | Espera solo a que RDS esté disponible |
| 8 | `infra/11-deploy-mensajeria.sh` | Base `mensajeria`, clúster RabbitMQ de dos nodos y los dos microservicios de mensajería | Unos 4 minutos la primera vez (descarga imágenes) |
| 9 | `infra/13-deploy-streaming.sh` | Zookeeper ×3, Kafka ×3, Kafka UI, ms-analitica y ms-streaming-admin; los tópicos los crea ms-analitica | Unos 5 minutos la primera vez |
| 10 | `infra/07-frontend-env.sh` | Escribe `frontend/.env.production` y `.env.development` con los valores nuevos | Ver 6.3 |
| 11 | `BRANCH=main infra/06-deploy-frontend.sh` | Publica el sitio | Crea la rama de Amplify si no existe |
| 12 | `infra/08-cognito-ui.sh` | Logo y colores del Hosted UI | Opcional |
| 13 | `infra/09-cognito-registro.sh` | Lambda que agrega a los usuarios registrados al grupo CLIENTE | |
| 14 | `infra/smoke-test.sh` | Verificación completa | Debe dar 55 OK |

### 6.3 Actualizar el repositorio con los valores nuevos

Un lab nuevo tiene otro user pool, otra API y otra URL de Amplify. Después del paso 6:

1. **Frontend:** `07-frontend-env.sh` ya reescribió `frontend/.env.production` y `frontend/.env.development`. Súbelos con un PR (son valores públicos, no secretos).
2. **README:** actualiza las URLs de la tabla del inicio (sitio y API).
3. **Mapbox (opcional):** crea `frontend/.env.production.local` y `frontend/.env.development.local` con `VITE_MAPBOX_TOKEN=pk....` (no se suben a git) y, en tu cuenta de Mapbox, agrega la URL nueva del sitio a las restricciones del token. Sin token, el buscador usa OpenStreetMap.
4. **Credenciales para el docente:** están en `infra/state.env` (`ADMIN_PASSWORD` y `CLIENTE_PASSWORD`).
5. **Postman:** actualiza las variables `baseUrl`, `cognitoDomain` y `clientId` de `tools/postman/Pedidos360-Mensajeria.postman_collection.json` con `API_URL`, `COGNITO_DOMAIN` y `COGNITO_CLIENT_ID` de `state.env`.

---

## 7. Qué cambiar en los scripts

La mayoría de los valores salen de `state.env` o de la cuenta, así que en otro Learner Lab los scripts funcionan sin editarlos. Esto es lo que está fijo, por si hace falta:

| Qué | Dónde | Valor actual | Cuándo cambiarlo |
|---|---|---|---|
| Archivo del perfil de AWS | `infra/lib.sh` | `AWS_ENV_FILE`, por defecto `~/.aws/dce1-env.sh` | Otra cuenta: `export AWS_ENV_FILE=~/.aws/otro-env.sh` antes de correr los scripts, sin editar nada |
| Región | `~/.aws/dce1-env.sh` (`AWS_REGION`) | `us-east-1` | Otra región. El Learner Lab normalmente solo permite `us-east-1` y `us-west-2` |
| Prefijo de los recursos | `infra/lib.sh` (`PROJECT`) | `pedidos360` | Dos copias en la misma cuenta. Solo cambia los nombres de los recursos; el identificador de los scopes (`pedidos360/...`) vive dentro de cada user pool y no hay que tocarlo |
| Rol de la Lambda | `infra/09-cognito-registro.sh` | `LabRole` | Cuenta que no es Learner Lab: crear un rol con permiso `cognito-idp:AdminAddUserToGroup` y poner su nombre |
| Perfil de la EC2 | `infra/03-ec2.sh` | `LabInstanceProfile` | Cuenta que no es Learner Lab: usar un instance profile propio (o quitar la opción) |
| Tamaño de la EC2 | `infra/03-ec2.sh` | `t3.small` | Más carga: `t3.medium` |
| Tamaño de RDS | `infra/01-network-rds.sh` | `db.t3.micro`, 20 GB | Más carga |
| Llave SSH | `infra/03-ec2.sh` | `~/.ssh/pedidos360-dce1.pem` | Si ya existe una de otro lab |
| JDK para compilar | `infra/05-deploy-backend.sh` | `JAVA_HOME` o la ruta de Homebrew en macOS | Linux o Windows (WSL): `export JAVA_HOME=...` antes de correrlo |
| Credenciales de Webpay | `ms-pedidos/src/main/resources/application.yml` | Sandbox público de Transbank | Producción: `WEBPAY_BASE_URL`, `WEBPAY_COMMERCE_CODE` y `WEBPAY_API_KEY` en `/opt/pedidos360/pedidos360.env` |

---

## 8. Problemas frecuentes

| Síntoma | Causa | Solución |
|---|---|---|
| `explicit deny ... voc-cancel-cred` | Venció la sesión del lab | Sección 2: nuevas credenciales |
| La API responde 503, el catálogo no carga | EC2 o RDS apagadas | `infra/encender.sh` |
| `05-deploy-backend.sh` o `encender.sh` se quedan pegados en SSH | Cambió tu IP pública | `infra/mi-ip.sh` |
| La API responde 502 en `/api/notificaciones` o `/api/mensajeria/*` | El BFF no alcanza la EC2 de mensajería (apagada, o `NOTIFICACIONES_URL`/`MENSAJERIA_URL` con una IP privada vieja) | `infra/encender.sh`; si se recreó la EC2, `infra/05-deploy-backend.sh` |
| `curl http://<EC2_IP>:8081` no responde | Es lo esperado: solo el BFF (8080) está expuesto | Probar dentro de la EC2: `curl localhost:8081/actuator/health` |
| El sitio dice "No se pudo contactar la API (red o CORS)" en el preview o en local | CORS solo acepta producción | `CORS_DEV=1 infra/04-apigw.sh` |
| Todas las llamadas dan 401 después de recrear Cognito | El frontend o el authorizer tienen el user pool anterior | `infra/04-apigw.sh`, `infra/05-deploy-backend.sh`, `infra/07-frontend-env.sh` y `06` |
| `smoke-test.sh` falla al crear el pedido con 409 | `cliente1` tiene un pedido en curso que el script no pudo cerrar | Entregarlo o cancelarlo desde el panel de admin |
| Amplify: `Job N: FAILED` | Error al compilar o subir | Correr `npm run build` en `frontend/` y revisar el error |
| `/api/mensajeria/*` o `/api/notificaciones` responden 503 | EC2 de mensajería apagada | `infra/encender.sh` |
| `/api/mensajeria/*` responde 403 siendo admin | El token no trae `pedidos360/mensajeria.admin` (sesión iniciada antes de agregar el scope) | Cerrar sesión y volver a entrar |
| La consola de RabbitMQ no carga | Cambió tu IP pública | `infra/10-rabbitmq-ec2.sh` (agrega la regla para la IP actual) |
| Postman: "Get New Access Token" falla o no vuelve | La URL de callback no coincide con el app client | Dejar `http://localhost:4200/callback` y la opción "Authorize using browser" desactivada |
| `carga-colas.sh api` responde 409 al crear | Quedó la topología de una corrida anterior | Seguir: el script la usa y la elimina al final, o borrar `carga.*` desde Admin → Mensajería |
| En la consola de RabbitMQ aparece un exchange `direct` sin uso | Lo dejó una versión anterior de `carga-colas.sh perftest` | Borrarlo en Exchanges → direct → Delete |
| ms-notificaciones no arranca: `PRECONDITION_FAILED - inequivalent arg` | Cambiaron los argumentos de una cola que ya existe | `RECREAR_COLAS=1 infra/11-deploy-mensajeria.sh` |
| Un nodo no aparece en `cluster_status` | El contenedor se reinició y aún no vuelve a unirse | `docker compose restart rabbit2` y esperar 20 s |
| `/api/streaming/*` o `/api/analitica/*` responden 502 | El BFF no alcanza la EC2 de streaming (apagada, o `ANALITICA_URL`/`STREAMING_URL` con una IP privada vieja) | `infra/encender.sh`; si se recreó la EC2, `infra/05-deploy-backend.sh` |
| `/api/streaming/*` responde 403 siendo admin | El token no trae `pedidos360/streaming.admin` (sesión iniciada antes de agregar el scope) | Cerrar sesión y volver a entrar |
| Kafka UI o el SSH a la EC2 de streaming no responden | Cambió tu IP pública | `infra/12-kafka-ec2.sh` (agrega las reglas para la IP actual) |
| Un broker no aparece en `/brokers/ids` o hay particiones con ISR incompleto | El contenedor se reinició y aún se está sincronizando | Esperar 30 s; si no vuelve, `docker compose restart kafka2` (el que falte) |
| ms-pedidos registra `Kafka no disponible` | EC2 de streaming apagada o brokers caídos | Los pedidos se crean igual; `infra/encender.sh` y revisar `docker compose ps` |
| El tablero o el seguimiento quedan vacíos después de reiniciar ms-analitica | Se están reconstruyendo desde el log | Esperar a `Proyecciones reconstruidas desde el log` en `docker compose logs ms-analitica` |
| RDS: `create-db-instance` falla por el nombre | Ya existe `pedidos360-db` de un intento anterior | Borrarla o cambiar `PROJECT` |

Registros útiles:

```bash
# Logs de un servicio en la EC2 (los últimos 100)
ssh -i ~/.ssh/pedidos360-dce1.pem ec2-user@<EC2_IP> "sudo journalctl -u pedidos360-ms-pedidos -n 100 --no-pager"
# Estado de los tres servicios
ssh -i ~/.ssh/pedidos360-dce1.pem ec2-user@<EC2_IP> "systemctl is-active pedidos360-bff pedidos360-ms-productos pedidos360-ms-pedidos"
```

---

## 9. Borrar todo (liberar presupuesto)

Solo si ya no se va a usar: **no se puede deshacer** y se pierden los datos. Primero carga el perfil y las variables de `state.env` (sin `lib.sh`, que en una terminal interactiva la cerraría ante cualquier error):

```bash
source ~/.aws/dce1-env.sh
set -a; source infra/state.env; set +a
aws apigatewayv2 delete-api --api-id "$API_ID"
aws ec2 terminate-instances --instance-ids "$EC2_INSTANCE_ID" "$MQ_INSTANCE_ID" "$KAFKA_INSTANCE_ID"
aws ec2 wait instance-terminated --instance-ids "$EC2_INSTANCE_ID" "$MQ_INSTANCE_ID" "$KAFKA_INSTANCE_ID"
for a in "$EC2_EIP_ALLOC" "$MQ_EIP_ALLOC" "$KAFKA_EIP_ALLOC"; do aws ec2 release-address --allocation-id "$a"; done   # las IP elásticas cobran aunque no se usen
aws rds delete-db-instance --db-instance-identifier pedidos360-db --skip-final-snapshot
aws lambda delete-function --function-name pedidos360-post-confirmation
aws cognito-idp delete-user-pool-domain --user-pool-id "$USER_POOL_ID" --domain "$(echo "$COGNITO_DOMAIN" | sed -E 's#https://([^.]+)\..*#\1#')"
aws cognito-idp delete-user-pool --user-pool-id "$USER_POOL_ID"
aws amplify delete-app --app-id "$AMPLIFY_APP_ID"
# Cuando RDS termine de borrarse:
aws ec2 delete-security-group --group-id "$KAFKA_SG_ID"
aws ec2 delete-security-group --group-id "$MQ_SG_ID"
aws ec2 delete-security-group --group-id "$RDS_SG_ID"
aws ec2 delete-security-group --group-id "$EC2_SG_ID"
aws ec2 delete-key-pair --key-name pedidos360-key
```

Al final, mueve `infra/state.env` a un respaldo para que un nuevo despliegue parta de cero.

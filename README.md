# ms-asistencia

Microservicio de **Asistencia** de EventoITCH. Registra la entrada de los estudiantes (por código QR o manual) y calcula su **avance hacia la constancia**.

La asistencia se guarda **por día**: un evento de 3 días genera hasta 3 registros por inscripción.

| Dato | Valor |
|---|---|
| Puerto | `8085` |
| `spring.application.name` | `ms-asistencia` |
| Ruta base | `/api/asistencia` |
| Base de datos | `asistenciaITCH` (MySQL, MariaDB o TiDB) |
| Stack | Java 17, Spring Boot 4.1.1, Spring Cloud 2025.1.3, JPA, OpenFeign, Eureka |

## Producción

| Dato | Valor |
|---|---|
| URL | `https://eventoitch-ms-asistencia.onrender.com` |
| Estado | [`/actuator/health`](https://eventoitch-ms-asistencia.onrender.com/actuator/health) |
| Plataforma | Render (plan Free) |
| Docker | **Docker** (`Dockerfile` y `render.yaml`) |
| Publicación | Render construye la imagen desde GitHub (Blueprint en la rama `main`). |
| Base de datos | TiDB Cloud, `asistenciaITCH`, con usuario propio (solo `SELECT`, `INSERT`, `UPDATE`, `DELETE`) y `DDL_AUTO=validate` |
| Registro en Eureka | Apagado (`EUREKA_ENABLED=false`): el equipo aún no publica el servidor |

**Comprobado el 30-nov-2026:** `health` responde `UP`, sin token responde `401` y, con un token de prueba firmado con `JWT_SECRET`, las consultas leen la base de datos. No se han probado en producción las operaciones que crean o cambian datos.

**Pendiente:** Faltan las URL reales de **Inscripciones y QR**: registrar asistencia y calcular avances todavía no funciona en producción. **Constancias** aún espera el formato anterior de `/api/asistencia/estudiante/{id}`.

El servicio se duerme tras 15 minutos sin tráfico; la primera petición puede tardar varios minutos. Antes de una demostración, abre `/actuator/health` con unos minutos de anticipación.

### URL de los servicios

| Servicio | Variable en este servicio | URL de producción |
|---|---|---|
| Asistencia (este servicio) | — | `https://eventoitch-ms-asistencia.onrender.com` |
| Eventos | `EVENTOS_URL` | `https://eventoitch-ms-eventos.onrender.com` |
| Agenda (se consulta a través de Eventos) | — | `https://eventoitch-agenda-bdbzbecrgbakejcn.belgiumcentral-01.azurewebsites.net` |
| Inscripciones | `INSCRIPCIONES_URL` | _Pendiente_ |
| QR | `QR_URL` | _Pendiente_ |
| Eureka (del equipo) | `EUREKA_URL` | _Pendiente_ |
| API Gateway (del equipo) | — | _Pendiente_ |

Cuando se publique una URL pendiente:

1. Si tiene variable en este servicio, cámbiala en Render: el servicio → **Environment** → guardar y volver a desplegar. Va sin `/` al final. Mientras no exista, puede dejarse el valor provisional `http://pendiente.invalid`.
2. Para Eureka no basta la URL: sigue las variables de `.env.produccion.example` (`EUREKA_ENABLED=true` y las `EUREKA_INSTANCE_*`).
3. Comprueba `/actuator/health`, prueba la integración y anota la URL en esta tabla.

No escribas aquí contraseñas ni secretos (una URL de Eureka puede llevar usuario y contraseña: anótala sin ellos).

## Cómo se relaciona con los otros servicios

| Origen | Cómo se consulta | Para qué |
|---|---|---|
| Inscripciones | `GET /api/inscripciones/{id}`, `/estudiante/{id}` y `/evento/{id}` | Saber quién está inscrito |
| [ms-eventos](https://github.com/eventoitch/eventoitch-ms-eventos) | `GET /api/evento/{id}` y `GET /api/evento/buscar` | Estado, agendas y porcentaje mínimo |
| QR (`ms-qr`) | `POST /api/v1/codigos-qr/validaciones` | Validar el código y marcarlo como usado |

- No llama a Agenda: recibe las fechas **a través de Eventos**. Si Eventos devuelve `agendas: null`, el registro y los cálculos de avance responden `503`.
- **No accede a bases de datos de otros servicios.** Los permisos los decide Inscripciones con el token del usuario: `/evento/{id}` (lo usa `evento/{id}/inscritos`) solo admite ORGANIZADOR o ADMINISTRADOR; las otras dos admiten además al propio estudiante. Su `403` se devuelve tal cual.
- Una inscripción cancelada consultada por id responde `404`.
- El endpoint de resumen está pensado para el servicio de **Reportes**.
- Las llamadas HTTP reenvían el header `Authorization`. El tiempo límite es de 3 segundos por defecto (en producción, 10 s para conectar y 60 s para leer).

## Autenticación

Todos los endpoints de `/api/asistencia` requieren un **access token** de ms-autenticacion:

```
Authorization: Bearer <access_token>
```

- Firma HS256 con `JWT_SECRET`, **igual en todos los servicios** y de al menos 32 bytes.
- El claim `tipo` debe ser `ACCESS`. Los tokens `REFRESH` y `SERVICIO` se rechazan.
- El claim `rol` se carga como `ROLE_<rol>`, pero **hoy ningún endpoint restringe por rol**. Cualquier usuario autenticado puede registrar, corregir o dar de baja asistencias.

## Modelo

| Campo | Tipo | Notas |
|---|---|---|
| `idAsistencia` | Long | Lo genera la BD |
| `inscripcionId`, `eventoId`, `estudianteId` | Long | Se toman de la inscripción |
| `fecha` | Date | Día del evento |
| `fechaHoraEntrada` | DateTime | Momento del registro |
| `metodoValidacion` | Enum | `QR` o `MANUAL` |
| `asistio` | Boolean | Se puede corregir |
| `estatus` | Integer | `1` activo, `0` dado de baja (borrado lógico) |

Solo puede haber **un registro por `inscripcionId` y `fecha`**.

## Reglas para registrar

1. La inscripción debe existir y estar `INSCRITO`.
2. El evento no puede estar `CANCELADO` ni `FINALIZADO`.
3. **Solo se registra el día en curso**, y ese día debe estar en la agenda del evento. El día y la hora usan `ZONA_HORARIA`.
4. No se permite registrar dos veces la misma inscripción el mismo día.
5. **Manual:** abre 30 minutos antes de `horaInicio` y cierra en `horaFin`.
6. **QR:** se envía el código escaneado. ms-qr lo valida y su `inscripcionId` debe coincidir con la que se registra. Este servicio no aplica la ventana de 30 minutos al QR.

El QR se valida al final, para no gastarlo si falla una regla anterior. Sin embargo, si el código pertenece a **otra inscripción**, ms-qr ya lo habrá marcado como usado cuando este servicio lo rechace.

Si ese día tenía un registro dado de baja o con `asistio = false`, se reutiliza.

## Cálculo de la constancia

**Días del evento:** fechas distintas de todas sus programaciones.

**Porcentaje mínimo:** el que capturó el organizador. Si no capturó ninguno:

| Días del evento | Mínimo |
|---|---|
| 3 | 66 % |
| 4 | 75 % |
| Cualquier otra cantidad | 70 % |

- Solo cuentan los registros activos, con `asistio = true`, de días del evento que ya llegaron.
- `porcentaje` se trunca a un decimal. `cumple` se calcula con los días enteros, así que 2 de 3 días cumple un mínimo de 66.
- Un evento cancelado, o sin días, nunca cumple.
- `definitivo: true` indica que ya terminó el último día. Antes de eso, **el resultado todavía puede cambiar**.
- Cada día aparece como `PRESENTE`, `FALTA` (ya cerró y no hay asistencia) o `PENDIENTE`.

Este servicio calcula el avance, pero no emite constancias.

## Endpoints

| Método | Ruta | Qué hace | Éxito |
|---|---|---|---|
| POST | `/api/asistencia/registrar` | Registra la asistencia de hoy | `201` |
| GET | `/api/asistencia/{idAsistencia}` | Consulta un registro | `200` |
| GET | `/api/asistencia/evento/{eventoId}` | Registros activos del evento | `200` |
| GET | `/api/asistencia/evento/{eventoId}/resumen` | Total de personas que asistieron | `200` |
| GET | `/api/asistencia/evento/{eventoId}/inscritos` | Inscritos con su avance | `200` |
| GET | `/api/asistencia/estudiante/{estudianteId}` | Eventos del estudiante con su avance | `200` |
| PUT | `/api/asistencia/{idAsistencia}?asistio=false` | Corrige el campo `asistio` | `200` |
| DELETE | `/api/asistencia/{idAsistencia}` | Da de baja un registro | `204` |

### POST `/api/asistencia/registrar`

Identifica al estudiante de una de estas formas: con `inscripcionId`, o con `eventoId` y `estudianteId`. Si envías ambas, se usa `inscripcionId`.

Manual:

```json
{ "eventoId": 5, "estudianteId": 20, "metodoValidacion": "MANUAL" }
```

Con QR:

```json
{ "inscripcionId": 12, "metodoValidacion": "QR", "codigoHash": "<texto-leido-del-qr>" }
```

`fecha` es opcional. Si la envías y no es la de hoy, responde `400`.

Respuesta `201` (la misma forma se usa en las consultas de registros y en la corrección):

```json
{
  "idAsistencia": 30,
  "inscripcionId": 12,
  "eventoId": 5,
  "estudianteId": 20,
  "fecha": "2026-12-10",
  "fechaHoraEntrada": "2026-12-10T08:45:12",
  "metodoValidacion": "MANUAL",
  "asistio": true,
  "estatus": 1
}
```

### GET `/api/asistencia/{idAsistencia}`

Responde `404` si no existe o está dado de baja.

### GET `/api/asistencia/evento/{eventoId}`

Devuelve los registros activos, incluidos los que tengan `asistio = false`. No valida que el evento exista.

### GET `/api/asistencia/evento/{eventoId}/resumen`

```json
{ "eventoId": 5, "totalAsistentes": 42 }
```

Cuenta **inscripciones distintas**: una persona que fue 3 días cuenta una vez.

### GET `/api/asistencia/evento/{eventoId}/inscritos`

Devuelve todos los inscritos vigentes, tengan o no asistencias:

```json
[
  {
    "id": 12,
    "eventoId": 5,
    "estudianteId": 20,
    "estado": "INSCRITO",
    "diasAsistidos": 2,
    "diasDelEvento": 3,
    "porcentaje": 66.6,
    "porcentajeMinimo": 66,
    "cumple": true,
    "definitivo": false,
    "registros": [
      { "fecha": "2026-12-10", "horaEntrada": "08:45:12", "metodo": "MANUAL" },
      { "fecha": "2026-12-11", "horaEntrada": "09:02:40", "metodo": "QR" }
    ]
  }
]
```

`id` es el ID de la inscripción.

### GET `/api/asistencia/estudiante/{estudianteId}`

Incluye los eventos donde está `INSCRITO`, aunque no tenga asistencias. Los eventos dados de baja se omiten. A diferencia del anterior, detalla **todos los días** en `dias`:

```json
[
  {
    "inscripcionId": 12,
    "eventoId": 5,
    "titulo": "Congreso de Sistemas",
    "ciclo": "2026-2",
    "estadoEvento": "PROGRAMADO",
    "diasAsistidos": 2,
    "diasDelEvento": 3,
    "porcentaje": 66.6,
    "porcentajeMinimo": 66,
    "cumple": true,
    "definitivo": false,
    "dias": [
      { "fecha": "2026-12-10", "situacion": "PRESENTE" },
      { "fecha": "2026-12-11", "situacion": "PRESENTE" },
      { "fecha": "2026-12-12", "situacion": "PENDIENTE" }
    ]
  }
]
```

### PUT `/api/asistencia/{idAsistencia}?asistio=false`

El parámetro `asistio` (`true` o `false`) es obligatorio. No lleva body. Esta corrección no tiene restricción de día ni de horario.

### DELETE `/api/asistencia/{idAsistencia}`

Borrado lógico (`estatus = 0`).

## Errores

| Código | Causa habitual |
|---|---|
| `400` | Faltan datos, la fecha no es hoy, hoy no es día del evento o el QR es inválido |
| `401` | Falta el token, es inválido, expiró o no es `ACCESS` |
| `404` | Asistencia, inscripción o evento inexistente |
| `409` | Inscripción no vigente, evento cerrado o sin agenda, fuera del horario manual, registro repetido, o QR usado, expirado o de otra inscripción |
| `503` | No responde Eventos, QR o Inscripciones, o no se pudo consultar la agenda |
| `403` | Inscripciones no permite la consulta a ese usuario |

Todos los errores usan el formato común: `timestamp`, `status`, `error`, `mensaje`, `ruta` y `detalles`. En los errores de validación del cuerpo, `detalles` lista `campo` y `mensaje`.

`GET /actuator/health` y `GET /actuator/info` no piden token.

## Cómo ejecutarlo

### Requisitos

- JDK 17 (o Docker).
- Un servidor MySQL, MariaDB o TiDB. La base `asistenciaITCH` se crea sola si el usuario tiene permiso.
- Inscripciones, Eventos y Agenda activos para registrar. QR activo para el método `QR`.

### Variables de entorno

| Variable | Valor por defecto | Para qué |
|---|---|---|
| `JWT_SECRET` | **obligatoria** | Secreto compartido (32 bytes o más). Pídelo al equipo |
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | Base de datos propia |
| `DB_USER` / `DB_PASSWORD` | `root` / vacío | Credenciales |
| `DB_SSL_MODE` | `PREFERRED` | En TiDB Cloud, `VERIFY_IDENTITY` |
| `EVENTOS_URL` | `http://localhost:8083` | URL de Eventos |
| `QR_URL` | vacío (busca `ms-qr` en Eureka) | URL de QR. Sin Eureka, defínela para usar QR |
| `INSCRIPCIONES_URL` | `http://localhost:8087` | URL de Inscripciones |
| `ZONA_HORARIA` | `America/Mexico_City` | Día en curso y horario manual |
| `EUREKA_ENABLED` | `false` | `true` para registrarse en Eureka |
| `EUREKA_URL` | `http://localhost:8761/eureka/` | Servidor Eureka |
| `MI_IP` | `127.0.0.1` | IP con la que se registra (por ejemplo, la de Tailscale) |

Spring Boot **no carga `.env` automáticamente**. Exporta las variables en tu terminal o configúralas en tu IDE. No subas secretos al repositorio.

Para producción, consulta `.env.produccion.example` y **reemplaza todos los valores `<...>`**. Ahí algunos comentarios están en la misma línea que el valor. Si usas el archivo con `docker --env-file`, quítalos, porque Docker los toma como parte del valor.

> **Eureka:** si una URL queda vacía, el servicio busca `ms-eventos`, `inscripciones` o `ms-qr`. Para usar Eureka con las que tienen valor por defecto, define la variable vacía (`EVENTOS_URL=`).

### Migración de la base de datos

Si tu tabla `asistencia` viene de la versión **anterior al registro por día**, ejecuta [`sql/migracion_asistencia_por_dia.sql`](sql/migracion_asistencia_por_dia.sql) **antes de arrancar**:

1. Respalda la tabla.
2. Sigue el script paso a paso. En el paso 4 debes completar a mano el nombre del índice antiguo.

Hibernate no quita la restricción antigua. En una base nueva no necesitas la migración.

### Con el wrapper de Maven

```bash
export JWT_SECRET='<secreto-del-equipo>'
export DB_PASSWORD='<tu-password>'
export QR_URL='http://<host-qr>:<puerto>'
./mvnw spring-boot:run
```

En Windows se usa `mvnw.cmd`.

### Con Docker

```bash
docker build -t eventoitch/ms-asistencia .
export JWT_SECRET='<secreto-del-equipo>' DB_HOST='<host>' DB_PORT='<puerto>' DB_USER='<usuario>' DB_PASSWORD='<password>'
docker run --rm -p 8085:8085 \
  -e JWT_SECRET -e DB_HOST -e DB_PORT -e DB_USER -e DB_PASSWORD \
  -e EVENTOS_URL='http://<host-eventos>:8083' \
  -e INSCRIPCIONES_URL='http://<host-inscripciones>:<puerto>' \
  -e QR_URL='http://<host-qr>:<puerto>' \
  eventoitch/ms-asistencia
```

Dentro del contenedor, `localhost` es el propio contenedor. Usa la IP o el nombre real de cada servidor.

### Pruebas

```bash
./mvnw test
```

### Probar un endpoint

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8085/api/asistencia/evento/5/resumen
```

## Postman

| Archivo en `postman/` | Contenido |
|---|---|
| `ms-asistencia.postman_collection.json` | Colección de este servicio |
| `ms-asistencia-produccion.postman_environment.json` | Ambiente de producción, **sin secretos** |

1. En Postman: **Import** y elige los dos archivos.
2. Arriba a la derecha, selecciona el ambiente **ms-asistencia Produccion** (si dice *No Environment*, nada funciona).
3. Pon el secreto del equipo en `jwt_secret` **solo como valor local**; no lo compartas ni lo sincronices. La colección firma un token de prueba de 15 minutos. Si ms-autenticacion te da un access token, ponlo en `token_manual`.
4. Clic derecho en una carpeta → **Run folder**.

Carpetas: 0. Salud; 1. Consultas (solo lectura); 2. Seguridad y errores (`401`, `404` y `400`); 3. Consultas que dependen de otros servicios (fallan mientras falte Inscripciones); 4. MODIFICA DATOS DE PRODUCCION.

- La carpeta **MODIFICA DATOS DE PRODUCCION** está bloqueada mientras `permitir_cambios` sea `no`. Si pones `si`, envía las peticiones una por una: crean, cambian o dan de baja datos reales.
- El token de prueba usa el rol de la variable `rol` (`ADMIN`). No prueba el inicio de sesión.
- Antes de subir cambios a la colección, revisa que el ambiente no tenga el secreto ni tokens.
- Para correr en local, cambia `asistencia_url` por `http://localhost:8085`.

## Despliegue

Ver [DESPLIEGUE.md](DESPLIEGUE.md). Funciona con MySQL, MariaDB o TiDB (por defecto) y con PostgreSQL (`SPRING_PROFILES_ACTIVE=postgres`). Variables de hosting: [.env.produccion.example](.env.produccion.example). El puerto se toma de `PORT`; el SQL se imprime solo con `SHOW_SQL=true`.

## Estructura del código

Dentro de `src/main/java/com/eventoitch/asistencia/`:

| Paquete | Contenido |
|---|---|
| `controller` | Endpoints REST |
| `service` | Reglas de registro (`AsistenciaServiceImpl`) y cálculo de constancia (`AvanceAsistencia`) |
| `repository`, `entity` | Persistencia propia |
| `dto`, `mapper` | Datos de entrada y salida |
| `client` | Clientes Feign hacia otros servicios |
| `security` | Validación del JWT |
| `config`, `exception` | Configuración y errores de seguridad |

## Notas

- `DDL_AUTO` es `update` por defecto y modifica el esquema al arrancar; en producción usa `validate`.

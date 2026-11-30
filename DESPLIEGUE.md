# Despliegue de ms-asistencia

Destino: Render, con **Docker**, según la distribución de ejemplo del documento del proyecto.

## 1. Base de datos

Cada servicio usa su propia base (MySQL) o esquema (PostgreSQL) con **su propio usuario**. Elige un motor y ejecuta los dos scripts como administrador, en orden. Antes, cambia la contraseña del primero y no la subas a git.

| Motor | Scripts en `db/` | Perfil |
|---|---|---|
| TiDB Cloud, MySQL, MariaDB | `mysql-1-usuario.sql`, `mysql-2-tablas.sql` | ninguno |
| PostgreSQL (Supabase, Neon) | `postgres-1-usuario.sql`, `postgres-2-tablas.sql` | `SPRING_PROFILES_ACTIVE=postgres` |

- Si la base **ya tiene las tablas**, ejecuta solo lo que crea el usuario y no ejecutes el script de tablas.
- **TiDB Cloud:** el usuario lleva el prefijo del clúster (`<prefijo>.ms_asistencia`), también en `CREATE USER` y `GRANT`.
- **Supabase:** usa la conexión **Session pooler** (puerto 5432, funciona por IPv4), no la *Transaction pooler* (6543). El usuario es `ms_asistencia.<ref-del-proyecto>`. No agregues estos esquemas a los expuestos por su Data API.
- Los scripts se probaron en MariaDB 11 y PostgreSQL 17 locales, **no en TiDB ni en Supabase**.
- Cambiar de motor **no copia los datos** existentes.

Si vas a reutilizar una tabla `asistencia` anterior al registro por día, ejecuta antes `sql/migracion_asistencia_por_dia.sql`.

## 2. Publicar

Las plataformas despliegan desde GitHub: los cambios deben estar en la rama que elijas.

1. En Render: **New → Blueprint** y elige este repo (lee `render.yaml`). El repo es privado de la organización: un administrador debe autorizar a Render en GitHub.
2. Captura los valores que pide el panel (ver `.env.produccion.example`).
3. Render construye la imagen con el `Dockerfile` y asigna `PORT`; el servicio lo usa solo.

> Probado en local: la imagen funciona con 512 MB (usa unos 270 MB), pero con 0.1 de CPU **tarda cerca de 3 minutos en arrancar**.

## 3. Comprobar

```bash
curl https://<dominio>/actuator/health      # {"status":"UP"}
curl -i https://<dominio>/api/asistencia/1    # 401 sin token
```

Después, con un access token real, prueba un endpoint y su integración con los demás servicios.

## 4. Antes de la presentación

- Un servicio gratuito de Render **se duerme tras 15 minutos** sin tráfico. Abre `/actuator/health` de todos varios minutos antes y comprueba que respondan `UP`.
- Las 750 horas gratuitas al mes de Render se comparten entre los servicios gratuitos de un mismo espacio de trabajo.
- La URL es pública y **todavía no hay control por rol**: cualquier usuario con un token válido puede usar todos los endpoints.
- Las condiciones de los planes cambian: confírmalas en la página de cada proveedor.

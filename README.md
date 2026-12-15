# CoWorkHub

Aplicación web para la gestión integral de una red de coworking, desarrollada con **Java 21**, **Spring Boot 4.1.2**, **Spring Security (JWT)**, **Spring Data JPA**, **MySQL 8** y un frontend en **HTML, CSS y JavaScript**.

> **Modalidad:** Proyecto individual.

---

## Tecnologías utilizadas

- **Backend:** Java 21, Spring Boot 4.1.2 (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `spring-boot-starter-security`, `spring-boot-starter-oauth2-resource-server`, `spring-boot-starter-actuator`), Lombok.
- **Documentación API:** SpringDoc OpenAPI 3.2.0 (`/v3/api-docs`, `/doc/swagger-ui.html`).
- **Base de datos:** MySQL 8 (`mysql-connector-j`), carga inicial automática mediante `src/main/resources/import.sql` (y respaldo en `src/main/resources/migration.sql`).
- **Frontend:** HTML5, CSS3 y JavaScript Vanilla servido desde `src/main/resources/static/`.
- **Pruebas:** JUnit 5, Spring Boot Test, MockMvc, Spring Security Test, H2 en modo MySQL.

---

## Requisitos previos

- **JDK 21** o superior.
- **Maven 3.9+** (o usar el Maven integrado de IntelliJ IDEA).
- **MySQL 8.x** instalado localmente o **Docker**.

---

## Preparación de la base de datos MySQL

### Opción A: Docker

En Linux/macOS:

```bash
docker run -d --name coworkhub-mysql \
  -e MYSQL_DATABASE=coworkhub \
  -e MYSQL_USER=coworkhub \
  -e MYSQL_PASSWORD=coworkhub \
  -e MYSQL_ROOT_PASSWORD=root \
  -p 3306:3306 \
  -v coworkhub-datos:/var/lib/mysql \
  mysql:8.4
```

En Windows (PowerShell o CMD, en una sola línea):

```powershell
docker run -d --name coworkhub-mysql -e MYSQL_DATABASE=coworkhub -e MYSQL_USER=coworkhub -e MYSQL_PASSWORD=coworkhub -e MYSQL_ROOT_PASSWORD=root -p 3306:3306 -v coworkhub-datos:/var/lib/mysql mysql:8.4
```

Espere hasta que `docker logs coworkhub-mysql` muestre `ready for connections`. Si el puerto `3306` está ocupado, use `-p 3307:3306` y ajuste `SPRING_DATASOURCE_URL`.

### Opción B: MySQL 8 instalado localmente

Ejecute en MySQL como `root`:

```sql
CREATE DATABASE IF NOT EXISTS coworkhub CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'coworkhub'@'localhost' IDENTIFIED BY 'coworkhub';
GRANT ALL PRIVILEGES ON coworkhub.* TO 'coworkhub'@'localhost';
FLUSH PRIVILEGES;
```

Al arrancar la aplicación con `spring.jpa.hibernate.ddl-auto=create`, Hibernate creará las tablas y ejecutará automáticamente `src/main/resources/import.sql` con los datos iniciales de prueba.

---

## Configuración mediante variables de entorno

Todos los valores tienen valores por defecto para desarrollo en `src/main/resources/application.properties`:

| Variable | Descripción | Valor por defecto |
| --- | --- | --- |
| `SERVER_PORT` | Puerto HTTP del servidor | `8080` |
| `SPRING_DATASOURCE_URL` | URL JDBC de MySQL | `jdbc:mysql://localhost:3306/coworkhub?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Bogota` |
| `SPRING_DATASOURCE_USERNAME` | Usuario de base de datos | `coworkhub` |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña de base de datos | `coworkhub` |
| `COWORKHUB_JWT_SECRET` | Secreto HMAC-SHA256 (mín. 32 bytes UTF-8) | `coworkhub-dev-secret-key-32-chars-min` |
| `APP_JWT_EXPIRATION_MINUTES` | Duración del token JWT en minutos (`1..1440`) | `60` |
| `APP_LOGIN_MAX_ATTEMPTS` | Máximo de intentos fallidos de login antes de bloqueo temporal (`429`) | `5` |
| `APP_LOGIN_WINDOW_SECONDS` | Ventana de bloqueo/conteo de intentos fallidos en segundos | `300` |
| `APP_RELOJ_MODO` | Modo del reloj de negocio (`demo` o `sistema`) | `demo` |
| `APP_RELOJ_HORA_DEMO` | Hora fija en modo `demo` (`HH:mm`) | `08:00` |

---

## Instalación y ejecución (Backend y Frontend)

El frontend estático se sirve directamente desde Spring Boot (`src/main/resources/static/index.html`), por lo que ambos arrancan con un único comando:

```bash
mvn spring-boot:run
```

Una vez iniciado:
- **Aplicación web (Frontend):** http://localhost:8080
- **Swagger UI:** http://localhost:8080/doc/swagger-ui.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs (también exportado en [`docs/openapi.json`](docs/openapi.json))
- **Actuator Health / Info:** http://localhost:8080/actuator/health y http://localhost:8080/actuator/info

---

## Roles y usuarios de prueba (`import.sql`)

| Rol | Permisos principales |
| --- | --- |
| `ADMIN` | Acceso completo: CRUD de catálogos (`/api/sedes`, `/api/salas`, `/api/equipamientos`, `/api/servicios-adicionales`, `/api/planes`), gestión y eliminación de miembros, consulta y gestión de todas las reservas. |
| `RECEPTIONIST` | Lectura de catálogos, registro/edición/suspensión/activación de miembros, eliminación de miembros sin reservas, creación y gestión de reservas a nombre de cualquier miembro (confirmar, completar, cancelar, modificar servicios). No administra catálogos. |
| `MEMBER` | Consulta de catálogos y disponibilidad, creación de reservas únicamente a su nombre, consulta y cancelación/edición de servicios únicamente sobre sus propias reservas, consulta de su propio perfil y consumo mensual. |

### Credenciales precargadas

| Usuario | Contraseña | Rol | Estado del miembro |
| --- | --- | --- | --- |
| `admin` | `admin123` | `ADMIN` | Empleado (sin perfil de miembro) |
| `recepcion` | `recep123` | `RECEPTIONIST` | Empleado (sin perfil de miembro) |
| `ana` | `ana123` | `MEMBER` | `ACTIVE` (Plan `Pro`, id `2`) |
| `carlos` | `carlos123` | `MEMBER` | `ACTIVE` (Plan `Básico`, id `1`) |
| *(sin cuenta)* | — | — | `Lucía Méndez`, `SUSPENDED` (Plan `Básico`) |
| *(sin cuenta)* | — | — | `Mateo Silva`, `ACTIVE` (Plan `Empresarial`) |
| *(sin cuenta)* | — | — | `Sofía Vargas`, `ACTIVE` (Plan `Pro`) |

La semilla incluye 2 sedes, 6 salas (una inactiva), 4 equipamientos, 4 servicios adicionales, 3 planes, 5 miembros y 15 reservas con ítems de servicios.

---

## Reglas de negocio implementadas

Todas las violaciones de reglas de negocio responden `409 Conflict` con el código `RN-xx` (Tabla 11 del enunciado).

- **RN-01 (`409`):** No se permiten reservas solapadas (`PENDING` o `CONFIRMED`) para la misma sala (con bloqueo pesimista).
- **RN-02 (`409`):** Duración entre 30 minutos y 8 horas, mismo día, en múltiplos de 30 minutos (`:00` o `:30`).
- **RN-03 (`409`):** Reserva futura con al menos 1 hora de anticipación y dentro del horario de la sede.
- **RN-04 (`409`):** Sala activa y asistentes `<=` capacidad.
- **RN-05 (`409`):** Miembros `SUSPENDED` no pueden reservar.
- **RN-06 (`409`):** Límite de reservas activas futuras según el plan.
- **RN-07:** Horas incluidas del plan sin costo de sala; excedente con tarifa por hora y descuento del plan.
- **RN-08 (`409`):** Cancelación con al menos 2 horas de anticipación (`>= 24h`: cargo `0.00`; entre `2h` y `24h`: `50%` del costo de sala).
- **RN-09 (`409`):** Transiciones válidas: `PENDING -> CONFIRMED | CANCELLED`, `CONFIRMED -> COMPLETED | CANCELLED`.
- **RN-10 (`409`):** Los servicios adicionales solo se modifican en estado `PENDING`.
- **RN-11 (`409`):** Unicidad de nombres, documento, email y usuario.
- **RN-12 (`409`):** Restricciones de borrado ante relaciones activas o históricas.
- **RN-13 (`403`):** Control de acceso por rol y propiedad de datos (`@ownership`).

---

## Seguridad

La aplicación aplica controles alineados con **OWASP Top 10 (2021)**:
- **Autenticación y sesión (A02, A07):** contraseñas con BCrypt (límite de 72 caracteres contra DoS/truncamiento), comparación en tiempo constante contra enumeración de usuarios, protección contra fuerza bruta (`429 RATE_LIMIT`), JWT HS256 con validación de `iss`, `jti`, `exp`, revocación en servidor mediante `POST /auth/logout` e invalidación inmediata de cuentas eliminadas.
- **Control de acceso e integridad de negocio (A01, A04):** autorización declarativa con `@PreAuthorize` y `@ownership`, validación estricta de rangos y longitudes (`@Size`, `@DecimalMax("1.00")`, `@Max`, control de overflow entero) y bloqueo pesimista ante reservas concurrentes.
- **Prevención de inyección y XSS (A03, A05):** consultas JPA/JPQL parametrizadas con escape de comodines `LIKE`, frontend libre de manejadores inline (`addEventListener` delegado + `escapeHtml`), `Content-Security-Policy` estricta con `default-src 'self'; script-src 'self'`, cabeceras `nosniff`, `DENY`, `COOP`, `CORP`, `Referrer-Policy` y `Permissions-Policy`, respuestas de error sin filtración interna y Actuator endurecido.
- **Auditoría (A09):** registro estructurado `SECURITY_AUDIT` con sanitización anti-CRLF para eventos de autenticación, bloqueos, denegaciones `401`/`403`, cambios administrativos sobre miembros y errores inesperados.

El detalle completo de hallazgos, remediaciones y pruebas se encuentra en [`docs/seguridad-owasp.md`](docs/seguridad-owasp.md).

> Para producción: definir `COWORKHUB_JWT_SECRET`, usar HTTPS, sustituir las credenciales de demostración, desactivar `ddl-auto=create`/`import.sql`, restringir Swagger/actuator y añadir rate limiting.

---

## Pruebas y evidencias de funcionamiento

### Pruebas automatizadas

Ejecutar la suite completa (reglas de negocio, integración de API, concurrencia, OpenAPI y seguridad RBAC):

```bash
mvn test
```

### Colección Postman

Importar [`postman/CoWorkHub.postman_collection.json`](postman/CoWorkHub.postman_collection.json) para ejecutar los **14 escenarios de aceptación**. La colección obtiene los tokens y calcula las fechas dinámicamente en la carpeta `00 - Preparación`.

Está pensada para ejecutarse sobre una base recién inicializada (al reiniciar la aplicación, `ddl-auto=create` recrea el esquema y vuelve a cargar la semilla). Con la aplicación en marcha se puede ejecutar también desde la terminal:

```bash
npx newman run postman/CoWorkHub.postman_collection.json \
  --env-var baseUrl=http://localhost:8080
```

### Ejemplos rápidos con `curl`

```bash
# 1. Iniciar sesión
curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d "{\"usuario\":\"ana\",\"contrasena\":\"ana123\"}"

# 2. Consultar disponibilidad (reemplazar <TOKEN> y fecha)
curl -s -H "Authorization: Bearer <TOKEN>" \
  "http://localhost:8080/api/disponibilidad?sedeId=1&fecha=2026-12-12&horaInicio=10:00&horaFin=12:00"

# 3. Consultar consumo mensual propio
curl -s -H "Authorization: Bearer <TOKEN>" \
  "http://localhost:8080/api/miembros/1/consumo"
```

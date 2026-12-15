# Auditoría y Remediación de Seguridad — OWASP Top 10 (2021)

- **Proyecto:** CoWorkHub
- **Fecha:** 2026-12-15
- **Alcance:** código Java (controladores, servicios, repositorios, seguridad JWT, manejo de errores), configuración de Spring Security y Actuator, frontend estático (`index.html`, `styles.css`, `app.js`), dependencias Maven y suite de pruebas automatizadas.
- **Guías de referencia:** `TASK.pdf`, `rubrica.md`, `STATUS.json` y OWASP Top 10 (2021).

---

## Resumen ejecutivo

Se realizó una auditoría integral bajo el estándar **OWASP Top 10 (2021)** y se corrigieron las vulnerabilidades y brechas residuales detectadas sin alterar los contratos funcionales ni los 14 escenarios de aceptación exigidos en `TASK.pdf` y `rubrica.md`:

1. **A01 — Broken Access Control:** Se añadió autorización explícita `@PreAuthorize` en todos los endpoints autenticados, se cerró una omisión de validación de rol en filtros parciales de `GET /api/reservas` (`?salaId=` o `?fecha=` individuales) y se invalidan inmediatamente los JWT de cuentas eliminadas o con rol discrepante en base de datos.
2. **A02 — Cryptographic Failures:** Se reforzó `AppSettingsValidator` para exigir al menos **32 bytes efectivos en UTF-8 (256 bits)** no vacíos para `app.jwt.secret` y un rango válido (`1..1440` min) de expiración; además, `TokenService` y `JwtConfig` emiten y validan `iss` (`coworkhub`), `jti` y `exp` con HS256.
3. **A03 — Injection (SQLi, LIKE Wildcards, XSS, CRLF):**
   - Todas las consultas usan JPA/JPQL parametrizado; además, se escaparon explícitamente los comodines `%`, `_` y `!` (`ESCAPE '!'`) en la búsqueda de miembros por nombre para impedir extracción masiva por comodines `LIKE`.
   - Se eliminaron **todos** los manejadores inline (`onclick`, `onsubmit`) y estilos inline del frontend (`app.js`, `index.html`), sustituyéndolos por delegación con `addEventListener`, escapado completo `escapeHtml` y `rel="noopener noreferrer"`.
   - Se sanitizan `\r`, `\n` y caracteres de control en `SecurityAuditLogger` para impedir **Log Injection (CWE-117)**.
4. **A04 — Insecure Design:** Se añadieron cotas superiores de negocio en todos los DTOs (`@DecimalMax("1.00")` en `PlanRequest.descuentoExcedente` para impedir costos negativos de sala, `@Max(1000)` y `Math.addExact` en cantidades de servicios para evitar desbordamiento entero, `@Size(max=...)` alineado con las columnas JPA) y normalización `trim()` previa a las validaciones de unicidad (`RN-11`).
5. **A05 — Security Misconfiguration:** Gracias a la eliminación de scripts inline, se activó una **Content-Security-Policy estricta** con `default-src 'self'; script-src 'self'`, junto con `Cross-Origin-Opener-Policy: same-origin`, `Cross-Origin-Resource-Policy: same-origin`, `Referrer-Policy: no-referrer`, `Permissions-Policy`, `X-Content-Type-Options: nosniff` y `X-Frame-Options: DENY`. En Actuator se deshabilitó la exposición de variables de entorno (`management.info.env.enabled=false`) y detalles internos de salud (`management.endpoint.health.show-details=never`).
6. **A07 — Identification and Authentication Failures:** Se impuso `@Size(max = 72)` en contraseñas para evitar **DoS por hashing BCrypt de entradas gigantes** y truncamiento silencioso a 72 bytes, se añadió verificación BCrypt en tiempo constante contra un hash señuelo para mitigar enumeración de usuarios por tiempos de respuesta, se implementó protección contra fuerza bruta (`LoginAttemptService`, `429 RATE_LIMIT`) y revocación de tokens en servidor mediante `POST /auth/logout` (`TokenRevocationService`).
7. **A09 — Security Logging and Monitoring Failures:** Se incorporó `SecurityAuditLogger` (`SECURITY_AUDIT`) para registrar inicios de sesión exitosos y fallidos, bloqueos por fuerza bruta (`429`), cierres de sesión, accesos no autenticados (`401`), denegaciones de permisos (`403`), acciones administrativas sobre miembros y errores internos `500`.

---

## Matriz OWASP Top 10 (2021)

| Categoría | Estado final | Controles y correcciones aplicadas |
| --- | --- | --- |
| **A01 — Broken Access Control** | **Corregido y verificado** | `@PreAuthorize` explícito en todos los controladores; evaluación de propiedad `@ownership`; bloqueo de filtros parciales de staff en `/api/reservas`; rechazo inmediato (`401 AUTH`) de tokens cuya cuenta fue eliminada o cuyo rol no coincide en BD. |
| **A02 — Cryptographic Failures** | **Corregido y verificado** | Contraseñas con `BCryptPasswordEncoder`; JWT HS256 con validación de 256 bits reales (`>= 32` bytes UTF-8 no vacíos), validación de `iss=coworkhub`, `jti` y `exp`. |
| **A03 — Injection** | **Corregido y verificado** | Consultas JPA/JPQL parametrizadas; escape `LIKE ... ESCAPE '!'` en filtros de texto; cero manejadores inline en HTML/JS; `escapeHtml` sistemático; sanitización anti-CRLF en logs. |
| **A04 — Insecure Design** | **Corregido y verificado** | `@DecimalMax("1.00")` en descuentos; `@Max` y `Math.addExact` contra overflow entero; `@Size(max=...)` según longitud de columnas JPA; `trim()` antes de unicidad `RN-11`; bloqueo pesimista `PESSIMISTIC_WRITE` en reservas simultáneas (`RN-01`). |
| **A05 — Security Misconfiguration** | **Corregido y verificado** | CSP con `default-src 'self'; script-src 'self'`; cabeceras `COOP`, `CORP`, `nosniff`, `DENY`, `Referrer-Policy` y `Permissions-Policy`; errores estandarizados sin trazas internas; Actuator limitado a `health` (`{"status":"UP"}`) e `info` del reloj (`management.info.env.enabled=false`). |
| **A06 — Vulnerable and Outdated Components** | **Sin vulnerabilidades conocidas** | Verificación en OSV de Spring Boot 4.1.2, Spring Framework 7.0.10, Spring Security 7.1.2, Tomcat 11.0.27, Hibernate 7.4.13, Jackson 3.1.7, MySQL Connector/J 9.7.0, Nimbus JOSE+JWT 10.9.1, SpringDoc 3.2.0, HikariCP 7.0.2 y Logback 1.5.38. |
| **A07 — Identification and Authentication Failures** | **Corregido y verificado** | Límite de 72 caracteres en contraseñas (anti-DoS BCrypt); verificación BCrypt dummy contra enumeración por timing; rate limiting de intentos fallidos (`LoginAttemptService` -> `429 RATE_LIMIT`); revocación de `jti` en `POST /auth/logout` (`TokenRevocationService`). |
| **A08 — Software and Data Integrity Failures** | **Verificado** | DTOs inmutables (`record`) con Bean Validation; sin deserialización polimórfica insegura; sin `eval`/`new Function` ni scripts externos de terceros. |
| **A09 — Security Logging and Monitoring Failures** | **Corregido y verificado** | Logger dedicado `SECURITY_AUDIT` (`SecurityAuditLogger`) para `LOGIN_SUCCESS`, `LOGIN_FAILURE`, `LOGIN_RATE_LIMITED`, `LOGOUT`, `AUTH_REQUIRED`, `ACCESS_DENIED`, `ADMIN_ACTION` y `UNEXPECTED_ERROR`, con sanitización anti-CRLF. |
| **A10 — Server-Side Request Forgery (SSRF)** | **No aplica / Seguro** | El backend no realiza peticiones HTTP salientes ni procesa URLs suministradas por usuarios. |

---

## Recomendaciones adicionales para despliegue en producción

Los valores por defecto de desarrollo permiten ejecutar la evaluación académica con `mvn spring-boot:run` según `TASK.pdf`. Para un entorno productivo real se recomienda:

1. Definir `COWORKHUB_JWT_SECRET` mediante gestor de secretos con un valor aleatorio de alta entropía (>= 32 bytes) y servir todo el tráfico exclusivamente bajo **HTTPS / TLS** (añadiendo HSTS en el proxy inverso o servidor).
2. Desactivar `spring.jpa.hibernate.ddl-auto=create` y `spring.sql.init.mode=always`, empleando migraciones versionadas (`ddl-auto=validate`) sin credenciales de demostración.
3. Si se despliegan múltiples réplicas detrás de un balanceador, respaldar `LoginAttemptService` y `TokenRevocationService` en un almacén compartido (por ejemplo, Redis) y restringir el acceso público a Swagger UI.

---

## Verificación automatizada

```bash
# Ejecutar toda la suite (reglas de negocio, concurrencia, E2E, OpenAPI y pruebas OWASP Top 10)
mvn test
```

Pruebas de seguridad verificadas en `SecurityRbacIntegrationTest`:
- Autenticación obligatoria en rutas protegidas y rechazo de tokens alterados, revocados (`POST /auth/logout`), con `role` forjado o pertenecientes a cuentas eliminadas (`401 AUTH`).
- Control de acceso por rol (`ADMIN`, `RECEPTIONIST`, `MEMBER`), propiedad de recursos (`@ownership`) y bloqueo de filtros parciales de reservas (`403 RN-13` / `400 VALIDATION`).
- Payloads de inyección SQL en login, parámetros numéricos y filtros de texto, así como escape literal de comodines `%` y `_` en búsquedas `LIKE`.
- Transporte seguro de payloads XSS como JSON con `X-Content-Type-Options: nosniff`, ausencia total de manejadores inline (`onclick`, `onsubmit`, `style`) en el frontend y presencia de `script-src 'self'` en `Content-Security-Policy`.
- Rechazo de contraseñas mayores a 72 caracteres, validación de límites de descuento (`<= 1.00`), normalización de espacios en unicidad (`RN-11`), bloqueo `429 RATE_LIMIT` ante fuerza bruta y sanitización anti-CRLF en `SECURITY_AUDIT`.

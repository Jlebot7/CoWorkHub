# Auditoría de seguridad — OWASP Top 10 (2021)

- **Proyecto:** CoWorkHub
- **Fecha:** 2026-12-15
- **Alcance:** código Java, configuración de Spring Security, frontend estático, dependencias Maven y pruebas automatizadas.
- **Método:** revisión estática de la superficie de ataque, búsqueda de patrones inseguros, pruebas de integración con payloads y consulta de vulnerabilidades conocidas a OSV.

## Resumen ejecutivo

No se encontraron consultas SQL construidas dinámicamente ni puntos de inyección SQL. Todas las consultas usan Spring Data JPA (métodos derivados o JPQL con parámetros nombrados); la única sentencia JDBC es la constante `SELECT CURDATE()` de `ClockConfig`.

Se identificó **un XSS almacenado** en el frontend: el nombre de un miembro se interpolaba dentro de un atributo `onclick` con un escape de JavaScript insuficiente. Un nombre que contuviera una comilla doble podía cerrar el atributo e inyectar un manejador de eventos. El vector fue eliminado y se añadió una prueba de regresión.

También se endurecieron las respuestas de error (ya no reflejan detalles internos), se añadieron cabeceras defensivas y se incorporaron pruebas con payloads de inyección SQL/XSS. Las 19 dependencias principales consultadas en OSV no presentan vulnerabilidades conocidas para las versiones resueltas.

## Resultado por categoría

| Categoría | Resultado | Evidencia principal |
| --- | --- | --- |
| A01 — Broken Access Control | Sin hallazgos | RBAC con `@PreAuthorize` y evaluación de propiedad `@ownership`; pruebas de IDOR en `SecurityRbacIntegrationTest`. |
| A02 — Cryptographic Failures | Sin hallazgos; riesgo de despliegue | Contraseñas con BCrypt; JWT HS256 con secreto de mínimo 32 caracteres y expiración de 60 minutos. |
| A03 — Injection | SQLi no encontrada; XSS corregido | Repositorios JPA parametrizados; salida HTML escapada; se eliminó la interpolación insegura en `app.js`. |
| A04 — Insecure Design | Sin hallazgos | Reglas de negocio, límites de plan, bloqueo pesimista y validación de transiciones. |
| A05 — Security Misconfiguration | Endurecido | Errores genéricos, cabeceras CSP/Referrer-Policy/Permissions-Policy, actuator limitado a `health`/`info`. |
| A06 — Vulnerable and Outdated Components | Sin hallazgos | Consulta OSV de Spring Boot, Spring Framework, Spring Security, Tomcat, Hibernate, Jackson, MySQL, Nimbus, Logback, Log4j, SnakeYAML, Commons Lang, SpringDoc, Swagger, HikariCP y Lombok. |
| A07 — Identification and Authentication Failures | Sin hallazgos críticos; riesgo residual | BCrypt, mensajes de login genéricos, JWT firmado y con expiración; no hay rate limiting ni bloqueo de cuenta. |
| A08 — Software and Data Integrity Failures | Sin hallazgos | Sin deserialización polimórfica, sin `eval`, sin carga de artefactos en tiempo de ejecución; dependencias desde Maven Central. |
| A09 — Security Logging and Monitoring Failures | Riesgo residual | No se registran intentos fallidos de autenticación ni denegaciones de acceso. |
| A10 — Server-Side Request Forgery | No aplica | La aplicación no realiza peticiones HTTP salientes ni carga URL proporcionadas por el usuario. |

## Detalle de los controles verificados

### Inyección SQL

- No hay `nativeQuery`, `createNativeQuery`, `JdbcTemplate`, `EntityManager.createQuery` con concatenación ni `Statement` con entrada de usuario.
- Los filtros (`nombre`, `estado`, `sedeId`, `miembroId`, fechas) se enlazan como parámetros de JPA; los tipos numéricos y enum se convierten antes de llegar a la consulta.
- El filtro `nombre` usa `ContainingIgnoreCase`, que genera un `LIKE` parametrizado. Los caracteres `%` y `_` actúan como comodines de `LIKE`, no como sintaxis SQL.
- `ClockConfig` ejecuta únicamente la constante `SELECT CURDATE()` sin interpolación.

Pruebas añadidas en `SecurityRbacIntegrationTest`:

- Login con `admin' OR '1'='1` y `admin'--` responde `401`.
- `GET /api/miembros?nombre=' OR '1'='1` devuelve una lista vacía, no todos los registros.
- `sedeId=1 OR 1=1` y un `id` de reserva con el mismo payload responden `400` por conversión de tipo.

### XSS

- `app.js` escapa con `escapeHtml` los nombres, ciudades, direcciones, documentos, planes y servicios antes de insertarlos con `innerHTML`.
- Los mensajes se muestran con `textContent` (`showToast`, datos del usuario).
- **Hallazgo corregido:** `viewMemberUsage(${m.id}, '${escapeJs(m.nombre)}')` interpolaba el nombre en un `onclick`. `escapeJs` solo escapaba `'` y `\`, no `"`, por lo que un nombre como `"><img src=x onerror=alert(1)>` podía inyectar atributos HTML. Ahora el manejador recibe solo el id numérico y el nombre se obtiene del estado ya cargado.
- Se añadió una prueba que verifica que `app.js` no vuelve a interpolar nombres en manejadores inline.
- La CSP añadida restringe `object-src`, `base-uri`, `frame-ancestors` y `form-action`. No se declara `script-src` porque la interfaz usa manejadores inline; una CSP estricta requeriría migrarlos a escuchadores registrados con `addEventListener`.

### Autenticación y sesión

- Contraseñas almacenadas con `BCryptPasswordEncoder`.
- Login con mensaje único para usuario inexistente o contraseña incorrecta.
- JWT firmado con HS256; el decodificador fija el algoritmo y valida `exp`.
- Token en `sessionStorage` y enviado en `Authorization: Bearer`; no se usan cookies de sesión.
- `CSRF` está deshabilitado de forma justificada: la API es stateless y no autentica con cookies.
- No hay CORS cruzado configurado; el frontend se sirve desde el mismo origen.

### Autorización

- `ADMIN` y `RECEPTIONIST` gestionan catálogos, miembros y reservas según su rol.
- `MEMBER` solo puede consultar/crear/cancelar sus propios recursos.
- La propiedad se valida tanto en anotaciones `@PreAuthorize` como en el servicio (`assertCanView`, `assertCanManage`, `resolveMemberId`).
- La creación de miembros fuerza el rol `MEMBER`; el rol no es asignable desde la API.

### Errores y cabeceras

- `GlobalExceptionHandler` ya no incluye `ex.getMessage()` ni rutas internas en respuestas `400`, `401`, `404` y `405`.
- Los errores inesperados responden `500` con un mensaje genérico.
- Cabeceras activas: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Cache-Control` con `no-store`, `Referrer-Policy: no-referrer`, `Permissions-Policy` y CSP parcial.

## Dependencias

Consulta realizada contra `https://api.osv.dev/v1/query` para las versiones resueltas por Maven:

| Componente | Versión | Resultado |
| --- | --- | --- |
| Spring Boot | 4.1.2 | Sin vulnerabilidades conocidas |
| Spring Framework | 7.0.10 | Sin vulnerabilidades conocidas |
| Spring Security | 7.1.2 | Sin vulnerabilidades conocidas |
| Tomcat Embed | 11.0.27 | Sin vulnerabilidades conocidas |
| Hibernate ORM | 7.4.13.Final | Sin vulnerabilidades conocidas |
| Jackson (3.x / 2.x) | 3.1.7 / 2.21.7 | Sin vulnerabilidades conocidas |
| MySQL Connector/J | 9.7.0 | Sin vulnerabilidades conocidas |
| Nimbus JOSE+JWT | 10.9.1 | Sin vulnerabilidades conocidas |
| Logback | 1.5.38 | Sin vulnerabilidades conocidas |
| Log4j API | 2.25.5 | Sin vulnerabilidades conocidas |
| SnakeYAML | 2.6 | Sin vulnerabilidades conocidas |
| Commons Lang | 3.20.0 | Sin vulnerabilidades conocidas |
| SpringDoc / Swagger | 3.2.0 / 2.2.55 | Sin vulnerabilidades conocidas |
| HikariCP | 7.0.2 | Sin vulnerabilidades conocidas |
| Lombok | 1.18.48 | Sin vulnerabilidades conocidas |

## Riesgos residuales y recomendaciones de producción

Estos puntos no bloquean la entrega académica, pero deben atenderse antes de un despliegue real:

1. **Secreto JWT por defecto:** `COWORKHUB_JWT_SECRET` tiene un valor de desarrollo conocido. En producción debe definirse un secreto aleatorio de al menos 32 caracteres y rotarse.
2. **Credenciales de demostración:** `import.sql` y el README publican usuarios y contraseñas de prueba. No deben existir en producción.
3. **Esquema y semilla automáticos:** `spring.jpa.hibernate.ddl-auto=create` y `spring.sql.init.mode=always` recrean la base en cada arranque. En producción usar migraciones y `ddl-auto=validate`.
4. **Sin rate limiting ni bloqueo de cuenta:** añadir límite de intentos por usuario/IP para reducir fuerza bruta y rociado de credenciales.
5. **Sin revocación de tokens:** el logout es local; un token robado sigue siendo válido hasta su expiración. Considerar lista de revocación o tokens de corta duración con refresh.
6. **Sin auditoría de seguridad:** registrar intentos fallidos, denegaciones `403` y cambios administrativos.
7. **Swagger y actuator públicos:** son requisito de la entrega; en producción conviene restringirlos o deshabilitarlos.
8. **CSP parcial:** al no declarar `script-src`, no mitiga por sí sola una futura inyección de scripts inline. La mitigación principal es el escape de salida y, a futuro, migrar los manejadores inline a `addEventListener` para habilitar una CSP estricta.

## Reproducción

```bash
# Suite completa (incluye las pruebas de inyección y cabeceras)
mvn test

# Búsqueda de patrones de inyección SQL
rg -n "nativeQuery|createNativeQuery|JdbcTemplate|createStatement|executeQuery" src/main/java

# Búsqueda de sumideros DOM
rg -n "innerHTML|outerHTML|insertAdjacentHTML|eval\\(|new Function" src/main/resources/static
```

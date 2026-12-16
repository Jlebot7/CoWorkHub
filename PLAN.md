# Plan de implementación — CoWorkHub

> Hoja de ruta basada en `TASK.pdf` para construir y entregar la aplicación de gestión de una red de coworking.

## 1. Objetivo

Construir una aplicación web full stack para administrar miembros, sedes, salas, equipamientos, servicios adicionales, planes de membresía y reservas, con estas garantías:

- Evitar reservas solapadas para una misma sala.
- Controlar el consumo mensual de horas de cada miembro.
- Aplicar una regla uniforme de cobro por cancelación.
- Restringir funcionalidades y datos según el rol y la propiedad del recurso.
- Ofrecer una interfaz web y una API REST documentada con Swagger/OpenAPI, Postman y `curl`.

**Stack:** Java 21, Spring Boot 4.1.x, Maven, Spring Data JPA, Spring Security con JWT, MySQL 8, HTML, CSS y JavaScript vanilla servido por Spring Boot.

---

## 2. Resultado esperado

Una sola aplicación Spring Boot que:

1. Exponga una API REST en `http://localhost:8080`.
2. Sirva el frontend estático desde `src/main/resources/static/`.
3. Persista la información en MySQL 8.
4. Inicialice datos de prueba desde `src/main/resources/import.sql` (y mantenga `migration.sql` como respaldo solicitado).
5. Documente la API en Swagger UI (`/doc/swagger-ui.html`) y en `docs/openapi.json`.
6. Incluya una colección Postman con los 14 escenarios de aceptación.
7. Se pueda ejecutar con `mvn spring-boot:run` y validar con `mvn test`.

---

## 3. Arquitectura

Aplicación en capas dentro del paquete base `com.coworkhub`:

```text
src/main/java/com/coworkhub
├── CoWorkHubApplication.java
├── config/          Configuración general, reloj, JWT, OpenAPI y seguridad
├── security/        Token JWT, usuario actual, handlers 401/403 y ownership
├── persistence/
│   ├── entity/      Entidades JPA y enums del dominio
│   └── repository/  Repositorios Spring Data
├── business/
│   ├── dto/         Request/response records y validaciones
│   ├── exception/   Excepciones de negocio
│   ├── service/     Interfaces de servicios
│   ├── service/impl Implementaciones y transacciones
│   └── support/     Reglas, cálculos, mappers y utilidades de tiempo
└── presentation/
    ├── controller/  Endpoints REST
    └── advice/      Manejo global de errores
```

**Flujo de una petición:** controlador → servicio → repositorio → MySQL. Los controladores no contienen reglas de negocio; las reglas viven en servicios y clases de soporte.

**Decisiones clave:**

- `Clock` inyectado para que RN-03 y RN-08 sean deterministas en pruebas.
- Bloqueo pesimista al crear reservas para evitar solapamientos por concurrencia.
- Respuestas y errores con un contrato uniforme.
- Frontend sin build de Node: HTML, CSS y JavaScript estáticos consumen la misma API.

---

## 4. Modelo de datos

Usar entidades y tablas en inglés, con `@Table(name = "...")` explícito.

| Entidad | Tabla | Campos principales | Relaciones |
| --- | --- | --- | --- |
| `Location` | `locations` | `id`, `name`, `city`, `address`, `openingTime`, `closingTime` | 1:N con `Room` |
| `Room` | `rooms` | `id`, `name`, `type`, `capacity`, `hourlyRate`, `active`, `location` | N:1 con `Location`; N:M con `Equipment` |
| `Equipment` | `equipment` | `id`, `name` | N:M con `Room` |
| `AdditionalService` | `additional_services` | `id`, `name`, `unitPrice` | 1:N con `BookingItem` |
| `MembershipPlan` | `membership_plans` | `id`, `name`, `includedHoursPerMonth`, `overageDiscount`, `maxActiveBookings` | 1:N con `Member` |
| `Member` | `members` | `id`, `documentNumber`, `fullName`, `email`, `status`, `plan`, `userAccount` | N:1 con `MembershipPlan`; 1:1 opcional con `UserAccount`; 1:N con `Booking` |
| `UserAccount` | `user_accounts` | `id`, `username`, `password`, `role` | 1:1 opcional con `Member` |
| `Booking` | `bookings` | `id`, `startTime`, `endTime`, `attendees`, `status`, costos y tarifa de cancelación | N:1 con `Room` y `Member`; 1:N con `BookingItem` |
| `BookingItem` | `booking_items` | `id`, `quantity`, `appliedUnitPrice` | N:1 con `Booking` y `AdditionalService` |

**Enums:** `Role` (`ADMIN`, `RECEPTIONIST`, `MEMBER`), `MemberStatus` (`ACTIVE`, `SUSPENDED`), `RoomType` y `BookingStatus` (`PENDING`, `CONFIRMED`, `CANCELLED`, `COMPLETED`).

**Restricciones:** documento, email y usuario únicos; nombre de sede/equipamiento/servicio/plan único; sala única por sede; un ítem por servicio y reserva. Las cuentas de empleados no tienen `Member` ni plan.

---

## 5. API REST

Base: `http://localhost:8080`. Todo excepto los endpoints públicos requiere `Authorization: Bearer <token>`.

### Autenticación y plataforma

| Método | Ruta | Acceso | Propósito |
| --- | --- | --- | --- |
| `POST` | `/auth/login` | Público | Autenticar y devolver JWT |
| `GET` | `/auth/perfil` | Autenticado | Consultar usuario, rol y miembro asociado |
| `GET` | `/actuator/health` | Público | Estado de la aplicación |
| `GET` | `/actuator/info` | Público | Información de la aplicación |

### Catálogos (RF-01)

Recursos: `/api/sedes`, `/api/salas`, `/api/equipamientos`, `/api/servicios-adicionales` y `/api/planes`.

Cada recurso implementa:

- `GET /` — listar, autenticado.
- `GET /{id}` — obtener, autenticado.
- `POST /` — crear, solo `ADMIN`.
- `PUT /{id}` — actualizar, solo `ADMIN`.
- `DELETE /{id}` — eliminar, solo `ADMIN`, respetando RN-12.

### Miembros

| Método | Ruta | Acceso |
| --- | --- | --- |
| `GET` | `/api/miembros` | `ADMIN`, `RECEPTIONIST` |
| `GET` | `/api/miembros/{id}` | Roles anteriores o el propio `MEMBER` |
| `POST` | `/api/miembros` | `ADMIN`, `RECEPTIONIST`; crea `Member` y `UserAccount` |
| `PUT` | `/api/miembros/{id}` | `ADMIN`, `RECEPTIONIST` |
| `PATCH` | `/api/miembros/{id}/suspender` | `ADMIN`, `RECEPTIONIST` |
| `PATCH` | `/api/miembros/{id}/activar` | `ADMIN`, `RECEPTIONIST` |
| `DELETE` | `/api/miembros/{id}` | `ADMIN`, `RECEPTIONIST`; responde `200` sin cuerpo y aplica RN-12 |
| `GET` | `/api/miembros/{id}/consumo` | Roles anteriores o el propio `MEMBER` |

### Disponibilidad

| Método | Ruta | Acceso | Parámetros |
| --- | --- | --- | --- |
| `GET` | `/api/disponibilidad` | Autenticado | `sedeId`, `fecha`, `horaInicio`, `horaFin`, `capacidadMinima`, `equipamientoIds` |

Devuelve las salas activas libres en el rango solicitado que cumplen capacidad y equipamiento.

### Reservas

| Método | Ruta | Acceso |
| --- | --- | --- |
| `POST` | `/api/reservas` | `MEMBER` solo para sí mismo; `ADMIN`/`RECEPTIONIST` para cualquier miembro |
| `GET` | `/api/reservas` | `MEMBER` ve solo las propias; empleados pueden filtrar por miembro, sala, estado y fechas |
| `GET` | `/api/reservas/{id}` | Propietario o empleados autorizados |
| `POST` | `/api/reservas/{id}/servicios` | Propietario o empleados autorizados; solo `PENDING` |
| `DELETE` | `/api/reservas/{id}/servicios/{servicioId}` | Propietario o empleados autorizados; solo `PENDING` |
| `POST` | `/api/reservas/{id}/confirmar` | `ADMIN`, `RECEPTIONIST` |
| `POST` | `/api/reservas/{id}/cancelar` | Propietario o empleados autorizados |
| `POST` | `/api/reservas/{id}/completar` | `ADMIN`, `RECEPTIONIST` |

### Contrato de error

Todos los errores deben devolver el mismo cuerpo:

```json
{
  "error": "La sala ya está reservada en ese horario",
  "codigo": "RN-01",
  "timestamp": "2030-06-03T13:00:00Z"
}
```

Códigos HTTP previstos: `400` validación, `401` no autenticado, `403` rol/propiedad, `404` no encontrado y `409` para conflictos de unicidad, solapamientos y cualquier violación de regla de negocio (Tabla 11).

---

## 6. Reglas de negocio

| Regla | Implementación esperada | HTTP |
| --- | --- | --- |
| RN-01 | No solapar reservas `PENDING`/`CONFIRMED` de la misma sala; usar bloqueo pesimista y validar dentro de la transacción | `409` |
| RN-02 | Duración entre 30 min y 8 h, mismo día, inicio/fin en `:00` o `:30` | `409` |
| RN-03 | Reserva futura con al menos 1 h de anticipación y dentro del horario de la sede; usar `Clock` | `409` |
| RN-04 | Sala activa y asistentes ≤ capacidad | `409` |
| RN-05 | Miembro `SUSPENDED` no puede reservar | `409` |
| RN-06 | No superar el máximo de reservas activas futuras del plan | `409` |
| RN-07 | Las horas incluidas del plan son gratuitas; el excedente se cobra a la tarifa de sala con el descuento del plan | — |
| RN-08 | Cancelar con al menos 2 h de anticipación: ≥ 24 h sin cargo; entre 2 h y 24 h, 50 % del costo de sala | `409` fuera de plazo |
| RN-09 | Transiciones válidas: `PENDING -> CONFIRMED/CANCELLED`, `CONFIRMED -> COMPLETED/CANCELLED` | `409` |
| RN-10 | Servicios adicionales solo modificables en `PENDING` | `409` |
| RN-11 | Unicidad de nombre, documento, email y usuario | `409` |
| RN-12 | No borrar recursos con relaciones activas o históricas | `409` |
| RN-13 | RBAC y ownership: un `MEMBER` solo accede a sus datos | `403` |

**Cálculos:** centralizar horas, costos, consumo mensual y tarifa de cancelación en clases de soporte testeables. No usar `LocalDateTime.now()` directamente.

---

## 7. Seguridad

1. Login con usuario/contraseña y BCrypt.
2. Emisión de JWT firmado con HMAC-SHA256; claims mínimos: usuario, rol y `miembroId` cuando aplique.
3. Filtro de recursos OAuth2/JWT en Spring Security, sesiones stateless y CSRF deshabilitado para la API.
4. Endpoints públicos: login, Swagger/OpenAPI, frontend estático, health e info.
5. Autorización por rol con `@PreAuthorize`.
6. Ownership con un bean evaluador (`@ownership`) para miembros, reservas y consumo.
7. Respuestas JSON uniformes para `401` y `403`.
8. Configuración por variables de entorno; el secreto JWT de desarrollo no debe usarse en producción.

---

## 8. Datos iniciales

`src/main/resources/import.sql` debe cargar, como mínimo:

- 2 sedes con horarios.
- 6 salas: activas, inactiva, de diferentes tipos, capacidades y tarifas.
- 4 equipamientos y sus asociaciones con salas.
- 4 servicios adicionales.
- 3 planes con horas incluidas, descuento de excedente y máximo de reservas activas.
- 4 cuentas: `admin`, `recepcion`, `ana`, `carlos`, con contraseñas BCrypt.
- 5 miembros: 2 con cuenta (`Ana Gómez`, `Carlos Ruiz`), 1 suspendida (`Lucía Méndez`) y 2 sin cuenta (`Mateo Silva`, `Sofía Vargas`).
- 15 reservas en distintos estados, con ítems de servicios y fechas calculadas con funciones de MySQL (`CURDATE()`, `INTERVAL`) para que sigan siendo válidas con el tiempo.

Orden obligatorio: sedes → equipamientos/salas → relación sala-equipamiento → servicios/planes → cuentas → miembros → reservas → ítems. Cada sentencia en una línea y terminada en `;`.

Mantener `migration.sql` con la misma estructura y datos para cumplir el entregable solicitado.

---

## 9. Frontend

Aplicación estática de una sola página en `src/main/resources/static/`:

- `index.html`: login y shell con pestañas.
- `css/styles.css`: diseño responsive, tarjetas, formularios, tablas y estados.
- `js/app.js`: cliente de la API, manejo de JWT, renderizado y control de visibilidad por rol.

Vistas mínimas:

1. Login y cierre de sesión.
2. Consulta de disponibilidad con filtros.
3. Creación y listado de reservas.
4. Detalle/cancelación, confirmación, finalización y servicios adicionales.
5. Miembros: alta, edición, suspensión, activación y consumo mensual.
6. Catálogos: sedes, salas, equipamientos, servicios y planes.
7. Mensajes de error y estados de carga.

El menú y las acciones deben ocultarse o bloquearse según el rol; la seguridad real siempre se valida en el backend.

---

## 10. Fases de implementación

### Fase 0 — Preparación

- Verificar Java 21, Maven 3.9+ y MySQL 8 o Docker.
- Crear la base `coworkhub` y el usuario `coworkhub`.
- Definir variables de entorno y configuración local.
- Inicializar Git y `.gitignore`.

### Fase 1 — Proyecto base

- Crear `pom.xml` con Spring Web MVC, Data JPA, Validation, Security, OAuth2 Resource Server, Actuator, MySQL, Lombok, SpringDoc, H2 para pruebas.
- Crear `CoWorkHubApplication`.
- Configurar `application.properties`, perfiles de prueba y conexión MySQL.
- Verificar arranque y health check.

### Fase 2 — Modelo JPA y esquema

- Implementar enums y entidades con nombres de tabla explícitos.
- Definir relaciones, cascadas, unicidad y restricciones.
- Crear repositorios Spring Data, incluyendo consultas de solapamiento, consumo y disponibilidad.
- Configurar `ddl-auto=create` y `import.sql`.

### Fase 3 — Contratos y DTOs

- Crear requests/responses como records.
- Añadir validaciones Bean Validation.
- Implementar mappers y respuestas de error.
- Definir interfaces de servicios.

### Fase 4 — Lógica de negocio

- Implementar CRUD de catálogos y miembros.
- Implementar disponibilidad.
- Implementar creación, consulta, servicios y transiciones de reservas.
- Implementar RN-01 a RN-13.
- Implementar cálculo de consumo, costos y cancelación con `Clock`.
- Añadir bloqueo pesimista para concurrencia.

### Fase 5 — Errores y validación

- Implementar excepciones de negocio, no encontrado y prohibido.
- Añadir `GlobalExceptionHandler`.
- Unificar el cuerpo `{error, codigo, timestamp}`.
- Mapear validaciones, conflictos y errores de integridad.

### Fase 6 — Seguridad

- Configurar BCrypt, login y emisión JWT.
- Configurar filtro JWT, roles y endpoints públicos.
- Implementar `OwnershipEvaluator`.
- Añadir handlers JSON de `401`/`403`.
- Probar RBAC y ownership.

### Fase 7 — Controladores y OpenAPI

- Implementar controladores REST.
- Añadir anotaciones OpenAPI y configuración de Swagger.
- Verificar códigos HTTP y ejemplos.
- Exportar `docs/openapi.json`.

### Fase 8 — Frontend

- Maquetar login y shell.
- Implementar cliente API y manejo de token.
- Implementar las vistas y acciones por rol.
- Añadir validaciones de formulario y mensajes de error.

### Fase 9 — Pruebas y escenarios

- Pruebas unitarias de reglas, cálculos y reloj.
- Pruebas de integración de API con H2 en modo MySQL.
- Pruebas de concurrencia para dos reservas simultáneas sobre la misma sala.
- Pruebas de seguridad RBAC/ownership.
- Pruebas de OpenAPI y catálogos.
- Ejecutar los 14 escenarios de Postman.

### Fase 10 — Documentación y entrega

- Completar `README.md`: descripción, tecnologías, requisitos, instalación, variables, ejecución, roles, Swagger y evidencias.
- Verificar `import.sql` y `migration.sql`.
- Exportar OpenAPI y validar la colección Postman.
- Revisar que el proyecto arranque limpio con MySQL.
- Preparar la entrega en GitHub.

---

## 11. Escenarios de aceptación

La colección Postman debe cubrir, en este orden:

1. Autenticación y plataforma.
2. Catálogos y CRUD autorizado.
3. Registro de miembro con cuenta, suspensión, activación y consumo.
4. Disponibilidad por sede, fecha, horario y equipamiento.
5. Creación de reserva válida.
6. RN-01: solapamiento → `409`.
7. RN-02/RN-03: duración u horario inválido → `409`.
8. RN-04: sala inactiva o capacidad excedida → `409`.
9. RN-05/RN-06: miembro suspendido o tope de reservas → `409`.
10. RN-07: cálculo de excedente con descuento.
11. RN-08: cancelación fuera de plazo y con cargo del 50 %.
12. RN-09/RN-10: transiciones y edición de servicios.
13. RN-11/RN-12: unicidad y restricciones de borrado → `409`.
14. RN-13: sin token `401`; acceso a datos ajenos o rol insuficiente `403`.

Cada escenario debe incluir aserciones de estado HTTP, código de error y campos relevantes.

---

## 12. Verificación y definición de terminado

### Comandos

```bash
mvn test
mvn spring-boot:run
```

### Checklist

- [ ] La aplicación arranca con MySQL y ejecuta `import.sql`.
- [ ] `mvn test` pasa completo.
- [ ] Login funciona para `ADMIN`, `RECEPTIONIST` y `MEMBER`.
- [ ] Los catálogos respetan roles y restricciones de borrado.
- [ ] Se crea un miembro con su cuenta en una sola operación.
- [ ] La disponibilidad excluye salas ocupadas e inactivas.
- [ ] Las reservas válidas calculan costos y consumo correctamente.
- [ ] RN-01 a RN-13 tienen pruebas o escenarios reproducibles.
- [ ] No se puede acceder a datos de otro miembro.
- [ ] Swagger UI y `docs/openapi.json` están disponibles.
- [ ] La colección Postman contiene los 14 escenarios.
- [ ] `README.md` permite ejecutar el proyecto desde cero.
- [ ] El repositorio no contiene `target/`, `.idea/`, secretos ni datos locales.

---

## 13. Riesgos y mitigaciones

| Riesgo | Mitigación |
| --- | --- |
| Reservas simultáneas que superan la validación | Bloqueo pesimista y validación dentro de la transacción |
| Diferencias entre H2 y MySQL | Probar con MySQL real antes de entregar; usar modo MySQL en pruebas |
| Fechas de `import.sql` que quedan en el pasado | Calcular fechas con `CURDATE()` e intervalos |
| Zona horaria inconsistente | Configurar `America/Bogota` en aplicación, JDBC y pruebas |
| Reglas de negocio dispersas | Centralizar en servicios y clases de soporte |
| Tokens o secretos expuestos | Variables de entorno y secreto de desarrollo solo local |
| Errores con formatos distintos | `GlobalExceptionHandler` y contrato único |
| Frontend con acciones no autorizadas | Ocultar por rol y validar siempre en backend |

---

## 14. Estrategia de commits

El historial se construirá con **un commit independiente por archivo**, usando Conventional Commits. No se agruparán varios archivos en un mismo commit.

Tipos permitidos:

- `feat`: funcionalidad nueva.
- `fix`: corrección.
- `test`: pruebas y colecciones de pruebas.
- `docs`: documentación y especificaciones.
- `chore`: configuración y mantenimiento.
- `build`: Maven y dependencias.
- `refactor`: reorganización sin cambio funcional.

Ejemplos:

```text
chore: add Git ignore rules
build: add Maven project configuration
feat(domain): add Location entity
feat(persistence): add BookingRepository
feat(api): add ReservaController
feat(ui): add booking management script
test(security): add RBAC integration tests
docs: add implementation plan
docs(api): add OpenAPI specification
```

El orden recomendado es: configuración → dominio → persistencia → DTOs → reglas de negocio → seguridad → API → frontend → pruebas → documentación.

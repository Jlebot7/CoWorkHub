package com.coworkhub.security;

import com.coworkhub.persistence.entity.Location;
import com.coworkhub.persistence.entity.Member;
import com.coworkhub.persistence.entity.MemberStatus;
import com.coworkhub.persistence.entity.MembershipPlan;
import com.coworkhub.persistence.entity.Role;
import com.coworkhub.persistence.entity.Room;
import com.coworkhub.persistence.entity.RoomType;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.AdditionalServiceRepository;
import com.coworkhub.persistence.repository.BookingRepository;
import com.coworkhub.persistence.repository.EquipmentRepository;
import com.coworkhub.persistence.repository.LocationRepository;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.MembershipPlanRepository;
import com.coworkhub.persistence.repository.RoomRepository;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = {"app.reloj.modo=demo", "app.reloj.hora-demo=08:00"})
class SecurityRbacIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtEncoder jwtEncoder;
    @Autowired private LoginAttemptService loginAttemptService;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private LocationRepository locationRepository;
    @Autowired private EquipmentRepository equipmentRepository;
    @Autowired private AdditionalServiceRepository additionalServiceRepository;
    @Autowired private MembershipPlanRepository membershipPlanRepository;

    private Member ana;
    private Member carlos;
    private Room room;
    private MembershipPlan plan;
    private LocalDate demoDate;

    @BeforeEach
    void setUp() {
        loginAttemptService.clearAll();
        bookingRepository.deleteAll();
        memberRepository.deleteAll();
        userAccountRepository.deleteAll();
        roomRepository.deleteAll();
        locationRepository.deleteAll();
        equipmentRepository.deleteAll();
        additionalServiceRepository.deleteAll();
        membershipPlanRepository.deleteAll();

        demoDate = LocalDate.now(ZoneId.of("America/Bogota"));

        plan = new MembershipPlan();
        plan.setName("Pro");
        plan.setIncludedHoursPerMonth(10);
        plan.setOverageDiscount(new BigDecimal("0.20"));
        plan.setMaxActiveBookings(3);
        plan = membershipPlanRepository.save(plan);

        Location loc = new Location();
        loc.setName("Sede Norte");
        loc.setCity("Bogotá");
        loc.setAddress("Cra 15 # 93-40");
        loc.setOpeningTime(LocalTime.of(7, 0));
        loc.setClosingTime(LocalTime.of(21, 0));
        loc = locationRepository.save(loc);

        room = new Room();
        room.setName("Sala 1");
        room.setType(RoomType.MEETING_ROOM);
        room.setCapacity(8);
        room.setHourlyRate(new BigDecimal("40.00"));
        room.setActive(true);
        room.setLocation(loc);
        room = roomRepository.save(room);

        UserAccount adminAcc = new UserAccount();
        adminAcc.setUsername("admin");
        adminAcc.setPassword(passwordEncoder.encode("admin123"));
        adminAcc.setRole(Role.ADMIN);
        userAccountRepository.save(adminAcc);

        UserAccount recepAcc = new UserAccount();
        recepAcc.setUsername("recepcion");
        recepAcc.setPassword(passwordEncoder.encode("recep123"));
        recepAcc.setRole(Role.RECEPTIONIST);
        userAccountRepository.save(recepAcc);

        UserAccount anaAcc = new UserAccount();
        anaAcc.setUsername("ana");
        anaAcc.setPassword(passwordEncoder.encode("ana123"));
        anaAcc.setRole(Role.MEMBER);

        ana = new Member();
        ana.setDocumentNumber("101");
        ana.setFullName("Ana Gómez");
        ana.setEmail("ana@test.com");
        ana.setStatus(MemberStatus.ACTIVE);
        ana.setPlan(plan);
        ana.setUserAccount(anaAcc);
        ana = memberRepository.save(ana);

        UserAccount carlosAcc = new UserAccount();
        carlosAcc.setUsername("carlos");
        carlosAcc.setPassword(passwordEncoder.encode("carlos123"));
        carlosAcc.setRole(Role.MEMBER);

        carlos = new Member();
        carlos.setDocumentNumber("102");
        carlos.setFullName("Carlos Ruiz");
        carlos.setEmail("carlos@test.com");
        carlos.setStatus(MemberStatus.ACTIVE);
        carlos.setPlan(plan);
        carlos.setUserAccount(carlosAcc);
        carlos = memberRepository.save(carlos);
    }

    private String login(String user, String pass) throws Exception {
        String resp = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario":"%s","contrasena":"%s"}
                                """.formatted(user, pass)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resp, "$.token");
    }

    @Test
    void publicEndpointsAreAccessibleWithoutTokenAndProtectedRequireAuth() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/info")).andExpect(status().isOk());
        mockMvc.perform(get("/")).andExpect(status().isOk());

        mockMvc.perform(get("/api/sedes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("AUTH"));
    }

    @Test
    void receptionistCannotManageCatalogsAndMemberCannotListMembers() throws Exception {
        String recepToken = login("recepcion", "recep123");
        String anaToken = login("ana", "ana123");

        mockMvc.perform(post("/api/sedes")
                        .header("Authorization", "Bearer " + recepToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Sede Sur","ciudad":"Bogotá","direccion":"Calle 1","horaApertura":"07:00","horaCierre":"20:00"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        mockMvc.perform(get("/api/miembros")
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));
    }

    @Test
    void memberOwnershipEnforcedOnMembersAndBookings() throws Exception {
        String anaToken = login("ana", "ana123");
        String carlosToken = login("carlos", "carlos123");
        String recepToken = login("recepcion", "recep123");

        // Ana can access her own profile and consumption, but not Carlos's
        mockMvc.perform(get("/api/miembros/" + ana.getId())
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/miembros/" + carlos.getId())
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        mockMvc.perform(get("/api/miembros/" + carlos.getId() + "/consumo")
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        // Ana cannot book for Carlos
        LocalDate tomorrow = demoDate.plusDays(1);
        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", "Bearer " + anaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"miembroId":%d,"salaId":%d,"inicio":"%sT10:00:00","fin":"%sT12:00:00","asistentes":2}
                                """.formatted(carlos.getId(), room.getId(), tomorrow, tomorrow)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        // Ana books for herself
        String createdJson = mockMvc.perform(post("/api/reservas")
                        .header("Authorization", "Bearer " + anaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salaId":%d,"inicio":"%sT10:00:00","fin":"%sT12:00:00","asistentes":2}
                                """.formatted(room.getId(), tomorrow, tomorrow)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number bookingId = JsonPath.read(createdJson, "$.id");

        // Carlos cannot view or cancel Ana's booking
        mockMvc.perform(get("/api/reservas/" + bookingId)
                        .header("Authorization", "Bearer " + carlosToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        mockMvc.perform(post("/api/reservas/" + bookingId + "/cancelar")
                        .header("Authorization", "Bearer " + carlosToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        // Ana cannot list bookings of another member
        mockMvc.perform(get("/api/reservas")
                        .header("Authorization", "Bearer " + anaToken)
                        .param("miembroId", String.valueOf(carlos.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        // Ana cannot confirm her own booking; Receptionist can
        mockMvc.perform(post("/api/reservas/" + bookingId + "/confirmar")
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        mockMvc.perform(post("/api/reservas/" + bookingId + "/confirmar")
                        .header("Authorization", "Bearer " + recepToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CONFIRMED"));

        // RN-12 prevents deleting a member with bookings
        mockMvc.perform(delete("/api/miembros/" + ana.getId())
                        .header("Authorization", "Bearer " + recepToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-12"));

        // Receptionist can delete a member without bookings (200 without body)
        String newMemberJson = mockMvc.perform(post("/api/miembros")
                        .header("Authorization", "Bearer " + recepToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "documento":"888001",
                                  "nombre":"Temporal Sin Reservas",
                                  "email":"temporal@coworkhub.com",
                                  "planId":%d,
                                  "usuario":"temporal",
                                  "contrasena":"temporal123"
                                }
                                """.formatted(plan.getId())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number newMemberId = JsonPath.read(newMemberJson, "$.id");

        mockMvc.perform(delete("/api/miembros/" + newMemberId)
                        .header("Authorization", "Bearer " + recepToken))
                .andExpect(status().isOk());
    }

    @Test
    void alteredTokenAndSuspendedMemberFilter() throws Exception {
        String recepToken = login("recepcion", "recep123");

        mockMvc.perform(get("/api/reservas")
                        .header("Authorization", "Bearer " + recepToken + "alterado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("AUTH"));

        mockMvc.perform(patch("/api/miembros/" + carlos.getId() + "/suspender")
                        .header("Authorization", "Bearer " + recepToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SUSPENDED"));

        mockMvc.perform(get("/api/miembros")
                        .header("Authorization", "Bearer " + recepToken)
                        .param("estado", "SUSPENDED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(carlos.getId()))
                .andExpect(jsonPath("$[0].estado").value("SUSPENDED"));
    }

    @Test
    void sqlInjectionPayloadsAreTreatedAsLiteralValues() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario":"admin' OR '1'='1","contrasena":"' OR '1'='1"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("AUTH"));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario":"admin'--","contrasena":"x"}
                                """))
                .andExpect(status().isUnauthorized());

        String adminToken = login("admin", "admin123");

        mockMvc.perform(get("/api/miembros")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("nombre", "' OR '1'='1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/miembros")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("nombre", "Ana"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ana.getId()));

        mockMvc.perform(get("/api/salas")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("sedeId", "1 OR 1=1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Solicitud inválida"));

        mockMvc.perform(get("/api/reservas/{id}", "1 OR 1=1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Solicitud inválida"));
    }

    @Test
    void maliciousMemberNameIsTransportedAsJsonDataWithNosniff() throws Exception {
        String adminToken = login("admin", "admin123");
        String payload = "\"><img src=x onerror=alert(1)>";
        String escaped = payload.replace("\"", "\\\"");

        mockMvc.perform(post("/api/miembros")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "documento":"777001",
                                  "nombre":"%s",
                                  "email":"xss@coworkhub.com",
                                  "planId":%d,
                                  "usuario":"xssuser",
                                  "contrasena":"secret123"
                                }
                                """.formatted(escaped, plan.getId())))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(jsonPath("$.nombre").value(payload));
    }

    @Test
    void frontendUsesDelegatedListenersWithoutInlineHandlers() throws Exception {
        String appJs = new String(new ClassPathResource("static/js/app.js")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String indexHtml = new String(new ClassPathResource("static/index.html")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(appJs).doesNotContain("onclick=");
        assertThat(appJs).doesNotContain("onsubmit=");
        assertThat(appJs).doesNotContain("style=\"");
        assertThat(appJs).doesNotContain("escapeJs(");
        assertThat(appJs).doesNotContain("eval(");
        assertThat(indexHtml).doesNotContain("onclick=");
        assertThat(indexHtml).doesNotContain("onsubmit=");
        assertThat(indexHtml).contains("rel=\"noopener noreferrer\"");
    }

    @Test
    void errorResponsesDoNotExposeInternalDetails() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Solicitud inválida"));

        String adminToken = login("admin", "admin123");
        mockMvc.perform(get("/ruta-inexistente")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Recurso no encontrado"));
    }

    @Test
    void securityHeadersArePresentOnPublicResponses() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin"))
                .andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"))
                .andExpect(header().string("Permissions-Policy", containsString("camera=()")))
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("object-src 'none'")))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }

    @Test
    void likeWildcardsAreEscapedAndPartialBookingFiltersEnforceAccessControl() throws Exception {
        String adminToken = login("admin", "admin123");
        String anaToken = login("ana", "ana123");

        // '%' and '_' must be treated as literal characters, not SQL LIKE wildcards
        mockMvc.perform(get("/api/miembros")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("nombre", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/miembros")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("nombre", "_"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // MEMBER cannot bypass staff filter check by passing only salaId or only fecha
        mockMvc.perform(get("/api/reservas")
                        .header("Authorization", "Bearer " + anaToken)
                        .param("salaId", String.valueOf(room.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        mockMvc.perform(get("/api/reservas")
                        .header("Authorization", "Bearer " + anaToken)
                        .param("fecha", demoDate.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("RN-13"));

        // Staff passing incomplete salaId without fecha gets 400 VALIDATION instead of unfiltered dump
        mockMvc.perform(get("/api/reservas")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("salaId", String.valueOf(room.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDATION"));
    }

    @Test
    void logoutRevokesJwtDeletedAccountInvalidatesTokenAndForgedClaimsAreRejected() throws Exception {
        String anaToken = login("ana", "ana123");

        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isOk());

        // Revoked token cannot be reused
        mockMvc.perform(get("/auth/perfil")
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("AUTH"));

        // Deleting a member account immediately invalidates its active JWT
        String recepToken = login("recepcion", "recep123");
        String tempJson = mockMvc.perform(post("/api/miembros")
                        .header("Authorization", "Bearer " + recepToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "documento":"666001",
                                  "nombre":"Temp Revocado",
                                  "email":"revocado@coworkhub.com",
                                  "planId":%d,
                                  "usuario":"revocado",
                                  "contrasena":"secret123"
                                }
                                """.formatted(plan.getId())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number tempId = JsonPath.read(tempJson, "$.id");
        String tempToken = login("revocado", "secret123");

        mockMvc.perform(delete("/api/miembros/" + tempId)
                        .header("Authorization", "Bearer " + recepToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/sedes")
                        .header("Authorization", "Bearer " + tempToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("AUTH"));

        // Token signed with valid key but missing issuer / jti or mismatched role is rejected
        Instant now = Instant.now();
        String forgedRoleToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                        .issuer(TokenService.ISSUER)
                        .id("forged-jti-1")
                        .subject("ana")
                        .issuedAt(now)
                        .expiresAt(now.plusSeconds(3600))
                        .claim("role", "ADMIN")
                        .build()
        )).getTokenValue();

        mockMvc.perform(get("/api/miembros")
                        .header("Authorization", "Bearer " + forgedRoleToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("AUTH"));
    }

    @Test
    void bruteForceRateLimitingBcryptBoundsBusinessLimitsAndAuditLogSanitization(CapturedOutput output) throws Exception {
        // Oversized password (> 72 chars) is rejected before BCrypt hashing
        String oversizedPassword = "a".repeat(80);
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario":"admin","contrasena":"%s"}
                                """.formatted(oversizedPassword)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDATION"));

        // Business bounds: overage discount > 1.00 is rejected to prevent negative room costs
        String adminToken = login("admin", "admin123");
        mockMvc.perform(post("/api/planes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Invalido","horasIncluidas":10,"descuentoExcedente":1.50,"maxReservasActivas":2}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDATION"));

        // Leading/trailing whitespace cannot bypass uniqueness checks
        mockMvc.perform(post("/api/miembros")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "documento":"  101  ",
                                  "nombre":"Duplicado Espacios",
                                  "email":"duplicado@coworkhub.com",
                                  "planId":%d,
                                  "usuario":"dupesp",
                                  "contrasena":"secret123"
                                }
                                """.formatted(plan.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-11"));

        // 5 failed logins trigger 429 RATE_LIMIT on the 6th attempt, and CRLF in username is sanitized in logs
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"usuario\":\"atacante\\r\\nFAKE_LOG\",\"contrasena\":\"mal\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"atacante\\r\\nFAKE_LOG\",\"contrasena\":\"mal\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.codigo").value("RATE_LIMIT"));

        assertThat(output.getAll()).contains("event=LOGIN_FAILURE");
        assertThat(output.getAll()).contains("event=LOGIN_RATE_LIMITED");
        assertThat(output.getAll()).doesNotContain("\nFAKE_LOG");
        assertThat(SecurityAuditLogger.sanitize("user\r\ninjected")).isEqualTo("user__injected");
    }
}

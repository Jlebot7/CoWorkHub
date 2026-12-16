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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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
@TestPropertySource(properties = {"app.reloj.modo=demo", "app.reloj.hora-demo=08:00"})
class SecurityRbacIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private PasswordEncoder passwordEncoder;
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
    void frontendDoesNotInterpolateMemberNamesIntoInlineHandlers() throws Exception {
        String appJs = new String(new ClassPathResource("static/js/app.js")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertThat(appJs).contains("onclick=\"viewMemberUsage(${m.id})\"");
        assertThat(appJs).doesNotContain("viewMemberUsage(${m.id}, '");
        assertThat(appJs).doesNotContain("escapeJs(");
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
                .andExpect(header().string("Permissions-Policy", containsString("camera=()")))
                .andExpect(header().string("Content-Security-Policy", containsString("object-src 'none'")))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }
}

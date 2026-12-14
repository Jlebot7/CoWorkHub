package com.coworkhub.presentation;

import com.coworkhub.persistence.entity.AdditionalService;
import com.coworkhub.persistence.entity.Equipment;
import com.coworkhub.persistence.entity.Location;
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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"app.reloj.modo=demo", "app.reloj.hora-demo=08:00"})
class CoWorkHubEndToEndIntegrationTest {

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

    private Location sede;
    private Equipment proyector;
    private Room salaActiva;
    private Room salaInactiva;
    private AdditionalService cafe;
    private MembershipPlan planBasico;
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

        UserAccount admin = new UserAccount();
        admin.setUsername("admin");
        admin.setPassword(passwordEncoder.encode("admin123"));
        admin.setRole(Role.ADMIN);
        userAccountRepository.save(admin);

        UserAccount recep = new UserAccount();
        recep.setUsername("recepcion");
        recep.setPassword(passwordEncoder.encode("recep123"));
        recep.setRole(Role.RECEPTIONIST);
        userAccountRepository.save(recep);

        sede = new Location();
        sede.setName("Sede Norte");
        sede.setCity("Bogotá");
        sede.setAddress("Cra 15 # 93-40");
        sede.setOpeningTime(LocalTime.of(7, 0));
        sede.setClosingTime(LocalTime.of(21, 0));
        sede = locationRepository.save(sede);

        proyector = new Equipment();
        proyector.setName("Proyector 4K");
        proyector = equipmentRepository.save(proyector);

        salaActiva = new Room();
        salaActiva.setName("Sala Innovación");
        salaActiva.setType(RoomType.MEETING_ROOM);
        salaActiva.setCapacity(6);
        salaActiva.setHourlyRate(new BigDecimal("50.00"));
        salaActiva.setActive(true);
        salaActiva.setLocation(sede);
        salaActiva.setEquipment(Set.of(proyector));
        salaActiva = roomRepository.save(salaActiva);

        salaInactiva = new Room();
        salaInactiva.setName("Sala Cerrada");
        salaInactiva.setType(RoomType.MEETING_ROOM);
        salaInactiva.setCapacity(10);
        salaInactiva.setHourlyRate(new BigDecimal("40.00"));
        salaInactiva.setActive(false);
        salaInactiva.setLocation(sede);
        salaInactiva = roomRepository.save(salaInactiva);

        cafe = new AdditionalService();
        cafe.setName("Café");
        cafe.setUnitPrice(new BigDecimal("5.00"));
        cafe = additionalServiceRepository.save(cafe);

        planBasico = new MembershipPlan();
        planBasico.setName("Básico");
        planBasico.setIncludedHoursPerMonth(2);
        planBasico.setOverageDiscount(new BigDecimal("0.20"));
        planBasico.setMaxActiveBookings(2);
        planBasico = membershipPlanRepository.save(planBasico);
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
    void fullBookingLifecycleBusinessRulesAndHttpStatusCodes() throws Exception {
        String adminToken = login("admin", "admin123");
        String recepToken = login("recepcion", "recep123");

        // 1. Register member + account via POST /api/miembros
        String memberJson = mockMvc.perform(post("/api/miembros")
                        .header("Authorization", "Bearer " + recepToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "documento":"999001",
                                  "nombre":"Laura Torres",
                                  "email":"laura@coworkhub.com",
                                  "planId":%d,
                                  "usuario":"laura",
                                  "contrasena":"secret123"
                                }
                                """.formatted(planBasico.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuario").value("laura"))
                .andReturn().getResponse().getContentAsString();
        Number memberId = JsonPath.read(memberJson, "$.id");

        String lauraToken = login("laura", "secret123");

        // 2. Availability search excludes inactive room
        LocalDate tomorrow = demoDate.plusDays(1);
        mockMvc.perform(get("/api/disponibilidad")
                        .header("Authorization", "Bearer " + lauraToken)
                        .param("sedeId", String.valueOf(sede.getId()))
                        .param("fecha", tomorrow.toString())
                        .param("horaInicio", "10:00")
                        .param("horaFin", "12:00")
                        .param("capacidadMinima", "4")
                        .param("equipamientoIds", String.valueOf(proyector.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(salaActiva.getId()));

        // 3. RN-04 inactive room and excess attendees -> 422
        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", "Bearer " + lauraToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salaId":%d,"inicio":"%sT10:00:00","fin":"%sT12:00:00","asistentes":2}
                                """.formatted(salaInactiva.getId(), tomorrow, tomorrow)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("RN-04"));

        // 4. Create booking consuming 2 included hours (0.00 room cost) + 2 cafes (10.00)
        String b1Json = mockMvc.perform(post("/api/reservas")
                        .header("Authorization", "Bearer " + lauraToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "salaId":%d,
                                  "inicio":"%sT10:00:00",
                                  "fin":"%sT12:00:00",
                                  "asistentes":4,
                                  "servicios":[{"servicioId":%d,"cantidad":2}]
                                }
                                """.formatted(salaActiva.getId(), tomorrow, tomorrow, cafe.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.costoSala").value(0.0))
                .andExpect(jsonPath("$.costoServicios").value(10.0))
                .andExpect(jsonPath("$.costoTotal").value(10.0))
                .andReturn().getResponse().getContentAsString();
        Number b1Id = JsonPath.read(b1Json, "$.id");

        // 5. RN-01 overlapping booking -> 409 Conflict
        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", "Bearer " + lauraToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salaId":%d,"inicio":"%sT11:00:00","fin":"%sT13:00:00","asistentes":2}
                                """.formatted(salaActiva.getId(), tomorrow, tomorrow)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-01"));

        // 6. RN-07 overage booking today 14:00-16:00 (2h * 50 * 0.80 = 80.00)
        String b2Json = mockMvc.perform(post("/api/reservas")
                        .header("Authorization", "Bearer " + lauraToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salaId":%d,"inicio":"%sT14:00:00","fin":"%sT16:00:00","asistentes":2}
                                """.formatted(salaActiva.getId(), demoDate, demoDate)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.costoSala").value(80.0))
                .andReturn().getResponse().getContentAsString();
        Number b2Id = JsonPath.read(b2Json, "$.id");

        // 7. RN-06 max active bookings reached (2/2) -> 422
        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", "Bearer " + lauraToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salaId":%d,"inicio":"%sT15:00:00","fin":"%sT16:00:00","asistentes":2}
                                """.formatted(salaActiva.getId(), tomorrow, tomorrow)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("RN-06"));

        // 8. Check consumption -> 4h used, 2h remaining=0, 2h overage
        mockMvc.perform(get("/api/miembros/" + memberId + "/consumo")
                        .header("Authorization", "Bearer " + lauraToken)
                        .param("mes", demoDate.toString().substring(0, 7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horasUsadas").value(4.0))
                .andExpect(jsonPath("$.horasExcedentes").value(2.0));

        // 9. Confirm b1 -> RN-10 forbids service edits on CONFIRMED
        mockMvc.perform(patch("/api/reservas/" + b1Id + "/confirmar")
                        .header("Authorization", "Bearer " + recepToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CONFIRMED"));

        mockMvc.perform(post("/api/reservas/" + b1Id + "/servicios")
                        .header("Authorization", "Bearer " + lauraToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"servicioId":%d,"cantidad":1}
                                """.formatted(cafe.getId())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("RN-10"));

        // 10. RN-08 cancel b2 (6h before start -> 50% of 80 = 40.00 fee)
        mockMvc.perform(patch("/api/reservas/" + b2Id + "/cancelar")
                        .header("Authorization", "Bearer " + lauraToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELLED"))
                .andExpect(jsonPath("$.cargoCancelacion").value(40.0));

        // 11. RN-12 cannot delete location with rooms -> 409 Conflict
        mockMvc.perform(delete("/api/sedes/" + sede.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-12"));

        // 12. RN-05 suspended member cannot book
        mockMvc.perform(patch("/api/miembros/" + memberId + "/suspender")
                        .header("Authorization", "Bearer " + recepToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("SUSPENDED"));

        mockMvc.perform(post("/api/reservas")
                        .header("Authorization", "Bearer " + lauraToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"salaId":%d,"inicio":"%sT16:00:00","fin":"%sT17:00:00","asistentes":2}
                                """.formatted(salaActiva.getId(), tomorrow, tomorrow)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("RN-05"));
    }
}

package com.coworkhub.presentation;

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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"app.reloj.modo=demo", "app.reloj.hora-demo=08:00"})
class ReservaConcurrencyIntegrationTest {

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

    private String token;
    private Room room;
    private LocalDate tomorrow;

    @BeforeEach
    void setUp() throws Exception {
        bookingRepository.deleteAll();
        memberRepository.deleteAll();
        userAccountRepository.deleteAll();
        roomRepository.deleteAll();
        locationRepository.deleteAll();
        equipmentRepository.deleteAll();
        additionalServiceRepository.deleteAll();
        membershipPlanRepository.deleteAll();

        MembershipPlan plan = new MembershipPlan();
        plan.setName("Concurrencia");
        plan.setIncludedHoursPerMonth(100);
        plan.setOverageDiscount(BigDecimal.ZERO);
        plan.setMaxActiveBookings(5);
        plan = membershipPlanRepository.save(plan);

        Location location = new Location();
        location.setName("Sede Concurrencia");
        location.setCity("Bogotá");
        location.setAddress("Calle 1");
        location.setOpeningTime(LocalTime.of(7, 0));
        location.setClosingTime(LocalTime.of(21, 0));
        location = locationRepository.save(location);

        room = new Room();
        room.setName("Sala Simultánea");
        room.setType(RoomType.MEETING_ROOM);
        room.setCapacity(6);
        room.setHourlyRate(new BigDecimal("40.00"));
        room.setActive(true);
        room.setLocation(location);
        room = roomRepository.save(room);

        UserAccount account = new UserAccount();
        account.setUsername("ana");
        account.setPassword(passwordEncoder.encode("ana123"));
        account.setRole(Role.MEMBER);

        Member member = new Member();
        member.setDocumentNumber("777001");
        member.setFullName("Ana Concurrente");
        member.setEmail("ana.concurrente@coworkhub.com");
        member.setStatus(MemberStatus.ACTIVE);
        member.setPlan(plan);
        member.setUserAccount(account);
        memberRepository.save(member);

        String response = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"ana\",\"contrasena\":\"ana123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(response, "$.token");
        tomorrow = LocalDate.now(ZoneId.of("America/Bogota")).plusDays(1);
    }

    @Test
    void simultaneousRequestsForTheSameSlotProduceOneCreatedAndOneConflict() throws Exception {
        String body = """
                {"salaId":%d,"inicio":"%sT10:00:00","fin":"%sT12:00:00","asistentes":2}
                """.formatted(room.getId(), tomorrow, tomorrow);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<MvcResult> attempt = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/reservas")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andReturn();
            };

            Future<MvcResult> first = pool.submit(attempt);
            Future<MvcResult> second = pool.submit(attempt);

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<MvcResult> results = List.of(
                    first.get(30, TimeUnit.SECONDS),
                    second.get(30, TimeUnit.SECONDS)
            );

            assertThat(results)
                    .extracting(result -> result.getResponse().getStatus())
                    .containsExactlyInAnyOrder(201, 409);

            MvcResult conflict = results.stream()
                    .filter(result -> result.getResponse().getStatus() == 409)
                    .findFirst()
                    .orElseThrow();
            assertThat(conflict.getResponse().getContentAsString()).contains("\"RN-01\"");

            assertThat(bookingRepository.count()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }
}

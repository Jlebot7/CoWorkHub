package com.coworkhub.presentation;

import com.coworkhub.persistence.entity.Role;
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
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiAndCatalogIntegrationTest {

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

    private String adminToken;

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

        UserAccount admin = new UserAccount();
        admin.setUsername("admin");
        admin.setPassword(passwordEncoder.encode("admin123"));
        admin.setRole(Role.ADMIN);
        userAccountRepository.save(admin);

        String resp = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"admin\",\"contrasena\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        adminToken = JsonPath.read(resp, "$.token");
    }

    @Test
    void openApiDocsAndSwaggerArePubliclyAccessible() throws Exception {
        String apiDocs = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/auth/login")))
                .andExpect(content().string(containsString("/api/sedes")))
                .andExpect(content().string(containsString("/api/reservas")))
                .andExpect(content().string(containsString("/api/reservas/{id}/confirmar")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        if ("true".equals(System.getProperty("exportOpenApi"))) {
            Path out = Path.of("docs/openapi.json");
            Files.createDirectories(out.getParent());
            Files.writeString(out, apiDocs, StandardCharsets.UTF_8);
        }

        mockMvc.perform(get("/doc/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/doc/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    void catalogsCrudValidationNotFoundAndUniqueness() throws Exception {
        mockMvc.perform(post("/api/equipamientos")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDATION"));

        mockMvc.perform(get("/api/sedes/9999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NOT_FOUND"));

        String planJson = mockMvc.perform(post("/api/planes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Starter\",\"horasIncluidas\":4,\"descuentoExcedente\":0.10,\"maxReservasActivas\":2}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number planId = JsonPath.read(planJson, "$.id");

        mockMvc.perform(post("/api/planes")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Starter\",\"horasIncluidas\":4,\"descuentoExcedente\":0.10,\"maxReservasActivas\":2}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("RN-11"));

        mockMvc.perform(put("/api/planes/" + planId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Starter Plus\",\"horasIncluidas\":6,\"descuentoExcedente\":0.15,\"maxReservasActivas\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Starter Plus"));

        mockMvc.perform(delete("/api/planes/" + planId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }
}

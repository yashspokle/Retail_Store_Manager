package com.ethnicretail;

import com.ethnicretail.auth.AuthDtos.LoginRequest;
import com.ethnicretail.auth.User;
import com.ethnicretail.auth.UserRepository;
import com.ethnicretail.security.UserRole;
import com.ethnicretail.store.Store;
import com.ethnicretail.store.StoreRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected StoreRepository storeRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    protected UUID defaultStoreId;

    @BeforeEach
    void setupBaseUsers() {
        Store store = storeRepository.findFirstByActiveTrueOrderByCreatedAtAsc().orElseThrow();
        defaultStoreId = store.getId();

        ensureUser("test_owner", "Owner Test", UserRole.OWNER, "Pass@123");
        ensureUser("test_manager", "Manager Test", UserRole.MANAGER, "Pass@123");
        ensureUser("test_cashier", "Cashier Test", UserRole.CASHIER, "Pass@123");
    }

    protected User ensureUser(String username, String fullName, UserRole role, String rawPass) {
        return userRepository.findByUsernameIgnoreCase(username).orElseGet(() -> {
            OffsetDateTime now = OffsetDateTime.now();
            User u = new User();
            u.setId(UUID.randomUUID());
            u.setStoreId(defaultStoreId);
            u.setUsername(username);
            u.setFullName(fullName);
            u.setPasswordHash(passwordEncoder.encode(rawPass));
            u.setRole(role);
            u.setActive(true);
            u.setCreatedAt(now);
            u.setUpdatedAt(now);
            return userRepository.save(u);
        });
    }

    protected String loginAs(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(username, password))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
        return node.get("accessToken").asText();
    }

    protected String ownerToken() throws Exception {
        return loginAs("test_owner", "Pass@123");
    }

    protected String managerToken() throws Exception {
        return loginAs("test_manager", "Pass@123");
    }

    protected String cashierToken() throws Exception {
        return loginAs("test_cashier", "Pass@123");
    }
}

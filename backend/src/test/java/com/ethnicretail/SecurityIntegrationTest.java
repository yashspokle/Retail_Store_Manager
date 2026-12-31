package com.ethnicretail;

import com.ethnicretail.auth.AuthDtos.LoginRequest;
import com.ethnicretail.auth.AuthDtos.RefreshRequest;
import com.ethnicretail.loyalty.LoyaltyDtos.LoyaltyRuleRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityIntegrationTest extends BaseIntegrationTest {

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/products"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidCredentialsReturn401() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("test_owner", "WrongPassword"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cashierBlockedFromOwnerAndManagerEndpoints() throws Exception {
        String cashier = cashierToken();

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + cashier))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + cashier))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/reports/daily")
                        .header("Authorization", "Bearer " + cashier))
                .andExpect(status().isForbidden());

        var ruleReq = new LoyaltyRuleRequest("Test", 1, 2, new BigDecimal("10.00"), true, null, null, 1);
        mockMvc.perform(post("/api/v1/loyalty-rules")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ruleReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    void loggedOutRefreshSessionCannotBeReused() throws Exception {
        var loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("test_cashier", "Pass@123"))))
                .andExpect(status().isOk())
                .andReturn();
        String refreshToken = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .get("refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshRequest(refreshToken))))
                .andExpect(status().isUnauthorized());
    }
}

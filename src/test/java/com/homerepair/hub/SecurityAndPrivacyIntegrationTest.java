package com.homerepair.hub;

import com.homerepair.hub.domain.Role;
import com.homerepair.hub.domain.ServiceCategory;
import com.homerepair.hub.dto.AuthResponse;
import com.homerepair.hub.dto.CreateQuoteRequestDto;
import com.homerepair.hub.dto.CreateRepairRequestDto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityAndPrivacyIntegrationTest extends BaseIntegrationTest {

    @Test
    void enforcesRolePermissionsAndCrossUserOwnership() throws Exception {
        AuthResponse customerA = registerUser("Alice", "alice-sec@test.com", "StrongPass1!", Role.CUSTOMER, null, null);
        AuthResponse customerB = registerUser("Beth", "beth-sec@test.com", "StrongPass1!", Role.CUSTOMER, null, null);
        AuthResponse providerA = registerUser("Bob", "bob-sec@test.com", "StrongPass1!", Role.PROVIDER, "South", "CARPENTRY");
        AuthResponse providerB = registerUser("Carl", "carl-sec@test.com", "StrongPass1!", Role.PROVIDER, "South", "CARPENTRY");

        LocalDate date = LocalDate.now().plusDays(6);
        CreateRepairRequestDto reqDto = new CreateRepairRequestDto(
                "Broken cabinet hinge", "Kitchen cabinet door hangs crooked",
                ServiceCategory.CARPENTRY, "South", "55 Secret Terrace", date
        );

        assertThat(sendJson("POST", "/api/requests", reqDto, providerA.token()).statusCode()).isEqualTo(403);

        long reqId = parseJson(sendJson("POST", "/api/requests", reqDto, customerA.token()).body()).get("id").asLong();

        assertThat(sendJson("GET", "/api/requests/open", null, customerA.token()).statusCode()).isEqualTo(403);
        assertThat(sendJson("POST", "/api/requests/" + reqId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("80.00"), date, "No"), customerA.token()).statusCode()).isEqualTo(403);

        assertThat(sendJson("GET", "/api/requests/" + reqId, null, customerB.token()).statusCode()).isEqualTo(403);
        assertThat(sendJson("POST", "/api/requests/" + reqId + "/cancel", null, customerB.token()).statusCode()).isEqualTo(403);
        assertThat(sendJson("GET", "/api/requests/" + reqId + "/quotes", null, customerB.token()).statusCode()).isEqualTo(403);

        long quoteId = parseJson(sendJson("POST", "/api/requests/" + reqId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("85.00"), date, "Can fix quickly"), providerA.token()).body()).get("id").asLong();

        assertThat(sendJson("GET", "/api/quotes/" + quoteId, null, providerB.token()).statusCode()).isEqualTo(403);
        assertThat(sendJson("POST", "/api/quotes/" + quoteId + "/withdraw", null, providerB.token()).statusCode()).isEqualTo(403);

        assertThat(sendJson("POST", "/api/requests/" + reqId + "/quotes/" + quoteId + "/accept", null, customerB.token()).statusCode()).isEqualTo(403);
    }

    @Test
    void healthAndOpenApiDocsArePubliclyAccessible() throws Exception {
        HttpResponse<String> health = sendJson("GET", "/actuator/health", null, null);
        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(health.body()).contains("UP");

        HttpResponse<String> openApi = sendJson("GET", "/v3/api-docs", null, null);
        assertThat(openApi.statusCode()).isEqualTo(200);
        assertThat(openApi.body()).contains("Home Repair Service Hub API");
        assertThat(openApi.body()).contains("bearerAuth");
    }
}

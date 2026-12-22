package com.homerepair.hub;

import com.homerepair.hub.domain.Role;
import com.homerepair.hub.dto.AuthResponse;
import com.homerepair.hub.dto.LoginRequest;
import com.homerepair.hub.dto.RegisterRequest;
import com.homerepair.hub.repository.BookingRepository;
import com.homerepair.hub.repository.NotificationRepository;
import com.homerepair.hub.repository.QuoteRepository;
import com.homerepair.hub.repository.RepairRequestRepository;
import com.homerepair.hub.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    @LocalServerPort
    protected int port;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected NotificationRepository notificationRepository;

    @Autowired
    protected BookingRepository bookingRepository;

    @Autowired
    protected QuoteRepository quoteRepository;

    @Autowired
    protected RepairRequestRepository repairRequestRepository;

    @Autowired
    protected UserRepository userRepository;

    protected final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void cleanDatabase() {
        notificationRepository.deleteAll();
        bookingRepository.deleteAll();
        quoteRepository.deleteAll();
        repairRequestRepository.deleteAll();
        userRepository.deleteAll();
    }

    protected String url(String path) {
        return "http://localhost:" + port + path;
    }

    protected HttpResponse<String> sendJson(String method, String path, Object body, String bearerToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url(path)))
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

        if (bearerToken != null) {
            builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
        }

        if (body != null) {
            String json = body instanceof String s ? s : objectMapper.writeValueAsString(body);
            builder.header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
            builder.method(method, HttpRequest.BodyPublishers.ofString(json));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }

        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    protected JsonNode parseJson(String body) {
        return objectMapper.readTree(body);
    }

    protected AuthResponse registerUser(String name, String email, String password, Role role, String area, String specialty) throws Exception {
        RegisterRequest req = new RegisterRequest(name, email, password, role, "+1-555-0100", area, specialty);
        HttpResponse<String> resp = sendJson("POST", "/api/auth/register", req, null);
        if (resp.statusCode() != 201) {
            throw new AssertionError("Expected 201 registering " + email + " but got " + resp.statusCode() + ": " + resp.body());
        }
        return objectMapper.readValue(resp.body(), AuthResponse.class);
    }

    protected AuthResponse loginUser(String email, String password) throws Exception {
        HttpResponse<String> resp = sendJson("POST", "/api/auth/login", new LoginRequest(email, password), null);
        if (resp.statusCode() != 200) {
            throw new AssertionError("Expected 200 logging in " + email + " but got " + resp.statusCode() + ": " + resp.body());
        }
        return objectMapper.readValue(resp.body(), AuthResponse.class);
    }
}

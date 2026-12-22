package com.homerepair.hub;

import com.homerepair.hub.domain.Role;
import com.homerepair.hub.dto.AuthResponse;
import com.homerepair.hub.dto.LoginRequest;
import com.homerepair.hub.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

class AuthIntegrationTest extends BaseIntegrationTest {

    @Test
    void registerLoginAndFetchCurrentUser() throws Exception {
        AuthResponse registered = registerUser("Alice Home", "alice@test.com", "StrongPass1!", Role.CUSTOMER, null, null);
        assertThat(registered.token()).isNotBlank();
        assertThat(registered.tokenType()).isEqualTo("Bearer");
        assertThat(registered.user().role()).isEqualTo(Role.CUSTOMER);

        AuthResponse loggedIn = loginUser("alice@test.com", "StrongPass1!");
        assertThat(loggedIn.token()).isNotBlank();

        HttpResponse<String> me = sendJson("GET", "/api/auth/me", null, loggedIn.token());
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(parseJson(me.body()).get("email").asString()).isEqualTo("alice@test.com");
    }

    @Test
    void duplicateEmailReturnsConflict() throws Exception {
        registerUser("Alice", "dup@test.com", "StrongPass1!", Role.CUSTOMER, null, null);
        RegisterRequest duplicate = new RegisterRequest("Alice Two", "DUP@test.com", "StrongPass1!", Role.PROVIDER, null, "Downtown", "PLUMBING");

        HttpResponse<String> resp = sendJson("POST", "/api/auth/register", duplicate, null);
        assertThat(resp.statusCode()).isEqualTo(409);
        assertThat(parseJson(resp.body()).get("status").asInt()).isEqualTo(409);
    }

    @Test
    void badCredentialsAndMissingTokenReturnUnauthorized() throws Exception {
        registerUser("Bob", "bob@test.com", "StrongPass1!", Role.PROVIDER, "Downtown", "PLUMBING");

        HttpResponse<String> badLogin = sendJson("POST", "/api/auth/login", new LoginRequest("bob@test.com", "WrongPass!"), null);
        assertThat(badLogin.statusCode()).isEqualTo(401);

        HttpResponse<String> noAuth = sendJson("GET", "/api/auth/me", null, null);
        assertThat(noAuth.statusCode()).isEqualTo(401);

        HttpResponse<String> badToken = sendJson("GET", "/api/auth/me", null, "not-a-valid-jwt");
        assertThat(badToken.statusCode()).isEqualTo(401);
    }

    @Test
    void invalidRegistrationPayloadReturnsStructuredValidationErrors() throws Exception {
        RegisterRequest invalid = new RegisterRequest("", "not-an-email", "short", null, null, null, null);
        HttpResponse<String> resp = sendJson("POST", "/api/auth/register", invalid, null);

        assertThat(resp.statusCode()).isEqualTo(400);
        JsonNode json = parseJson(resp.body());
        assertThat(json.get("status").asInt()).isEqualTo(400);
        assertThat(json.get("message").asString()).isEqualTo("Validation failed");
        assertThat(json.get("fieldErrors").has("fullName")).isTrue();
        assertThat(json.get("fieldErrors").has("email")).isTrue();
        assertThat(json.get("fieldErrors").has("password")).isTrue();
        assertThat(json.get("fieldErrors").has("role")).isTrue();
    }
}

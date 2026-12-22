package com.homerepair.hub;

import com.homerepair.hub.domain.Role;
import com.homerepair.hub.domain.ServiceCategory;
import com.homerepair.hub.dto.AuthResponse;
import com.homerepair.hub.dto.CreateQuoteRequestDto;
import com.homerepair.hub.dto.CreateRepairRequestDto;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class RepairWorkflowIntegrationTest extends BaseIntegrationTest {

    @Test
    void completePlumbingEndToEndWorkflowWithNotificationsAndPrivacy() throws Exception {
        AuthResponse customer = registerUser("Alice Home", "alice@flow.test", "StrongPass1!", Role.CUSTOMER, null, null);
        AuthResponse provider1 = registerUser("Bob Plumb", "bob@flow.test", "StrongPass1!", Role.PROVIDER, "Downtown", "PLUMBING");
        AuthResponse provider2 = registerUser("Carol Plumb", "carol@flow.test", "StrongPass1!", Role.PROVIDER, "Downtown", "PLUMBING");

        LocalDate preferredDate = LocalDate.now().plusDays(4);
        String exactAddress = "742 Maple Avenue, Apt 4B";

        HttpResponse<String> createReq = sendJson("POST", "/api/requests",
                new CreateRepairRequestDto(
                        "Burst bathroom pipe",
                        "Slow leak under the vanity sink shutoff valve.",
                        ServiceCategory.PLUMBING,
                        "Downtown",
                        exactAddress,
                        preferredDate
                ), customer.token());
        assertThat(createReq.statusCode()).isEqualTo(201);
        JsonNode createdRequest = parseJson(createReq.body());
        long requestId = createdRequest.get("id").asLong();
        assertThat(createdRequest.get("status").asString()).isEqualTo("OPEN");
        assertThat(createdRequest.get("exactAddress").asString()).isEqualTo(exactAddress);

        HttpResponse<String> browse = sendJson("GET", "/api/requests/open?category=PLUMBING&area=down", null, provider1.token());
        assertThat(browse.statusCode()).isEqualTo(200);
        assertThat(browse.body()).doesNotContain(exactAddress);
        assertThat(parseJson(browse.body()).get("totalElements").asLong()).isEqualTo(1);

        HttpResponse<String> browseMiss = sendJson("GET", "/api/requests/open?category=ELECTRICAL", null, provider1.token());
        assertThat(browseMiss.statusCode()).isEqualTo(200);
        assertThat(parseJson(browseMiss.body()).get("totalElements").asLong()).isEqualTo(0);

        HttpResponse<String> p1First = sendJson("POST", "/api/requests/" + requestId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("180.00"), preferredDate, "Initial estimate"), provider1.token());
        assertThat(p1First.statusCode()).isEqualTo(201);
        long firstQuoteId = parseJson(p1First.body()).get("id").asLong();

        HttpResponse<String> p1Dup = sendJson("POST", "/api/requests/" + requestId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("160.00"), preferredDate, "Duplicate active"), provider1.token());
        assertThat(p1Dup.statusCode()).isEqualTo(409);

        HttpResponse<String> p1Withdraw = sendJson("POST", "/api/quotes/" + firstQuoteId + "/withdraw", null, provider1.token());
        assertThat(p1Withdraw.statusCode()).isEqualTo(200);
        assertThat(parseJson(p1Withdraw.body()).get("status").asString()).isEqualTo("WITHDRAWN");

        HttpResponse<String> p1Quote = sendJson("POST", "/api/requests/" + requestId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("150.00"), preferredDate, "Revised quote"), provider1.token());
        assertThat(p1Quote.statusCode()).isEqualTo(201);
        long winningQuoteId = parseJson(p1Quote.body()).get("id").asLong();

        HttpResponse<String> p2Quote = sendJson("POST", "/api/requests/" + requestId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("165.00"), preferredDate.plusDays(1), "Can arrive morning"), provider2.token());
        assertThat(p2Quote.statusCode()).isEqualTo(201);
        long losingQuoteId = parseJson(p2Quote.body()).get("id").asLong();

        HttpResponse<String> compare = sendJson("GET", "/api/requests/" + requestId + "/quotes", null, customer.token());
        assertThat(compare.statusCode()).isEqualTo(200);
        JsonNode quotes = parseJson(compare.body());
        assertThat(quotes.size()).isEqualTo(3);
        assertThat(quotes.get(0).get("price").decimalValue()).isEqualByComparingTo("150.00");

        HttpResponse<String> accept = sendJson("POST",
                "/api/requests/" + requestId + "/quotes/" + winningQuoteId + "/accept", null, customer.token());
        assertThat(accept.statusCode()).isEqualTo(201);
        JsonNode booking = parseJson(accept.body());
        long bookingId = booking.get("id").asLong();
        assertThat(booking.get("status").asString()).isEqualTo("SCHEDULED");
        assertThat(booking.get("agreedPrice").decimalValue()).isEqualByComparingTo("150.00");
        assertThat(booking.get("agreedDate").asString()).isEqualTo(preferredDate.toString());
        assertThat(booking.get("exactAddress").asString()).isEqualTo(exactAddress);

        HttpResponse<String> losingQuoteCheck = sendJson("GET", "/api/quotes/" + losingQuoteId, null, provider2.token());
        assertThat(losingQuoteCheck.statusCode()).isEqualTo(200);
        assertThat(parseJson(losingQuoteCheck.body()).get("status").asString()).isEqualTo("REJECTED");

        HttpResponse<String> lateQuote = sendJson("POST", "/api/requests/" + requestId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("120.00"), preferredDate, "Late bid"), provider2.token());
        assertThat(lateQuote.statusCode()).isEqualTo(409);

        HttpResponse<String> p1View = sendJson("GET", "/api/requests/" + requestId, null, provider1.token());
        assertThat(p1View.statusCode()).isEqualTo(200);
        assertThat(parseJson(p1View.body()).get("exactAddress").asString()).isEqualTo(exactAddress);

        HttpResponse<String> p2View = sendJson("GET", "/api/requests/" + requestId, null, provider2.token());
        assertThat(p2View.statusCode()).isEqualTo(200);
        assertThat(p2View.body()).doesNotContain(exactAddress);
        assertThat(parseJson(p2View.body()).get("addressVisible").asBoolean()).isFalse();

        assertThat(sendJson("GET", "/api/bookings/" + bookingId, null, provider2.token()).statusCode()).isEqualTo(403);
        assertThat(sendJson("POST", "/api/bookings/" + bookingId + "/start", null, provider2.token()).statusCode()).isEqualTo(403);
        assertThat(sendJson("POST", "/api/bookings/" + bookingId + "/complete", null, provider2.token()).statusCode()).isEqualTo(403);

        assertThat(sendJson("POST", "/api/bookings/" + bookingId + "/complete", null, provider1.token()).statusCode()).isEqualTo(409);

        HttpResponse<String> started = sendJson("POST", "/api/bookings/" + bookingId + "/start", null, provider1.token());
        assertThat(started.statusCode()).isEqualTo(200);
        assertThat(parseJson(started.body()).get("status").asString()).isEqualTo("IN_PROGRESS");

        assertThat(sendJson("POST", "/api/bookings/" + bookingId + "/start", null, provider1.token()).statusCode()).isEqualTo(409);

        HttpResponse<String> completed = sendJson("POST", "/api/bookings/" + bookingId + "/complete", null, provider1.token());
        assertThat(completed.statusCode()).isEqualTo(200);
        assertThat(parseJson(completed.body()).get("status").asString()).isEqualTo("COMPLETED");

        HttpResponse<String> customerBooking = sendJson("GET", "/api/bookings/" + bookingId, null, customer.token());
        assertThat(customerBooking.statusCode()).isEqualTo(200);
        assertThat(parseJson(customerBooking.body()).get("status").asString()).isEqualTo("COMPLETED");

        HttpResponse<String> p1Notifs = sendJson("GET", "/api/notifications", null, provider1.token());
        assertThat(p1Notifs.body()).contains("QUOTE_ACCEPTED");

        HttpResponse<String> p2Notifs = sendJson("GET", "/api/notifications", null, provider2.token());
        assertThat(p2Notifs.body()).contains("QUOTE_REJECTED");

        HttpResponse<String> customerNotifs = sendJson("GET", "/api/notifications", null, customer.token());
        assertThat(customerNotifs.body()).contains("BOOKING_STARTED").contains("BOOKING_COMPLETED");

        HttpResponse<String> markAll = sendJson("POST", "/api/notifications/read-all", null, customer.token());
        assertThat(markAll.statusCode()).isEqualTo(200);
        assertThat(parseJson(markAll.body()).get("unreadCount").asLong()).isZero();

        assertThat(sendJson("POST", "/api/requests/" + requestId + "/cancel", null, customer.token()).statusCode()).isEqualTo(409);
    }

    @Test
    void cancellingOpenRequestClosesPendingQuotesAndNotifiesProviders() throws Exception {
        AuthResponse customer = registerUser("Alice", "alice-cancel@flow.test", "StrongPass1!", Role.CUSTOMER, null, null);
        AuthResponse provider = registerUser("Bob", "bob-cancel@flow.test", "StrongPass1!", Role.PROVIDER, "North", "HVAC");

        LocalDate date = LocalDate.now().plusDays(3);
        long requestId = parseJson(sendJson("POST", "/api/requests",
                new CreateRepairRequestDto("AC inspection", "Unit blows warm air", ServiceCategory.HVAC, "North", "10 Oak St", date),
                customer.token()).body()).get("id").asLong();

        long quoteId = parseJson(sendJson("POST", "/api/requests/" + requestId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("95.00"), date, "Same day"),
                provider.token()).body()).get("id").asLong();

        HttpResponse<String> cancelled = sendJson("POST", "/api/requests/" + requestId + "/cancel", null, customer.token());
        assertThat(cancelled.statusCode()).isEqualTo(200);
        assertThat(parseJson(cancelled.body()).get("status").asString()).isEqualTo("CANCELLED");

        HttpResponse<String> quoteCheck = sendJson("GET", "/api/quotes/" + quoteId, null, provider.token());
        assertThat(parseJson(quoteCheck.body()).get("status").asString()).isEqualTo("REJECTED");

        HttpResponse<String> notifCheck = sendJson("GET", "/api/notifications", null, provider.token());
        assertThat(notifCheck.body()).contains("REQUEST_CANCELLED");

        assertThat(sendJson("POST", "/api/requests/" + requestId + "/quotes/" + quoteId + "/accept", null, customer.token()).statusCode())
                .isEqualTo(409);
    }
}

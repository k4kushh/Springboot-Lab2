package com.homerepair.hub;

import com.homerepair.hub.domain.Booking;
import com.homerepair.hub.domain.Quote;
import com.homerepair.hub.domain.QuoteStatus;
import com.homerepair.hub.domain.RepairRequest;
import com.homerepair.hub.domain.RequestStatus;
import com.homerepair.hub.domain.Role;
import com.homerepair.hub.domain.ServiceCategory;
import com.homerepair.hub.dto.AuthResponse;
import com.homerepair.hub.dto.CreateQuoteRequestDto;
import com.homerepair.hub.dto.CreateRepairRequestDto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class ConcurrentQuoteAcceptanceIntegrationTest extends BaseIntegrationTest {

    @Test
    void concurrentQuoteAcceptancesProduceExactlyOneBookingAndProtectLosingProviderAccess() throws Exception {
        AuthResponse customer = registerUser("Alice", "alice-race@test.com", "StrongPass1!", Role.CUSTOMER, null, null);
        AuthResponse providerA = registerUser("Bob", "bob-race@test.com", "StrongPass1!", Role.PROVIDER, "Midtown", "PLUMBING");
        AuthResponse providerB = registerUser("Carol", "carol-race@test.com", "StrongPass1!", Role.PROVIDER, "Midtown", "PLUMBING");

        LocalDate date = LocalDate.now().plusDays(5);
        String secretAddress = "999 Private Lane, Unit 12";

        long requestId = parseJson(sendJson("POST", "/api/requests",
                new CreateRepairRequestDto(
                        "Main water line leak",
                        "Water pooling near basement shutoff valve.",
                        ServiceCategory.PLUMBING,
                        "Midtown",
                        secretAddress,
                        date
                ), customer.token()).body()).get("id").asLong();

        long quoteAId = parseJson(sendJson("POST", "/api/requests/" + requestId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("210.00"), date, "Provider A quote"),
                providerA.token()).body()).get("id").asLong();

        long quoteBId = parseJson(sendJson("POST", "/api/requests/" + requestId + "/quotes",
                new CreateQuoteRequestDto(new BigDecimal("205.00"), date.plusDays(1), "Provider B quote"),
                providerB.token()).body()).get("id").asLong();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch startGun = new CountDownLatch(1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<HttpResponse<String>> callA = pool.submit(() -> {
                ready.countDown();
                startGun.await(5, TimeUnit.SECONDS);
                return sendJson("POST", "/api/requests/" + requestId + "/quotes/" + quoteAId + "/accept", null, customer.token());
            });
            Future<HttpResponse<String>> callB = pool.submit(() -> {
                ready.countDown();
                startGun.await(5, TimeUnit.SECONDS);
                return sendJson("POST", "/api/requests/" + requestId + "/quotes/" + quoteBId + "/accept", null, customer.token());
            });

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            startGun.countDown();

            HttpResponse<String> respA = callA.get(15, TimeUnit.SECONDS);
            HttpResponse<String> respB = callB.get(15, TimeUnit.SECONDS);

            List<Integer> statuses = List.of(respA.statusCode(), respB.statusCode());
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);

            List<Booking> bookings = bookingRepository.findAll();
            assertThat(bookings).hasSize(1);
            Booking booking = bookings.get(0);
            assertThat(booking.getRepairRequest().getId()).isEqualTo(requestId);

            RepairRequest reloaded = repairRequestRepository.findById(requestId).orElseThrow();
            assertThat(reloaded.getStatus()).isEqualTo(RequestStatus.BOOKED);

            Quote qA = quoteRepository.findById(quoteAId).orElseThrow();
            Quote qB = quoteRepository.findById(quoteBId).orElseThrow();
            assertThat(List.of(qA.getStatus(), qB.getStatus()))
                    .containsExactlyInAnyOrder(QuoteStatus.ACCEPTED, QuoteStatus.REJECTED);

            String winningToken = booking.getProvider().getId().equals(providerA.user().id())
                    ? providerA.token() : providerB.token();
            String losingToken = booking.getProvider().getId().equals(providerA.user().id())
                    ? providerB.token() : providerA.token();

            HttpResponse<String> winnerReq = sendJson("GET", "/api/requests/" + requestId, null, winningToken);
            assertThat(winnerReq.statusCode()).isEqualTo(200);
            assertThat(winnerReq.body()).contains(secretAddress);

            HttpResponse<String> loserReq = sendJson("GET", "/api/requests/" + requestId, null, losingToken);
            assertThat(loserReq.statusCode()).isEqualTo(200);
            assertThat(loserReq.body()).doesNotContain(secretAddress);

            assertThat(sendJson("GET", "/api/bookings/" + booking.getId(), null, losingToken).statusCode()).isEqualTo(403);
            assertThat(sendJson("POST", "/api/bookings/" + booking.getId() + "/start", null, losingToken).statusCode()).isEqualTo(403);
            assertThat(sendJson("POST", "/api/bookings/" + booking.getId() + "/complete", null, losingToken).statusCode()).isEqualTo(403);
        } finally {
            pool.shutdownNow();
        }
    }
}

package com.homerepair.hub;

import com.homerepair.hub.domain.Role;
import com.homerepair.hub.domain.ServiceCategory;
import com.homerepair.hub.dto.AuthResponse;
import com.homerepair.hub.dto.CreateRepairRequestDto;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PhotoUploadIntegrationTest extends BaseIntegrationTest {

    // Minimal valid PNG header + IHDR + IEND bytes.
    private static final byte[] VALID_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x02, 0x00, 0x00, 0x00, (byte) 0x90, 0x77, 0x53, (byte) 0xDE
    };

    @Test
    void uploadAndDownloadPhotoAndRejectInvalidFiles() throws Exception {
        AuthResponse owner = registerUser("Owner", "owner@photo.test", "StrongPass1!", Role.CUSTOMER, null, null);
        AuthResponse otherCustomer = registerUser("Other", "other@photo.test", "StrongPass1!", Role.CUSTOMER, null, null);
        AuthResponse provider = registerUser("Provider", "prov@photo.test", "StrongPass1!", Role.PROVIDER, "East", "PLUMBING");

        CreateRepairRequestDto dto = new CreateRepairRequestDto(
                "Clogged kitchen drain",
                "Water drains slowly",
                ServiceCategory.PLUMBING,
                "East",
                "12 Pine Road",
                LocalDate.now().plusDays(2)
        );
        String dtoJson = objectMapper.writeValueAsString(dto);

        HttpResponse<String> created = sendMultipart("/api/requests/with-photo", dtoJson, "leak.png", "image/png", VALID_PNG, owner.token());
        assertThat(created.statusCode()).isEqualTo(201);
        long requestId = parseJson(created.body()).get("id").asLong();
        assertThat(parseJson(created.body()).get("photoUrl").asString()).isEqualTo("/api/requests/" + requestId + "/photo");

        HttpRequest getPhoto = HttpRequest.newBuilder()
                .uri(URI.create(url("/api/requests/" + requestId + "/photo")))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + provider.token())
                .GET()
                .build();
        HttpResponse<byte[]> downloaded = httpClient.send(getPhoto, HttpResponse.BodyHandlers.ofByteArray());
        assertThat(downloaded.statusCode()).isEqualTo(200);
        assertThat(downloaded.headers().firstValue("Content-Type")).hasValue("image/png");
        assertThat(downloaded.headers().firstValue("X-Content-Type-Options")).hasValue("nosniff");
        assertThat(downloaded.body()).isEqualTo(VALID_PNG);

        HttpRequest otherGet = HttpRequest.newBuilder()
                .uri(URI.create(url("/api/requests/" + requestId + "/photo")))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherCustomer.token())
                .GET()
                .build();
        assertThat(httpClient.send(otherGet, HttpResponse.BodyHandlers.ofByteArray()).statusCode()).isEqualTo(403);

        HttpResponse<String> spoofed = sendMultipart("/api/requests/" + requestId + "/photo", null,
                "fake.png", "image/png", "not-actually-a-png".getBytes(StandardCharsets.UTF_8), owner.token());
        assertThat(spoofed.statusCode()).isEqualTo(400);

        HttpResponse<String> pdf = sendMultipart("/api/requests/" + requestId + "/photo", null,
                "doc.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8), owner.token());
        assertThat(pdf.statusCode()).isEqualTo(400);

        HttpResponse<String> stolenReplace = sendMultipart("/api/requests/" + requestId + "/photo", null,
                "leak.png", "image/png", VALID_PNG, otherCustomer.token());
        assertThat(stolenReplace.statusCode()).isEqualTo(403);
    }

    private HttpResponse<String> sendMultipart(
            String path,
            String jsonDataPart,
            String filename,
            String contentType,
            byte[] fileBytes,
            String token
    ) throws Exception {
        String boundary = "----HomeRepairBoundary" + System.nanoTime();
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        if (jsonDataPart != null) {
            out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.write("Content-Disposition: form-data; name=\"data\"\r\n".getBytes(StandardCharsets.UTF_8));
            out.write("Content-Type: application/json\r\n\r\n".getBytes(StandardCharsets.UTF_8));
            out.write(jsonDataPart.getBytes(StandardCharsets.UTF_8));
            out.write("\r\n".getBytes(StandardCharsets.UTF_8));
        }

        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"photo\"; filename=\"" + filename + "\"\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(fileBytes);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url(path)))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.CONTENT_TYPE, "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}

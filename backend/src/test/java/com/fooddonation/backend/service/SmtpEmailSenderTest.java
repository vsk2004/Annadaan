
package com.fooddonation.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fooddonation.backend.exception.EmailDeliveryException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SmtpEmailSenderTest {

    private static final String API_KEY = "test-brevo-api-key";
    private static final String SENDER = "notifications@example.com";

    private final ObjectMapper objectMapper = new ObjectMapper();

    private HttpServer server;
    private SmtpEmailSender sender;

    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> apiKeyHeader = new AtomicReference<>();

    private volatile int responseStatus;
    private volatile String responseBody;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);

        responseStatus = 200;
        responseBody = """
                {"messageId":"<test-brevo-message-id>"}
                """;

        server.createContext("/v3/smtp/email", exchange -> {
            requestBody.set(new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8));

            apiKeyHeader.set(
                    exchange.getRequestHeaders().getFirst("api-key"));

            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json");

            exchange.sendResponseHeaders(responseStatus, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });

        server.start();

        String apiUrl = "http://127.0.0.1:"
                + server.getAddress().getPort() + "/v3/smtp/email";

        sender = new SmtpEmailSender(
                objectMapper,
                API_KEY,
                SENDER,
                "Annadaan",
                apiUrl
        );
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void sendsPlainTextResetEmailThroughBrevo() throws Exception {
        String messageId = sender.sendEmail(
                "user@example.com",
                null,
                "Reset password",
                null,
                "Use token test-reset-token"
        );

        assertEquals("<test-brevo-message-id>", messageId);
        assertEquals(API_KEY, apiKeyHeader.get());

        JsonNode json = objectMapper.readTree(requestBody.get());

        assertEquals(SENDER, json.path("sender").path("email").asText());
        assertEquals("Annadaan", json.path("sender").path("name").asText());
        assertEquals("user@example.com",
                json.path("to").get(0).path("email").asText());
        assertEquals("Reset password", json.path("subject").asText());
        assertTrue(json.path("textContent").asText()
                .contains("test-reset-token"));
    }

    @Test
    void sendsHtmlAndTextEmailWithRecipientName() throws Exception {
        sender.sendEmail(
                "john@example.com",
                "John Donor",
                "Donation accepted",
                "<h1>Accepted</h1>",
                "Accepted text"
        );

        JsonNode json = objectMapper.readTree(requestBody.get());

        assertEquals(
                "john@example.com",
                json.path("to").get(0).path("email").asText());

        assertEquals(
                "John Donor",
                json.path("to").get(0).path("name").asText());

        assertEquals("<h1>Accepted</h1>",
                json.path("htmlContent").asText());

        assertEquals("Accepted text",
                json.path("textContent").asText());
    }

    @Test
    void rejectsBrevoApiFailureWithoutExposingApiKey() {
        responseStatus = 401;
        responseBody = """
                {"message":"Invalid API key"}
                """;

        EmailDeliveryException exception = assertThrows(
                EmailDeliveryException.class,
                () -> sender.sendResetEmail(
                        "user@example.com", "Reset", "Reset token"));

        assertTrue(exception.getMessage().contains("401"));
        assertFalse(exception.getMessage().contains(API_KEY));
    }

    @Test
    void rejectsMissingApiKey() {
        SmtpEmailSender unconfiguredSender = new SmtpEmailSender(
                objectMapper,
                "",
                SENDER,
                "Annadaan",
                "http://127.0.0.1:" + server.getAddress().getPort()
                        + "/v3/smtp/email"
        );

        assertThrows(
                EmailDeliveryException.class,
                () -> unconfiguredSender.sendResetEmail(
                        "user@example.com", "Reset", "Body"));

        assertNull(requestBody.get());
    }

    @Test
    void rejectsMissingSenderAddress() {
        SmtpEmailSender unconfiguredSender = new SmtpEmailSender(
                objectMapper,
                API_KEY,
                "",
                "Annadaan",
                "http://127.0.0.1:" + server.getAddress().getPort()
                        + "/v3/smtp/email"
        );

        assertThrows(
                EmailDeliveryException.class,
                () -> unconfiguredSender.sendResetEmail(
                        "user@example.com", "Reset", "Body"));

        assertNull(requestBody.get());
    }

    @Test
    void rejectsBlankRecipientEmail() {
        assertThrows(
                EmailDeliveryException.class,
                () -> sender.sendEmail(
                        "   ", "Donor", "Subject", "<p>Hi</p>", "Hi"));

        assertNull(requestBody.get());
    }

    @Test
    void rejectsBrevoResponseWithoutMessageId() {
        responseBody = """
                {"message":"Accepted"}
                """;

        assertThrows(
                EmailDeliveryException.class,
                () -> sender.sendResetEmail(
                        "user@example.com", "Reset", "Body"));
    }
}

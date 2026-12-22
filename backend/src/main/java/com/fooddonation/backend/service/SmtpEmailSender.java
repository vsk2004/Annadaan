
package com.fooddonation.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fooddonation.backend.exception.EmailDeliveryException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class SmtpEmailSender {

    private static final Logger logger =
            LoggerFactory.getLogger(SmtpEmailSender.class);

    private static final String BREVO_API_URL =
            "https://api.brevo.com/v3/smtp/email";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String brevoApiKey;
    private final String senderAddress;
    private final String senderName;
    private final String apiUrl;

    public SmtpEmailSender(
            ObjectMapper objectMapper,
            @Value("${brevo.api-key:}") String brevoApiKey,
            @Value("${app.mail.from:}") String senderAddress,
            @Value("${app.mail.from-name:Annadaan}") String senderName,
            @Value("${brevo.api-url:https://api.brevo.com/v3/smtp/email}") String apiUrl) {

        this.objectMapper = objectMapper;
        this.brevoApiKey = brevoApiKey != null ? brevoApiKey.trim() : "";
        this.senderAddress = senderAddress != null ? senderAddress.trim() : "";
        this.senderName = senderName != null && !senderName.isBlank()
                ? senderName.trim() : "Annadaan";
        this.apiUrl = apiUrl != null ? apiUrl : BREVO_API_URL;

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public boolean isConfigured() {
        return !brevoApiKey.isEmpty() && !senderAddress.isEmpty();
    }

    public String sendEmail(
            String recipientEmail,
            String recipientName,
            String subject,
            String htmlContent,
            String textContent) {

        if (!isConfigured()) {
            throw new EmailDeliveryException(
                    "Brevo is not configured. Set BREVO_API_KEY and MAIL_FROM.");
        }

        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new EmailDeliveryException(
                    "Recipient email address is missing or blank.");
        }

        Map<String, Object> sender = new LinkedHashMap<>();
        sender.put("name", senderName);
        sender.put("email", senderAddress);

        Map<String, Object> recipient = new LinkedHashMap<>();
        recipient.put("email", recipientEmail.trim());

        if (recipientName != null && !recipientName.isBlank()) {
            recipient.put("name", recipientName.trim());
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sender", sender);
        payload.put("to", List.of(recipient));
        payload.put("subject", subject != null ? subject : "");

        boolean hasHtml = htmlContent != null && !htmlContent.isBlank();
        boolean hasText = textContent != null && !textContent.isBlank();

        if (hasHtml) {
            payload.put("htmlContent", htmlContent);
        }

        if (hasText) {
            payload.put("textContent", textContent);
        }

        if (!hasHtml && !hasText) {
            payload.put("textContent", "");
        }

        try {
            String requestBody = objectMapper.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl))
                    .timeout(Duration.ofSeconds(30))
                    .header("api-key", brevoApiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            requestBody, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                logger.error(
                        "Brevo API failed for email [{}]. HTTP status: {}, response: {}",
                        subject, response.statusCode(), response.body());

                throw new EmailDeliveryException(
                        "Brevo email delivery failed (HTTP "
                                + response.statusCode() + "): " + response.body());
            }

            JsonNode responseJson = objectMapper.readTree(response.body());
            String messageId = responseJson.path("messageId").asText("");

            if (messageId.isBlank()) {
                throw new EmailDeliveryException(
                        "Brevo accepted the request but returned no message ID.");
            }

            logger.info(
                    "Email [{}] accepted by Brevo for {} (messageId: {})",
                    subject, recipientEmail, messageId);

            return messageId;

        } catch (JsonProcessingException e) {
            logger.error("Failed to process Brevo email request.", e);
            throw new EmailDeliveryException(
                    "Failed to process Brevo email request.", e);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("Brevo email request was interrupted.", e);
            throw new EmailDeliveryException(
                    "Brevo email request was interrupted.", e);

        } catch (IOException e) {
            logger.error("Could not connect to Brevo API.", e);
            throw new EmailDeliveryException(
                    "Brevo API connection failed: " + e.getMessage(), e);
        }
    }

    public void sendResetEmail(
            String recipient, String subject, String textContent) {
        sendEmail(recipient, null, subject, null, textContent);
    }
}

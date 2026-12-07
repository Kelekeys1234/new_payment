package com.example.payment.service;

import com.example.payment.exception.EmailDeliveryException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Sends wallet and payment emails through Brevo's HTTPS transactional email API. */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "app.mail", name = "provider", havingValue = "brevo")
public class BrevoEmailService implements EmailService {

    private static final URI SEND_URI = URI.create("https://api.brevo.com/v3/smtp/email");

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String fromAddress;
    private final String fromName;

    public BrevoEmailService(ObjectMapper objectMapper,
                             @Value("${app.mail.api-key:}") String apiKey,
                             @Value("${app.mail.from:}") String fromAddress,
                             @Value("${app.mail.from-name:Nehemiah Building}") String fromName) {
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.fromAddress = fromAddress;
        this.fromName = fromName;
    }

    @Override
    public void sendWalletOtp(String toEmail, String otp) {
        send(toEmail, "Your wallet verification code", EmailTemplates.walletOtp(otp));
    }

    @Override
    public void sendPaymentConfirmationRequest(String toEmail, String payerName, BigDecimal amount, String currency,
                                               LocalDateTime submittedAt, String confirmUrl, String rejectUrl) {
        send(toEmail, "Payment confirmation needed - " + payerName,
                EmailTemplates.paymentSubmitted(payerName, amount, currency, submittedAt, confirmUrl, rejectUrl));
    }

    private void send(String toEmail, String subject, String html) {
        sendMessage(toEmail, subject, html);
    }

    @Override
    public void sendMessage(String toEmail, String subject, String html) {
        if (apiKey.isBlank() || fromAddress.isBlank()) {
            throw new EmailDeliveryException(
                    "Brevo email is not configured. Set APP_MAIL_API_KEY and APP_MAIL_FROM on the backend.", null);
        }

        Map<String, Object> payload = Map.of(
                "sender", Map.of("name", fromName, "email", fromAddress),
                "to", List.of(Map.of("email", toEmail)),
                "subject", subject,
                "htmlContent", html);
        try {
            String body = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder(SEND_URI)
                    .timeout(Duration.ofSeconds(20))
                    .header("api-key", apiKey)
                    .header("accept", "application/json")
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new EmailDeliveryException("Brevo rejected the email request (HTTP "
                        + response.statusCode() + "): " + response.body(), null);
            }
            log.info("Email sent through Brevo to {}", toEmail);
        } catch (JsonProcessingException e) {
            throw new EmailDeliveryException("Could not prepare email request for " + toEmail, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EmailDeliveryException("Email delivery was interrupted for " + toEmail, e);
        } catch (IOException e) {
            throw new EmailDeliveryException("Brevo email API request failed for " + toEmail, e);
        }
    }
}

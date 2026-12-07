package com.example.payment.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.example.payment.dto.UserResponse;

@Slf4j
@Service
public class PaymentNotificationService {

    private final EmailService emailService;

    @Value("${app.public-base-url}")
    private String publicBaseUrl;

    @Value("${app.giving.admin-email}")
    private String adminEmail;

    public PaymentNotificationService(EmailService emailService) {
        this.emailService = emailService;
    }

    @Async
    public void notifyAdmin(String paymentId, String confirmationToken, String payerName, BigDecimal amount,
                            String currency, LocalDateTime submittedAt) {
        String confirmUrl = publicBaseUrl + "/api/payments/confirm/" + confirmationToken;
        String rejectUrl = publicBaseUrl + "/api/payments/reject/" + confirmationToken;
        try {
            emailService.sendPaymentConfirmationRequest(adminEmail, payerName, amount, currency,
                    submittedAt, confirmUrl, rejectUrl);
        } catch (Exception e) {
            log.error("Failed to send payment confirmation email for payment {}: {}", paymentId,
                    e.getMessage(), e);
        }
    }

    @Async
    public void notifyUserJoined(UserResponse user) {
        if (user.getEmail() == null || user.getEmail().isBlank()) return;
        try {
            emailService.sendMessage(user.getEmail(), "Welcome to Nehemiah Builders",
                    EmailTemplates.welcome(user.getFullName()));
        } catch (Exception e) {
            log.error("Failed to send registration email to user {}: {}", user.getId(), e.getMessage(), e);
        }
    }

    @Async
    public void notifyPayerVerified(String paymentId, String recipientEmail, String payerName,
                                    BigDecimal amount, String currency) {
        if (recipientEmail == null || recipientEmail.isBlank()) return;
        try {
            emailService.sendMessage(recipientEmail, "Your payment has been verified",
                    EmailTemplates.paymentVerified(payerName, amount, currency, paymentId));
        } catch (Exception e) {
            log.error("Failed to send payment verification email for payment {}: {}", paymentId,
                    e.getMessage(), e);
        }
    }

}

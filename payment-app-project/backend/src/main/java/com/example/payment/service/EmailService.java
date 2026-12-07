package com.example.payment.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface EmailService {

    void sendWalletOtp(String toEmail, String otp);

    void sendPaymentConfirmationRequest(String toEmail, String payerName, BigDecimal amount, String currency,
                                         LocalDateTime submittedAt, String confirmUrl, String rejectUrl);

    void sendMessage(String toEmail, String subject, String html);
}

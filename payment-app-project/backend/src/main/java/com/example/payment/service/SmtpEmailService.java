package com.example.payment.service;

import com.example.payment.exception.EmailDeliveryException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Sends the payment-confirmation email via SMTP. Active when {@code app.mail.provider=smtp}.
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "app.mail", name = "provider", havingValue = "smtp")
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public SmtpEmailService(JavaMailSender mailSender, @Value("${app.mail.from}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public void sendWalletOtp(String toEmail, String otp) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject("Your wallet verification code");
            helper.setText(EmailTemplates.walletOtp(otp), true);
            mailSender.send(message);
        } catch (Exception e) {
            throw new EmailDeliveryException("Failed to send wallet verification email to " + toEmail, e);
        }
    }

    @Override
    public void sendPaymentConfirmationRequest(String toEmail, String payerName, BigDecimal amount, String currency,
                                                LocalDateTime submittedAt, String confirmUrl, String rejectUrl) {
        String html = EmailTemplates.paymentSubmitted(payerName, amount, currency, submittedAt, confirmUrl, rejectUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject("Payment confirmation needed - " + payerName + " (" + amount + " " + currency + ")");
            helper.setText(html, true);
            mailSender.send(message);
        } catch (Exception e) {
            throw new EmailDeliveryException("Failed to send payment confirmation email to " + toEmail, e);
        }
    }

    @Override
    public void sendMessage(String toEmail, String subject, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
        } catch (Exception e) {
            throw new EmailDeliveryException("Failed to send email to " + toEmail, e);
        }
    }
}

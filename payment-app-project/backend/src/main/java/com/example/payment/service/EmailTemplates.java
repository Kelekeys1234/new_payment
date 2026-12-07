package com.example.payment.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Responsive, table-based HTML email layouts that match the website's navy and coral palette. */
final class EmailTemplates {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a");

    private EmailTemplates() {
    }

    static String walletOtp(String otp) {
        String content = """
                <p style="margin:0 0 20px;color:#526386;font-size:16px;line-height:1.7">
                  Use this code to verify your wallet account. It expires in five minutes.
                </p>
                <div style="margin:26px 0;padding:19px 12px;border:1px solid #e4e9f2;background:#f6f8fc;
                            text-align:center;border-radius:4px">
                  <span style="color:#0d285e;font-family:Arial,sans-serif;font-size:32px;font-weight:800;
                               letter-spacing:9px">%s</span>
                </div>
                <p style="margin:0;color:#7180a0;font-size:13px;line-height:1.6">
                  If you did not request this code, you can safely ignore this message.
                </p>
                """.formatted(escape(otp));
        return layout("ACCOUNT SECURITY", "Your verification code", content,
                "Keep this code private. Our team will never ask you to share it.");
    }

    static String welcome(String name) {
        String content = """
                <div style="width:48px;height:48px;margin:0 auto 18px;border-radius:50%;background:#fff0e9;
                            color:#d9552a;text-align:center;font:700 24px/48px Arial,sans-serif">✓</div>
                <p style="margin:0 0 14px;color:#263e6c;font-size:17px;line-height:1.6">Hello %s,</p>
                <p style="margin:0;color:#526386;font-size:16px;line-height:1.75">
                  Welcome to Nehemiah Builders Partners International. Your registration is complete,
                  and we’re glad to have you with us.
                </p>
                """.formatted(escape(name));
        return layout("WELCOME", "You’re part of the community", content,
                "We’re grateful you chose to join Nehemiah Builders Partners International.");
    }

    static String paymentSubmitted(String payerName, BigDecimal amount, String currency,
                                   LocalDateTime submittedAt, String confirmUrl, String rejectUrl) {
        String content = """
                <p style="margin:0 0 21px;color:#526386;font-size:16px;line-height:1.65">
                  A payment has been submitted and is waiting for your review.
                </p>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"
                       style="margin:0 0 24px;border:1px solid #e4e9f2;border-radius:4px;background:#f8f9fc">
                  <tr><td style="padding:13px 16px;color:#7180a0;font-size:13px">Payer</td>
                      <td style="padding:13px 16px;text-align:right;color:#10295f;font-size:14px;font-weight:700">%s</td></tr>
                  <tr><td style="padding:13px 16px;border-top:1px solid #e4e9f2;color:#7180a0;font-size:13px">Amount</td>
                      <td style="padding:13px 16px;border-top:1px solid #e4e9f2;text-align:right;color:#10295f;font-size:18px;font-weight:800">%s %s</td></tr>
                  <tr><td style="padding:13px 16px;border-top:1px solid #e4e9f2;color:#7180a0;font-size:13px">Submitted</td>
                      <td style="padding:13px 16px;border-top:1px solid #e4e9f2;text-align:right;color:#263e6c;font-size:13px">%s</td></tr>
                </table>
                <table role="presentation" cellpadding="0" cellspacing="0" style="margin:0 auto 22px">
                  <tr>
                    <td style="padding-right:8px"><a href="%s" style="display:inline-block;padding:13px 20px;
                      background:#0d285e;border-radius:3px;color:#fff;text-decoration:none;font-size:14px;font-weight:700">Confirm payment</a></td>
                    <td><a href="%s" style="display:inline-block;padding:12px 18px;background:#fff;
                      border:1px solid #dce2ee;border-radius:3px;color:#536789;text-decoration:none;font-size:14px;font-weight:700">Reject</a></td>
                  </tr>
                </table>
                <p style="margin:0;color:#7180a0;font-size:12px;line-height:1.6">
                  If the buttons don’t work, open these links:<br/>Confirm: %s<br/>Reject: %s
                </p>
                """.formatted(escape(payerName), escape(amount.toPlainString()), escape(currency),
                escape(submittedAt.format(TIME_FORMAT)), escapeAttribute(confirmUrl), escapeAttribute(rejectUrl),
                escape(confirmUrl), escape(rejectUrl));
        return layout("PAYMENT REVIEW", "A payment needs your attention", content,
                "Please review the payment before confirming it.");
    }

    static String paymentVerified(String payerName, BigDecimal amount, String currency, String paymentId) {
        String content = """
                <div style="margin:0 auto 18px;width:52px;height:52px;border-radius:50%;background:#e4f7ee;
                            color:#1e7a51;text-align:center;font:700 26px/52px Arial,sans-serif">✓</div>
                <p style="margin:0 0 18px;color:#526386;font-size:16px;line-height:1.7">Hello %s, your payment has been verified. Thank you for your support.</p>
                <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"
                       style="border:1px solid #e4e9f2;border-radius:4px;background:#f8f9fc">
                  <tr><td style="padding:14px 16px;color:#7180a0;font-size:13px">Verified amount</td>
                      <td style="padding:14px 16px;text-align:right;color:#10295f;font-size:18px;font-weight:800">%s %s</td></tr>
                  <tr><td style="padding:14px 16px;border-top:1px solid #e4e9f2;color:#7180a0;font-size:13px">Reference</td>
                      <td style="padding:14px 16px;border-top:1px solid #e4e9f2;text-align:right;color:#263e6c;font-size:13px;font-weight:700">%s</td></tr>
                </table>
                """.formatted(escape(payerName), escape(amount.toPlainString()), escape(currency), escape(paymentId));
        return layout("PAYMENT RECEIPT", "Your payment is confirmed", content,
                "Thank you for supporting Nehemiah Builders Partners International.");
    }

    private static String layout(String eyebrow, String title, String content, String footerMessage) {
        return """
                <!doctype html>
                <html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"></head>
                <body style="margin:0;padding:0;background:#f1f3f9;font-family:Arial,Helvetica,sans-serif;color:#10295f">
                  <div style="display:none;max-height:0;overflow:hidden;opacity:0">%s</div>
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#f1f3f9;padding:34px 12px">
                    <tr><td align="center">
                      <table role="presentation" width="600" cellpadding="0" cellspacing="0" style="width:100%%;max-width:600px">
                        <tr><td style="padding:21px 28px;background:#0d285e;border-bottom:4px solid #ff7542">
                          <div style="color:#fff;font-size:15px;font-weight:800;letter-spacing:1.2px">NEHEMIAH BUILDERS</div>
                          <div style="margin-top:5px;color:#c7d2e8;font-size:10px;letter-spacing:2px">PARTNERS INTERNATIONAL</div>
                        </td></tr>
                        <tr><td style="padding:34px 38px 32px;background:#fff">
                          <div style="margin-bottom:10px;color:#d9552a;font-size:10px;font-weight:800;letter-spacing:2px">%s</div>
                          <h1 style="margin:0 0 22px;color:#0d285e;font-size:27px;line-height:1.25;font-weight:800">%s</h1>
                          %s
                        </td></tr>
                        <tr><td style="padding:22px 28px;text-align:center;background:#e8edf7">
                          <p style="margin:0 0 7px;color:#536789;font-size:12px;line-height:1.6">%s</p>
                          <p style="margin:0;color:#7180a0;font-size:10px;letter-spacing:1px">NEHEMIAH BUILDERS PARTNERS INTERNATIONAL</p>
                        </td></tr>
                      </table>
                    </td></tr>
                  </table>
                </body></html>
                """.formatted(escape(title), escape(eyebrow), escape(title), content, escape(footerMessage));
    }

    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String escapeAttribute(String value) {
        return escape(value);
    }
}

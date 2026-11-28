package com.archivalia.fine.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class EmailService {

    private static final String BREVO_ENDPOINT = "https://api.brevo.com/v3/smtp/email";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String resendApiKey;
    private final String fromAddress;

    @Value("${MAIL_USERNAME:${spring.mail.username:}}")
    private String adminEmail;

    public EmailService(
            ObjectMapper objectMapper,
            @Value("${RESEND_API_KEY:${resend.api-key:}}") String resendApiKey,
            @Value("${MAIL_FROM:${resend.from:harshamedapati235@gmail.com}}") String fromAddress) {
        this.objectMapper = objectMapper;
        this.resendApiKey = resendApiKey == null ? "" : resendApiKey.trim();
        this.fromAddress = (fromAddress == null || fromAddress.isBlank())
                ? "harshamedapati235@gmail.com"
                : fromAddress.trim();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    // ---------------------------------------------------------
    // 1. EMAIL TO ADMIN WHEN USER SUBMITS PAYMENT
    // ---------------------------------------------------------
    public void sendPaymentSubmittedEmail(
            Long fineId,
            Long borrowId,
            Long userId,
            Double fineAmount) {

        String subject = "Archivalia - Fine Payment Pending Approval";
        String text =
                "Dear Administrator,\n\n"
                + "A user has submitted a fine payment "
                + "for admin verification.\n\n"
                + "Payment Details:\n"
                + "Fine ID: " + fineId + "\n"
                + "Borrow ID: " + borrowId + "\n"
                + "User ID: " + userId + "\n"
                + "Fine Amount: ₹" + fineAmount + "\n"
                + "Payment Status: PENDING_APPROVAL\n\n"
                + "Please verify the payment in the "
                + "Archivalia admin dashboard and approve "
                + "or reject it accordingly.\n\n"
                + "Regards,\n"
                + "Archivalia Digital E-Library";

        sendViaBrevo(adminEmail, subject, text);
    }

    // ---------------------------------------------------------
    // 2. EMAIL TO USER WHEN ADMIN APPROVES PAYMENT
    // ---------------------------------------------------------
    public void sendPaymentApprovedEmail(
            String userEmail,
            String userName,
            Long fineId,
            Double fineAmount) {

        String subject = "Archivalia - Fine Payment Approved";
        String text =
                "Dear " + userName + ",\n\n"
                + "Your fine payment has been successfully "
                + "verified and approved by the Archivalia administrator.\n\n"
                + "Payment Details:\n"
                + "Fine ID: " + fineId + "\n"
                + "Fine Amount: ₹" + fineAmount + "\n"
                + "Payment Status: APPROVED\n"
                + "Fine Status: PAID\n\n"
                + "Your fine has been marked as PAID. "
                + "If this fine was blocking a book return, "
                + "you can now proceed with the return.\n\n"
                + "Thank you for using Archivalia Digital E-Library.\n\n"
                + "Regards,\n"
                + "Archivalia Digital E-Library";

        sendViaBrevo(userEmail, subject, text);
    }

    // ---------------------------------------------------------
    // 3. EMAIL TO USER WHEN ADMIN REJECTS PAYMENT
    // ---------------------------------------------------------
    public void sendPaymentRejectedEmail(
            String userEmail,
            String userName,
            Long fineId,
            Double fineAmount) {

        String subject = "Archivalia - Fine Payment Rejected";
        String text =
                "Dear " + userName + ",\n\n"
                + "Your fine payment submitted through "
                + "Archivalia Digital E-Library could not be "
                + "verified by the administrator.\n\n"
                + "Payment Details:\n"
                + "Fine ID: " + fineId + "\n"
                + "Fine Amount: ₹" + fineAmount + "\n"
                + "Payment Status: REJECTED\n"
                + "Fine Status: UNPAID\n\n"
                + "Please verify your payment details and "
                + "submit the payment again if you have made "
                + "the payment successfully.\n\n"
                + "Your fine remains unpaid until the payment "
                + "is verified and approved by the administrator.\n\n"
                + "Thank you for using Archivalia Digital E-Library.\n\n"
                + "Regards,\n"
                + "Archivalia Digital E-Library";

        sendViaBrevo(userEmail, subject, text);
    }

    private void sendViaBrevo(String to, String subject, String text) {
        if (resendApiKey.isEmpty()) {
            throw new IllegalStateException("BREVO_API_KEY (RESEND_API_KEY) is not configured");
        }
        if (to == null || to.isBlank()) {
            throw new IllegalArgumentException("Recipient email address is empty");
        }

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sender", Map.of(
                    "name", "Archivalia Digital E-Library",
                    "email", fromAddress
            ));
            payload.put("to", List.of(Map.of("email", to.trim())));
            payload.put("subject", subject);
            payload.put("textContent", text);

            String jsonBody = objectMapper.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BREVO_ENDPOINT))
                    .timeout(Duration.ofSeconds(15))
                    .header("api-key", resendApiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new RuntimeException(
                        "Brevo API returned HTTP " + response.statusCode()
                                + ": " + response.body()
                );
            }
        } catch (Exception ex) {
            throw new RuntimeException("Failed to send email via Brevo: " + ex.getMessage(), ex);
        }
    }
}
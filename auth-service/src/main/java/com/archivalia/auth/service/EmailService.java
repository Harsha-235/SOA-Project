package com.archivalia.auth.service;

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

    // =========================
    // EMAIL VERIFICATION OTP
    // =========================

    public void sendEmailOtp(String to, String otp) {
        String subject = "Archivalia - Email Verification OTP";
        String text =
                "Hello,\n\n" +
                "Your Archivalia email verification OTP is:\n\n" +
                otp + "\n\n" +
                "This OTP is valid for 5 minutes.\n\n" +
                "If you did not create an Archivalia account, " +
                "please ignore this email.\n\n" +
                "Regards,\n" +
                "Archivalia Digital E-Library";

        sendViaBrevo(to, subject, text);
    }

    // =========================
    // LOGIN NOTIFICATION
    // =========================

    public void sendLoginNotification(String to, String name) {
        String subject = "Archivalia - Login Successful";
        String text =
                "Hello " + name + ",\n\n" +
                "You have successfully logged in to your " +
                "Archivalia Digital E-Library account.\n\n" +
                "If you did not perform this login, please contact " +
                "the Archivalia administrator immediately.\n\n" +
                "Regards,\n" +
                "Archivalia Digital E-Library";

        sendViaBrevo(to, subject, text);
    }

    // =========================
    // PASSWORD RESET OTP
    // =========================

    public void sendPasswordResetOtp(
            String to,
            String userName,
            String otp) {
        String subject = "Archivalia - Password Reset OTP";
        String text =
                "Hello " + userName + ",\n\n" +
                "We received a request to reset your " +
                "Archivalia Digital E-Library password.\n\n" +
                "Your password reset OTP is: " + otp + "\n\n" +
                "This OTP is valid for 5 minutes.\n\n" +
                "If you did not request a password reset, " +
                "please ignore this email.\n\n" +
                "Regards,\n" +
                "Archivalia Digital E-Library";

        sendViaBrevo(to, subject, text);
    }

    // =========================
    // ACCOUNT SUSPENSION
    // =========================

    public void sendAccountSuspensionEmail(
            String to,
            String userName) {
        String subject = "Archivalia - Account Suspended";
        String text =
                "Hello " + userName + ",\n\n" +
                "Your Archivalia Digital E-Library account " +
                "has been suspended by the administrator.\n\n" +
                "Your account is currently unavailable for login " +
                "and other protected activities.\n\n" +
                "Your borrowing, fine, payment, and account history " +
                "have not been deleted.\n\n" +
                "If you believe this suspension was made in error " +
                "or you need further information, please contact " +
                "the Archivalia administrator.\n\n" +
                "Regards,\n" +
                "Archivalia Digital E-Library";

        sendViaBrevo(to, subject, text);
    }

    // =========================
    // ACCOUNT DELETION
    // =========================

    public void sendAccountDeletionEmail(
            String to,
            String userName) {
        String subject = "Archivalia - Account Deleted";
        String text =
                "Dear " + userName + ",\n\n" +
                "Your Archivalia Digital E-Library account " +
                "has been successfully deleted.\n\n" +
                "The account deletion has been processed by the " +
                "Archivalia administrator.\n\n" +
                "Thank you for using Archivalia Digital E-Library.\n\n" +
                "Regards,\n" +
                "Archivalia Digital E-Library";

        sendViaBrevo(to, subject, text);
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
package com.archivalia.borrow.service;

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

    private static final String RESEND_ENDPOINT = "https://api.resend.com/emails";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String resendApiKey;
    private final String fromAddress;

    public EmailService(
            ObjectMapper objectMapper,
            @Value("${RESEND_API_KEY:${resend.api-key:}}") String resendApiKey,
            @Value("${MAIL_FROM:${resend.from:onboarding@resend.dev}}") String fromAddress) {
        this.objectMapper = objectMapper;
        this.resendApiKey = resendApiKey == null ? "" : resendApiKey.trim();
        this.fromAddress = (fromAddress == null || fromAddress.isBlank())
                ? "onboarding@resend.dev"
                : fromAddress.trim();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public void sendBorrowConfirmation(
            String to,
            String userName,
            String bookTitle,
            String issueDate,
            String dueDate) {

        String subject = "Archivalia - Book Borrowing Confirmation";
        String text =
                "Hello " + userName + ",\n\n" +
                "Your book has been successfully borrowed from " +
                "Archivalia Digital E-Library.\n\n" +
                "Book: " + bookTitle + "\n" +
                "Issue Date: " + issueDate + "\n" +
                "Due Date: " + dueDate + "\n\n" +
                "Please return the book on or before the due date.\n\n" +
                "Regards,\n" +
                "Archivalia Digital E-Library";

        sendViaResend(to, subject, text);
    }

    public void sendReturnConfirmation(
            String to,
            String userName,
            String bookTitle,
            String returnDate,
            double fine) {

        String subject = "Archivalia - Book Return Confirmation";
        String text =
                "Hello " + userName + ",\n\n" +
                "Your book has been successfully returned.\n\n" +
                "Book: " + bookTitle + "\n" +
                "Return Date: " + returnDate + "\n" +
                "Fine: ₹" + fine + "\n\n" +
                "Thank you for using Archivalia Digital E-Library.\n\n" +
                "Regards,\n" +
                "Archivalia Digital E-Library";

        sendViaResend(to, subject, text);
    }

    public void sendNewBorrowRequestEmail(
            String to,
            String adminName,
            String userName,
            String userEmail,
            String bookTitle,
            String requestDate) {

        String subject = "Archivalia - New Book Borrow Request";
        String text =
                "Hello " + adminName + ",\n\n" +
                "A new book borrowing request has been submitted " +
                "in Archivalia Digital E-Library.\n\n" +
                "Student Name: " + userName + "\n" +
                "Student Email: " + userEmail + "\n" +
                "Book: " + bookTitle + "\n" +
                "Request Date: " + requestDate + "\n\n" +
                "Please log in to the Archivalia Admin Dashboard " +
                "to review and approve or reject this request.\n\n" +
                "Regards,\n" +
                "Archivalia Digital E-Library";

        sendViaResend(to, subject, text);
    }

    private void sendViaResend(String to, String subject, String text) {
        if (resendApiKey.isEmpty()) {
            throw new IllegalStateException("RESEND_API_KEY is not configured");
        }

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("from", fromAddress);
            payload.put("to", List.of(to));
            payload.put("subject", subject);
            payload.put("text", text);

            String jsonBody = objectMapper.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(RESEND_ENDPOINT))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + resendApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new RuntimeException(
                        "Resend API returned HTTP " + response.statusCode()
                                + ": " + response.body()
                );
            }
        } catch (Exception ex) {
            throw new RuntimeException("Failed to send email via Resend: " + ex.getMessage(), ex);
        }
    }
}
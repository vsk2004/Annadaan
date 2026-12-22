package com.fooddonation.backend.service;

import com.fooddonation.backend.exception.EmailDeliveryException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

@Component
public class SmtpEmailSender {

    private static final Logger logger = LoggerFactory.getLogger(SmtpEmailSender.class);
    private static final String DEFAULT_SENDER_ADDRESS = "projectannadaan@gmail.com";
    private static final String DEFAULT_SENDER_NAME = "Annadaan";

    private final JavaMailSender mailSender;
    private final String smtpUsername;
    private final String smtpPassword;
    private final String senderAddress;
    private final String senderName;

    @Autowired
    public SmtpEmailSender(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:${MAIL_USERNAME:}}") String smtpUsername,
            @Value("${spring.mail.password:${MAIL_PASSWORD:}}") String smtpPassword,
            @Value("${app.mail.from:${MAIL_FROM:}}") String senderAddress,
            @Value("${app.mail.from-name:${MAIL_FROM_NAME:Annadaan}}") String senderName) {
        this.mailSender = mailSender;
        this.smtpUsername = smtpUsername != null ? smtpUsername.trim() : "";
        this.smtpPassword = smtpPassword != null ? smtpPassword.trim() : "";
        String trimmedFrom = senderAddress != null ? senderAddress.trim() : "";
        if (!trimmedFrom.isEmpty()) {
            this.senderAddress = trimmedFrom;
        } else if (!this.smtpUsername.isEmpty()) {
            this.senderAddress = this.smtpUsername;
        } else {
            this.senderAddress = DEFAULT_SENDER_ADDRESS;
        }
        this.senderName = (senderName != null && !senderName.isBlank()) ? senderName.trim() : DEFAULT_SENDER_NAME;
    }

    public boolean isConfigured() {
        return mailSender != null && !smtpUsername.isEmpty() && !smtpPassword.isEmpty();
    }

    public String sendEmail(String recipientEmail, String recipientName, String subject,
                            String htmlContent, String textContent) {
        if (!isConfigured()) {
            logger.error("Gmail SMTP credentials are not configured; email was not sent. Please set MAIL_USERNAME and MAIL_PASSWORD (Gmail App Password) in backend/.env.");
            throw new EmailDeliveryException("Gmail SMTP credentials are not configured; email was not sent. Please set MAIL_USERNAME and MAIL_PASSWORD in backend/.env.");
        }

        if (recipientEmail == null || recipientEmail.isBlank()) {
            logger.error("Cannot send email: recipient email address is missing or blank");
            throw new EmailDeliveryException("Recipient email address is missing or blank");
        }

        boolean hasHtml = htmlContent != null && !htmlContent.isBlank();
        boolean hasText = textContent != null && !textContent.isBlank();

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, hasHtml, StandardCharsets.UTF_8.name());

            helper.setFrom(new InternetAddress(senderAddress, senderName, StandardCharsets.UTF_8.name()));
            if (recipientName != null && !recipientName.isBlank()) {
                helper.setTo(new InternetAddress(recipientEmail.trim(), recipientName.trim(), StandardCharsets.UTF_8.name()));
            } else {
                helper.setTo(recipientEmail.trim());
            }
            helper.setSubject(subject != null ? subject : "");

            if (hasHtml && hasText) {
                helper.setText(textContent, htmlContent);
            } else if (hasHtml) {
                helper.setText(htmlContent, true);
            } else if (hasText) {
                helper.setText(textContent, false);
            } else {
                helper.setText("", false);
            }

            message.saveChanges();
            mailSender.send(message);

            String messageId = message.getMessageID();
            logger.info("Email [{}] sent successfully via Gmail SMTP to {} (messageId: {})",
                    subject, recipientEmail, messageId);
            return messageId;
        } catch (MailAuthenticationException e) {
            logger.error("Gmail SMTP authentication failed for email [{}]. Verify MAIL_USERNAME and Gmail App Password.", subject);
            throw new EmailDeliveryException("SMTP authentication failed. Check MAIL_USERNAME and Gmail App Password in backend/.env.", e);
        } catch (MailException e) {
            logger.error("SMTP email delivery failed for [{}] ({}): {}", subject, e.getClass().getSimpleName(), e.getMessage());
            throw new EmailDeliveryException("SMTP email delivery failed: " + e.getMessage(), e);
        } catch (MessagingException | UnsupportedEncodingException e) {
            logger.error("Failed to compose email [{}] ({}): {}", subject, e.getClass().getSimpleName(), e.getMessage());
            throw new EmailDeliveryException("Failed to compose email message: " + e.getMessage(), e);
        }
    }

    public void sendResetEmail(String recipient, String subject, String textContent) {
        sendEmail(recipient, null, subject, null, textContent);
    }
}

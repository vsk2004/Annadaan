package com.fooddonation.backend.service;

import com.fooddonation.backend.exception.EmailDeliveryException;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SmtpEmailSenderTest {

    private static final String SMTP_USERNAME = "sender@gmail.com";
    private static final String SMTP_PASSWORD = "test-app-password";
    private static final String RESET_TOKEN = "test-reset-token";

    @Mock
    private JavaMailSender javaMailSender;

    private SmtpEmailSender sender;

    @BeforeEach
    void setUp() {
        lenient().when(javaMailSender.createMimeMessage())
                .thenAnswer(invocation -> new MimeMessage(Session.getInstance(new Properties())));
        sender = new SmtpEmailSender(javaMailSender, SMTP_USERNAME, SMTP_PASSWORD, "sender@gmail.com", "Annadaan");
    }

    @Test
    void sendsPlainTextResetEmailViaJavaMailSender() throws Exception {
        sender.sendResetEmail("user@example.com", "Reset password", "Use token " + RESET_TOKEN);

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender).send(captor.capture());

        MimeMessage message = captor.getValue();
        InternetAddress from = (InternetAddress) message.getFrom()[0];
        assertEquals("sender@gmail.com", from.getAddress());
        assertEquals("Annadaan", from.getPersonal());
        assertEquals("user@example.com", ((InternetAddress) message.getAllRecipients()[0]).getAddress());
        assertEquals("Reset password", message.getSubject());
        assertTrue(message.getContent().toString().contains(RESET_TOKEN));
        assertNotNull(message.getMessageID());
    }

    @Test
    void sendsHtmlAndTextMultipartEmailWithRecipientName() throws Exception {
        String messageId = sender.sendEmail(
                "john@example.com",
                "John Donor",
                "Your Annadaan Donation Has Been Accepted!",
                "<h1>Accepted</h1>",
                "Accepted text"
        );

        assertNotNull(messageId);
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender).send(captor.capture());

        MimeMessage message = captor.getValue();
        InternetAddress from = (InternetAddress) message.getFrom()[0];
        InternetAddress to = (InternetAddress) message.getAllRecipients()[0];
        assertEquals("sender@gmail.com", from.getAddress());
        assertEquals("Annadaan", from.getPersonal());
        assertEquals("john@example.com", to.getAddress());
        assertEquals("John Donor", to.getPersonal());
        assertEquals("Your Annadaan Donation Has Been Accepted!", message.getSubject());

        assertInstanceOf(Multipart.class, message.getContent());
        String combinedText = collectMultipartContent((Multipart) message.getContent(), "text/plain");
        String combinedHtml = collectMultipartContent((Multipart) message.getContent(), "text/html");
        assertTrue(combinedText.contains("Accepted text"));
        assertTrue(combinedHtml.contains("<h1>Accepted</h1>"));
    }

    private String collectMultipartContent(Multipart multipart, String mimePrefix) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < multipart.getCount(); i++) {
            var part = multipart.getBodyPart(i);
            Object content = part.getContent();
            if (content instanceof Multipart nested) {
                sb.append(collectMultipartContent(nested, mimePrefix));
            } else if (part.getContentType() != null && part.getContentType().toLowerCase().startsWith(mimePrefix)) {
                sb.append(content);
            }
        }
        return sb.toString();
    }

    @Test
    void fallsBackToSmtpUsernameWhenMailFromIsBlank() throws Exception {
        SmtpEmailSender fallbackSender = new SmtpEmailSender(javaMailSender, SMTP_USERNAME, SMTP_PASSWORD, "", "Annadaan");

        fallbackSender.sendResetEmail("user@example.com", "Subject", "Body");

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender).send(captor.capture());
        assertEquals(SMTP_USERNAME, ((InternetAddress) captor.getValue().getFrom()[0]).getAddress());
    }

    @Test
    void rejectsAuthenticationFailureWithoutExposingSecrets() {
        doThrow(new MailAuthenticationException("535-5.7.8 Username and Password not accepted"))
                .when(javaMailSender).send(any(MimeMessage.class));

        EmailDeliveryException exception = assertThrows(EmailDeliveryException.class,
                () -> sender.sendResetEmail("user@example.com", "Reset password", RESET_TOKEN));

        assertFalse(exception.getMessage().contains(SMTP_PASSWORD));
        assertFalse(exception.getMessage().contains(RESET_TOKEN));
        assertTrue(exception.getMessage().contains("SMTP authentication failed"));
    }

    @Test
    void rejectsMailSendFailureWithoutExposingSecrets() {
        doThrow(new MailSendException("Connection timed out"))
                .when(javaMailSender).send(any(MimeMessage.class));

        EmailDeliveryException exception = assertThrows(EmailDeliveryException.class,
                () -> sender.sendResetEmail("user@example.com", "Reset password", RESET_TOKEN));

        assertFalse(exception.getMessage().contains(SMTP_PASSWORD));
        assertFalse(exception.getMessage().contains(RESET_TOKEN));
        assertTrue(exception.getMessage().contains("Connection timed out"));
    }

    @Test
    void rejectsMissingCredentialsWithoutCallingMailSender() {
        SmtpEmailSender unconfiguredSender = new SmtpEmailSender(javaMailSender, "", "", "sender@gmail.com", "Annadaan");

        assertThrows(EmailDeliveryException.class,
                () -> unconfiguredSender.sendResetEmail("user@example.com", "Reset password", RESET_TOKEN));
        verify(javaMailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void rejectsBlankRecipientEmail() {
        assertThrows(EmailDeliveryException.class,
                () -> sender.sendEmail("   ", "Donor", "Subject", "<p>hi</p>", "hi"));
        verify(javaMailSender, never()).send(any(MimeMessage.class));
    }
}

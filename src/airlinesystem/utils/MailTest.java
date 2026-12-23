package airlinesystem.utils;

import javax.mail.*;
import javax.mail.internet.*;
import java.util.Properties;

/**
 * Standalone SMTP connection test - completely separate from the booking
 * screens. Run THIS directly (right-click this file -> Run File) instead of
 * the whole app, so you get a pass/fail answer in a few seconds instead of
 * clicking through Login -> New Booking -> Seat Selection -> Confirm every
 * single time.
 *
 * It sends one plain test email to yourself using whatever is currently in
 * MailConfig.java, and prints exactly what happened.
 */
public class MailTest {
    public static void main(String[] args) {
        System.out.println("Testing SMTP connection...");
        System.out.println("Host: " + MailConfig.SMTP_HOST + ":" + MailConfig.SMTP_PORT);
        System.out.println("From: " + MailConfig.SENDER_EMAIL);
        System.out.println();

        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", MailConfig.SMTP_HOST);
        props.put("mail.smtp.port", String.valueOf(MailConfig.SMTP_PORT));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        // Prints the full back-and-forth with the Gmail server - very useful
        // for seeing exactly where it fails.
        props.put("mail.debug", "true");

        Session session = Session.getInstance(props, new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(MailConfig.SENDER_EMAIL, MailConfig.SENDER_PASSWORD);
            }
        });
        session.setDebug(true);

        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(MailConfig.SENDER_EMAIL, MailConfig.SENDER_DISPLAY_NAME));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(MailConfig.SENDER_EMAIL));
            message.setSubject("SkyWings SMTP Test");
            message.setText("If you're reading this, your SMTP settings work!");

            Transport.send(message);

            System.out.println();
            System.out.println("=================================");
            System.out.println("SUCCESS! Check " + MailConfig.SENDER_EMAIL + "'s inbox.");
            System.out.println("=================================");
        } catch (Exception e) {
            System.out.println();
            System.out.println("=================================");
            System.out.println("FAILED: " + e.getClass().getSimpleName());
            System.out.println("Message: " + e.getMessage());
            System.out.println("=================================");
            e.printStackTrace();
        }
    }
}
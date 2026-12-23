package airlinesystem.utils;

import airlinesystemModels.Booking;
import airlinesystemModels.Flight;

import javax.mail.*;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMultipart;
import java.io.File;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.Properties;

/**
 * Sends the booking confirmation email (with the PDF ticket attached).
 *
 * REQUIRES two libraries to be added to the project (Right-click Project ->
 * Properties -> Libraries -> Compile -> Add JAR/Folder for each):
 *
 *   1. javax.mail-1.6.2.jar ("com.sun.mail:javax.mail:1.6.2")
 *      https://mvnrepository.com/artifact/com.sun.mail/javax.mail
 *
 *   2. javax.activation-1.2.0.jar ("com.sun.activation:javax.activation")
 *      https://mvnrepository.com/artifact/com.sun.activation/javax.activation
 *      This one is easy to miss: on Java 11+ the JDK no longer bundles
 *      javax.activation, so without this jar you'll get
 *      "NoClassDefFoundError: javax/activation/DataHandler" the first time
 *      an email is actually sent (attaching the PDF is what needs it).
 *
 * Also fill in your real SMTP credentials in MailConfig.java before this will send anything.
 */
public final class EmailService {

    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("hh:mm a");

    private EmailService() {}

    public static void sendBookingConfirmation(String toEmail, String passengerFirstName,
                                                 Booking booking, Flight flight, File pdfTicket) throws MessagingException {

        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", MailConfig.SMTP_HOST);
        props.put("mail.smtp.port", String.valueOf(MailConfig.SMTP_PORT));
        // Without these, a bad/placeholder MailConfig (or an unreachable SMTP
        // server) can hang for minutes instead of failing - which used to
        // freeze the whole booking screen. 10s is plenty for a real server.
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(MailConfig.SENDER_EMAIL, MailConfig.SENDER_PASSWORD);
            }
        });

        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(MailConfig.SENDER_EMAIL, MailConfig.SENDER_DISPLAY_NAME));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail));
            message.setSubject("Booking Confirmation - BK" + booking.getBookingId());

            String rawClass = booking.getSeatClass();
            String classLabel = "FIRST".equalsIgnoreCase(rawClass) ? "First Class"
                    : "BUSINESS".equalsIgnoreCase(rawClass) ? "Business Class" : "Economy";
            String priceStr = booking.getPricePaid() == null ? "0.00" :
                    booking.getPricePaid().setScale(2, RoundingMode.HALF_UP).toPlainString();
            String timeStr = flight.getFlightTime() == null ? "" : TIME_FORMAT.format(flight.getFlightTime());
            java.time.LocalDateTime arrival = flight.getEstimatedArrivalDateTime();
            String arrivalStr = arrival == null ? "" : arrival.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, hh:mm a"));

            String body =
                "Dear " + passengerFirstName + ",\n\n" +
                "Your flight has been successfully confirmed.\n\n" +
                "Booking Reference: BK" + booking.getBookingId() + "\n" +
                "Flight: #" + flight.getFlightId() + "\n" +
                "From: " + flight.getDeparture() + "\n" +
                "To: " + flight.getDestination() + "\n" +
                "Date: " + flight.getFlightDate() + "\n" +
                "Time: " + timeStr + "\n" +
                "Estimated Arrival: " + arrivalStr + "\n" +
                "Seat: " + booking.getSeatNumber() + "\n" +
                "Class: " + classLabel + "\n" +
                "Fare Paid: $" + priceStr + "\n\n" +
                "Your electronic ticket is attached to this email.\n\n" +
                "Thank you for flying with SkyWings Airlines.\n";

            MimeBodyPart textPart = new MimeBodyPart();
            textPart.setText(body);

            MimeMultipart multipart = new MimeMultipart();
            multipart.addBodyPart(textPart);

            if (pdfTicket != null && pdfTicket.exists()) {
                MimeBodyPart attachmentPart = new MimeBodyPart();
                attachmentPart.attachFile(pdfTicket);
                attachmentPart.setFileName("ticket_BK" + booking.getBookingId() + ".pdf");
                multipart.addBodyPart(attachmentPart);
            }

            message.setContent(multipart);
            Transport.send(message);

        } catch (Exception e) {
            throw new MessagingException("Failed to send booking confirmation email", e);
        }
    }
}
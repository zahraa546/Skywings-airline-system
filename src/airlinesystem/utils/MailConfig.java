package airlinesystem.utils;

/**
 * SMTP settings used to send booking confirmation emails.
 *
 * IMPORTANT: fill these in with your own mail account before email sending will work.
 * For Gmail: enable 2-Step Verification on the account, then create an "App Password"
 * (Google Account -> Security -> App passwords) and use that here - NOT your normal
 * Gmail password.
 *
 * This class only compiles/runs once the Jakarta/JavaMail library has been added to
 * the project (see EmailService.java for the exact jar to add in NetBeans).
 */
public final class MailConfig {

    // SMTP server for your email provider. Gmais
    public static final String SMTP_HOST = "smtp.gmail.com";
    public static final int SMTP_PORT = 587;

    // The account that will send ticket emails.
    public static final String SENDER_EMAIL = "zahramslmani@gmail.com";
    public static final String SENDER_PASSWORD = System.getenv("MAIL_PASSWORD");

    // Shown as the "From" display name in the email client.
    public static final String SENDER_DISPLAY_NAME = "SkyWings Airline System";

    private MailConfig() {}
}

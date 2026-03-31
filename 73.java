import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.*;
import jakarta.mail.internet.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Properties;

public class SiemensEmailUtility {

    public static void main(String[] args) throws Exception {
        // 1. Load Configuration
        ObjectMapper mapper = new ObjectMapper();
        JsonNode config = mapper.readTree(new File("config.json"));
        JsonNode smtp = config.get("smtp");

        // 2. Setup SMTP Session
        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", smtp.get("host").asText());
        props.put("mail.smtp.port", smtp.get("port").asText());

        Session session = Session.getInstance(props, new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(smtp.get("username").asText(), smtp.get("password").asText());
            }
        });

        // 3. Load HTML Template and Attachment
        String htmlTemplate = Files.readString(Paths.get("template.html"));
        File attachment = new File("Project_Update.pdf");

        // 4. Iterate and Send
        for (JsonNode recipient : config.get("recipients")) {
            String name = recipient.get("name").asText();
            String email = recipient.get("email").asText();
            
            sendEmail(session, smtp.get("username").asText(), email, name, htmlTemplate, attachment);
        }
    }

    private static void sendEmail(Session session, String from, String to, String name, String template, File file) throws Exception {
        Message message = new MimeMessage(session);
        message.setFrom(new InternetAddress(from));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));
        message.setSubject("Siemens Project Update for " + name);

        // Create the HTML part
        String personalizedHtml = template.replace("{{name}}", name);
        MimeBodyPart messageBodyPart = new MimeBodyPart();
        messageBodyPart.setContent(personalizedHtml, "text/html; charset=utf-8");

        // Create the attachment part
        MimeBodyPart attachmentPart = new MimeBodyPart();
        attachmentPart.attachFile(file);

        // Combine parts
        Multipart multipart = new MimeMultipart();
        multipart.addBodyPart(messageBodyPart);
        multipart.addBodyPart(attachmentPart);

        message.setContent(multipart);

        Transport.send(message);
        System.out.println("[SUCCESS] Email sent to: " + to);
    }
}
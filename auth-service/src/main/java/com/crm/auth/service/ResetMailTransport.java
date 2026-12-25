package com.crm.auth.service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
@Component
public class ResetMailTransport {
    private final JavaMailSender mail;
    private final String mode;
    private final String from;
    public ResetMailTransport(JavaMailSender mail,@Value("${app.mail.mode:disabled}") String mode,
            @Value("${app.mail.from:crm@localhost}") String from) {
        this.mail=mail;this.mode=mode;this.from=from;
    }
    public boolean isConfigured() { return "smtp".equals(mode); }
    public void send(String recipient,String subject,String body) {
        if(!isConfigured())throw new IllegalStateException("Mail transport is not configured");
        SimpleMailMessage message=new SimpleMailMessage();message.setFrom(from);message.setTo(recipient);
        message.setSubject(subject);message.setText(body);mail.send(message);
    }
}

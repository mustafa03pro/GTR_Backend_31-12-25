package com.example.multi_tanent.spersusers.components;

import com.example.multi_tanent.spersusers.dto.NotificationRequest;
import com.example.multi_tanent.spersusers.enitity.Tenant;
import com.example.multi_tanent.spersusers.enums.ChannelType;
import com.example.multi_tanent.spersusers.interfaces.NotificationChannel;
import com.example.multi_tanent.spersusers.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import jakarta.mail.internet.MimeMessage;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mail.javamail.MimeMessageHelper;

import java.io.File;
import java.util.Properties;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailChannel implements NotificationChannel {

    private final TenantRepository tenantRepository;

    @Override
    public void send(NotificationRequest request) {
        log.info("Sending EMAIL to {} for Tenant {}", request.getRecipient(), request.getTenantId());

        Tenant tenant = tenantRepository.findById(request.getTenantId())
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found for ID: " + request.getTenantId()));

        if (!StringUtils.hasText(tenant.getCompanyEmail()) ||
                !StringUtils.hasText(tenant.getSmtpHost()) ||
                tenant.getSmtpPort() == null) {
            throw new IllegalStateException("SMTP settings are not configured for tenant: " + tenant.getName());
        }

        try {
            JavaMailSender mailSender = getJavaMailSender(tenant);
            sendMimeMessage(mailSender, request, tenant.getCompanyEmail());
            log.info("Email sent successfully to {}", request.getRecipient());
        } catch (Exception e) {
            log.error("Failed to send email for tenant {}", tenant.getName(), e);
            throw new RuntimeException("Email sending failed", e);
        }
    }

    private JavaMailSender getJavaMailSender(Tenant tenant) {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(tenant.getSmtpHost());
        mailSender.setPort(tenant.getSmtpPort());

        if (StringUtils.hasText(tenant.getSmtpUsername())) {
            mailSender.setUsername(tenant.getSmtpUsername());
        }
        if (StringUtils.hasText(tenant.getSmtpPassword())) {
            mailSender.setPassword(tenant.getSmtpPassword());
        }

        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        // props.put("mail.debug", "true"); // Enable for debugging

        return mailSender;
    }

    private void sendMimeMessage(JavaMailSender mailSender, NotificationRequest request, String fromEmail) {
        try {
            boolean isMultipart = request.getAttachmentPaths() != null && !request.getAttachmentPaths().isEmpty();
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, isMultipart);

            helper.setFrom(fromEmail);
            helper.setTo(request.getRecipient());
            helper.setSubject(request.getSubject());
            helper.setText(request.getBody());

            if (isMultipart) {
                for (String path : request.getAttachmentPaths()) {
                    File file = new File(path);
                    if (file.exists()) {
                        FileSystemResource resource = new FileSystemResource(file);
                        helper.addAttachment(file.getName(), resource);
                    } else {
                        log.warn("Attachment not found: {}", path);
                    }
                }
            }

            mailSender.send(message);
        } catch (Exception e) {
            throw new RuntimeException("Failed to create or send email message", e);
        }
    }

    @Override
    public ChannelType getChannelType() {
        return ChannelType.EMAIL;
    }
}
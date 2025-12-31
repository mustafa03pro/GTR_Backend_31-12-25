package com.example.multi_tanent.spersusers.service;

import com.example.multi_tanent.spersusers.enitity.NotificationLog;
import com.example.multi_tanent.spersusers.dto.NotificationRequest;
import com.example.multi_tanent.spersusers.enums.ChannelType;
import com.example.multi_tanent.spersusers.enums.NotificationStatus;
import com.example.multi_tanent.spersusers.interfaces.NotificationChannel;
import com.example.multi_tanent.spersusers.components.NotificationChannelFactory;
// import com.example.multi_tanent.core.repository.NotificationLogRepository; // Assuming you create this repo
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationChannelFactory channelFactory;
    // private final NotificationLogRepository logRepository; // Inject your
    // repository

    @Async // Run in background so user doesn't wait for email/sms
    public void sendNotification(NotificationRequest request) {
        if (request.getChannels() == null || request.getChannels().isEmpty()) {
            log.warn("No channels specified for notification to {}", request.getRecipient());
            return;
        }

        for (ChannelType type : request.getChannels()) {
            try {
                NotificationChannel channel = channelFactory.getChannel(type);
                channel.send(request);
                saveLog(request, type, NotificationStatus.SENT, null);
            } catch (Exception e) {
                log.error("Failed to send {} notification", type, e);
                saveLog(request, type, NotificationStatus.FAILED, e.getMessage());
            }
        }
    }

    private void saveLog(NotificationRequest request, ChannelType type, NotificationStatus status, String error) {
        NotificationLog logEntry = NotificationLog.builder()
                .tenantId(request.getTenantId())
                .recipient(request.getRecipient())
                .subject(request.getSubject())
                .channel(type)
                .status(status)
                .errorMessage(error)
                .sentAt(LocalDateTime.now())
                .build();

        // logRepository.save(logEntry);
    }
}
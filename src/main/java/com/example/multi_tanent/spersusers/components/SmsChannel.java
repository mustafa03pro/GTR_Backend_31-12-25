package com.example.multi_tanent.spersusers.components;

import com.example.multi_tanent.spersusers.dto.NotificationRequest;
import com.example.multi_tanent.spersusers.enums.ChannelType;
import com.example.multi_tanent.spersusers.interfaces.NotificationChannel;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SmsChannel implements NotificationChannel {

    @Override
    public void send(NotificationRequest request) {
        log.info("Sending SMS to {} for Tenant {}", request.getRecipient(), request.getTenantId());
        // Integration with Twilio / Vonage / AWS SNS
        // 1. Fetch Tenant API Keys
        // 2. Call 3rd party API
    }

    @Override
    public ChannelType getChannelType() {
        return ChannelType.SMS;
    }
}
package com.example.multi_tanent.spersusers.interfaces;

import com.example.multi_tanent.spersusers.dto.NotificationRequest;
import com.example.multi_tanent.spersusers.enums.ChannelType;

public interface NotificationChannel {
    void send(NotificationRequest request);

    // Used by the factory to identify the channel
    ChannelType getChannelType();
}
package com.example.multi_tanent.spersusers.components;

import com.example.multi_tanent.spersusers.enums.ChannelType;
import com.example.multi_tanent.spersusers.interfaces.NotificationChannel;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class NotificationChannelFactory {

    private final Map<ChannelType, NotificationChannel> channelMap = new EnumMap<>(ChannelType.class);

    // Spring automatically injects all beans implementing NotificationChannel
    public NotificationChannelFactory(List<NotificationChannel> channels) {
        for (NotificationChannel channel : channels) {
            channelMap.put(channel.getChannelType(), channel);
        }
    }

    public NotificationChannel getChannel(ChannelType type) {
        return Optional.ofNullable(channelMap.get(type))
                .orElseThrow(() -> new IllegalArgumentException("Channel not implemented: " + type));
    }
}
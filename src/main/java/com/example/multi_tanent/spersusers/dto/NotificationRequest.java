package com.example.multi_tanent.spersusers.dto;

import lombok.Builder;
import lombok.Data;

import java.util.Map;
import java.util.Set;

import com.example.multi_tanent.spersusers.enums.ChannelType;

@Data
@Builder
public class NotificationRequest {
    private String recipient; // Email address, Phone number, or User ID
    private String subject;
    private String body;
    private Set<ChannelType> channels; // Send via multiple channels at once

    // Dynamic data for template replacement or specific channel config
    private Map<String, Object> metadata;

    private Long tenantId; // For multi-tenancy context

    private java.util.List<String> attachmentPaths; // Absolute paths to files to attach
}
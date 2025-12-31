package com.example.multi_tanent.spersusers.enitity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

import com.example.multi_tanent.spersusers.enums.ChannelType;
import com.example.multi_tanent.spersusers.enums.NotificationStatus;

@Entity
@Table(name = "notification_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long tenantId;
    private String recipient;
    private String subject;

    @Enumerated(EnumType.STRING)
    private ChannelType channel;

    @Enumerated(EnumType.STRING)
    private NotificationStatus status;

    private String errorMessage;
    private LocalDateTime sentAt;
}
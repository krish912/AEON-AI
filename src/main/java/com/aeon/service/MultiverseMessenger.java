package com.aeon.service;

import com.aeon.dto.TimelineStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class MultiverseMessenger {

    private final SimpMessagingTemplate messaging;

    // Spring Boot automatically provides this template
    public MultiverseMessenger(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    public void broadcast(TimelineStatus status) {
        // THIS IS THE "FREQUENCY" -> /topic/timeline
        // Your React app MUST listen to this exact string
        messaging.convertAndSend("/topic/timeline", status);
    }
}
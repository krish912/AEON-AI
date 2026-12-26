package com.aeon.dto;


// 1. The Data Packet
public record TimelineStatus(
        String id,
        String status,
        int progress,
        String message
) {}


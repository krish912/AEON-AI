package com.aeon.dto;

public record AiPatchEvent(
        String requestId,
        String timelineId,
        String eventType, // "VERIFIED_UNCHANGED" | "PATCHED_CORRECTION" | "VERIFICATION_SKIPPED_OR_FAILED"
        String correctedAnswer,
        String reason
) {}
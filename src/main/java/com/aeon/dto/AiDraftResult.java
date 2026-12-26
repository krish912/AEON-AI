package com.aeon.dto;

import java.util.List;

public record AiDraftResult(
        String requestId,
        String timelineId,
        String answer,
        double confidence,
        boolean needsVerification,
        String sourceUsed
) {}
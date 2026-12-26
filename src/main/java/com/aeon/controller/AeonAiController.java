package com.aeon.controller;

import com.aeon.dto.AiDraftResult;
import com.aeon.service.AeonAiService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/aeon/v1/ai")
@CrossOrigin(origins = "http://localhost:5173")
public class AeonAiController {

    private final AeonAiService aiService;

    public AeonAiController(AeonAiService aiService) {
        this.aiService = aiService;
    }

    public record AskRequest(String timelineId, String prompt) {}

    @PostMapping("/ask")
    public AiDraftResult ask(@RequestBody AskRequest request) {
        String timelineId = (request.timelineId() == null || request.timelineId().isBlank())
                ? "DEFAULT_TIMELINE"
                : request.timelineId();
        return aiService.askSpeculative(timelineId, request.prompt());
    }
}
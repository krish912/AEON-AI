package com.aeon.service;

import com.aeon.core.entropy.SemanticAetherCache;
import com.aeon.dto.AiDraftResult;
import com.aeon.dto.AiPatchEvent;
import com.aeon.dto.TimelineStatus;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Service
public class AeonAiService {

    private static final Set<String> COMPLEX_KEYWORDS = Set.of(
            "compare", "difference", "architecture", "design", "tradeoff", "trade-off",
            "optimize", "debug", "error", "exception", "thread", "concurrency", "deadlock",
            "scale", "scalability", "security", "sql", "index", "transaction", "why", "how does"
    );

    private final ChatClient fastClient;
    private final ChatClient verifierClient;
    private final SimpMessagingTemplate messaging;
    private final SemanticAetherCache semanticCache;

    public AeonAiService(
            @Qualifier("fastChatClient") ChatClient fastClient,
            @Qualifier("verifierChatClient") ChatClient verifierClient,
            SimpMessagingTemplate messaging,
            SemanticAetherCache semanticCache) {
        this.fastClient = fastClient;
        this.verifierClient = verifierClient;
        this.messaging = messaging;
        this.semanticCache = semanticCache;
    }

    private record ModelDraftPayload(String answer, double confidence, boolean uncertain) {}
    private record VerificationVerdict(boolean accurate, String correctedAnswer, String reason) {}

    public AiDraftResult askSpeculative(String timelineId, String prompt) {
        String requestId = UUID.randomUUID().toString();

        // PATH A: Race Exact Hash vs. Semantic Vector Similarity (> 0.92) in MapDB
        Optional<SemanticAetherCache.CacheHit> cachedHit = semanticCache.raceLookup(prompt);
        if (cachedHit.isPresent()) {
            SemanticAetherCache.CacheHit hit = cachedHit.get();
            messaging.convertAndSend("/topic/timeline",
                    new TimelineStatus(
                            timelineId,
                            "AI_CACHE_HIT",
                            100,
                            String.format(Locale.ROOT, "%s hit (sim=%.2f) [%s]",
                                    hit.matchType(), hit.similarity(), requestId)
                    ));
            return new AiDraftResult(
                    requestId,
                    timelineId,
                    hit.answer(),
                    Math.max(0.95, hit.similarity()),
                    false,
                    hit.matchType()
            );
        }

        // PATH B: Complexity-Gated Speculative Execution
        boolean complexQuery = isComplexPrompt(prompt);

        try {
            ModelDraftPayload draft = fastClient.prompt()
                    .system("""
                            Answer concisely and accurately.
                            Set uncertain=true if details could be risky, ambiguous, edge-case heavy, or incomplete.
                            """)
                    .user(prompt)
                    .call()
                    .entity(ModelDraftPayload.class);

            boolean shouldVerify = complexQuery || draft.uncertain() || draft.confidence() < 0.85;

            if (shouldVerify) {
                triggerBackgroundVerification(requestId, timelineId, prompt, draft.answer());
            } else {
                // Low-risk / simple query verified on fast path: cache for future Path A hits
                semanticCache.store(prompt, draft.answer());
            }

            return new AiDraftResult(
                    requestId,
                    timelineId,
                    draft.answer(),
                    draft.confidence(),
                    shouldVerify,
                    complexQuery ? "FAST_SPECULATIVE_COMPLEX" : "FAST_SPECULATIVE_SIMPLE"
            );
        } catch (Exception ex) {
            ex.printStackTrace();
            return new AiDraftResult(
                    requestId,
                    timelineId,
                    "Fast model unavailable or timed out; please retry or check service health.",
                    0.0,
                    false,
                    "FALLBACK"
            );
        }
    }

    private boolean isComplexPrompt(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            return false;
        }
        String lower = prompt.toLowerCase(Locale.ROOT).trim();
        int wordCount = lower.split("\\s+").length;
        if (wordCount >= 12) {
            return true;
        }
        for (String kw : COMPLEX_KEYWORDS) {
            if (lower.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private void triggerBackgroundVerification(
            String requestId,
            String timelineId,
            String prompt,
            String draftAnswer) {

        messaging.convertAndSend("/topic/timeline",
                new TimelineStatus(timelineId, "AI_VERIFYING", 75, "Verifying draft [" + requestId + "]..."));

        Thread.startVirtualThread(() -> {
            try {
                VerificationVerdict verdict = verifierClient.prompt()
                        .system("""
                        Audit the draft answer against the user prompt.
                        If accurate, set accurate=true and correctedAnswer="".
                        Otherwise set accurate=false and provide correctedAnswer.
                        """)
                        .user("Prompt: " + prompt + "\nDraft Answer: " + draftAnswer)
                        .call()
                        .entity(VerificationVerdict.class);

                if (verdict != null && !verdict.accurate()
                        && verdict.correctedAnswer() != null && !verdict.correctedAnswer().isBlank()) {
                    semanticCache.store(prompt, verdict.correctedAnswer());
                    messaging.convertAndSend("/topic/timeline",
                            new AiPatchEvent(requestId, timelineId,
                                    "PATCHED_CORRECTION", verdict.correctedAnswer(), verdict.reason()));
                    messaging.convertAndSend("/topic/timeline",
                            new TimelineStatus(timelineId, "AI_PATCHED", 100, "Updated answer after verification"));
                } else {
                    semanticCache.store(prompt, draftAnswer);
                    messaging.convertAndSend("/topic/timeline",
                            new AiPatchEvent(requestId, timelineId,
                                    "VERIFIED_UNCHANGED", "", "Draft verified; no UI update needed"));
                    messaging.convertAndSend("/topic/timeline",
                            new TimelineStatus(timelineId, "AI_VERIFIED", 100, "Draft verified"));
                }
            } catch (Exception ex) {
                messaging.convertAndSend("/topic/timeline",
                        new AiPatchEvent(requestId, timelineId,
                                "VERIFICATION_SKIPPED_OR_FAILED", "", "Verification failed or timed out"));
            }
        });
    }
}
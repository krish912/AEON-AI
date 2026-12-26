package com.aeon.controller;

import com.aeon.core.dispatcher.QuantumDispatcher;
import com.aeon.core.entropy.AetherService;
import com.aeon.core.entropy.EntropyStore;
import kotlin.reflect.KCallable;
import org.mapdb.DB;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

@RestController
@RequestMapping("/aeon/v1")
@CrossOrigin(origins = "http://localhost:5173")
public class AeonController {

    private final QuantumDispatcher dispatcher;
    private final AetherService aether;

    // Constructor Injection
    public AeonController(QuantumDispatcher dispatcher, AetherService aether) {
        this.dispatcher = dispatcher;
        this.aether = aether;
    }

//    @GetMapping("/execute")
//    public String runTimelineTest() {
//        Map<String, Callable<String>> tasks = Map.of(
//                "PATH_A", () -> {
//                    try (DB shadow = entropyStore.createShadowStore("path_A")) {
//                        simulateDelay(2000); // Now it can find the method!
//                        return "Success A";
//                    }
//                },
//                "PATH_B", () -> {
//                    simulateDelay(500);
//                    throw new RuntimeException("B_CRASHED");
//                },
//                "PATH_C", () -> {
//                    simulateDelay(800);
//                    return "TimeLineC: The Optimal reality";
//                }
//        );
//
//        return dispatcher.executeAndCollapse(tasks);
//    }
//
//    // --- MOVE THIS METHOD HERE ---
//    private void simulateDelay(long ms) {
//        try {
//            Thread.sleep(ms);
//        } catch (InterruptedException e) {
//            // This is actually expected in AEON when a timeline is erased!
//            Thread.currentThread().interrupt();
//            System.out.println("Timeline interrupted and resources reclaimed.");
//        }
//    }


    @GetMapping("/speculate")
    public String runSpeculationTest(@RequestParam(defaultValue = "false") boolean causeParadox) {
        String timelineId = "CORE_TIMELINE";

        // Gather our parallel speculative tasks
        Map<String, Callable<String>> aetherStrategies = Map.of(
                "AETHER_CACHE",     () -> aether.readFromCache(timelineId),
                "AETHER_MAPDB",     () -> aether.readFromMapDB(timelineId),
                "AETHER_FALLBACK",  () -> aether.getSystemFallback()
        );

        // Ground Truth task (Slow Database Operation)
        Callable<String> groundTruthComputation = () -> {
            Thread.sleep(2500); // Simulated blocking network/DB call
            String absoluteTruth = causeParadox ? "MUTATED_DATA_STATE_V2" : "STATE_DEFAULTS_GENERIC";

            if (!causeParadox) {
                aether.updateTelemetry(timelineId, absoluteTruth);
            }
            return absoluteTruth;
        };

        return dispatcher.speculateAndVerify(timelineId, aetherStrategies, groundTruthComputation);
    }
}




package com.aeon.core.dispatcher;

import com.aeon.dto.TimelineStatus;
import com.aeon.service.MultiverseMessenger;
import org.springframework.stereotype.Component;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.StructuredTaskScope;

@Component
public class QuantumDispatcher {

    private final MultiverseMessenger messenger;

    public QuantumDispatcher(MultiverseMessenger messenger) {
        this.messenger = messenger;
    }

    public <T> T speculateAndVerify(
            String id,
            Map<String, Callable<T>> aetherStrategies,
            Callable<T> groundTask) {

        T speculativeWinner;

        // --- PHASE 1: THE PARALLEL SPECULATIVE RACE ---
        try (var raceScope = new StructuredTaskScope.ShutdownOnSuccess<T>()) {

            aetherStrategies.forEach((strategyId, strategyTask) -> {
                messenger.broadcast(new TimelineStatus(strategyId, "AETHER_RACING", 30, "Racing speculative strategy..."));

                raceScope.fork(() -> {
                    try {
                        T result = strategyTask.call();
                        messenger.broadcast(new TimelineStatus(strategyId, "AETHER_WINNER", 60, "Won speculative race!"));
                        return result;
                    } catch (InterruptedException e) {
                        messenger.broadcast(new TimelineStatus(strategyId, "AETHER_ERASED", 0, "Speculative task terminated."));
                        throw e;
                    } catch (Exception e) {
                        messenger.broadcast(new TimelineStatus(strategyId, "AETHER_FAILED", 0, e.getMessage()));
                        throw e;
                    }
                });
            });

            raceScope.join(); // Wait for the fastest strategy to finish
            speculativeWinner = raceScope.result(); // The winner is chosen; losers are immediately interrupted!

        } catch (Exception e) {
            throw new RuntimeException("Aether speculation phase collapsed", e);
        }

        // --- PHASE 2: THE GROUND VERIFICATION ---
        try (var verifyScope = new StructuredTaskScope<T>()) {
            StructuredTaskScope.Subtask<T> groundSubtask = verifyScope.fork(groundTask);

            messenger.broadcast(new TimelineStatus(id, "GROUND_VERIFICATION", 80, "Verifying " + speculativeWinner + " against Ground Truth..."));
            verifyScope.join(); // Wait for Ground Truth

            T absoluteTruth = groundSubtask.get();

            if (speculativeWinner.equals(absoluteTruth)) {
                messenger.broadcast(new TimelineStatus(id, "VERIFIED_SUCCESS", 100, "Reality Confirmed. Speculation matches Ground."));
            } else {
                messenger.broadcast(new TimelineStatus(id, "PARADOX_DETECTED", 100, "TEMPORAL PARADOX: Correcting reality to " + absoluteTruth));
            }
            return absoluteTruth;

        } catch (Exception e) {
            messenger.broadcast(new TimelineStatus(id, "SYSTEM_FAULT", 0, "Verification Engine collapsed."));
            throw new RuntimeException("Quantum Verification Failure", e);
        }
    }
}
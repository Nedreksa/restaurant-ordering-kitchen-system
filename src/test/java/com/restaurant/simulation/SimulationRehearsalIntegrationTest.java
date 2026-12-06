package com.restaurant.simulation;

import com.restaurant.simulation.cli.RecoveryPlanApprovalCliHandler;
import com.restaurant.simulation.cli.SimulationCliHandler;
import com.restaurant.simulation.engine.RecoveryPlanApprovalService;
import com.restaurant.simulation.engine.RecoverySimulationEngine;
import com.restaurant.simulation.scenario.DemoKitchenSnapshots;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import com.restaurant.simulation.strategy.LoadBalancingRecoveryStrategy;
import com.restaurant.simulation.strategy.TableSyncRecoveryStrategy;
import com.restaurant.simulation.support.StubKitchenService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises the simulation module's rehearsal-to-approval handoff with its test stub. */
class SimulationRehearsalIntegrationTest {
    @Test
    void rehearsesComparesAndTransfersOnlyTheExplicitlyApprovedPlan() {
        var fixture = DemoKitchenSnapshots.presentationExample();
        var kitchen = new StubKitchenService(fixture);
        var rehearsalOutput = runRehearsal("1\n0\n", kitchen);

        assertTrue(rehearsalOutput.contains("REHEARSAL AND RECOVERY PLAN COMPARISON"));
        assertTrue(rehearsalOutput.contains("Directly affected candidates"));
        assertTrue(rehearsalOutput.contains("RECOVERY STRATEGIES"));
        assertTrue(rehearsalOutput.contains("This rehearsal is read-only"));
        assertEquals(1, kitchen.snapshotReadCount());
        assertTrue(kitchen.appliedPlans().isEmpty(), "Prova canlı mutfağa plan yazmamalı.");

        var scenario = ScenarioCatalog.examples().getFirst().scenario();
        var comparison = new RecoverySimulationEngine(List.of(
                new TableSyncRecoveryStrategy(), new LoadBalancingRecoveryStrategy()))
                .compare(kitchen.createSnapshot(), scenario);
        var proposal = comparison.strategies().values().iterator().next().plan();
        assertFalse(proposal.approved());

        String approvalOutput = runApproval("1\nevet\n", kitchen, comparison);

        assertTrue(approvalOutput.contains("APPROVE RECOVERY PLAN"));
        assertTrue(approvalOutput.contains("Plan approved and applied to the kitchen service:"));
        assertEquals(1, kitchen.appliedPlans().size());
        var applied = kitchen.appliedPlans().getFirst();
        assertTrue(applied.approved());
        assertEquals(proposal.planId(), applied.planId());
        assertFalse(proposal.approved(), "Onay, karşılaştırmadaki öneri nesnesini değiştirmemeli.");
        assertEquals(3, kitchen.snapshotReadCount(),
                "Prova, karşılaştırma ve onay ön kontrolü KitchenService sınırından snapshot almalı.");
    }

    @Test
    void cancelledApprovalDoesNotSubmitAnyPlanToTheStub() {
        var kitchen = new StubKitchenService(DemoKitchenSnapshots.presentationExample());
        var comparison = new RecoverySimulationEngine(List.of(
                new TableSyncRecoveryStrategy(), new LoadBalancingRecoveryStrategy()))
                .compare(kitchen.createSnapshot(), ScenarioCatalog.examples().getFirst().scenario());

        String output = runApproval("0\n", kitchen, comparison);

        assertTrue(output.contains("No plan applied; the live kitchen was not changed."));
        assertTrue(kitchen.appliedPlans().isEmpty());
        assertEquals(1, kitchen.snapshotReadCount(),
                "Vazgeçme onay ön kontrolü için yeni snapshot okumamalı.");
    }

    private static String runRehearsal(String input, StubKitchenService kitchen) {
        var bytes = new ByteArrayOutputStream();
        new SimulationCliHandler(kitchen::createSnapshot).run(new Scanner(input),
                new PrintStream(bytes, true, StandardCharsets.UTF_8));
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static String runApproval(String input, StubKitchenService kitchen,
                                      com.restaurant.simulation.engine.PlanComparisonResult comparison) {
        var bytes = new ByteArrayOutputStream();
        var approvalService = new RecoveryPlanApprovalService(kitchen);
        new RecoveryPlanApprovalCliHandler(approvalService).run(new Scanner(input),
                new PrintStream(bytes, true, StandardCharsets.UTF_8), comparison);
        return bytes.toString(StandardCharsets.UTF_8);
    }
}

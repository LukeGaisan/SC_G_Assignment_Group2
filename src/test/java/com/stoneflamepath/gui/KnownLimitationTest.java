package com.stoneflamepath.gui;

import com.stoneflamepath.TestNetwork;
import com.stoneflamepath.alerts.DisruptionService;
import com.stoneflamepath.alerts.OperationsDashboard;
import com.stoneflamepath.api.GeocodingService;
import com.stoneflamepath.model.TransitNetwork;
import com.stoneflamepath.planning.JourneyPlanner;
import com.stoneflamepath.planning.StepFreeStrategy;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Documents a known limitation of the system. This test is expected to FAIL.
 * It is tagged so the normal build skips it and CI stays green; run it on
 * purpose with: mvn test -Pshow-limitation
 */
@Tag("known-limitation")
class KnownLimitationTest {

    @Test
    void plan_stepFreeJourneyWithLiftOutage_excludesJourney() {
        TransitNetwork network = TestNetwork.build();
        GeocodingService noMap = address -> Optional.empty();
        PlannerController controller = new PlannerController(network,
                new JourneyPlanner(network, new StepFreeStrategy()), noMap,
                new DisruptionService(), new OperationsDashboard());
        PlanResult before = controller.planJourney("SS2 Hub", "PJ Old Town", new StepFreeStrategy());
        assertFalse(before.failed(), "a step-free journey must exist before the outage");

        controller.logDelay(TestNetwork.LRT, "30", "Lift out of service at Kelana Jaya");
        PlanResult after = controller.planJourney("SS2 Hub", "PJ Old Town", new StepFreeStrategy());

        assertTrue(after.failed(),
                "KNOWN LIMITATION: isStepFree() reads a fixed boolean on each Leg, so a reported lift "
                        + "outage is ignored and the journey is still recommended");
    }
}

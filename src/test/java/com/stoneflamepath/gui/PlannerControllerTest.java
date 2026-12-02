package com.stoneflamepath.gui;

import com.stoneflamepath.TestNetwork;
import com.stoneflamepath.alerts.Commuter;
import com.stoneflamepath.alerts.DisruptionService;
import com.stoneflamepath.alerts.OperationsDashboard;
import com.stoneflamepath.api.GeocodingException;
import com.stoneflamepath.api.GeocodingService;
import com.stoneflamepath.model.Coordinate;
import com.stoneflamepath.model.Journey;
import com.stoneflamepath.model.Leg;
import com.stoneflamepath.model.Stop;
import com.stoneflamepath.model.TransitNetwork;
import com.stoneflamepath.planning.FastestStrategy;
import com.stoneflamepath.planning.JourneyPlanner;
import com.stoneflamepath.planning.StepFreeStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlannerControllerTest {

    private static final double DELTA = 0.0001;

    private static class StubGeocoder implements GeocodingService {
        private final Map<String, Coordinate> places = new HashMap<>();
        private boolean serviceDown;
        private boolean cached;

        @Override
        public Optional<Coordinate> geocode(String address) throws GeocodingException {
            if (serviceDown) {
                throw new GeocodingException("The map service is not available right now.");
            }
            return Optional.ofNullable(places.get(address.toLowerCase()));
        }

        @Override
        public boolean isLastResultCached() {
            return cached;
        }
    }

    private StubGeocoder geocoder;
    private DisruptionService disruptions;
    private OperationsDashboard dashboard;
    private TransitNetwork network;
    private PlannerController controller;

    @BeforeEach
    void setUp() {
        geocoder = new StubGeocoder();
        geocoder.places.put("paradigm area", new Coordinate(3.1051, 101.5961));
        geocoder.places.put("old town area", new Coordinate(3.0881, 101.6461));
        geocoder.places.put("kuala lumpur", new Coordinate(3.1390, 101.6869));
        disruptions = new DisruptionService();
        dashboard = new OperationsDashboard();
        network = TestNetwork.build();
        controller = new PlannerController(network,
                new JourneyPlanner(network, new FastestStrategy()), geocoder, disruptions, dashboard);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void planJourney_blankStart_returnsFailureAskingForBoth(String blank) {
        PlanResult result = controller.planJourney(blank, "PJ Old Town", new FastestStrategy());

        assertAll(
                () -> assertTrue(result.failed()),
                () -> assertTrue(result.message().contains("both")));
    }

    @Test
    void planJourney_sameStartAndDestination_returnsFailure() {
        PlanResult result = controller.planJourney("PJ Old Town", " pj old town ", new FastestStrategy());

        assertTrue(result.failed());
    }

    @Test
    void planJourney_nullStrategy_throwsNullPointerException() {
        assertThrows(NullPointerException.class,
                () -> controller.planJourney("SS2 Hub", "PJ Old Town", null));
    }

    @Test
    void planJourney_twoStopNames_returnsJourneysWithoutCallingMapService() {
        geocoder.serviceDown = true;

        PlanResult result = controller.planJourney("SS2 Hub", "PJ Old Town", new FastestStrategy());

        assertAll(
                () -> assertFalse(result.failed()),
                () -> assertFalse(result.journeys().isEmpty()));
    }

    @Test
    void planJourney_placeNamesNearStops_findsNearestStopsAndPlans() {
        PlanResult result = controller.planJourney("Paradigm Area", "Old Town Area", new FastestStrategy());

        assertAll(
                () -> assertFalse(result.failed()),
                () -> assertEquals("Paradigm Mall", result.journeys().get(0).getOrigin().getName()),
                () -> assertEquals("PJ Old Town", result.journeys().get(0).getDestination().getName()));
    }

    @Test
    void planJourney_placeNotOnAStop_summaryNamesNearestStopAndDistance() {
        PlanResult result = controller.planJourney("Paradigm Area", "Old Town Area", new FastestStrategy());

        assertAll(
                () -> assertTrue(result.matchSummary().contains("Paradigm Area, boarding at Paradigm Mall")),
                () -> assertTrue(result.matchSummary().contains("km)")),
                () -> assertTrue(result.matchSummary().contains("Old Town Area, boarding at PJ Old Town")));
    }

    @Test
    void planJourney_unknownPlace_returnsNotFoundMessage() {
        PlanResult result = controller.planJourney("Atlantis", "PJ Old Town", new FastestStrategy());

        assertAll(
                () -> assertTrue(result.failed()),
                () -> assertTrue(result.message().contains("Atlantis")));
    }

    @Test
    void planJourney_placeFarFromAnyStop_returnsNotFoundMessage() {
        PlanResult result = controller.planJourney("Kuala Lumpur", "PJ Old Town", new FastestStrategy());

        assertTrue(result.failed());
    }

    @Test
    void planJourney_mapServiceDown_returnsFriendlyMessage() {
        geocoder.serviceDown = true;

        PlanResult result = controller.planJourney("Paradigm Area", "PJ Old Town", new FastestStrategy());

        assertAll(
                () -> assertTrue(result.failed()),
                () -> assertTrue(result.message().contains("not available")));
    }

    @Test
    void planJourney_lastKnownLocationUsed_addsOfflineNote() {
        geocoder.cached = true;

        PlanResult result = controller.planJourney("Paradigm Area", "PJ Old Town", new FastestStrategy());

        assertAll(
                () -> assertFalse(result.failed()),
                () -> assertTrue(result.message().contains("offline")));
    }

    @Test
    void planJourney_stepFreeOptionWithNoStepFreeRoute_returnsNoJourneyMessage() {
        PlanResult result = controller.planJourney("Paradigm Mall", "Taman Bahagia", new StepFreeStrategy());

        assertAll(
                () -> assertTrue(result.failed()),
                () -> assertTrue(result.message().contains("Step-free")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "0", "-5", "", "2.5"})
    void logDelay_invalidMinutes_returnsFailure(String minutes) {
        Feedback feedback = controller.logDelay(TestNetwork.BUS_1, minutes, "Breakdown");

        assertTrue(feedback.failed());
    }

    @Test
    void logDelay_blankReason_returnsFailure() {
        assertTrue(controller.logDelay(TestNetwork.BUS_1, "10", "  ").failed());
    }

    @Test
    void logDelay_validDelay_notifiesSubscribersOfThatRouteOnly() {
        Commuter onBus1 = new Commuter("Aina");
        Commuter onLrt = new Commuter("Raj");
        controller.subscribe(TestNetwork.BUS_1, onBus1);
        controller.subscribe(TestNetwork.LRT, onLrt);

        Feedback feedback = controller.logDelay(TestNetwork.BUS_1, "10", "Breakdown");

        assertAll(
                () -> assertFalse(feedback.failed()),
                () -> assertEquals(1, onBus1.getAlerts().size()),
                () -> assertEquals(0, onLrt.getAlerts().size()));
    }

    private static Journey bus1Journey() {
        return new Journey(List.of(new Leg(TestNetwork.SS2_HUB, TestNetwork.PARADIGM, TestNetwork.BUS_1)));
    }

    @Test
    void addStop_validDetails_stopIsAddedToNetwork() {
        Feedback feedback = controller.addStop("Taman Medan", "3.1000", "101.6200", true);

        assertAll(
                () -> assertFalse(feedback.failed()),
                () -> assertTrue(network.getStops().stream()
                        .anyMatch(stop -> stop.getName().equals("Taman Medan"))));
    }

    @Test
    void getStopNames_afterAddingStop_includesNewStopInAlphabeticalOrder() {
        controller.addStop("Aman Suria", "3.1000", "101.6200", true);

        List<String> names = controller.getStopNames();

        assertAll(
                () -> assertTrue(names.contains("Aman Suria")),
                () -> assertEquals(names.stream().sorted().toList(), names));
    }

    @Test
    void addStop_duplicateName_returnsFailure() {
        assertTrue(controller.addStop("ss2 hub", "3.1000", "101.6200", true).failed());
    }

    @ParameterizedTest
    @CsvSource({"abc,101.6", "3.1,xyz", "95,101.6", "3.1,200", ",101.6"})
    void addStop_invalidCoordinates_returnsFailure(String latitude, String longitude) {
        assertTrue(controller.addStop("Taman Medan", latitude, longitude, true).failed());
    }

    @Test
    void addRoute_validDetails_routeIsAddedAndDashboardHearsItsDelays() {
        Feedback added = controller.addRoute("Bus 9", "SS2 Hub, Paradigm Mall", "3", "1.50", true);

        controller.logDelay(network.findRoute("R4").orElseThrow(), "5", "Traffic");

        assertAll(
                () -> assertFalse(added.failed()),
                () -> assertEquals(5, controller.getTotalDelayMinutes()));
    }

    @Test
    void addRoute_unknownStop_returnsFailureNamingTheStop() {
        Feedback feedback = controller.addRoute("Bus 9", "SS2 Hub, Nowhere", "3", "1.50", true);

        assertAll(
                () -> assertTrue(feedback.failed()),
                () -> assertTrue(feedback.message().contains("Nowhere")));
    }

    @Test
    void addRoute_onlyOneStop_returnsFailure() {
        assertTrue(controller.addRoute("Bus 9", "SS2 Hub", "3", "1.50", true).failed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "-1", ""})
    void addRoute_invalidFare_returnsFailure(String fare) {
        assertTrue(controller.addRoute("Bus 9", "SS2 Hub, Paradigm Mall", "3", fare, true).failed());
    }

    @Test
    void addRoute_zeroMinutesBetweenStops_returnsFailure() {
        assertTrue(controller.addRoute("Bus 9", "SS2 Hub, Paradigm Mall", "0", "1.50", true).failed());
    }

    @Test
    void delayNoteFor_recentDelayOnJourneyRoute_namesRouteAndMinutes() {
        controller.logDelay(TestNetwork.BUS_1, "10", "Breakdown");

        assertEquals("Bus 1 +10 min", controller.delayNoteFor(bus1Journey()));
    }

    @Test
    void delayNoteFor_noDelaysLogged_returnsEmptyString() {
        assertEquals("", controller.delayNoteFor(bus1Journey()));
    }

    @Test
    void delayNoteFor_delayOnDifferentRoute_returnsEmptyString() {
        controller.logDelay(TestNetwork.LRT, "10", "Signal fault");

        assertEquals("", controller.delayNoteFor(bus1Journey()));
    }

    @Test
    void delayNoteFor_delayOlderThanOneHour_returnsEmptyString() {
        Clock loggedAt = Clock.fixed(Instant.parse("2026-12-01T08:00:00Z"), ZoneOffset.UTC);
        PlannerController later = new PlannerController(network,
                new JourneyPlanner(network, new FastestStrategy()), geocoder,
                new DisruptionService(loggedAt), new OperationsDashboard(),
                Clock.offset(loggedAt, Duration.ofHours(2)));
        later.logDelay(TestNetwork.BUS_1, "10", "Breakdown");

        assertEquals("", later.delayNoteFor(bus1Journey()));
    }
}

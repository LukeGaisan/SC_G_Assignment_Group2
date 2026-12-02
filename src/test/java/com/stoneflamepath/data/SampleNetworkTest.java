package com.stoneflamepath.data;

import com.stoneflamepath.model.Route;
import com.stoneflamepath.model.Stop;
import com.stoneflamepath.model.TransitNetwork;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SampleNetworkTest {

    private static final double PJ_MIN_LATITUDE = 3.05;
    private static final double PJ_MAX_LATITUDE = 3.17;
    private static final double PJ_MIN_LONGITUDE = 101.55;
    private static final double PJ_MAX_LONGITUDE = 101.70;

    private TransitNetwork network;

    @BeforeEach
    void setUp() {
        network = SampleNetwork.build();
    }

    @Test
    void build_demoData_hasStopsAndRoutesFromTheJsonFile() {
        assertAll(
                () -> assertEquals(22, network.getStops().size()),
                () -> assertEquals(10, network.getRoutes().size()));
    }

    @Test
    void build_demoData_everyStopIsServedByAtLeastOneRoute() {
        for (Stop stop : network.getStops()) {
            boolean served = network.getRoutes().stream().anyMatch(route -> route.getStops().contains(stop));
            assertTrue(served, stop.getName() + " is not on any route");
        }
    }

    @Test
    void build_twoWayRoute_hasAReturnTripInTheOppositeDirection() {
        Route out = network.findRoute("R3").orElseThrow();
        Route back = network.findRoute("R3-return").orElseThrow();

        assertAll(
                () -> assertTrue(out.travelsBetween(out.getStops().get(0), out.getStops().get(1))),
                () -> assertTrue(back.travelsBetween(out.getStops().get(1), out.getStops().get(0))));
    }

    @Test
    void build_demoData_everyStopIsInsideThePetalingJayaSearchBox() {
        for (Stop stop : network.getStops()) {
            double latitude = stop.getLocation().getLatitude();
            double longitude = stop.getLocation().getLongitude();
            assertAll(stop.getName(),
                    () -> assertTrue(latitude >= PJ_MIN_LATITUDE && latitude <= PJ_MAX_LATITUDE),
                    () -> assertTrue(longitude >= PJ_MIN_LONGITUDE && longitude <= PJ_MAX_LONGITUDE));
        }
    }
}

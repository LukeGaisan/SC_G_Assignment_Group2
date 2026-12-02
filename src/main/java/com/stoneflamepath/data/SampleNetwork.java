package com.stoneflamepath.data;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.stoneflamepath.model.Coordinate;
import com.stoneflamepath.model.Route;
import com.stoneflamepath.model.Stop;
import com.stoneflamepath.model.TransitNetwork;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads the demo network for Petaling Jaya from {@code network.json}. To add a
 * stop or an LRT station, add it to that file; no Java code needs to change.
 * The stops are roughly placed and the routes are made up for the demo.
 */
public final class SampleNetwork {

    private static final String RESOURCE = "/network.json";
    private static final String RETURN_SUFFIX = "-return";

    private record StopData(String id, String name, double latitude, double longitude, boolean stepFree) { }

    private record RouteData(String id, String name, List<String> stops, int minutesBetweenStops,
                             String fare, boolean stepFreeVehicle, boolean twoWay) { }

    private record NetworkData(List<StopData> stops, List<RouteData> routes) { }

    private SampleNetwork() {
    }

    /**
     * Builds the demo network.
     *
     * @return a network with the stops and routes from {@code network.json}
     * @throws IllegalStateException if the file is missing or not valid
     */
    public static TransitNetwork build() {
        NetworkData data = readData();
        Map<String, Stop> stopsById = new HashMap<>();
        TransitNetwork network = new TransitNetwork();
        for (StopData stop : data.stops()) {
            Stop created = new Stop(stop.id(), stop.name(),
                    new Coordinate(stop.latitude(), stop.longitude()), stop.stepFree());
            stopsById.put(stop.id(), created);
            network.addStop(created);
        }
        data.routes().forEach(route -> addRoutes(network, stopsById, route));
        return network;
    }

    private static NetworkData readData() {
        try (InputStream input = SampleNetwork.class.getResourceAsStream(RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException(RESOURCE + " is missing");
            }
            Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8);
            return new Gson().fromJson(reader, NetworkData.class);
        } catch (IOException | JsonParseException unreadable) {
            throw new IllegalStateException("Could not read " + RESOURCE, unreadable);
        }
    }

    private static void addRoutes(TransitNetwork network, Map<String, Stop> stopsById, RouteData data) {
        List<Stop> stops = new ArrayList<>();
        for (String stopId : data.stops()) {
            Stop stop = stopsById.get(stopId);
            if (stop == null) {
                throw new IllegalStateException("Route " + data.id() + " uses unknown stop " + stopId);
            }
            stops.add(stop);
        }
        network.addRoute(newRoute(data, data.id(), stops));
        if (data.twoWay()) {
            List<Stop> backwards = new ArrayList<>(stops);
            Collections.reverse(backwards);
            network.addRoute(newRoute(data, data.id() + RETURN_SUFFIX, backwards));
        }
    }

    private static Route newRoute(RouteData data, String id, List<Stop> stops) {
        String name = data.name() + " to " + stops.get(stops.size() - 1).getName();
        return new Route(id, name, stops, data.minutesBetweenStops(),
                new BigDecimal(data.fare()), data.stepFreeVehicle());
    }
}
package com.stoneflamepath.gui;

import com.stoneflamepath.alerts.DelayObserver;
import com.stoneflamepath.alerts.DisruptionService;
import com.stoneflamepath.alerts.OperationsDashboard;
import com.stoneflamepath.api.GeocodingException;
import com.stoneflamepath.api.GeocodingService;
import com.stoneflamepath.model.Coordinate;
import com.stoneflamepath.model.Disruption;
import com.stoneflamepath.model.Journey;
import com.stoneflamepath.model.Leg;
import com.stoneflamepath.model.Route;
import com.stoneflamepath.model.Stop;
import com.stoneflamepath.model.TransitNetwork;
import com.stoneflamepath.planning.JourneyPlanner;
import com.stoneflamepath.planning.JourneyRankingStrategy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The Controller in MVC. It validates what the user typed, finds the places,
 * asks the planner for journeys and hands plain results back to the views.
 * It contains no Swing code, so it can be unit tested.
 */
public class PlannerController {

    private static final double MAX_WALK_KM = 5.0;
    private static final int MIN_DELAY_MINUTES = 1;
    private static final int MIN_ROUTE_STOPS = 2;
    private static final long ACTIVE_DELAY_MINUTES = 60;
    private static final String NEED_BOTH_MESSAGE = "Please enter both a start and a destination.";
    private static final String SAME_PLACE_MESSAGE = "Start and destination must be different places.";
    private static final String OFFLINE_NOTE =
            "The map service is offline, so the last known location was used.";

    private final TransitNetwork network;
    private final JourneyPlanner planner;
    private final GeocodingService geocoder;
    private final DisruptionService disruptions;
    private final OperationsDashboard dashboard;
    private final Clock clock;
    private final List<DelayObserver> citywideObservers = new ArrayList<>();

    private record Located(String typedText, Stop stop, double distanceKm, boolean fromCache, boolean byName) { }

    private static class InvalidInputException extends Exception {
        InvalidInputException(String message) {
            super(message);
        }
    }

    /**
     * Creates the controller using the system clock.
     *
     * @param network     the stops and routes
     * @param planner     plans journeys with the chosen ranking rule
     * @param geocoder    turns place names into map points
     * @param disruptions records and broadcasts delays
     * @param dashboard   keeps the delay log for transport planners
     */
    public PlannerController(TransitNetwork network, JourneyPlanner planner, GeocodingService geocoder,
                             DisruptionService disruptions, OperationsDashboard dashboard) {
        this(network, planner, geocoder, disruptions, dashboard, Clock.systemDefaultZone());
    }

    /**
     * Creates the controller with a given clock, so tests can control the time.
     *
     * @param network     the stops and routes
     * @param planner     plans journeys with the chosen ranking rule
     * @param geocoder    turns place names into map points
     * @param disruptions records and broadcasts delays
     * @param dashboard   keeps the delay log for transport planners
     * @param clock       the clock used to decide whether a delay is still current
     */
    public PlannerController(TransitNetwork network, JourneyPlanner planner, GeocodingService geocoder,
                             DisruptionService disruptions, OperationsDashboard dashboard, Clock clock) {
        this.network = Objects.requireNonNull(network, "network");
        this.planner = Objects.requireNonNull(planner, "planner");
        this.geocoder = Objects.requireNonNull(geocoder, "geocoder");
        this.disruptions = Objects.requireNonNull(disruptions, "disruptions");
        this.dashboard = Objects.requireNonNull(dashboard, "dashboard");
        this.clock = Objects.requireNonNull(clock, "clock");
        registerCitywide(dashboard);
    }

    /**
     * Measures how far a journey travels, stop to stop along each route.
     *
     * @param journey the journey to measure
     * @return the ride distance in kilometres, in a straight line between stops
     */
    public double distanceKmOf(Journey journey) {
        return journey.getLegs().stream().mapToDouble(this::legDistanceKm).sum();
    }

    /**
     * Measures one leg of a journey, stop to stop along its route.
     *
     * @param leg the leg to measure
     * @return the distance in kilometres
     */
    public double legDistanceKm(Leg leg) {
        List<Stop> stops = leg.getRoute().getStops();
        int first = stops.indexOf(leg.getFrom());
        int last = stops.indexOf(leg.getTo());
        return IntStream.range(Math.min(first, last), Math.max(first, last))
                .mapToDouble(i -> stops.get(i).getLocation().distanceTo(stops.get(i + 1).getLocation()))
                .sum();
    }

    /** @return every stop name, sorted, for the place suggestions */
    public List<String> getStopNames() {
        return network.getStops().stream().map(Stop::getName).sorted().toList();
    }

    /** @return every route, for the route drop-down lists */
    public List<Route> getRoutes() {
        return network.getRoutes();
    }

    /**
     * Plans journeys between two places typed by the user.
     *
     * @param fromText the start, a stop name or a place name
     * @param toText   the destination, a stop name or a place name
     * @param strategy the ranking rule chosen in the window
     * @return ranked journeys, or a friendly explanation of what went wrong
     * @throws NullPointerException if {@code strategy} is null
     */
    public PlanResult planJourney(String fromText, String toText, JourneyRankingStrategy strategy) {
        Objects.requireNonNull(strategy, "strategy");
        Optional<String> problem = validateInputs(fromText, toText);
        if (problem.isPresent()) {
            return PlanResult.failure(problem.get());
        }
        try {
            return planBetween(fromText.trim(), toText.trim(), strategy);
        } catch (GeocodingException serviceDown) {
            return PlanResult.failure(serviceDown.getMessage());
        }
    }

    /**
     * Records a delay on a route after checking what the staff member entered.
     *
     * @param route       the delayed route
     * @param minutesText the delay as typed, in whole minutes
     * @param reason      why the route is delayed
     * @return a message for the status line
     */
    public Feedback logDelay(Route route, String minutesText, String reason) {
        if (route == null) {
            return Feedback.failure("Please choose a route.");
        }
        if (reason == null || reason.isBlank()) {
            return Feedback.failure("Please give a reason for the delay.");
        }
        OptionalInt minutes = parseMinutes(minutesText);
        if (minutes.isEmpty()) {
            return Feedback.failure("Delay must be a whole number of minutes, at least "
                    + MIN_DELAY_MINUTES + ".");
        }
        int toNotify = disruptions.subscriberCount(route.getRouteId());
        disruptions.recordDelay(route, minutes.getAsInt(), reason.trim());
        return Feedback.success("Delay logged. " + toNotify + " subscriber(s) notified.");
    }

    /**
     * Signs an observer up for delay alerts on one route.
     *
     * @param route    the route to follow
     * @param observer who should be told about delays
     * @return a message for the status line
     */
    public Feedback subscribe(Route route, DelayObserver observer) {
        if (route == null) {
            return Feedback.failure("Please choose a route.");
        }
        disruptions.subscribe(route.getRouteId(), observer);
        return Feedback.success("Subscribed to " + route.getName() + ".");
    }

    /**
     * Signs an observer up for delays on every route, including routes added later.
     *
     * @param observer who should hear about every delay
     */
    public void subscribeToAllRoutes(DelayObserver observer) {
        registerCitywide(observer);
    }

    /** @return every delay logged so far, oldest first, for the transport planners' log */
    public List<Disruption> getDelayLog() {
        return dashboard.getDelayLog();
    }

    /** @return the total minutes of delay logged so far */
    public int getTotalDelayMinutes() {
        return dashboard.getTotalDelayMinutes();
    }

    /**
     * Describes any current delays on the routes a journey uses, so passengers
     * are warned before they set out.
     *
     * @param journey the journey to check
     * @return for example "Bus 1 +10 min", or an empty string if nothing is delayed
     */
    public String delayNoteFor(Journey journey) {
        return journey.getLegs().stream()
                .map(leg -> leg.getRoute())
                .distinct()
                .map(this::currentDelayOn)
                .flatMap(Optional::stream)
                .map(delay -> delay.getRoute().getName() + " +" + delay.getDelayMinutes() + " min")
                .collect(Collectors.joining(", "));
    }

    /**
     * Adds a stop recorded by control room staff.
     *
     * @param name         the stop name
     * @param latitudeText the latitude as typed
     * @param longitudeText the longitude as typed
     * @param stepFree     true if the stop has step-free access
     * @return a message for the status line
     */
    public Feedback addStop(String name, String latitudeText, String longitudeText, boolean stepFree) {
        try {
            String cleanName = requireText(name, "Please enter a stop name.");
            if (findStopByName(cleanName).isPresent()) {
                throw new InvalidInputException("A stop called \"" + cleanName + "\" already exists.");
            }
            Coordinate location = parseCoordinate(latitudeText, longitudeText);
            network.addStop(new Stop("S" + (network.getStops().size() + 1), cleanName, location, stepFree));
            return Feedback.success("Stop \"" + cleanName + "\" added.");
        } catch (InvalidInputException invalid) {
            return Feedback.failure(invalid.getMessage());
        }
    }

    /**
     * Adds a route recorded by control room staff.
     *
     * @param name            the route name
     * @param stopNamesText   existing stop names in travel order, separated by commas
     * @param minutesText     minutes between stops, as typed
     * @param fareText        the fare in RM, as typed
     * @param stepFreeVehicle true if the vehicles are step-free
     * @return a message for the status line
     */
    public Feedback addRoute(String name, String stopNamesText, String minutesText,
                             String fareText, boolean stepFreeVehicle) {
        try {
            String cleanName = requireText(name, "Please enter a route name.");
            List<Stop> stops = parseStops(stopNamesText);
            int minutes = parseMinutes(minutesText).orElseThrow(() -> new InvalidInputException(
                    "Minutes between stops must be a whole number, at least " + MIN_DELAY_MINUTES + "."));
            Route route = new Route("R" + (network.getRoutes().size() + 1), cleanName, stops,
                    minutes, parseFare(fareText), stepFreeVehicle);
            network.addRoute(route);
            citywideObservers.forEach(observer -> disruptions.subscribe(route.getRouteId(), observer));
            return Feedback.success("Route \"" + cleanName + "\" added with " + stops.size() + " stops.");
        } catch (InvalidInputException invalid) {
            return Feedback.failure(invalid.getMessage());
        }
    }

    private void registerCitywide(DelayObserver observer) {
        citywideObservers.add(observer);
        network.getRoutes().forEach(route -> disruptions.subscribe(route.getRouteId(), observer));
    }

    private Optional<Disruption> currentDelayOn(Route route) {
        LocalDateTime cutoff = LocalDateTime.now(clock).minusMinutes(ACTIVE_DELAY_MINUTES);
        return dashboard.getDelayLog().stream()
                .filter(delay -> delay.getRoute().getRouteId().equals(route.getRouteId()))
                .filter(delay -> delay.getReportedAt().isAfter(cutoff))
                .reduce((earlier, later) -> later);
    }

    private String requireText(String text, String message) throws InvalidInputException {
        if (isBlank(text)) {
            throw new InvalidInputException(message);
        }
        return text.trim();
    }

    private Coordinate parseCoordinate(String latitudeText, String longitudeText)
            throws InvalidInputException {
        try {
            return new Coordinate(Double.parseDouble(requireText(latitudeText, "")),
                    Double.parseDouble(requireText(longitudeText, "")));
        } catch (IllegalArgumentException | InvalidInputException bad) {
            throw new InvalidInputException(
                    "Latitude and longitude must be valid numbers, e.g. 3.1073 and 101.6067.");
        }
    }

    private List<Stop> parseStops(String stopNamesText) throws InvalidInputException {
        List<Stop> stops = new ArrayList<>();
        for (String name : Objects.toString(stopNamesText, "").split(",")) {
            if (!name.isBlank()) {
                stops.add(findStopByName(name.trim()).orElseThrow(() -> new InvalidInputException(
                        "Unknown stop \"" + name.trim() + "\". Add the stop first.")));
            }
        }
        if (stops.size() < MIN_ROUTE_STOPS) {
            throw new InvalidInputException(
                    "A route needs at least " + MIN_ROUTE_STOPS + " stops, separated by commas.");
        }
        return stops;
    }

    private BigDecimal parseFare(String fareText) throws InvalidInputException {
        try {
            BigDecimal fare = new BigDecimal(requireText(fareText, ""));
            if (fare.signum() >= 0) {
                return fare;
            }
        } catch (NumberFormatException | InvalidInputException bad) {
            // falls through to the message below
        }
        throw new InvalidInputException("Fare must be a number such as 1.50.");
    }

    private Optional<String> validateInputs(String from, String to) {
        if (isBlank(from) || isBlank(to)) {
            return Optional.of(NEED_BOTH_MESSAGE);
        }
        if (from.trim().equalsIgnoreCase(to.trim())) {
            return Optional.of(SAME_PLACE_MESSAGE);
        }
        return Optional.empty();
    }

    private PlanResult planBetween(String fromText, String toText, JourneyRankingStrategy strategy)
            throws GeocodingException {
        Optional<Located> from = locate(fromText);
        if (from.isEmpty()) {
            return PlanResult.failure(notFoundMessage(fromText));
        }
        Optional<Located> to = locate(toText);
        if (to.isEmpty()) {
            return PlanResult.failure(notFoundMessage(toText));
        }
        if (from.get().stop().equals(to.get().stop())) {
            return PlanResult.failure("Both places are nearest to the same stop ("
                    + from.get().stop().getName() + "). Try two places further apart.");
        }
        planner.setStrategy(strategy);
        List<Journey> journeys = planner.plan(from.get().stop(), to.get().stop());
        String summary = "From: " + describe(from.get()) + " | To: " + describe(to.get());
        return describe(journeys, strategy, from.get().fromCache() || to.get().fromCache(), summary);
    }

    private Optional<Located> locate(String text) throws GeocodingException {
        Optional<Stop> named = findStopByName(text);
        if (named.isPresent() && isServed(named.get())) {
            return Optional.of(new Located(text, named.get(), 0, false, true));
        }
        if (named.isPresent()) {
            return fromSpot(text, named.get().getLocation(), false);
        }
        Optional<Coordinate> point = geocoder.geocode(text);
        boolean cached = geocoder.isLastResultCached();
        return point.isEmpty() ? Optional.empty() : fromSpot(text, point.get(), cached);
    }

    private Optional<Located> fromSpot(String text, Coordinate spot, boolean cached) {
        return nearestServedStop(spot).map(stop -> new Located(
                text, stop, stop.getLocation().distanceTo(spot), cached, false));
    }

    private Optional<Stop> findStopByName(String text) {
        return network.getStops().stream()
                .filter(stop -> stop.getName().equalsIgnoreCase(text))
                .findFirst();
    }

    private Optional<Stop> nearestServedStop(Coordinate spot) {
        return network.getStops().stream()
                .filter(this::isServed)
                .min(Comparator.comparingDouble(stop -> stop.getLocation().distanceTo(spot)))
                .filter(stop -> stop.getLocation().distanceTo(spot) <= MAX_WALK_KM);
    }

    private boolean isServed(Stop stop) {
        return network.getRoutes().stream().anyMatch(route -> route.getStops().contains(stop));
    }

    private String km(double distance) {
        return String.format(Locale.ROOT, "%.1f", distance);
    }

    private String describe(Located place) {
        if (place.byName()) {
            return place.stop().getName();
        }
        return place.typedText() + ", boarding at " + place.stop().getName()
                + " (" + km(place.distanceKm()) + " km)";
    }

    private PlanResult describe(List<Journey> journeys, JourneyRankingStrategy strategy,
                                boolean cached, String summary) {
        if (journeys.isEmpty()) {
            return PlanResult.failure("No journey found with the \"" + strategy.getName()
                    + "\" option. Try another option. (" + summary + ")");
        }
        return PlanResult.success(journeys, cached ? OFFLINE_NOTE : "", summary);
    }

    private String notFoundMessage(String text) {
        return "We could not find \"" + text + "\" within " + (int) MAX_WALK_KM
                + " km of a stop with a route. Try a more specific place in Petaling Jaya, or a stop name.";
    }

    private OptionalInt parseMinutes(String text) {
        if (text == null) {
            return OptionalInt.empty();
        }
        try {
            int minutes = Integer.parseInt(text.trim());
            return minutes >= MIN_DELAY_MINUTES ? OptionalInt.of(minutes) : OptionalInt.empty();
        } catch (NumberFormatException notANumber) {
            return OptionalInt.empty();
        }
    }

    private boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}

package com.cityexplorer.ui;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import com.cityexplorer.catalog.Catalog;
import com.cityexplorer.model.Destination;
import com.cityexplorer.model.Route;
import com.cityexplorer.model.Venue;

public final class TravelerPortal {
    private final Catalog catalog;
    private final ConsoleSupport console;

    public TravelerPortal(Catalog catalog, Scanner input) {
        this.catalog = catalog;
        this.console = new ConsoleSupport(input);
    }

    public void run() {
        while (true) {
            System.out.println("\nTraveler portal");
            System.out.println("1. Browse destinations");
            System.out.println("2. Browse venues");
            System.out.println("3. Recommend routes");
            System.out.println("4. Browse venues open now");
            System.out.println("0. Back");

            String choice = console.read("Choose a traveler option: ");
            if (choice == null || choice.equals("0")) return;
            switch (choice) {
                case "1": browseDestinations(); break;
                case "2": browseVenues(false); break;
                case "3": recommendRoutes(); break;
                case "4": browseVenues(true); break;
                default: System.out.println("Enter a number from 0 to 4.");
            }
        }
    }

    private void browseVenues(boolean openOnly) {
        LocalTime now = Venue.currentLocalTime();
        Predicate<Venue> filter = openOnly ? venue -> venue.isOpenAt(now) : venue -> true;
        List<Venue> options = catalog.venues().stream().filter(filter).collect(Collectors.toList());
        if (options.isEmpty()) {
            System.out.println(openOnly ? "No venues are open right now in Islamabad."
                    : "No venues are available. Check the venue catalog.");
            return;
        }
        Venue venue = console.select("Venue name or ID", options, Venue::getVenueID,
                Venue::getName, TravelerPortal::venueLabel);
        if (venue != null) System.out.println("\n" + venue.getVenueDetails(now));
    }

    private void browseDestinations() {
        List<Destination> options = catalog.destinations();
        if (options.isEmpty()) {
            System.out.println("No destinations are available. Check the destination catalog.");
            return;
        }
        Destination destination = console.select("Destination name or ID", options,
                Destination::getDestinationID, Destination::getName, TravelerPortal::destinationLabel);
        if (destination != null) System.out.println("\n" + destination.getDetails());
    }

    private void recommendRoutes() {
        List<String> origins = catalog.origins();
        if (origins.isEmpty()) {
            System.out.println("No routes are available. Check the route catalog.");
            return;
        }
        String origin = console.select("Starting location", origins,
                name -> name, name -> name, name -> name);
        if (origin == null) return;

        List<Route> originRoutes = catalog.routesFrom(origin);
        Map<String, Destination> reachable = new LinkedHashMap<>();
        for (Route route : originRoutes) reachable.putIfAbsent(route.getDestination().getDestinationID(), route.getDestination());
        List<Destination> options = new ArrayList<>(reachable.values());
        options.sort(Comparator.comparing(Destination::getName, String.CASE_INSENSITIVE_ORDER));
        Destination destination = console.select("Destination name or ID", options,
                Destination::getDestinationID, Destination::getName, TravelerPortal::destinationLabel);
        if (destination == null) return;

        List<Route> candidates = originRoutes.stream()
                .filter(route -> route.getDestination() == destination).collect(Collectors.toList());
        Set<String> interests = readInterests(candidates);
        if (interests == null) return;

        Comparator<Route> fastestFirst = Comparator.comparingInt(Route::getTravelMinutes)
                .thenComparingDouble(Route::getTotalDistanceKm).thenComparing(Route::getRouteID);
        Comparator<Route> ranking = interests.isEmpty() ? fastestFirst
                : Comparator.comparingInt((Route route) -> route.countMatchingInterests(interests))
                    .reversed().thenComparing(fastestFirst);
        candidates.sort(ranking);
        System.out.printf("%n%s to %s%n", origin, destination.getName());
        System.out.println("Sample routes with illustrative travel estimates.");
        for (int index = 0; index < candidates.size(); index++) {
            Route route = candidates.get(index);
            System.out.println(index == 0 ? "\nRecommended route" : "\nAlternative route");
            System.out.println(route.getRouteDetails());
            if (!interests.isEmpty()) {
                System.out.printf("Matching interests: %d of %d%n",
                        route.countMatchingInterests(interests), interests.size());
            }
        }
    }

    private Set<String> readInterests(List<Route> candidates) {
        Map<String, String> available = new TreeMap<>();
        candidates.stream().flatMap(Route::interestCategories)
                .forEach(category -> available.putIfAbsent(Catalog.key(category), category));
        if (available.isEmpty()) {
            System.out.println("No interest categories are available. Ranking by travel time.");
            return Collections.emptySet();
        }
        System.out.println("Available interests: " + String.join(", ", available.values()));
        while (true) {
            String answer = console.read("Enter interests separated by commas (Enter for fastest, :back cancels): ");
            if (answer == null) return null;
            Set<String> selected = new LinkedHashSet<>();
            List<String> unknown = new ArrayList<>();
            for (String interest : Catalog.categories(answer)) {
                String key = Catalog.key(interest);
                if (available.containsKey(key)) selected.add(key);
                else unknown.add(interest);
            }
            if (unknown.isEmpty()) return selected;
            System.out.println("Unavailable interests: " + String.join(", ", unknown));
            System.out.println("Choose from: " + String.join(", ", available.values()));
        }
    }

    private static String venueLabel(Venue venue) {
        return venue.getVenueID() + " - " + venue.getName();
    }

    private static String destinationLabel(Destination destination) {
        return destination.getDestinationID() + " - " + destination.getName();
    }
}

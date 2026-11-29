package com.cityexplorer.catalog;

import com.cityexplorer.model.Destination;
import com.cityexplorer.model.Route;
import com.cityexplorer.model.Venue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class Catalog {
    private final VenueFile venueFile;
    private final Map<String, Destination> destinations = new LinkedHashMap<>();
    private final Map<String, List<Route>> routesByOrigin = new LinkedHashMap<>();

    public Catalog(Path venuePath, Path destinationFile, Path routeFile, PrintStream errors) {
        venueFile = new VenueFile(venuePath, errors);
        loadRows(destinationFile, this::loadDestination, errors);
        if (!destinations.isEmpty()) {
            Set<String> routeIds = new LinkedHashSet<>();
            loadRows(routeFile, row -> loadRoute(row, routeIds), errors);
        } else {
            errors.println("No destinations loaded. Route recommendations are unavailable.");
        }
    }

    public List<Venue> venues() {
        return venueFile.venues();
    }

    public List<Venue> vendorVenues() {
        return venueFile.vendorVenues();
    }

    public List<Destination> destinations() {
        return new ArrayList<>(destinations.values());
    }

    public boolean hasVenueId(String id) {
        return venueFile.idInUse(id);
    }

    public void addVenue(Venue venue) throws IOException {
        venueFile.add(venue);
    }

    public void updateVendorVenue(Venue venue, String value, boolean updateHours) throws IOException {
        venueFile.update(venue, value, updateHours);
    }

    public void deleteVendorVenue(Venue venue) throws IOException {
        venueFile.delete(venue);
        for (List<Route> routes : routesByOrigin.values()) {
            routes.removeIf(route -> route.includesVenue(venue));
        }
        routesByOrigin.values().removeIf(List::isEmpty);
    }

    public List<String> origins() {
        List<String> names = new ArrayList<>();
        for (List<Route> routes : routesByOrigin.values()) {
            names.add(routes.get(0).getOrigin());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public List<Route> routesFrom(String origin) {
        return routesByOrigin.getOrDefault(key(origin), Collections.emptyList());
    }

    public static String key(String value) {
        return value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public static List<String> categories(String value) {
        Map<String, String> unique = new LinkedHashMap<>();
        for (String part : value.split(",")) {
            String category = part.trim();
            if (!category.isEmpty()) {
                unique.putIfAbsent(key(category), category);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private void loadDestination(String row) {
        String[] fields = row.split("\\s*\\|\\s*", -1);
        if (fields.length != 6 || fields[0].isEmpty() || fields[1].isEmpty()
                || fields[2].isEmpty() || fields[3].isEmpty()) {
            throw new IllegalArgumentException("Expected ID, name, description, location, categories, and rating.");
        }
        String id = fields[0].toUpperCase(Locale.ROOT);
        String idKey = key(id);
        if (destinations.containsKey(idKey)) {
            throw new IllegalArgumentException("Duplicate destination ID " + id + ".");
        }
        float rating = Float.parseFloat(fields[5]);
        if (!Float.isFinite(rating) || rating < 0 || rating > 5) {
            throw new IllegalArgumentException("Rating must be from 0 to 5.");
        }
        destinations.put(idKey, new Destination(id, fields[1], fields[2], fields[3],
                Collections.emptyList(), categories(fields[4]), rating));
    }

    private void loadRoute(String row, Set<String> routeIds) {
        String[] fields = row.split("\\s*\\|\\s*", -1);
        if (fields.length != 6 || fields[0].isEmpty() || fields[1].isEmpty()) {
            throw new IllegalArgumentException("Expected route ID, origin, destination ID, minutes, distance, and stops.");
        }
        String id = key(fields[0]);
        if (routeIds.contains(id)) {
            throw new IllegalArgumentException("Duplicate route ID " + fields[0] + ".");
        }
        Destination destination = destinations.get(key(fields[2]));
        if (destination == null) {
            throw new IllegalArgumentException("Unknown destination ID " + fields[2] + ".");
        }
        int minutes = Integer.parseInt(fields[3]);
        float distance = Float.parseFloat(fields[4]);
        if (minutes <= 0 || !Float.isFinite(distance) || distance <= 0) {
            throw new IllegalArgumentException("Travel minutes and distance must be positive.");
        }
        List<Venue> stops = new ArrayList<>();
        boolean retiredStop = false;
        for (String stopId : fields[5].split(",", -1)) {
            if (venueFile.isDeleted(stopId)) {
                retiredStop = true;
                continue;
            }
            Venue stop = venueFile.find(stopId);
            if (stop == null) {
                throw new IllegalArgumentException("Unknown or missing venue ID: " + stopId.trim());
            }
            stops.add(stop);
        }

        routeIds.add(id);
        if (!retiredStop) {
            Route route = Route.withTravelMinutes(fields[0], fields[1], destination, minutes, distance, stops);
            routesByOrigin.computeIfAbsent(key(fields[1]), ignored -> new ArrayList<>()).add(route);
        }
    }

    private static void loadRows(Path file, Consumer<String> loadRow, PrintStream errors) {
        final int detailLimit = 5;
        int invalidCount = 0;
        int loadedCount = 0;
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber == 1 && line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
                String row = line.trim();
                if (row.isEmpty() || row.startsWith("#")) {
                    continue;
                }
                try {
                    loadRow.accept(row);
                    loadedCount++;
                } catch (IllegalArgumentException exception) {
                    invalidCount++;
                    if (invalidCount <= detailLimit) {
                        errors.printf("%s line %d: %s%n", file, lineNumber, exception.getMessage());
                    }
                }
            }
        } catch (IOException exception) {
            errors.println("Could not read " + file + ": " + exception.getMessage());
        }
        if (invalidCount > 0) {
            errors.printf("%s: loaded %d rows, skipped %d invalid rows.%n", file, loadedCount, invalidCount);
        }
    }
}

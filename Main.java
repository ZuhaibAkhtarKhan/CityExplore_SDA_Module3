import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class Main {
    private final Catalog catalog;
    private final Scanner input;

    private Main(Catalog catalog, Scanner input) {
        this.catalog = catalog;
        this.input = input;
    }

    public static void main(String[] args) {
        if (args.length > 3) {
            System.err.println("Usage: java Main [routes-file] [destinations-file] [venues-file]");
            return;
        }

        Path routeFile = args.length > 0 ? Paths.get(args[0]) : findCatalog("routes.txt");
        Path destinationFile = args.length > 1 ? Paths.get(args[1])
                : findCatalogNear(routeFile, "destinations.txt", "destination.txt");

        Path venueFile = args.length > 2 ? Paths.get(args[2]) : findCatalogNear(routeFile, "venues.txt");

        Catalog catalog = new Catalog(venueFile, destinationFile, routeFile, System.err);
        try (Scanner input = new Scanner(System.in)) {
            new Main(catalog, input).run();
        }
    }

    private void run() {
        while (true) {
            System.out.println("\nCity Explorer");
            System.out.println("1. Traveler portal");
            System.out.println("2. Vendor portal");
            System.out.println("0. Exit");

            String choice = read("Choose a portal: ");
            if (choice == null || choice.equals("0")) {
                return;
            }
            switch (choice) {
                case "1":
                    travelerPortal();
                    break;
                case "2":
                    vendorPortal();
                    break;
                default:
                    System.out.println("Enter 1, 2, or 0.");
            }
        }
    }

    private void travelerPortal() {
        while (true) {
            System.out.println("\nTraveler portal");
            System.out.println("1. Browse destinations");
            System.out.println("2. Browse venues");
            System.out.println("3. Recommend routes");
            System.out.println("4. Browse venues open now");
            System.out.println("0. Back");

            String choice = read("Choose a traveler option: ");
            if (choice == null || choice.equals("0")) {
                return;
            }
            switch (choice) {
                case "1":
                    browseDestinations();
                    break;
                case "2":
                    browseVenues(false);
                    break;
                case "3":
                    recommendRoutes();
                    break;
                case "4":
                    browseVenues(true);
                    break;
                default:
                    System.out.println("Enter a number from 0 to 4.");
            }
        }
    }

    private void vendorPortal() {
        while (true) {
            System.out.println("\nVendor portal (demo vendor)");
            System.out.println("1. View my venues");
            System.out.println("2. Update venue description");
            System.out.println("3. Update venue hours");
            System.out.println("4. Add a venue");
            System.out.println("5. Delete a venue");
            System.out.println("0. Back");

            String choice = read("Choose a vendor option: ");
            if (choice == null || choice.equals("0")) {
                return;
            }
            switch (choice) {
                case "1":
                    showVendorVenues();
                    break;
                case "2":
                    updateVenue(false);
                    break;
                case "3":
                    updateVenue(true);
                    break;
                case "4":
                    addVenue();
                    break;
                case "5":
                    deleteVenue();
                    break;
                default:
                    System.out.println("Enter a number from 0 to 5.");
            }
        }
    }

    private void showVendorVenues() {
        List<Venue> assigned = catalog.vendorVenues();
        if (assigned.isEmpty()) {
            System.out.println("You have no assigned venues.");
            return;
        }
        LocalTime now = Venue.currentLocalTime();
        for (Venue venue : assigned) {
            System.out.println("\n" + venue.getVenueDetails(now));
        }
    }

    private void browseVenues(boolean openOnly) {
        LocalTime now = Venue.currentLocalTime();
        // Both browse modes share search and display and supply different filtering strategies.
        Predicate<Venue> filter = openOnly ? venue -> venue.isOpenAt(now) : venue -> true;
        List<Venue> options = catalog.venues().stream().filter(filter).collect(Collectors.toList());
        if (options.isEmpty()) {
            System.out.println(openOnly ? "No venues are open right now in Islamabad."
                    : "No venues are available. Check the venue catalog.");
            return;
        }
        Venue venue = select("Venue name or ID", options, Venue::getVenueID, Venue::getName, Main::venueLabel);
        if (venue != null) {
            System.out.println("\n" + venue.getVenueDetails(now));
        }
    }

    private void browseDestinations() {
        List<Destination> options = catalog.destinations();
        if (options.isEmpty()) {
            System.out.println("No destinations are available. Check the destination catalog.");
            return;
        }
        Destination destination = select("Destination name or ID", options, Destination::getDestinationID,
                Destination::getName, Main::destinationLabel);
        if (destination != null) {
            System.out.println("\n" + destination.getDetails());
        }
    }

    private void recommendRoutes() {
        List<String> origins = catalog.origins();
        if (origins.isEmpty()) {
            System.out.println("No routes are available. Check the route catalog.");
            return;
        }
        String origin = select("Starting location", origins, name -> name, name -> name, name -> name);
        if (origin == null) {
            return;
        }

        List<Route> originRoutes = catalog.routesFrom(origin);
        Map<String, Destination> reachable = new LinkedHashMap<>();
        for (Route route : originRoutes) {
            Destination destination = route.getDestination();
            reachable.putIfAbsent(destination.getDestinationID(), destination);
        }
        List<Destination> options = new ArrayList<>(reachable.values());
        options.sort(Comparator.comparing(Destination::getName, String.CASE_INSENSITIVE_ORDER));
        Destination destination = select("Destination name or ID", options, Destination::getDestinationID,
                Destination::getName, Main::destinationLabel);
        if (destination == null) {
            return;
        }

        List<Route> candidates = originRoutes.stream()
                .filter(route -> route.getDestination() == destination)
                .collect(Collectors.toList());
        Set<String> interests = readInterests(candidates);
        if (interests == null) {
            return;
        }

        Comparator<Route> fastestFirst = Comparator.comparingInt(Route::getTravelMinutes)
                .thenComparingDouble(Route::getTotalDistanceKm)
                .thenComparing(Route::getRouteID);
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
            String answer = read("Enter interests separated by commas (Enter for fastest, :back cancels): ");
            if (answer == null) {
                return null;
            }
            Set<String> selected = new LinkedHashSet<>();
            List<String> unknown = new ArrayList<>();
            for (String interest : Catalog.categories(answer)) {
                String key = Catalog.key(interest);
                if (available.containsKey(key)) {
                    selected.add(key);
                } else {
                    unknown.add(interest);
                }
            }
            if (unknown.isEmpty()) {
                return selected;
            }
            System.out.println("Unavailable interests: " + String.join(", ", unknown));
            System.out.println("Choose from: " + String.join(", ", available.values()));
        }
    }

    private void addVenue() {
        System.out.println("Type :back at any prompt to cancel.");
        String id = read("New venue ID: ");
        if (id == null) {
            return;
        }
        if (id.isEmpty() || catalog.hasVenueId(id)) {
            System.out.println("Enter a non-empty venue ID that is neither in use nor retired.");
            return;
        }
        String name = read("Venue name: ");
        if (name == null) {
            return;
        }
        if (name.isEmpty()) {
            System.out.println("Venue name cannot be empty.");
            return;
        }
        String description = read("Description: ");
        if (description == null) {
            return;
        }
        if (description.isEmpty()) {
            System.out.println("Description cannot be empty.");
            return;
        }
        String categories = read("Interest categories (comma-separated, optional): ");
        if (categories == null) {
            return;
        }
        String hours = read("Daily hours (HH:mm-HH:mm): ");
        if (hours == null) {
            return;
        }

        try {
            Venue venue = new Venue(id, name, description, Collections.emptyList(),
                    Catalog.categories(categories), hours, 0.0f);
            catalog.addVenue(venue);
            System.out.println("Venue added.");
        } catch (IOException exception) {
            System.out.println("Could not save the venue: " + exception.getMessage());
        } catch (IllegalArgumentException exception) {
            System.out.println(exception.getMessage());
        }
    }

    private void updateVenue(boolean updateHours) {
        Venue venue = chooseVendorVenue();
        if (venue == null) {
            return;
        }

        String value = read(updateHours ? "New daily hours (HH:mm-HH:mm, :back cancels): "
                : "New description (:back cancels): ");
        if (value == null) {
            return;
        }
        try {
            catalog.updateVendorVenue(venue, value, updateHours);
            System.out.println("Venue updated.");
            System.out.println(venue.getVenueDetails());
        } catch (IOException exception) {
            System.out.println("Could not save the venue: " + exception.getMessage());
        } catch (IllegalArgumentException exception) {
            System.out.println(exception.getMessage());
        }
    }

    private void deleteVenue() {
        Venue venue = chooseVendorVenue();
        if (venue == null) {
            return;
        }
        String answer = read("Delete " + venue.getName() + " and hide routes that use it? [y/N]: ");
        if (!"y".equalsIgnoreCase(answer) && !"yes".equalsIgnoreCase(answer)) {
            System.out.println("Deletion canceled.");
            return;
        }
        try {
            catalog.deleteVendorVenue(venue);
            System.out.println("Venue deleted.");
        } catch (IOException exception) {
            System.out.println("Could not delete the venue: " + exception.getMessage());
        }
    }

    private Venue chooseVendorVenue() {
        List<Venue> assigned = catalog.vendorVenues();
        if (assigned.isEmpty()) {
            System.out.println("You have no assigned venues.");
            return null;
        }
        printOptions(assigned, Main::venueLabel);
        String id = read("Venue ID (:back cancels): ");
        if (id == null) {
            return null;
        }
        for (Venue venue : assigned) {
            if (Catalog.key(venue.getVenueID()).equals(Catalog.key(id))) {
                return venue;
            }
        }
        System.out.println("Venue ID not found among your assigned venues.");
        return null;
    }

    private <T> T select(String label, List<T> options, Function<T, String> id,
                         Function<T, String> name, Function<T, String> display) {
        while (true) {
            String query = read(label + " (Enter lists options, :back cancels): ");
            if (query == null) {
                return null;
            }
            List<T> matches = matchingOptions(options, query, id, name);
            if (matches.size() == 1) {
                return matches.get(0);
            }
            if (matches.isEmpty()) {
                System.out.println("No matches. Try a different name or enter a listed option.");
            } else {
                printOptions(matches, display);
            }
        }
    }

    private static <T> List<T> matchingOptions(List<T> options, String query,
                                               Function<T, String> id, Function<T, String> name) {
        String key = Catalog.key(query);
        List<T> matches = new ArrayList<>();
        for (T option : options) {
            if (Catalog.key(id.apply(option)).equals(key)) {
                return Collections.singletonList(option);
            }
        }
        List<T> partialMatches = new ArrayList<>();
        for (T option : options) {
            String optionName = Catalog.key(name.apply(option));
            if (optionName.equals(key)) {
                matches.add(option);
            } else if (optionName.contains(key)) {
                partialMatches.add(option);
            }
        }
        return matches.isEmpty() ? partialMatches : matches;
    }

    private static <T> void printOptions(List<T> options, Function<T, String> display) {
        for (T option : options) {
            System.out.println("  " + display.apply(option));
        }
    }

    private static String venueLabel(Venue venue) {
        return venue.getVenueID() + " - " + venue.getName();
    }

    private static String destinationLabel(Destination destination) {
        return destination.getDestinationID() + " - " + destination.getName();
    }

    private String read(String prompt) {
        System.out.print(prompt);
        if (!input.hasNextLine()) {
            return null;
        }
        String line = input.nextLine().trim();
        return line.equalsIgnoreCase(":back") ? null : line;
    }

    private static Path findCatalogNear(Path sibling, String... names) {
        Path directory = sibling.toAbsolutePath().getParent();
        if (directory != null) {
            for (String name : names) {
                Path candidate = directory.resolve(name);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        return findCatalog(names);
    }

    private static Path findCatalog(String... names) {
        Path workingDirectory = Paths.get("").toAbsolutePath();
        Path compiledLocation = workingDirectory;
        try {
            compiledLocation = Paths.get(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (Files.isRegularFile(compiledLocation)) {
                compiledLocation = compiledLocation.getParent();
            }
        } catch (URISyntaxException exception) {
            // The working directory remains available for catalog lookup.
        }

        for (Path directory : Arrays.asList(compiledLocation, workingDirectory,
                workingDirectory.resolve("outputs"), workingDirectory.resolve("src"))) {
            for (String name : names) {
                Path candidate = directory.resolve(name);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        return workingDirectory.resolve(names[0]);
    }
}

package com.cityexplorer.app;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Scanner;

import com.cityexplorer.catalog.Catalog;
import com.cityexplorer.ui.TravelerPortal;
import com.cityexplorer.ui.VendorPortal;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length > 3) {
            System.err.println("Usage: java com.cityexplorer.app.Main [routes-file] [destinations-file] [venues-file]");
            return;
        }

        Path routeFile = args.length > 0 ? Paths.get(args[0]) : findCatalog("routes.txt", "data/routes.txt");
        Path destinationFile = args.length > 1 ? Paths.get(args[1])
                : findCatalogNear(routeFile, "destinations.txt", "destination.txt");
        Path venueFile = args.length > 2 ? Paths.get(args[2])
                : findCatalogNear(routeFile, "venues.txt");

        Catalog catalog = new Catalog(venueFile, destinationFile, routeFile, System.err);
        try (Scanner input = new Scanner(System.in)) {
            run(catalog, input);
        }
    }

    private static void run(Catalog catalog, Scanner input) {
        TravelerPortal travelerPortal = new TravelerPortal(catalog, input);
        VendorPortal vendorPortal = new VendorPortal(catalog, input);
        while (true) {
            System.out.println("\nCity Explorer");
            System.out.println("1. Traveler portal");
            System.out.println("2. Vendor portal");
            System.out.println("0. Exit");
            System.out.print("Choose a portal: ");
            if (!input.hasNextLine()) return;
            String choice = input.nextLine().trim();
            switch (choice) {
                case "1": travelerPortal.run(); break;
                case "2": vendorPortal.run(); break;
                case "0": return;
                default: System.out.println("Enter 1, 2, or 0.");
            }
        }
    }

    private static Path findCatalogNear(Path sibling, String... names) {
        Path directory = sibling.toAbsolutePath().getParent();
        if (directory != null) {
            for (String name : names) {
                Path candidate = directory.resolve(name);
                if (Files.isRegularFile(candidate)) return candidate;
            }
        }
        return findCatalog(names);
    }

    private static Path findCatalog(String... names) {
        Path workingDirectory = Paths.get("").toAbsolutePath();
        Path compiledLocation = workingDirectory;
        try {
            compiledLocation = Paths.get(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (Files.isRegularFile(compiledLocation)) compiledLocation = compiledLocation.getParent();
        } catch (URISyntaxException exception) {
            // Use the working directory as the fallback.
        }
        for (Path directory : Arrays.asList(compiledLocation, workingDirectory,
                workingDirectory.resolve("out"), workingDirectory.resolve("src"))) {
            for (String name : names) {
                Path candidate = directory.resolve(name);
                if (Files.isRegularFile(candidate)) return candidate;
            }
        }
        return workingDirectory.resolve(names[0]);
    }
}

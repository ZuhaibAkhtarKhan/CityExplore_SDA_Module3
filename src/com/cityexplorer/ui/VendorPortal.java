package com.cityexplorer.ui;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;

import com.cityexplorer.catalog.Catalog;
import com.cityexplorer.model.Venue;

public final class VendorPortal {
    private final Catalog catalog;
    private final ConsoleSupport console;

    public VendorPortal(Catalog catalog, Scanner input) {
        this.catalog = catalog;
        this.console = new ConsoleSupport(input);
    }

    public void run() {
        while (true) {
            System.out.println("\nVendor portal (demo vendor)");
            System.out.println("1. View my venues");
            System.out.println("2. Update venue description");
            System.out.println("3. Update venue hours");
            System.out.println("4. Add a venue");
            System.out.println("5. Delete a venue");
            System.out.println("0. Back");

            String choice = console.read("Choose a vendor option: ");
            if (choice == null || choice.equals("0")) return;
            switch (choice) {
                case "1": showVendorVenues(); break;
                case "2": updateVenue(false); break;
                case "3": updateVenue(true); break;
                case "4": addVenue(); break;
                case "5": deleteVenue(); break;
                default: System.out.println("Enter a number from 0 to 5.");
            }
        }
    }

    private void showVendorVenues() {
        List<Venue> assigned = catalog.vendorVenues();
        if (assigned.isEmpty()) {
            System.out.println("You have no assigned venues.");
            return;
        }
        for (Venue venue : assigned) {
            System.out.println("\n" + venue.getVenueDetails(Venue.currentLocalTime()));
        }
    }

    private void addVenue() {
        System.out.println("Type :back at any prompt to cancel.");
        String id = console.read("New venue ID: ");
        if (id == null) return;
        if (id.isEmpty() || catalog.hasVenueId(id)) {
            System.out.println("Enter a non-empty venue ID that is neither in use nor retired.");
            return;
        }
        String name = console.read("Venue name: ");
        if (name == null) return;
        if (name.isEmpty()) {
            System.out.println("Venue name cannot be empty.");
            return;
        }
        String description = console.read("Description: ");
        if (description == null) return;
        if (description.isEmpty()) {
            System.out.println("Description cannot be empty.");
            return;
        }
        String categories = console.read("Interest categories (comma-separated, optional): ");
        if (categories == null) return;
        String hours = console.read("Daily hours (HH:mm-HH:mm): ");
        if (hours == null) return;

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
        if (venue == null) return;
        String value = console.read(updateHours
                ? "New daily hours (HH:mm-HH:mm, :back cancels): "
                : "New description (:back cancels): ");
        if (value == null) return;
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
        if (venue == null) return;
        String answer = console.read("Delete " + venue.getName() + " and hide routes that use it? [y/N]: ");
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
        ConsoleSupport.printOptions(assigned, venue -> venue.getVenueID() + " - " + venue.getName());
        String id = console.read("Venue ID (:back cancels): ");
        if (id == null) return null;
        for (Venue venue : assigned) {
            if (Catalog.key(venue.getVenueID()).equals(Catalog.key(id))) return venue;
        }
        System.out.println("Venue ID not found among your assigned venues.");
        return null;
    }
}

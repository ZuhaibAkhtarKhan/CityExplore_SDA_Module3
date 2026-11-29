package com.cityexplorer.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Destination {
    private final String destinationID;
    private final String name;
    private final String description;
    private final String location;
    private final List<String> imageUrls;
    private List<String> interestCategories;
    private final float averageRating;

    public Destination(String destinationID, String name, String description, String location,
                       List<String> imageUrls, List<String> interestCategories, float averageRating) {
        this.destinationID = destinationID;
        this.name = name;
        this.description = description;
        this.location = location;
        this.imageUrls = Collections.unmodifiableList(new ArrayList<>(imageUrls));
        if (!updateInterests(interestCategories)) {
            throw new IllegalArgumentException("Provide valid interest categories.");
        }
        this.averageRating = averageRating;
    }

    public String getDestinationID() {
        return destinationID;
    }

    public String getName() {
        return name;
    }

    public boolean updateInterests(List<String> updatedInterests) {
        if (updatedInterests == null || updatedInterests.stream()
                .anyMatch(interest -> interest == null || interest.trim().isEmpty())) {
            return false;
        }
        interestCategories = Collections.unmodifiableList(new ArrayList<>(updatedInterests));
        return true;
    }

    public float getRating() {
        return averageRating;
    }

    public String getDetails() {
        String details = String.format(java.util.Locale.ROOT,
                "%s (%s)%nLocation: %s%n%s%nCategories: %s%nRating: %.1f/5",
                name, destinationID, location, description,
                String.join(", ", interestCategories), getRating());
        if (!imageUrls.isEmpty()) {
            details += System.lineSeparator() + "Images: " + String.join(", ", imageUrls);
        }
        return details;
    }
}

package com.cityexplorer.model;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class Venue {
    private static final ZoneId ISLAMABAD = ZoneId.of("Asia/Karachi");
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    private final String venueID;
    private final String name;
    private String description;
    private final List<String> imageUrls;
    private final List<String> interestCategories;
    private String openingHours;
    private LocalTime opensAt;
    private LocalTime closesAt;
    private final float averageRating;

    public Venue(String venueID, String name, String description,
                 List<String> imageUrls, List<String> interestCategories,
                 String openingHours, float averageRating) {
        this.venueID = Objects.requireNonNull(venueID);
        this.name = Objects.requireNonNull(name);
        this.imageUrls = Collections.unmodifiableList(new ArrayList<>(imageUrls));
        this.interestCategories = Collections.unmodifiableList(
                new ArrayList<>(interestCategories));
        if (!updateDescription(description)) {
            throw new IllegalArgumentException("Description is required.");
        }
        if (!updateOperatingHours(openingHours)) {
            throw new IllegalArgumentException("Use distinct times in HH:mm-HH:mm format.");
        }
        if (!Float.isFinite(averageRating) || averageRating < 0 || averageRating > 5) {
            throw new IllegalArgumentException("Rating must be between 0 and 5.");
        }
        this.averageRating = averageRating;
    }

    public String getVenueID() {
        return venueID;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getOpeningHours() {
        return openingHours;
    }

    public List<String> getImageUrls() {
        return imageUrls;
    }

    public float getAverageRating() {
        return averageRating;
    }

    public List<String> getInterestCategories() {
        return interestCategories;
    }

    public String getVenueDetails() {
        return getVenueDetails(currentLocalTime());
    }

    public String getVenueDetails(LocalTime now) {
        return String.format(Locale.ROOT,
                "%s (%s)%n%s%nCategories: %s%nImages: %s%nHours: %s%nRating: %.1f/5%nStatus: %s",
                name, venueID, description, String.join(", ", interestCategories),
                imageUrls.isEmpty() ? "None" : String.join(", ", imageUrls),
                openingHours, averageRating, isOpenAt(now) ? "Open" : "Closed");
    }

    public boolean updateOperatingHours(String newOperatingHours) {
        if (newOperatingHours == null) {
            return false;
        }
        String[] times = newOperatingHours.trim().split("\\s*-\\s*", -1);
        if (times.length != 2) {
            return false;
        }

        try {
            LocalTime newOpening = LocalTime.parse(times[0]);
            LocalTime newClosing = LocalTime.parse(times[1]);
            if (!times[0].equals(newOpening.format(TIME_FORMAT))
                    || !times[1].equals(newClosing.format(TIME_FORMAT))
                    || newOpening.equals(newClosing)) {
                return false;
            }
            opensAt = newOpening;
            closesAt = newClosing;
            openingHours = times[0] + "-" + times[1];
            return true;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    public boolean updateDescription(String newDescription) {
        if (newDescription == null || newDescription.trim().isEmpty()) {
            return false;
        }
        description = newDescription.trim();
        return true;
    }

    public boolean isOpen() {
        return isOpenAt(currentLocalTime());
    }

    public static LocalTime currentLocalTime() {
        return LocalTime.now(ISLAMABAD);
    }

    public boolean isOpenAt(LocalTime now) {
        boolean afterOpening = !now.isBefore(opensAt);
        boolean beforeClosing = now.isBefore(closesAt);
        if (closesAt.isBefore(opensAt)) {
            return afterOpening || beforeClosing;
        }
        return afterOpening && beforeClosing;
    }
}

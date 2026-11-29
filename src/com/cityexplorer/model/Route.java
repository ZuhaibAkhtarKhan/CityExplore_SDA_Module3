package com.cityexplorer.model;

import com.cityexplorer.catalog.Catalog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class Route {
    private final String routeID;
    private final String origin;
    private final Destination destination;
    private final int travelMinutes;
    private final float totalDistanceKm;
    private final List<Venue> venues;

    public Route(String routeID, String origin, Destination destination, float estimatedTimeHours,
                 float totalDistanceKm, List<Venue> venues) {
        this(routeID, origin, destination, Math.round(estimatedTimeHours * 60), totalDistanceKm, venues);
    }

    public static Route withTravelMinutes(String routeID, String origin, Destination destination, int travelMinutes,
                                  float totalDistanceKm, List<Venue> venues) {
        return new Route(routeID, origin, destination, travelMinutes, totalDistanceKm, venues);
    }

    private Route(String routeID, String origin, Destination destination, int travelMinutes,
                  float totalDistanceKm, List<Venue> venues) {
        this.routeID = routeID;
        this.origin = origin;
        this.destination = destination;
        this.travelMinutes = travelMinutes;
        this.totalDistanceKm = totalDistanceKm;
        this.venues = Collections.unmodifiableList(new ArrayList<>(venues));
    }

    public String getRouteID() {
        return routeID;
    }

    public String getOrigin() {
        return origin;
    }

    public Destination getDestination() {
        return destination;
    }

    public float getEstimatedTimeHours() {
        return travelMinutes / 60.0f;
    }

    public int getTravelMinutes() {
        return travelMinutes;
    }

    public float getTotalDistanceKm() {
        return totalDistanceKm;
    }

    public boolean includesVenue(Venue venue) {
        return venues.contains(venue);
    }

    public Stream<String> interestCategories() {
        return venues.stream().flatMap(venue -> venue.getInterestCategories().stream());
    }

    public int countMatchingInterests(Set<String> interests) {
        return (int) interestCategories()
                .map(Catalog::key)
                .distinct()
                .filter(interests::contains)
                .count();
    }

    public String getRouteDetails() {
        String stops = venues.stream().map(Venue::getName).collect(Collectors.joining(" -> "));
        return String.format(Locale.ROOT,
                "%s | %.1f km | %d min estimated travel%nStops: %s%nDestination: %s",
                routeID, totalDistanceKm, travelMinutes,
                stops, destination.getName());
    }
}

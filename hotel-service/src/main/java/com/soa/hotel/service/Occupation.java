package com.soa.hotel.service;

import java.time.LocalDate;
import java.util.List;

/** Occupation nuit par nuit. Le jour du départ n'est pas une nuit occupée. */
public final class Occupation {

    public record Sejour(LocalDate arrivee, LocalDate depart, int nombre) {}

    private Occupation() {}

    public static int maximum(List<Sejour> sejours, LocalDate arrivee, LocalDate depart) {
        int max = 0;
        for (LocalDate nuit = arrivee; nuit.isBefore(depart); nuit = nuit.plusDays(1)) {
            int occupees = 0;
            for (Sejour s : sejours) {
                if (!nuit.isBefore(s.arrivee()) && nuit.isBefore(s.depart())) {
                    occupees += s.nombre();
                }
            }
            max = Math.max(max, occupees);
        }
        return max;
    }
}

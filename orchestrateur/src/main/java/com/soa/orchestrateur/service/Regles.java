package com.soa.orchestrateur.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/** Règles métier sur les dates, sans dépendance technique (testables seules). */
public final class Regles {

    public static final ZoneId ZONE = ZoneId.of("Africa/Tunis");

    private Regles() {}

    public static Optional<String> verifierDates(LocalDate aujourdhui, LocalDate vol,
                                                 LocalDate arrivee, LocalDate depart) {
        String erreur = null;
        if (vol.isBefore(aujourdhui)) {
            erreur = "La date du vol est dans le passé";
        } else if (vol.isAfter(aujourdhui.plusDays(365))) {
            erreur = "Réservation possible au maximum un an à l'avance";
        } else if (arrivee.isBefore(vol)) {
            erreur = "L'arrivée à l'hôtel ne peut pas précéder le vol";
        } else if (arrivee.isAfter(vol.plusDays(1))) {
            erreur = "L'arrivée à l'hôtel doit être le jour du vol ou le lendemain";
        } else if (!depart.isAfter(arrivee)) {
            erreur = "La date de départ de l'hôtel doit suivre la date d'arrivée";
        } else if (ChronoUnit.DAYS.between(arrivee, depart) > 30) {
            erreur = "Séjour limité à 30 nuits";
        }
        return Optional.ofNullable(erreur);
    }

    /** Le séjour doit se terminer le jour du vol retour ou la veille. */
    public static Optional<String> verifierRetour(LocalDate depart, LocalDate retour) {
        String erreur = null;
        if (retour.isBefore(depart)) {
            erreur = "Le vol retour ne peut pas précéder le départ de l'hôtel";
        } else if (retour.isAfter(depart.plusDays(1))) {
            erreur = "Le départ de l'hôtel doit être le jour du vol retour ou la veille";
        }
        return Optional.ofNullable(erreur);
    }

    /** Montant remboursé pour une annulation demandée par le client. La date ne doit pas être passée. */
    public static BigDecimal remboursement(BigDecimal prix, LocalDate aujourdhui, LocalDate date,
                                           int joursTotal, int joursPartiel, BigDecimal tauxPartiel) {
        long jours = ChronoUnit.DAYS.between(aujourdhui, date);
        if (jours < 0) {
            throw new IllegalStateException("Date passée");
        }
        BigDecimal taux = jours >= joursTotal ? BigDecimal.ONE
                : jours >= joursPartiel ? tauxPartiel : BigDecimal.ZERO;
        return prix.multiply(taux).setScale(2, RoundingMode.HALF_UP);
    }
}

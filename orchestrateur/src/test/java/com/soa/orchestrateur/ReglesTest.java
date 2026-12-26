package com.soa.orchestrateur;

import com.soa.orchestrateur.service.Regles;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ReglesTest {

    private final LocalDate j = LocalDate.of(2027, 1, 10);

    @Test
    void dates_coherentes() {
        assertTrue(Regles.verifierDates(j, j.plusDays(5), j.plusDays(5), j.plusDays(8)).isEmpty());
    }

    @Test
    void dates_refusees() {
        assertTrue(Regles.verifierDates(j, j.minusDays(1), j, j.plusDays(1)).isPresent());
        assertTrue(Regles.verifierDates(j, j.plusDays(5), j.plusDays(4), j.plusDays(8)).isPresent());
        assertTrue(Regles.verifierDates(j, j.plusDays(5), j.plusDays(7), j.plusDays(8)).isPresent());
        assertTrue(Regles.verifierDates(j, j.plusDays(5), j.plusDays(5), j.plusDays(5)).isPresent());
    }

    @Test
    void retour() {
        assertTrue(Regles.verifierRetour(j, j).isEmpty());
        assertTrue(Regles.verifierRetour(j, j.plusDays(1)).isEmpty());
        assertTrue(Regles.verifierRetour(j, j.minusDays(1)).isPresent());
        assertTrue(Regles.verifierRetour(j, j.plusDays(2)).isPresent());
    }

    @Test
    void bareme_remboursement() {
        BigDecimal prix = new BigDecimal("100.00"), moitie = new BigDecimal("0.50");
        assertEquals(new BigDecimal("100.00"), Regles.remboursement(prix, j, j.plusDays(7), 7, 2, moitie));
        assertEquals(new BigDecimal("50.00"), Regles.remboursement(prix, j, j.plusDays(2), 7, 2, moitie));
        assertEquals(new BigDecimal("0.00"), Regles.remboursement(prix, j, j.plusDays(1), 7, 2, moitie));
        assertThrows(IllegalStateException.class,
                () -> Regles.remboursement(prix, j, j.minusDays(1), 7, 2, moitie));
    }
}

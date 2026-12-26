package com.soa.hotel;

import com.soa.hotel.service.Occupation;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OccupationTest {

    @Test
    void occupation_par_nuit() {
        LocalDate j = LocalDate.of(2027, 1, 10);
        var sejours = List.of(new Occupation.Sejour(j, j.plusDays(2), 1),
                new Occupation.Sejour(j.plusDays(2), j.plusDays(4), 1));
        // Départ et arrivée le même jour : les séjours ne se chevauchent pas
        assertEquals(1, Occupation.maximum(sejours, j, j.plusDays(4)));
        assertEquals(0, Occupation.maximum(sejours, j.plusDays(4), j.plusDays(5)));
    }
}

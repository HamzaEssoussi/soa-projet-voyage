package com.soa.hotelv2.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Corps de la requête POST /api/v2/reservations :
 * { "chambreId": 2, "nombre": 1, "client": "Ali Ben Salah" }
 */
public record ReservationRequest(
        @NotNull(message = "chambreId est obligatoire") Long chambreId,
        @Min(value = 1, message = "Le nombre doit être >= 1") int nombre,
        @NotBlank(message = "Le client est obligatoire") String client) {
}

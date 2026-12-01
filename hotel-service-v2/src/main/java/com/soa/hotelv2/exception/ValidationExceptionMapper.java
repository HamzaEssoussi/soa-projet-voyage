package com.soa.hotelv2.exception;

import com.soa.hotelv2.exception.ApiExceptionMapper.ErreurApi;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.stream.Collectors;

/**
 * Nouveauté V2 : les erreurs de validation (400) utilisent AUSSI le format d'erreur commun
 * (en V1, Quarkus renvoyait son propre format pour les 400).
 * { "status": 400, "erreur": "Bad Request", "message": "Le type est obligatoire; ..." }
 */
@Provider
public class ValidationExceptionMapper implements ExceptionMapper<ConstraintViolationException> {

    @Override
    public Response toResponse(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .sorted()
                .collect(Collectors.joining("; "));
        return Response.status(400)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErreurApi(400, "Bad Request", message))
                .build();
    }
}

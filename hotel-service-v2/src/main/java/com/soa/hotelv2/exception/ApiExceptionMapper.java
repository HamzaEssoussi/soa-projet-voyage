package com.soa.hotelv2.exception;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Format d'erreur JSON commun à tous les services (identique à la V1) :
 * { "status": 404, "erreur": "Not Found", "message": "..." }
 */
@Provider
public class ApiExceptionMapper implements ExceptionMapper<WebApplicationException> {

    public record ErreurApi(int status, String erreur, String message) {}

    @Override
    public Response toResponse(WebApplicationException e) {
        int status = e.getResponse().getStatus();
        String raison = e.getResponse().getStatusInfo().getReasonPhrase();
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErreurApi(status, raison, e.getMessage()))
                .build();
    }
}

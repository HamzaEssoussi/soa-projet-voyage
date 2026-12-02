package com.soa.paiement.exception;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class ApiExceptionMapper implements ExceptionMapper<WebApplicationException> {

    public record ErreurApi(int status, String erreur, String message) {}

    @Override
    public Response toResponse(WebApplicationException e) {
        int status = e.getResponse().getStatus();
        String raison = e.getResponse().getStatusInfo().getReasonPhrase();
        return Response.fromResponse(e.getResponse())
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErreurApi(status, raison, e.getMessage()))
                .build();
    }
}

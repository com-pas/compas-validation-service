// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest.exception;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.lfenergy.compas.validation.rest.api.dto.ErrorResponse;

/**
 * Return ErrorResponse body for WebApplicationException which are wrapped Jackson failures while binding typed rules
 * (e.g. unsupported type, missing field, malformed JSON).
 */
@Provider
public class JsonBindingExceptionHandler implements ExceptionMapper<WebApplicationException> {

    @Override
    public Response toResponse(WebApplicationException e) {
        var jsonCause = findJsonCause(e);
        if (jsonCause == null || e.getResponse().getStatus() != Response.Status.BAD_REQUEST.getStatusCode()) {
            return e.getResponse();
        }

        var response = new ErrorResponse();
        response.setMessage("Invalid validation request");
        response.setDetails(jsonCause.getOriginalMessage());
        return Response.status(Response.Status.BAD_REQUEST).entity(response).build();
    }

    private static JsonProcessingException findJsonCause(Throwable e) {
        for (Throwable t = e.getCause(); t != null; t = t.getCause()) {
            if (t instanceof JsonProcessingException jsonException) {
                return jsonException;
            }
        }
        return null;
    }
}

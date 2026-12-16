// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest.exception;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.lfenergy.compas.validation.exception.CompasProcessingException;
import org.lfenergy.compas.validation.rest.api.dto.ErrorResponse;

@Provider
public class CompasProcessingExceptionHandler implements ExceptionMapper<CompasProcessingException> {

    @Override
    public Response toResponse(CompasProcessingException e) {
        var response = new ErrorResponse();
        response.setMessage(e.getMessage());
        return Response.status(Response.Status.INTERNAL_SERVER_ERROR).entity(response).build();
    }
}

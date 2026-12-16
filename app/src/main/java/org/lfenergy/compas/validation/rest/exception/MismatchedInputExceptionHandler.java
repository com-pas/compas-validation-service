// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest.exception;

import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.lfenergy.compas.validation.rest.api.dto.ErrorResponse;

/**
 * Return ErrorResponse body for MismatchedInputException thrown by Jackson when deserializing JSON bodies
 * with a wrong shape (e.g. missing required property, stringified array).
 */
@Provider
public class MismatchedInputExceptionHandler implements ExceptionMapper<MismatchedInputException> {

    @Override
    public Response toResponse(MismatchedInputException e) {
        var response = new ErrorResponse();
        response.setMessage("Invalid validation request");
        response.setDetails(e.getOriginalMessage());
        return Response.status(Response.Status.BAD_REQUEST).entity(response).build();
    }
}

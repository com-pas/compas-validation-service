// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest.exception;

import io.quarkus.hibernate.validator.runtime.jaxrs.ResteasyReactiveViolationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.lfenergy.compas.validation.rest.api.dto.ErrorResponse;

import java.util.stream.Collectors;

/**
 * Returns Bean Validation failures of request parameters as ErrorResponse instead of Quarkus' ViolationReport.
 */
@Provider
public class ConstraintViolationExceptionHandler implements ExceptionMapper<ResteasyReactiveViolationException> {

    @Override
    public Response toResponse(ResteasyReactiveViolationException e) {
        var response = new ErrorResponse();
        response.setMessage("Invalid validation request");
        response.setDetails(e.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .sorted()
                .collect(Collectors.joining("; ")));
        return Response.status(Response.Status.BAD_REQUEST).entity(response).build();
    }
}

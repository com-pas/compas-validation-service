// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest.exception;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.lfenergy.compas.validation.exception.CompasRuleSyntaxException;
import org.lfenergy.compas.validation.rest.api.dto.ErrorResponse;
import org.lfenergy.compas.validation.rest.mapper.ValidationMapper;

@Provider
public class CompasRuleSyntaxExceptionHandler implements ExceptionMapper<CompasRuleSyntaxException> {

    @Override
    public Response toResponse(CompasRuleSyntaxException e) {
        var response = new ErrorResponse();
        response.setMessage(e.getMessage());
        response.setRuleErrors(ValidationMapper.toRuleErrors(e.getErrors()));
        return Response.status(Response.Status.BAD_REQUEST).entity(response).build();
    }
}

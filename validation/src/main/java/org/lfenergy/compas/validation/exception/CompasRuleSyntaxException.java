// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.exception;

import org.lfenergy.compas.validation.xpath.RuleSyntaxError;

import java.util.List;

public class CompasRuleSyntaxException extends RuntimeException {

    private final transient List<RuleSyntaxError> errors;

    public CompasRuleSyntaxException(List<RuleSyntaxError> errors) {
        super("Invalid validation rules");
        this.errors = List.copyOf(errors);
    }

    public List<RuleSyntaxError> getErrors() {
        return errors;
    }
}

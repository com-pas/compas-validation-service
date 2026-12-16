// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.xpath;

import java.util.List;

public final class RuleCompilation {

    private final List<CompiledXPathRule> compiledRules;
    private final List<RuleSyntaxError> errors;

    public RuleCompilation(List<CompiledXPathRule> compiledRules, List<RuleSyntaxError> errors) {
        this.compiledRules = compiledRules;
        this.errors = errors;
    }

    public boolean isValid() {
        return errors.isEmpty();
    }

    public List<CompiledXPathRule> getCompiledRules() {
        return compiledRules;
    }

    public List<RuleSyntaxError> getErrors() {
        return errors;
    }
}

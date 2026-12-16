// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.xpath;

public class RuleSyntaxError {

    private final int ruleIndex;
    private final Field field;
    private final String message;

    public RuleSyntaxError(int ruleIndex, Field field, String message) {
        this.ruleIndex = ruleIndex;
        this.field = field;
        this.message = message;
    }

    public int getRuleIndex() {
        return ruleIndex;
    }

    public Field getField() {
        return field;
    }

    public String getMessage() {
        return message;
    }

    public enum Field {
        CONTEXT,
        ASSERT
    }
}

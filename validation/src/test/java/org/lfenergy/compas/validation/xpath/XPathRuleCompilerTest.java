// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.xpath;

import net.sf.saxon.s9api.Processor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class XPathRuleCompilerTest {

    private final XPathRuleCompiler compiler = new XPathRuleCompiler(new Processor(false));

    @Test
    void shouldCompileAllValidRules() {
        var compilation = compiler.compileAll(List.of(
                new XPathRule("/", "count(//*[local-name()=\"Substation\"]) = 2"),
                new XPathRule("/SCL/Substation", "@name != ''")
        ));

        assertTrue(compilation.isValid());
        assertTrue(compilation.getErrors().isEmpty());
        assertEquals(2, compilation.getCompiledRules().size());
    }

    @Test
    void shouldReportInvalidAssertWithRuleIndexAndField() {
        var compilation = compiler.compileAll(List.of(
                new XPathRule("/", "true()"),
                new XPathRule("/", "count(//Substation) =")
        ));

        assertFalse(compilation.isValid());
        assertTrue(compilation.getCompiledRules().isEmpty());
        assertEquals(1, compilation.getErrors().size());

        var error = compilation.getErrors().getFirst();
        assertEquals(1, error.getRuleIndex());
        assertEquals(RuleSyntaxError.Field.ASSERT, error.getField());
        assertFalse(error.getMessage().isBlank());
    }

    @Test
    void shouldReportErrorsInBothFieldsOfOneRuleAndAcrossRules() {
        var compilation = compiler.compileAll(List.of(
                new XPathRule("//[", "count(//Substation) ="),
                new XPathRule("/", "true()"),
                new XPathRule("/", "not(")
        ));

        var errors = compilation.getErrors();
        assertEquals(List.of(0, 0, 2), errors.stream().map(RuleSyntaxError::getRuleIndex).toList());
        assertEquals(List.of(
                RuleSyntaxError.Field.CONTEXT,
                RuleSyntaxError.Field.ASSERT,
                RuleSyntaxError.Field.ASSERT
        ), errors.stream().map(RuleSyntaxError::getField).toList());
    }
}

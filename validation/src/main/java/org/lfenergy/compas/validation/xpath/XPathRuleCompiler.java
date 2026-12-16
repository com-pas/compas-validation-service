// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.xpath;

import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.UnprefixedElementMatchingPolicy;
import net.sf.saxon.s9api.XPathCompiler;
import net.sf.saxon.s9api.XPathExecutable;

import java.util.ArrayList;
import java.util.List;

public class XPathRuleCompiler {

    private final XPathCompiler compiler;

    public XPathRuleCompiler(Processor processor) {
        this.compiler = processor.newXPathCompiler();
        this.compiler.setUnprefixedElementMatchingPolicy(UnprefixedElementMatchingPolicy.ANY_NAMESPACE);
    }

    public CompiledXPathRule compileRule(XPathRule rule) throws SaxonApiException {
        XPathExecutable contextExec = compiler.compile(rule.getContext());
        XPathExecutable assertionExec = compiler.compile(rule.getAssertion());
        return new CompiledXPathRule(rule, contextExec, assertionExec);
    }

    /**
     * Compiles context and assertion of every rule separately and collects all syntax errors.
     * Compiled rules are only returned when no rule has a syntax error.
     */
    public RuleCompilation compileAll(List<XPathRule> rules) {
        var compiledRules = new ArrayList<CompiledXPathRule>();
        var errors = new ArrayList<RuleSyntaxError>();
        for (int i = 0; i < rules.size(); i++) {
            var rule = rules.get(i);
            var contextExec = compile(rule.getContext(), i, RuleSyntaxError.Field.CONTEXT, errors);
            var assertionExec = compile(rule.getAssertion(), i, RuleSyntaxError.Field.ASSERT, errors);
            if (contextExec != null && assertionExec != null) {
                compiledRules.add(new CompiledXPathRule(rule, contextExec, assertionExec));
            }
        }
        return new RuleCompilation(errors.isEmpty() ? compiledRules : List.of(), errors);
    }

    private XPathExecutable compile(String expression, int ruleIndex, RuleSyntaxError.Field field,
                                    List<RuleSyntaxError> errors) {
        try {
            return compiler.compile(expression);
        } catch (SaxonApiException e) {
            errors.add(new RuleSyntaxError(ruleIndex, field, e.getMessage()));
            return null;
        }
    }
}

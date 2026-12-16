// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.InternalServerErrorException;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XPathSelector;
import net.sf.saxon.s9api.XdmItem;
import net.sf.saxon.s9api.XdmNode;
import net.sf.saxon.s9api.XdmValue;
import org.lfenergy.compas.validation.exception.CompasInvalidInputException;
import org.lfenergy.compas.validation.exception.CompasRuleSyntaxException;
import org.lfenergy.compas.validation.model.TypedValidationInput;
import org.lfenergy.compas.validation.model.ValidationError;
import org.lfenergy.compas.validation.model.ValidationInput;
import org.lfenergy.compas.validation.model.ValidationResult;
import org.lfenergy.compas.validation.xpath.CompiledXPathRule;
import org.lfenergy.compas.validation.xpath.RuleSyntaxError;
import org.lfenergy.compas.validation.xpath.XPathRule;
import org.lfenergy.compas.validation.xpath.XPathRuleCompiler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.xml.transform.stream.StreamSource;
import java.io.StringReader;
import java.util.List;

@ApplicationScoped
public class XPathValidationService {

    private static final Logger LOG = LoggerFactory.getLogger(XPathValidationService.class);

    public ValidationResult validate(ValidationInput input) {
        LOG.info("Starting XPath validation");

        if (input == null
                || input.getSclContent().isBlank()
                || input.getRulesContent() == null
                || input.getRulesContent().isBlank()) {
            throw new CompasInvalidInputException("No XPATH rules or SCL content provided for validation");
        }

        var result = new ValidationResult();
        var processor = new Processor(false);
        var builder = processor.newDocumentBuilder();
        builder.setLineNumbering(true);

        var ruleCompiler = new XPathRuleCompiler(processor);

        try {
            var sclContent = input.getSclContent().trim();
            var document = builder.build(new StreamSource(new StringReader(sclContent)));

            LOG.debug("Parsing XPATH rules: {}", input.getRulesContent());
            var xpathRules = new ObjectMapper().readValue(input.getRulesContent().trim(), XPathRule[].class);

            for (XPathRule xPathRule : xpathRules) {
                CompiledXPathRule compiledRule = ruleCompiler.compileRule(xPathRule);
                if (!evaluateRule(document, compiledRule, result)) {
                    return result;
                }
            }
        } catch (SaxonApiException | JsonProcessingException e) {
            throw new InternalServerErrorException(e.getMessage());
        }
        return result;
    }

    public ValidationResult validate(TypedValidationInput input) {
        LOG.info("Starting typed XPath validation of {} file with {} rules",
                input.getFileType(), input.getRules().size());

        var result = new ValidationResult();
        var processor = new Processor(false);
        var builder = processor.newDocumentBuilder();
        builder.setLineNumbering(true);

        // compile all rules first to catch syntax errors before evaluating the SCL resource
        var compilation = new XPathRuleCompiler(processor).compileAll(input.getRules());
        if (!compilation.isValid()) {
            throw new CompasRuleSyntaxException(compilation.getErrors());
        }

        XdmNode document;
        try {
            document = builder.build(new StreamSource(new StringReader(input.getSclContent().trim())));
        } catch (SaxonApiException e) {
            throw new CompasInvalidInputException("Malformed SCL resource: " + e.getMessage());
        }

        try {
            for (CompiledXPathRule compiledRule : compilation.getCompiledRules()) {
                evaluateRule(document, compiledRule, result);
            }
        } catch (SaxonApiException e) {
            // unexpected evaluation errors (e.g. invalid type casts)
            throw new CompasInvalidInputException("Rule evaluation failed: " + e.getMessage());
        }
        return result;
    }

    public List<RuleSyntaxError> validateRules(List<XPathRule> rules) {
        LOG.info("Starting XPath rules validation of {} rules", rules.size());
        return new XPathRuleCompiler(new Processor(false))
                .compileAll(rules)
                .getErrors();
    }

    private boolean evaluateRule(XdmNode document,
                                 CompiledXPathRule compiledRule,
                                 ValidationResult result) throws SaxonApiException {
        // Evaluate the context to find the relevant nodes
        XPathSelector contextSelector = compiledRule.getContextExecutable().load();
        contextSelector.setContextItem(document);
        XdmValue contextNodes = contextSelector.evaluate();

        if (contextNodes.isEmptySequence()) {
            result.addError(new ValidationError(
                    "xpath rule",
                    "No context nodes found for: " + compiledRule.getRule().getContext(),
                    compiledRule.getRule().toString(),
                    "ERROR",
                    null
            ));
            return false;
        }

        for (XdmItem item : contextNodes) {
            if (item instanceof XdmNode node) {
                // Evaluate assertion for each relevant node
                evaluateAssertionOnContextNodes(node, compiledRule, result);
            }
        }
        return true;
    }

    private void evaluateAssertionOnContextNodes(XdmNode contextNode,
                                                 CompiledXPathRule compiledRule,
                                                 ValidationResult result) throws SaxonApiException {

        XPathSelector assertionSelector = compiledRule.getAssertionExecutable().load();
        assertionSelector.setContextItem(contextNode);
        boolean passed = assertionSelector.effectiveBooleanValue();

        if (!passed) {
            LOG.debug("XPath rule violated: {}", compiledRule.getRule());
            result.addError(new ValidationError(
                    "xpath rule",
                    "XPath rule violated: " + compiledRule.getRule(),
                    compiledRule.getRule().toString(),
                    "ERROR",
                    contextNode.getLineNumber()
            ));
        }
    }
}

// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.service;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.lfenergy.compas.validation.exception.CompasInvalidInputException;
import org.lfenergy.compas.validation.exception.CompasRuleSyntaxException;
import org.lfenergy.compas.validation.model.SclFileType;
import org.lfenergy.compas.validation.model.TypedValidationInput;
import org.lfenergy.compas.validation.model.ValidationInput;
import org.lfenergy.compas.validation.xpath.RuleSyntaxError;
import org.lfenergy.compas.validation.xpath.XPathRule;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
public class XPathValidationServiceTest {

    private static final String XPATH_RULES = """
        [
            {"context": "/*[local-name()='SCL']", "assertion": "count(*[local-name()='Substation']) = 2"},
            {"context": "/*[local-name()='SCL']", "assertion": "*[local-name()='Substation' and @name='Substation Eins']"}
        ]
    """;

    private static final List<XPathRule> TYPED_XPATH_RULES = List.of(
            new XPathRule("/*[local-name()='SCL']", "count(*[local-name()='Substation']) = 2"),
            new XPathRule("/*[local-name()='SCL']", "*[local-name()='Substation' and @name='Substation Eins']")
    );

    private static final String SCD_WITH_2_SUBSTATIONS = """
        <?xml version="1.0" encoding="UTF-8"?>
        <SCL xmlns="http://www.iec.ch/61850/2003/SCL" version="2007" revision="B" release="4" xmlns:compas="https://www.lfenergy.org/compas/extension/v1">
            <Private type="compas_scl">
                <compas:Labels/>
            </Private>
            <Header id="project"/>
            <Substation name="Substation Eins1" desc=""/>
            <Substation name="Substation Eins" desc=""/>
        </SCL>
    """;

    private static final String SCD_WITH_1_SUBSTATION = """
        <?xml version="1.0" encoding="UTF-8"?>
        <SCL xmlns="http://www.iec.ch/61850/2003/SCL" version="2007" revision="B" release="4" xmlns:compas="https://www.lfenergy.org/compas/extension/v1">
            <Private type="compas_scl">
                <compas:Labels/>
            </Private>
            <Header id="project"/>
            <Substation name="Substation Eins1" desc=""/>
        </SCL>
    """;

    @Inject
    XPathValidationService xPathValidationService;

    @Test
    void shouldReturnValidResultForXPathValidation() {
        var input = new ValidationInput(SCD_WITH_2_SUBSTATIONS.trim(), XPATH_RULES.trim());
        var result = xPathValidationService.validate(input);

        assertNotNull(result);
        assertTrue(result.isValid());
        assertTrue(result.getErrors().isEmpty());
    }

    @Test
    void shouldReturnInvalidResultForXPathValidation() {
        var input = new ValidationInput(SCD_WITH_1_SUBSTATION.trim(), XPATH_RULES.trim());
        var result = xPathValidationService.validate(input);

        assertNotNull(result);
        assertFalse(result.isValid());
        assertFalse(result.getErrors().isEmpty());
        assertEquals("ERROR", result.getErrors().getFirst().getSeverity());
    }

//    @Test
//    void shouldReportLineNumbersForNodeSelectingRules() {
//        var rules = """
//        [
//            {"context": "//", "assertion": "not(Substation[@name=''])"}
//        ]
//        """;
//        var scl = """
//            <?xml version="1.0" encoding="UTF-8"?>
//            <SCL xmlns="http://www.iec.ch/61850/2003/SCL">
//                <Substation name="Valid"/>
//                <Substation name=""/>
//            </SCL>
//        """;
//        var result = orchestrator.validate(input);
//
//        assertFalse(result.isValid());
//        assertEquals(1, result.getErrors().size());
//        assertNotNull(result.getErrors().getFirst().getLineNumber());
//        assertEquals(4, result.getErrors().getFirst().getLineNumber());
//    }

    @Test
    void shouldReturnValidResultForTypedXPathValidation() {
        var input = new TypedValidationInput(SCD_WITH_2_SUBSTATIONS, TYPED_XPATH_RULES, SclFileType.SCD);
        var result = xPathValidationService.validate(input);

        assertNotNull(result);
        assertTrue(result.isValid());
        assertTrue(result.getErrors().isEmpty());
    }

    @Test
    void shouldReturnInvalidResultWithLineNumberForTypedXPathValidation() {
        var input = new TypedValidationInput(SCD_WITH_1_SUBSTATION, TYPED_XPATH_RULES, SclFileType.SCD);
        var result = xPathValidationService.validate(input);

        assertNotNull(result);
        assertFalse(result.isValid());
        assertEquals(2, result.getErrors().size());
        assertEquals("ERROR", result.getErrors().getFirst().getSeverity());
        assertNotNull(result.getErrors().getFirst().getLineNumber());
    }

    @Test
    void shouldReportRuleSyntaxErrorsBeforeParsingTheSclResource() {
        var input = new TypedValidationInput("<SCL", List.of(
                new XPathRule("//[", "true()"),
                new XPathRule("/", "count(//Substation) =")
        ), SclFileType.SCD);

        var exception = assertThrows(CompasRuleSyntaxException.class, () -> xPathValidationService.validate(input));
        assertEquals(2, exception.getErrors().size());
    }

    @Test
    void shouldRejectMalformedSclResource() {
        var input = new TypedValidationInput("<SCL", TYPED_XPATH_RULES, SclFileType.SCD);

        var exception = assertThrows(CompasInvalidInputException.class, () -> xPathValidationService.validate(input));
        assertTrue(exception.getMessage().startsWith("Malformed SCL resource"));
    }

    @Test
    void shouldRejectRuleFailingAtRuntime() {
        var input = new TypedValidationInput(SCD_WITH_1_SUBSTATION, List.of(
                new XPathRule("//*[local-name()='Substation']", "xs:integer(@name) > 0")
        ), SclFileType.SCD);

        var exception = assertThrows(CompasInvalidInputException.class, () -> xPathValidationService.validate(input));
        assertTrue(exception.getMessage().startsWith("Rule evaluation failed"));
    }

    @Test
    void shouldContinueEvaluatingWhenNoContextNodesAreFound() {
        var input = new TypedValidationInput(SCD_WITH_1_SUBSTATION, List.of(
                new XPathRule("//*[local-name()='Bay']", "true()"),
                new XPathRule("/", "false()")
        ), SclFileType.SCD);
        var result = xPathValidationService.validate(input);

        assertEquals(2, result.getErrors().size());
        assertTrue(result.getErrors().get(0).getMessage().startsWith("No context nodes found"));
        assertTrue(result.getErrors().get(1).getMessage().startsWith("XPath rule violated"));
    }

    @Test
    void shouldReturnNoErrorsForRulesValidation() {
        assertTrue(xPathValidationService.validateRules(TYPED_XPATH_RULES).isEmpty());
    }

    @Test
    void shouldReturnAllErrorsForRulesValidation() {
        var errors = xPathValidationService.validateRules(List.of(
                new XPathRule("//[", "count(//Substation) ="),
                new XPathRule("/", "true()"),
                new XPathRule("/", "@name = ")
        ));

        assertEquals(3, errors.size());
        assertEquals(0, errors.get(0).getRuleIndex());
        assertEquals(RuleSyntaxError.Field.CONTEXT, errors.get(0).getField());
        assertEquals(0, errors.get(1).getRuleIndex());
        assertEquals(RuleSyntaxError.Field.ASSERT, errors.get(1).getField());
        assertEquals(2, errors.get(2).getRuleIndex());
        assertEquals(RuleSyntaxError.Field.ASSERT, errors.get(2).getField());
        errors.forEach(error -> assertFalse(error.getMessage().isBlank()));
    }

    @Test
    void rulesValidationAndTypedXPathValidationAgreeOnWhetherRulesCompile() {
        var ruleLists = List.of(
                TYPED_XPATH_RULES,
                List.of(new XPathRule("//*[local-name()='Bay']", "xs:integer(@name) > 0")),
                List.of(new XPathRule("/", "count(//*[local-name()=\"Substation\"]) =")),
                List.of(new XPathRule("//[", "true()")),
                List.of(new XPathRule("/SCL/Substation", "@name != ''"))
        );

        for (var rules : ruleLists) {
            var rulesValid = xPathValidationService.validateRules(rules).isEmpty();
            var input = new TypedValidationInput(SCD_WITH_2_SUBSTATIONS, rules, SclFileType.SCD);
            boolean typedCompiles;

            try {
                xPathValidationService.validate(input);
                typedCompiles = true;
            } catch (CompasRuleSyntaxException e) {
                typedCompiles = false;
            }

            assertEquals(typedCompiles, rulesValid, "Disagreement for rules " + rules);
        }
    }
}

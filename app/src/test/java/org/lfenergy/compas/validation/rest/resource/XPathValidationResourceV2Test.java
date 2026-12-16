// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest.resource;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.ArrayList;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.lfenergy.compas.validation.utils.FileTestUtils.stringifyFile;

@QuarkusTest
@TestSecurity(user = "test-user", roles = {"SCL_VALIDATION"})
class XPathValidationResourceV2Test {

    private static final String PATH = "/api/scl-resources/validation";
    private static final String SCL = "<SCL><Substation name=\"A\"/><Substation name=\"B\"/></SCL>";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static RequestSpecification requestWithoutExtension(String scl, String... rules) {
        var spec = given().multiPart("sclFile", "test.scd", scl.getBytes(), "application/xml");
        if (rules.length > 0) {
            spec.multiPart("rules", "[" + String.join(",", rules) + "]", "application/json");
        }
        return spec;
    }

    private static RequestSpecification request(String scl, String extension, String... rules) {
        return requestWithoutExtension(scl, rules).multiPart("sclFileExtension", extension);
    }

    private static String rule(String context, String assertion) throws IOException {
        ObjectNode typedRule = MAPPER.createObjectNode();
        typedRule.put("type", "XPATH");
        typedRule.put("context", context);
        typedRule.put("assert", assertion);
        return MAPPER.writeValueAsString(typedRule);
    }

    private static String[] rulesFromFile(String path) throws IOException {
        var rules = new ArrayList<String>();
        for (var rule : MAPPER.readTree(stringifyFile(path))) {
            rules.add(rule(rule.get("context").asText(), rule.get("assertion").asText()));
        }
        return rules.toArray(String[]::new);
    }

    @Test
    @TestSecurity
    void shouldRejectUnauthenticatedRequest() throws IOException {
        request(SCL, "SCD", rule("/", "true()"))
        .when()
            .post(PATH)
        .then()
            .statusCode(401);
    }

    @Test
    void shouldReturnValidResultForPassingRules() throws IOException {
        request(SCL, "SCD",
                rule("/", "count(//*[local-name()=\"Substation\"]) = 2"),
                rule("/SCL/Substation", "@name != ''"))
        .when()
            .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(true))
            .body("errors", empty());
    }

    @Test
    void shouldReturnInvalidResultWithLineNumberForFailingRule() throws IOException {
        request(stringifyFile("/scl/test_substation.scd"), "SCD",
                rulesFromFile("/xpath/not_contains_rule.json"))
        .when()
            .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(false))
            .body("errors", hasSize(1))
            .body("errors[0].severity", equalTo("ERROR"))
            .body("errors[0].lineNumber", equalTo(7));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/scl/small.scd",
            "/scl/small.icd",
            "/scl/small.ssd",
            "/scl/medium.scd",
            "/scl/large.scd",
            "/scl/xlarge.scd",
    })
    void shouldReturnValidResultForVariousFiles(String filePath) throws IOException {
        request(stringifyFile(filePath), "SCD",
                rulesFromFile("/xpath/25_rules.json"))
        .when()
            .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(true))
            .body("errors", empty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/scl/small.scd",
            "/scl/medium.scd",
            "/scl/large.scd",
            "/scl/xlarge.scd",
    })
    void shouldReturnAtLeast3ViolationsForSCDFiles(String filePath) throws IOException {
        request(stringifyFile(filePath), "SCD",
                rulesFromFile("/xpath/25_rules_with_some_violated.json"))
        .when()
            .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(false))
            .body("errors", hasSize(greaterThanOrEqualTo(3)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ICD", "SCD", "SSD", "CID", "IID", "SED"})
    void shouldAcceptEverySclFileExtension(String extension) throws IOException {
        request(SCL, extension,
                rule("/", "count(//*[local-name()=\"Substation\"]) = 2"))
        .when()
            .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(true))
            .body("errors", empty());
    }

    @Test
    void shouldDefaultSclFileExtensionWhenOmitted() throws IOException {
        requestWithoutExtension(SCL,
                rule("/", "count(//*[local-name()=\"Substation\"]) = 2"))
        .when()
            .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(true));
    }

    @Test
    void shouldRejectUnknownSclFileExtension() throws IOException {
        request(SCL, "XML",
                rule("/", "count(//*[local-name()=\"Substation\"]) = 2"))
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", equalTo("Invalid validation type or file extension."));
    }

    @Test
    void shouldRejectMissingSclFile() throws IOException {
        given()
            .multiPart("rules", "[" + rule("/", "count(//*[local-name()=\"Substation\"]) = 2") + "]", "application/json")
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", equalTo("SCL file is required for validation."));
    }

    @Test
    void shouldRejectMissingRules() {
        request(SCL, "SCD")
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", equalTo("rules must contain at least one rule"));
    }

    @Test
    void shouldRejectEmptyRules() {
        request(SCL, "SCD")
            .multiPart("rules", "[]", "application/json")
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", equalTo("rules must contain at least one rule"));
    }

    @Test
    void shouldRejectNullRule() {
        request(SCL, "SCD", "null")
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", equalTo("rules[0] must not be null"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{ \"type\": \"XPATH\", \"context\": \"\", \"assert\": \"true()\" }",
            "{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": \"\" }",
            "{ \"type\": \"XPATH\", \"context\": \"   \", \"assert\": \"true()\" }",
            "{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": \" \\t \" }",
            "{ \"type\": \"XPATH\", \"context\": null, \"assert\": \"true()\" }",
            "{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": null }",
    })
    void shouldRejectBlankExpressions(String blankRule) {
        request(SCL, "SCD",
                blankRule)
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", containsString("must not be blank"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[{ \"type\": \"OCL\", \"context\": \"/\", \"assert\": \"true()\" }]",
            "[{ \"context\": \"/\", \"assert\": \"true()\" }]",
            "[{ \"type\": \"XPATH\", \"context\": \"/\" }]",
            "[{ not json",
            "{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": \"true()\" }",
            "\"[{\\\"type\\\":\\\"XPATH\\\",\\\"context\\\":\\\"/\\\",\\\"assert\\\":\\\"true()\\\"}]\"",
    })
    void shouldRejectStructurallyInvalidRules(String invalidRulesPart) {
        request(SCL, "SCD")
            .multiPart("rules", invalidRulesPart, "application/json")
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", equalTo("Invalid validation request"))
            .body("details", not(blankOrNullString()));
    }

    @Test
    void shouldReturnAllRuleErrors() throws IOException {
        request(SCL, "SCD",
                rule("//[", "count(//Substation) ="),
                rule("/", "count(//*[local-name()=\"Substation\"]) = 2"),
                rule("/", "not("))
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", equalTo("Invalid validation rules"))
            .body("ruleErrors.ruleIndex", contains(0, 0, 2))
            .body("ruleErrors.field", contains("context", "assert", "assert"))
            .body("ruleErrors.code", everyItem(equalTo("INVALID_XPATH")))
            .body("ruleErrors.message", everyItem(not(blankOrNullString())));
    }

    @Test
    void shouldRejectMalformedSclResource() throws IOException {
        request("<SCL", "SCD",
                rule("/", "count(//*[local-name()=\"Substation\"]) = 2"))
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", containsString("Malformed SCL resource"));
    }

    @Test
    void shouldRejectRuleFailingAtRuntime() throws IOException {
        request(SCL, "SCD",
                rule("/SCL/Substation", "xs:integer(@name) > 0"))
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", containsString("Rule evaluation failed"));
    }
}

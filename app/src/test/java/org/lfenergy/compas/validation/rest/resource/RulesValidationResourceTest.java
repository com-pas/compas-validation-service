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

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
@TestSecurity(user = "test-user", roles = {"SCL_VALIDATION"})
class RulesValidationResourceTest {

    private static final String PATH = "/api/validation-rules/validation";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static RequestSpecification request(String... rules) {
        return given()
            .contentType("application/json")
            .body("{ \"rules\": [" + String.join(",", rules) + "] }");
    }

    private static String rule(String context, String assertion) throws IOException {
        ObjectNode typedRule = MAPPER.createObjectNode();
        typedRule.put("type", "XPATH");
        typedRule.put("context", context);
        typedRule.put("assert", assertion);
        return MAPPER.writeValueAsString(typedRule);
    }

    @Test
    @TestSecurity
    void shouldRejectUnauthenticatedRequest() throws IOException {
        request(rule("/", "true()"))
        .when()
            .post(PATH)
        .then()
            .statusCode(401);
    }

    @Test
    void shouldReturnValidResultForCompilableRules() throws IOException {
        request(rule("/", "count(//*[local-name()=\"Substation\"]) = 2"),
                rule("/SCL/Substation", "@name != ''"))
        .when()
            .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(true))
            .body("errors", empty());
    }

    @Test
    void shouldReturnInvalidResultForInvalidAssertion() throws IOException {
        request(rule("/", "count(//*[local-name()=\"Substation\"]) ="))
        .when()
                .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(false))
            .body("errors", hasSize(1))
            .body("errors[0].ruleIndex", equalTo(0))
            .body("errors[0].field", equalTo("assert"))
            .body("errors[0].code", equalTo("INVALID_XPATH"))
            .body("errors[0].message", not(blankOrNullString()));
    }

    @Test
    void shouldReturnInvalidResultForInvalidContext() throws IOException {
        request(rule("//[", "true()"))
        .when()
            .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(false))
            .body("errors", hasSize(1))
            .body("errors[0].ruleIndex", equalTo(0))
            .body("errors[0].field", equalTo("context"))
            .body("errors[0].code", equalTo("INVALID_XPATH"));
    }

    @Test
    void shouldReturnAllRuleErrors() throws IOException {
        request(rule("//[", "count(//Substation) ="),
                rule("/", "count(//*[local-name()=\"Substation\"]) = 2"),
                rule("/", "not("))
        .when()
            .post(PATH)
        .then()
            .statusCode(200)
            .body("valid", equalTo(false))
            .body("errors.ruleIndex", contains(0, 0, 2))
            .body("errors.field", contains("context", "assert", "assert"))
            .body("errors.code", everyItem(equalTo("INVALID_XPATH")))
            .body("errors.message", everyItem(not(blankOrNullString())));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{ \"rules\": [] }",
            "{ \"rules\": null }",
            "{}",
            "null",
            "",
    })
    void shouldRejectMissingOrEmptyRules(String body) {
        given()
            .contentType("application/json")
            .body(body)
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", not(blankOrNullString()))
            .body("details", not(blankOrNullString()))
            .body("ruleErrors", empty());
    }

    @Test
    void shouldRejectNullRule() {
        given()
            .contentType("application/json")
            .body("{ \"rules\": [null] }")
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", equalTo("rules[0] must not be null"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{ \"type\": \"XPATH\", \"context\": \"   \", \"assert\": \"true()\" }",
            "{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": \" \\t \" }",
    })
    void shouldRejectBlankExpressions(String blankRule) {
        request(blankRule)
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", containsString("must not be blank"))
            .body("ruleErrors", empty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{ \"context\": \"/\", \"assert\": \"true()\" }",
            "{ \"type\": \"XPATH\", \"assert\": \"true()\" }",
            "{ \"type\": \"XPATH\", \"context\": \"/\" }",
            "{ \"type\": null, \"context\": \"/\", \"assert\": \"true()\" }",
            "{ \"type\": \"XPATH\", \"context\": null, \"assert\": \"true()\" }",
            "{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": null }",
            "{ \"type\": \"XPATH\", \"context\": \"\", \"assert\": \"true()\" }",
            "{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": \"\" }",
            "{ \"type\": \"OCL\", \"context\": \"/\", \"assert\": \"true()\" }",
            "{ \"type\": \"xpath\", \"context\": \"/\", \"assert\": \"true()\" }",
    })
    void shouldRejectInvalidRule(String invalidRule) {
        request(invalidRule)
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", not(blankOrNullString()))
            .body("details", not(blankOrNullString()))
            .body("ruleErrors", empty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{ not json",
            "{ \"rules\": \"[{\\\"type\\\":\\\"XPATH\\\",\\\"context\\\":\\\"/\\\",\\\"assert\\\":\\\"true()\\\"}]\" }",
            "[{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": \"true()\" }]",
    })
    void shouldRejectStructurallyInvalidJson(String body) {
        given()
            .contentType("application/json")
            .body(body)
        .when()
            .post(PATH)
        .then()
            .statusCode(400)
            .body("message", equalTo("Invalid validation request"))
            .body("details", not(blankOrNullString()))
            .body("ruleErrors", empty());
    }
}

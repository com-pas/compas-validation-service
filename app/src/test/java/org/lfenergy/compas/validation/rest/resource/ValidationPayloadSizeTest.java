// SPDX-FileCopyrightText: 2026 BearingPoint GmbH
//
// SPDX-License-Identifier: Apache-2.0

package org.lfenergy.compas.validation.rest.resource;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.security.TestSecurity;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;

@QuarkusTest
@TestProfile(ValidationPayloadSizeTest.SmallBodyLimitProfile.class)
@TestSecurity(user = "test-user", roles = {"SCL_VALIDATION"})
class ValidationPayloadSizeTest {

    public static class SmallBodyLimitProfile implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.http.limits.max-body-size", "1K");
        }
    }

    @Test
    void shouldRejectResourcesValidationPayloadExceedingConfiguredLimit() {
        var largeScl = "<SCL>" + "<Substation name=\"A\"/>".repeat(200) + "</SCL>";

        given()
            .multiPart("sclFile", "test.scd", largeScl.getBytes(), "application/xml")
            .multiPart("rules", "[{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": \"true()\" }]", "application/json")
        .when()
            .post("/api/scl-resources/validation")
        .then()
            .statusCode(413);
    }

    @Test
    void shouldRejectRulesValidationPayloadExceedingConfiguredLimit() {
        var largeAssert = "true()" + " and true()".repeat(200);

        given()
            .contentType("application/json")
            .body("{ \"rules\": [{ \"type\": \"XPATH\", \"context\": \"/\", \"assert\": \"" + largeAssert + "\" }] }")
        .when()
            .post("/api/validation-rules/validation")
        .then()
            .statusCode(413);
    }
}

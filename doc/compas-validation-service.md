<!--
SPDX-FileCopyrightText: 2026 BearingPoint GmbH

SPDX-License-Identifier: Apache-2.0
-->

# CoMPAS Validation Service

## Introduction

The CoMPAS Validation Service is a REST interface that validates SCL XML files against rules and checks the syntax of
rules without an SCL file. Rules declare their type; currently only `XPATH` is supported. Other rule languages (for
example OCL) can be added later without new endpoints.

## Components

The service consists of three Maven modules:

- `api`: the OpenAPI specification (`api/src/main/openapi/validation-api.yaml`, version 2.0.0). The JAX-RS interface
  `ValidationApi` and the DTOs are generated from it during the build. Generated sources must not be edited by hand.
- `validation`: the plain Java validation logic, without a REST layer.
    - `XPathRuleCompiler` compiles the `context` and `assert` of a rule with Saxon.
    - `XPathValidationService` parses the SCL file and evaluates the compiled rules against it.
- `app`: the Quarkus application. `CompasValidationResource` implements `ValidationApi`, `ValidationMapper` converts
  between DTOs and the `validation` model, and the exception handlers in `rest/exception` turn exceptions into
  `ErrorResponse` bodies.

## REST interface

| Method | Path                             | Operation                 | Request body          |
| ------ | -------------------------------- | ------------------------- | --------------------- |
| POST   | /api/scl-resources/validation    | `validateSclResource`     | `multipart/form-data` |
| POST   | /api/validation-rules/validation | `validateValidationRules` | `application/json`    |

All endpoints require the role `SCL_VALIDATION` (see [README](../README.md#security)). The OpenAPI document is available
on `/q/openapi` when the application is running.

### Typed rules

Both endpoints use typed rules. Every rule needs all three fields:

```json
{
  "type": "XPATH",
  "context": "/SCL/Substation",
  "assert": "@name != ''"
}
```

- `type`: the rule language. Only `XPATH` is accepted (case-sensitive).
- `context`: XPath expression that selects the nodes the rule applies to.
- `assert`: XPath expression that must be true for every context node. This is an XPath expression, not a regular
  expression.

### SCL resource validation

`POST /api/scl-resources/validation` expects these multipart parts:

| Part             | Required | Content type                    | Description                                                    |
| ---------------- | -------- | ------------------------------- | -------------------------------------------------------------- |
| sclFile          | yes      | `application/xml` or `text/xml` | The SCL file to validate.                                      |
| sclFileExtension | no       | text                            | `ICD`, `SCD`, `SSD`, `CID`, `IID` or `SED`. Defaults to `SCD`. |
| rules            | yes      | `application/json`              | Nonempty JSON array of typed rules.                            |

Processing order:

1. The request is checked (file present, rules list not empty, all fields set, only known types).
2. All rules are compiled. If any `context` or `assert` does not compile, the request is rejected with `400` and all
   syntax errors in `ruleErrors`. No rule is evaluated against the document.
3. The SCL file is parsed. Malformed XML is rejected with `400`.
4. The rules are evaluated in order. Every context node that fails the `assert` adds an error with the line number of
   that node. If the `context` of a rule matches no nodes, an error is added and evaluation continues with the next rule.

| Status | Body                 | When                                                                                                                                   |
| ------ | -------------------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| 200    | `ValidationResponse` | `valid: true` with empty `errors`, or `valid: false` with the failed rules.                                                            |
| 400    | `ErrorResponse`      | Invalid request, invalid rule syntax (`ruleErrors`), malformed XML or a rule that fails at runtime (for example an invalid type cast). |
| 401    |                      | No or invalid JWT.                                                                                                                     |
| 403    |                      | JWT without the role `SCL_VALIDATION`.                                                                                                 |
| 413    |                      | Request larger than `quarkus.http.limits.max-body-size`.                                                                               |
| 500    | `ErrorResponse`      | Unexpected failure.                                                                                                                    |

Example of a `400` response for invalid rule syntax:

```json
{
  "message": "Invalid validation rules",
  "ruleErrors": [
    {
      "ruleIndex": 0,
      "field": "assert",
      "code": "INVALID_XPATH",
      "message": "Expected an expression after '='."
    }
  ]
}
```

### Rule syntax validation

`POST /api/validation-rules/validation` compiles the rules without an SCL file. It uses the same compiler
configuration as SCL resource validation, so both endpoints agree on whether a rule compiles.

```json
{
  "rules": [
    {
      "type": "XPATH",
      "context": "/",
      "assert": "count(//*[local-name()=\"Substation\"]) ="
    }
  ]
}
```

Both fields of every rule are compiled and all errors are returned. A request that is structurally valid returns `200`,
even if rules do not compile:

```json
{
  "valid": false,
  "errors": [
    {
      "ruleIndex": 0,
      "field": "assert",
      "code": "INVALID_XPATH",
      "message": "Expected an expression after '='."
    }
  ]
}
```

- `ruleIndex` is the zero-based index of the rule in the request.
- `field` is `context` or `assert`.
- `message` comes from the XPath compiler. Its wording may change and should not be parsed.

| Status | Body                     | When                                                                                   |
| ------ | ------------------------ | -------------------------------------------------------------------------------------- |
| 200    | `RuleValidationResponse` | Request is valid. `valid` is `true` exactly when `errors` is empty.                    |
| 400    | `ErrorResponse`          | Invalid JSON, missing `rules`, empty list, `null` entries, empty fields, unknown type. |
| 401    |                          | No or invalid JWT.                                                                     |
| 403    |                          | JWT without the role `SCL_VALIDATION`.                                                 |
| 413    |                          | Request larger than `quarkus.http.limits.max-body-size`.                               |
| 500    | `ErrorResponse`          | Unexpected failure.                                                                    |

A rule that compiles is not guaranteed to match nodes, to run without errors, or to pass for a given document.

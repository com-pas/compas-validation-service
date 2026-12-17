<!--
SPDX-FileCopyrightText: 2026 BearingPoint GmbH

SPDX-License-Identifier: Apache-2.0
-->

[![Build Project](https://github.com/com-pas/compas-validation-service/actions/workflows/build-project.yml/badge.svg)](https://github.com/com-pas/compas-validation-service/actions/workflows/build-project.yml)
[![REUSE Compliance Check](https://github.com/com-pas/compas-validation-service/actions/workflows/reuse.yml/badge.svg)](https://github.com/com-pas/compas-validation-service/actions/workflows/reuse.yml)
[![OpenSSF Best Practices](https://www.bestpractices.dev/projects/5925/badge)](https://www.bestpractices.dev/projects/5925)
[![Slack](https://raw.githubusercontent.com/com-pas/compas-architecture/master/public/LFEnergy-slack.svg)](http://lfenergy.slack.com/)

# CoMPAS Validation Service

Service to validate SCL XML files (ICD, SCD, SSD, CID, IID, SED) against XPath rules and to check the syntax of those
rules.

In the standard configuration this component uses Quarkus to run and to create an image. The repository consists
of three modules:

- `api`: the OpenAPI specification (`api/src/main/openapi/validation-api.yaml`) and the JAX-RS interfaces and DTOs that
  are generated from it during the build.
- `validation`: the plain Java validation logic (XPath rule compilation and evaluation). It has no Quarkus dependency
  and can be used as a Java component in your own project.
- `app`: the Quarkus application with the REST layer on top of the `validation` module.

## REST interface

| Method | Path                             | Description                                                                                 |
| ------ | -------------------------------- | ------------------------------------------------------------------------------------------- |
| POST   | /api/scl-resources/validation    | Validates an uploaded SCL file (`multipart/form-data`) against a JSON array of typed rules. |
| POST   | /api/validation-rules/validation | Checks the syntax of a JSON list of typed rules without an SCL file.                        |

Currently only rules of type `XPATH` are supported. A rule has a `context` (XPath selecting the nodes to check) and an
`assert` (XPath expression that must be true for every context node), for example:

```json
[
  {
    "type": "XPATH",
    "context": "/",
    "assert": "count(//*[local-name()=\"Substation\"]) = 1"
  }
]
```

The full API contract, including request and error formats, is described in the
[OpenAPI specification](api/src/main/openapi/validation-api.yaml). For details about the endpoints and their behavior, go to the
[service documentation](doc/compas-validation-service.md).

## Development

See [development](doc/development.md) documentation.

## Common Environment variables

Below environment variable(s) can be used to configure the HTTP server.

| Environment variable              | Java Property                     | Description                          | Example |
| --------------------------------- | --------------------------------- | ------------------------------------ | ------- |
| QUARKUS_HTTP_PORT                 | quarkus.http.port                 | The port the application listens on. | 8080    |
| QUARKUS_HTTP_LIMITS_MAX_BODY_SIZE | quarkus.http.limits.max-body-size | The maximum size of a request body.  | 600M    |

## Security

To use the validation endpoints users need to be authenticated using JWT in the authorization header. There are 4
environment variables that can be set in the container to configure the validation/processing of the JWT.

| Environment variable | Java Property                    | Description                                        | Example                                                                |
| -------------------- | -------------------------------- | -------------------------------------------------- | ---------------------------------------------------------------------- |
| JWT_VERIFY_KEY       | smallrye.jwt.verify.key.location | Location of certificates to verify the JWT.        | http://localhost:8089/auth/realms/compas/protocol/openid-connect/certs |
| JWT_VERIFY_ISSUER    | mp.jwt.verify.issuer             | The issuer of the JWT.                             | http://localhost:8089/auth/realms/compas                               |
| JWT_VERIFY_CLIENT_ID | mp.jwt.verify.audiences          | The Client ID that should be in the "aud" claim.   | validation-service                                                     |
| JWT_GROUPS_PATH      | smallrye.jwt.path.groups         | The JSON Path where to find the roles of the user. | resource_access/validation-service/roles                               |

The application uses the following list of roles.

- SCL_VALIDATION: required for all validation endpoints.

## Contributing

See the [CoMPAS Contributing Guide](https://com-pas.github.io/contributing/) for contribution guidelines.

- [Code of conduct](CODE_OF_CONDUCT.md)
- [Governance](GOVERNANCE.md)
- [Support](SUPPORT.md)
- [Releases](RELEASE.md)
- [Vulnerability reporting and image verification](SECURITY.md)

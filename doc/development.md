<!--
SPDX-FileCopyrightText: 2026 BearingPoint GmbH

SPDX-License-Identifier: Apache-2.0
-->

# Development

## Prerequisites

- Java 25
- Docker (optional, for building and running the container images)

The Maven Wrapper (`./mvnw`) is part of the repository, so no local Maven installation is needed.

## Building and testing

Build all modules and run the unit and integration tests:

```bash
./mvnw clean verify
```

The `api` module generates the JAX-RS interfaces and DTOs from `api/src/main/openapi/validation-api.yaml` during the
build. If the specification is changed, run the build again to regenerate the code.

## Running the application in dev mode

Run the application in development mode with live coding:

```bash
./mvnw -DskipTests quarkus:dev
```

The `dev` profile (`app/src/main/resources/application-dev.properties`) disables authentication and CORS, so no JWT is
needed. The Quarkus Dev UI is available on `http://localhost:8080/q/dev-ui/` and the Swagger UI on
`http://localhost:8080/q/swagger-ui/`.

To use a different port, add `-Dquarkus.http.port=<PORT>`.

## Verifying setup

To verify that the setup is correct, you can use the following curl command to check the syntax of a rule:

```bash
curl -X POST "http://localhost:8080/api/validation-rules/validation" \
  -H "Content-Type: application/json" \
  -d '{"rules":[{"type":"XPATH","context":"/","assert":"count(//*[local-name()=\"Substation\"]) = 1"}]}'
```

To validate an SCL file against rules, for example one of the test files:

```bash
curl -X POST "http://localhost:8080/api/scl-resources/validation" \
  -F "sclFile=@app/src/test/resources/scl/small.scd;type=application/xml" \
  -F "sclFileExtension=SCD" \
  -F 'rules=[{"type":"XPATH","context":"/","assert":"count(//*[local-name()=\"Substation\"]) = 1"}];type=application/json'
```

Both commands should return `{"valid":true,"errors":[]}`.

If authentication is enabled (any profile other than `dev`), you will also need to provide a token via
`-H "Authorization: Bearer <ACCESS_TOKEN>"`. The `<ACCESS_TOKEN>` should be a valid JWT obtained from Keycloak for the
client `validation-service` and a user with the role `SCL_VALIDATION`, for example:

```bash
curl -X POST "http://localhost:8089/auth/realms/compas/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "client_id=validation-service&username=<USERNAME>&password=<PASSWORD>&grant_type=password"
```

In case of issues enable full debug logging by uncommenting the enable `ALL` logs in
`app/src/main/resources/application-dev.properties`:

```properties
    quarkus.log.level = ALL
    quarkus.log.category."org.lfenergy.compas.validation".level = ALL
```

## Packaging and running the application

The application can be packaged using:

```bash
./mvnw package
```

It produces the `quarkus-run.jar` file in the `app/target/quarkus-app/` directory. It is not an _über-jar_, as the
dependencies are copied into the `app/target/quarkus-app/lib/` directory. Run it with:

```bash
java -jar app/target/quarkus-app/quarkus-run.jar
```

This runs the `prod` profile, so authentication is enabled. The default JWT settings expect Keycloak on
`http://localhost:8089`, which can be started with `docker compose up -d keycloak` (see
[Running with Docker Compose](#running-with-docker-compose)).

To build an _über-jar_, run:

```bash
./mvnw package -Dquarkus.package.jar.type=uber-jar
```

The _über-jar_ can then be run using `java -jar app/target/*-runner.jar`.

## Creating a native executable

Create a native executable using:

```bash
./mvnw package -Dquarkus.native.enabled=true
```

Or, if GraalVM is not installed, run the native executable build in a container using:

```bash
./mvnw package -Dquarkus.native.enabled=true -Dquarkus.native.container-build=true
```

The native executable can then be run with `./app/target/*-runner`.

## Creating a Docker image

A Docker image can be built with one of the Maven profiles `jvm-image` or `native-image`. Both use the Quarkus Docker
extension and produce the image `lfenergy/compas-validation-service:<project version>`, for example
`lfenergy/compas-validation-service:1.0-SNAPSHOT`.

To build an image that runs the application on the JVM (using `app/src/main/docker/Dockerfile.jvm`), run:

```bash
./mvnw package -Pjvm-image
```

To build an image that contains a native executable (using `app/src/main/docker/Dockerfile.native`), run:

```bash
./mvnw package -Pnative-image
```

The `native-image` profile builds the native executable inside a container, so GraalVM does not need to be installed
locally.

## Running with Docker Compose

`docker-compose.yml` starts a CoMPAS Keycloak on `http://localhost:8089/auth` and, depending on the selected
profile, the application on the JVM (`jvm`) or as a native executable (`native`). Both application services listen on
port `8080`, so only one profile can be active at a time.

The images are built from the existing build output, so package the application first. For the JVM profile, run:

```bash
./mvnw package -DskipTests
docker compose --profile jvm up -d --build
```

To use the native profile, run:

```bash
./mvnw package -DskipTests -Dquarkus.native.enabled=true -Dquarkus.native.container-build=true
docker compose --profile native up -d --build
```

Without a profile only Keycloak is started, for example to run the application locally with authentication enabled.
Stop everything with the same profile, for example `docker compose --profile jvm down`.

A token for the test user `scl-data-editor` can be obtained with:

```bash
curl -X POST "http://localhost:8089/auth/realms/compas/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "client_id=validation-service&username=scl-data-editor&password=editor&grant_type=password"
```

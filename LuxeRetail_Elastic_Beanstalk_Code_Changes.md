# LuxeRetail — Prepare Order and Inventory for Elastic Beanstalk + Docker

**Purpose:** Codex handover for the existing VS Code workspace, before Phase 16.8 (building and publishing images). This is a proposed code-change specification, not a record of completed changes or a replacement for the entire project.

## 1. Instructions to Codex

Read this document and inspect the current local repository first. The repository is `AGBJayanidu/luxeretail-cloud-platform`. The target is two independent Spring Boot microservices on **Elastic Beanstalk Standard, Docker running on 64bit Amazon Linux 2023**, one container per instance (not an ECS-managed Docker platform). Use the new LuxeRetail-FlashSale AWS project in Sydney (`ap-southeast-2`). Do not reuse AWS infrastructure, credentials or deployment targets from the previous ECS attempt.

Work in small, reviewable stages. First report the current branch, commit, working-tree status, differences from the source baseline below, and the proposed file changes. Wait for my approval before editing. Then make only the changes in Sections 4 and 5. Show the diff and stop before building or publishing Docker images. Run Maven tests only when I approve that step. Do not commit, push, merge, modify GitHub Actions, create AWS resources, read actual secret values, or perform cloud deployment without my separate approval. Do not discard local changes. If a local file differs materially from this document, preserve the teammate's changes and explain the discrepancy before replacing it. If a test fails, report it rather than disabling the test.

Preserve the existing Java APIs, entities, repositories, service logic, DTOs, exceptions, tests and Inventory HTTP client. No new business features, authentication framework, AWS SDK, ECS libraries, or Spring Boot version upgrade in this migration. Keep Java 21 and the existing Spring Boot 4.2.0 parent. Keep the local H2 profiles and the previously tested HTTP contracts. The existing code has a known multi-instance stock consistency limitation; Section 9 describes it, but remediation is a separate coordinated change.

## 2. Source baseline actually inspected

The following files were read from GitHub `main` via the repository connector. The local workspace may contain newer or uncommitted changes. This is a targeted configuration review, not an exhaustive review of every Java file. No build or runtime test was performed for these proposed replacements.

| File | Finding |
|---|---|
| [Inventory pom.xml](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/inventory-service/pom.xml) | Artifact ID, project name and description incorrectly identify Order. `finalName=application` matches its Dockerfile. Java 21, Spring Boot 4.2.0 and PostgreSQL dependency already present. |
| [Inventory application.properties](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/inventory-service/src/main/resources/application.properties) | Local H2 and port 8081. AWS datasource overrides are described in comments, but no dedicated production properties file was found at the expected path. H2 console and detailed error messages enabled by default. |
| [Inventory Dockerfile](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/inventory-service/Dockerfile) | Multi-stage Maven build, non-root user and EXPOSE 8080, but app defaults to 8081 without a runtime port override. |
| [Inventory .dockerignore](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/inventory-service/.dockerignore) | Excludes all of `target/`; must be updated if switching to a prebuilt JAR. |
| [Order pom.xml](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/order-service/pom.xml) | Correct Order metadata; Java 21, Spring Boot 4.2.0, H2 and PostgreSQL already present. |
| [Order application.yml](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/order-service/src/main/resources/application.yml) | Local H2, port 8082, Inventory default URL localhost:8081. |
| [Order application-prod.yml](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/order-service/src/main/resources/application-prod.yml) | Already uses DB_URL, DB_USER, DB_PASSWORD and INVENTORY_SERVICE_URL; no ECS dependency. |
| [Order Dockerfile](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/order-service/Dockerfile) | Prebuilt `target/order-service-0.0.1-SNAPSHOT.jar`, port 8082 and numeric non-root user. |
| [Order .dockerignore](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/order-service/.dockerignore) | Allows built JAR, excludes sources and common credentials. Can simplify with an allowlist. |
| [Order InventoryClient.java](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/order-service/src/main/java/com/luxeretail/order/client/InventoryClient.java) | Existing HTTP CRUD integration. No ECS-specific code. |
| [Order RestClientConfig.java](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/order-service/src/main/java/com/luxeretail/order/config/RestClientConfig.java) | External base URL, 2-second connect timeout and 3-second read timeout. No ECS-specific code. |
| [devsecops.yml](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/.github/workflows/devsecops.yml) | Still deploys Inventory to the previous account's ECS cluster and ECR repository. Runs on matching pushes to main. |
| [oidc-test.yml](https://github.com/AGBJayanidu/luxeretail-cloud-platform/blob/main/.github/workflows/oidc-test.yml) | Manual diagnostic still assumes the previous account's IAM role. |

### Important: prevent old ECS deployment

Before merging any changes into `main`, the repository maintainer should disable the old `devsecops` workflow via GitHub Actions (or approve replacing its deployment steps with the new Beanstalk workflow). Do not manually run `oidc-test` until its role target is updated. Do not reuse its old AWS role ARN, old ECR name, ECS task definitions, cluster or service. Do not disable unrelated workflows. The later DevSecOps phase will configure new OIDC trust, scoped permissions, Maven verification, Sonar quality gate, Trivy scan, ECR push and Beanstalk application-version rollout for **both** services. Until then work on a feature branch locally; do not push to main.

## 3. Agreed configuration and migration decisions

| Setting | Inventory | Order |
|---|---|---|
| Native local port | 8081 | 8082 (8083 can be used for a temporary local run) |
| Container application port | 8080 | 8082 |
| Beanstalk environment (proposed name) | luxeretail-inventory-env | luxeretail-order-env |
| ECR repository (created) | luxeretail-inventory-service | luxeretail-order-service |
| Database (created) | inventory_db | order_db |
| DB user (created) | inventory_user | order_user |
| Password secret (created) | luxeretail/inventory/db-password | luxeretail/order/db-password |
| EC2 instance profile (created) | luxeretail-inventory-ec2-role | luxeretail-eb-ec2-role |
| Health endpoint | /actuator/health | /actuator/health |
| Maven output JAR | target/application.jar | target/order-service-0.0.1-SNAPSHOT.jar |

**Design decisions:** Keep the existing container ports rather than changing the API architecture. Use `prod` for PostgreSQL in both services, with a common DB_URL / DB_USER / DB_PASSWORD contract. Standardize both Dockerfiles on packaging a previously tested JAR, rather than building Inventory twice in Maven and Docker. Keep the existing JAR filenames to avoid unnecessary downstream changes. Add the official RDS public CA bundle to both images for verified database TLS. Use a modest production Hikari pool (maximum 5 connections per application instance, minimum idle 1) for the shared db.t3.micro RDS instance; tune and validate later when scaling. Keep Hibernate `update` for this prototype, with no destructive schema settings in AWS.

## 4. Inventory Service — exact proposed file contents

### 4.1 `inventory-service/pom.xml` — targeted metadata edit only

Keep the existing dependencies, plugins, parent, version, and `<finalName>application</finalName>` unchanged. Replace only the project's metadata immediately below `<groupId>com.luxeretail</groupId>` with the following:

```xml
<groupId>com.luxeretail</groupId>
<artifactId>inventory-service</artifactId>
<version>0.0.1-SNAPSHOT</version>
<name>inventory-service</name>
<description>Inventory service for LuxeRetail</description>
```

This is a fragment to edit in place, not a complete POM. Do not change the dependency artifact IDs. Check SonarCloud project configuration separately during CI/CD migration because Maven metadata may influence project identification; set explicit per-service project keys there.

### 4.2 `inventory-service/src/main/resources/application.properties` — full replacement

```properties
spring.application.name=inventory-service
server.port=${SERVER_PORT:8081}

# Default profile: local development and automated tests.
spring.datasource.url=jdbc:h2:mem:inventory
spring.datasource.username=sa
spring.datasource.password=

spring.jpa.hibernate.ddl-auto=update
spring.jpa.open-in-view=false
spring.h2.console.enabled=true

server.error.include-message=always

management.endpoints.web.exposure.include=health,info
management.endpoint.health.show-details=never
```

The old `springdoc.swagger-ui.path` line is omitted because the inspected POM has no Springdoc dependency. If the local workspace has subsequently added a compatible Springdoc dependency, retain the appropriate Swagger configuration for local development instead of removing working functionality. Do not introduce a Swagger dependency solely for this deployment.

### 4.3 `inventory-service/src/main/resources/application-prod.properties` — new file (or reconcile if already present locally)

```properties
server.port=${SERVER_PORT:8080}

# Production database settings are supplied at runtime.
spring.datasource.url=${DB_URL}
spring.datasource.username=${DB_USER}
spring.datasource.password=${DB_PASSWORD}
spring.datasource.driver-class-name=org.postgresql.Driver
spring.datasource.hikari.maximum-pool-size=5
spring.datasource.hikari.minimum-idle=1

spring.jpa.hibernate.ddl-auto=${DB_DDL_AUTO:update}
spring.jpa.show-sql=false
spring.jpa.open-in-view=false

spring.h2.console.enabled=false
server.error.include-message=never
server.error.include-stacktrace=never
server.error.include-binding-errors=never

management.endpoints.web.exposure.include=health,info
management.endpoint.health.show-details=never
```

Default H2 remains available only when the production profile is not activated. On AWS set `SPRING_PROFILES_ACTIVE=prod` explicitly and provide all database variables. Remove stale `SPRING_DATASOURCE_*` overrides from the new deployment configuration (not from other projects), since those could override this contract. If a required production variable is absent, treat startup failure as a configuration error; never fall back to H2 in AWS.

### 4.4 `inventory-service/Dockerfile` — full replacement

```dockerfile
# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jre
WORKDIR /app

# Public AWS RDS CA certificates, not credentials.
ADD --chmod=0444 https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem /app/rds-ca.pem

# Build this JAR with Maven before building the image.
COPY target/application.jar app.jar

ENV SERVER_PORT=8080
EXPOSE 8080
USER 10001:10001
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 4.5 `inventory-service/.dockerignore` — full replacement

```dockerignore
# Only the tested executable JAR is needed in the build context.
**
!Dockerfile
!target/
target/*
!target/application.jar
```

With this single-stage approach, `mvn clean verify` must run successfully before `docker build`. The Docker image will no longer compile source or skip tests internally. Keep `.gitignore` excluding `target/` and local secrets; `.dockerignore` is not a substitute for `.gitignore`.

## 5. Order Service — exact proposed file contents

### 5.1 `order-service/pom.xml` — keep unchanged

The inspected POM already has the correct project metadata, Java 21, PostgreSQL JDBC driver and Spring Boot dependencies. Keep the existing JAR filename. Do not copy the Inventory POM over it.

### 5.2 `order-service/src/main/resources/application.yml` — full replacement

The only functional adjustment to this local file is making the port override explicit; the default behaviour remains the same.

```yaml
server:
  port: ${SERVER_PORT:8082}

spring:
  application:
    name: order-service

  datasource:
    url: jdbc:h2:mem:order_db
    driver-class-name: org.h2.Driver
    username: sa
    password: ""

  jpa:
    hibernate:
      ddl-auto: update
    show-sql: true
    open-in-view: false

  h2:
    console:
      enabled: true
      path: /h2-console

management:
  endpoints:
    web:
      exposure:
        include: health,info

  endpoint:
    health:
      show-details: never

inventory:
  service:
    base-url: ${INVENTORY_SERVICE_URL:http://localhost:8081}
```

### 5.3 `order-service/src/main/resources/application-prod.yml` — full replacement

```yaml
server:
  port: ${SERVER_PORT:8082}
  error:
    include-message: never
    include-stacktrace: never
    include-binding-errors: never

spring:
  datasource:
    url: ${DB_URL}
    username: ${DB_USER}
    password: ${DB_PASSWORD}
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: 5
      minimum-idle: 1

  jpa:
    hibernate:
      ddl-auto: ${DB_DDL_AUTO:update}
    show-sql: false
    open-in-view: false

  h2:
    console:
      enabled: false

inventory:
  service:
    base-url: ${INVENTORY_SERVICE_URL}

management:
  endpoints:
    web:
      exposure:
        include: health,info

  endpoint:
    health:
      show-details: never
```

### 5.4 `order-service/Dockerfile` — full replacement

```dockerfile
# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jre
WORKDIR /app

# Public AWS RDS CA certificates, not credentials.
ADD --chmod=0444 https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem /app/rds-ca.pem

# Build this JAR with Maven before building the image.
COPY target/order-service-0.0.1-SNAPSHOT.jar app.jar

ENV SERVER_PORT=8082
EXPOSE 8082
USER 10001:10001
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 5.5 `order-service/.dockerignore` — full replacement

```dockerignore
**
!Dockerfile
!target/
target/*
!target/order-service-0.0.1-SNAPSHOT.jar
```

### 5.6 Java files — keep unchanged for this phase

`InventoryClient.java` and `RestClientConfig.java` already use the correct external base URL and compatible HTTP paths. The native local integration tests successfully demonstrated order confirmation, price calculation, insufficient stock rejection, stock restoration, repeated cancellation and recovery following an Inventory lookup failure. Do not replace the client, controller, service, entity, DTOs or tests to change the deployment platform.

The cloud migration requires no Java AWS SDK because Elastic Beanstalk will inject the raw password from Secrets Manager at startup. Do not set the password to an ARN in an ordinary plaintext environment variable; select the Secrets Manager source instead.

## 6. Runtime settings for the future Beanstalk environments (reference only)

Do not create these environments or build deployment bundles in this stage. These settings are included to ensure the code and deployment configuration agree.

Use the actual RDS DNS endpoint (not its private IP). The following endpoint was verified in the user's successful CloudShell TLS connection. No password is embedded in either JDBC URL.

| Environment property | Inventory | Order |
|---|---|---|
| SPRING_PROFILES_ACTIVE | prod | prod |
| SERVER_PORT | 8080 | 8082 |
| DB_USER | inventory_user | order_user |
| DB_DDL_AUTO | update | update |
| DB_PASSWORD | Secrets Manager source: exact ARN of `luxeretail/inventory/db-password` | Secrets Manager source: exact ARN of `luxeretail/order/db-password` |
| INVENTORY_SERVICE_URL | Not needed | Actual reachable Inventory environment base URL, to be obtained after deployment |

Inventory `DB_URL`:

```text
jdbc:postgresql://luxeretail-postgres.cfqymgumqyn3.ap-southeast-2.rds.amazonaws.com:5432/inventory_db?sslmode=verify-full&sslrootcert=/app/rds-ca.pem
```

Order `DB_URL`:

```text
jdbc:postgresql://luxeretail-postgres.cfqymgumqyn3.ap-southeast-2.rds.amazonaws.com:5432/order_db?sslmode=verify-full&sslrootcert=/app/rds-ca.pem
```

The public CA bundle is downloaded from AWS at image build time and made readable by the non-root process. It is not a private key or a credential. Do not copy the CloudShell path `/certs/global-bundle.pem` into the JDBC URL because that path exists in CloudShell, not in our containers. The proposed Dockerfiles use Docker BuildKit's remote `ADD --chmod` support. If a build fails to fetch the AWS certificate, report the error and use a verified download of the official bundle with explicit COPY permissions instead; never disable certificate verification as a workaround. Rebuild and redeploy the images when trust certificates need updating.

For local PostgreSQL testing, supply a local JDBC URL and a suitable local SSL configuration separately. Keep cloud `verify-full` settings unchanged. The H2 default profile continues to be used for local native tests.

### Future `Dockerrun.aws.json` v1 manifests

Generate after the actual ECR image tag is published. The following are templates for deployment, NOT ready-to-upload files. Replace `NEW_ECR_REGISTRY` with the actual registry hostname copied from the new ECR console and `IMAGE_TAG` with the published immutable tag (e.g. a unique version or commit plus run identifier). The placeholder strings are intentionally unresolved.

Inventory:

```json
{
  "AWSEBDockerrunVersion": "1",
  "Image": {
    "Name": "NEW_ECR_REGISTRY/luxeretail-inventory-service:IMAGE_TAG",
    "Update": "true"
  },
  "Ports": [
    { "ContainerPort": "8080" }
  ]
}
```

Order:

```json
{
  "AWSEBDockerrunVersion": "1",
  "Image": {
    "Name": "NEW_ECR_REGISTRY/luxeretail-order-service:IMAGE_TAG",
    "Update": "true"
  },
  "Ports": [
    { "ContainerPort": "8082" }
  ]
}
```

Each environment gets its own deployment bundle, with `Dockerrun.aws.json` at the ZIP root. Do not include a Dockerfile in that bundle, since the image must be pulled from ECR rather than built on Beanstalk. Do not use ECS task-definition JSON, Dockerrun v2, or Docker Compose for this approach. The Beanstalk reverse proxy forwards HTTP to the declared container port. Clients use the environment endpoint, not a public `:8080` or `:8082` address.

### Networking and security constraints to preserve

- Existing VPC: `luxeretail-vpc`, two public and two private subnets. RDS stays in its private DB subnet group, no public access. Existing RDS security group permits TCP 5432 only from the two application instance security groups.
- The VPC has no NAT gateway. For initial low-cost Beanstalk deployment, use public application subnets with public IPv4 connectivity (or design and provision the required private service endpoints separately). Instances must be able to reach ECR, Secrets Manager, S3 and Beanstalk services. Do not place the app instances in isolated private subnets without a working egress design.
- Public IP connectivity does not mean allowing every inbound port. Restrict app ingress to the intended load balancer or authorized test sources. Inventory is an internal API; prefer an internal load balancer and allow traffic from the Order instance security group, plus controlled administration/testing access. If cost or Free plan restrictions require single-instance environments initially, restrict instance HTTP inbound to required sources and verify the Beanstalk-created security groups do not add broader access. Do not expose direct container ports, SSH or PostgreSQL publicly. Do not send real customer data over HTTP. Configure HTTPS for any public-facing endpoint that handles sensitive data.
- Use separate instance profiles created earlier. Each role is intended to retrieve only its own application password ARN; verify actual policy contents and successful retrieval. The master RDS secret is for administration only. Use a current Docker AL2023 platform version that supports environment secrets.
- Use the reachable Inventory environment DNS endpoint as `INVENTORY_SERVICE_URL` (e.g. `http://<internal-inventory-endpoint>` for a controlled internal demo, or HTTPS where configured). No localhost, Docker Desktop hostname, hardcoded instance IP, or old ECS URL on AWS.
- Use `/actuator/health` for Beanstalk health checks. A successful health endpoint verifies application health, not the complete cross-service workflow. Verify order confirmation and stock changes separately.

## 7. Verification plan — only run when approved

### 7.1 Read-only preflight (run first in VS Code PowerShell)

From the repository root:

```powershell
git branch --show-current
git status --short
git log -1 --oneline
```

Inspect both services' configuration and Dockerfiles, check for alternate production profiles and environment overrides, and inspect tracked files for ECS-specific settings. Do not display password values or access tokens. Confirm the proposed files can be changed without overwriting teammates' work. If the tree is clean and I approve, create a new local branch such as `feature/elastic-beanstalk-prep` from the current reviewed base. Do not reset or force-pull.

### 7.2 Review changed files

```powershell
git diff --check
git diff --stat
git status --short
```

The new Inventory production properties file is untracked until staged; review its contents separately. Show the complete proposed diff, including new files. Stop for approval before proceeding to build.

### 7.3 Maven verification (next approved phase)

From the repository root, in a fresh terminal without stale production environment variables:

```powershell
mvn -f inventory-service/pom.xml clean verify
mvn -f order-service/pom.xml clean verify
```

Run the second command only after the first succeeds. Confirm both report BUILD SUCCESS and no test failures. Preserve existing test coverage; do not use `-DskipTests`. Verify the executable JARs:

```powershell
Get-Item inventory-service/target/application.jar
Get-Item order-service/target/order-service-0.0.1-SNAPSHOT.jar
```

If the JAR filename changed in the local workspace, reconcile POM, Dockerfile and `.dockerignore` together. No assumed build success.

### 7.4 Docker verification (Phase 16.8, not now)

After approval and successful Maven builds:

```powershell
docker build --pull --platform linux/amd64 -t luxeretail-inventory-service:eb-prep inventory-service
docker build --pull --platform linux/amd64 -t luxeretail-order-service:eb-prep order-service
```

The example assumes x86_64 Beanstalk EC2 instances; if using Graviton, explicitly select matching arm64 images instead. Verify port, non-root user, JAR and certificate permissions before publishing. Run fresh local containers using a separate Docker network and unique container names, avoid existing PostgreSQL/Order containers, and use a test-only profile/database. For H2 smoke tests map Inventory host port 8081 to container 8080 and Order host port 8083 to container 8082, or use alternative free host ports. Set Order's `INVENTORY_SERVICE_URL` to the Inventory container DNS name and its port 8080 when both containers share the same Docker network. Do not send test traffic to the old ECS environment.

Verify health endpoints, create a disposable product and stock, create an order for five units, check calculated total and stock deduction, reject an excessive order, cancel and verify stock restoration, repeat cancellation and verify no second stock increase, simulate a lookup failure and test retry. The prior sequential tests passed, but these are new image regression checks and must be executed again. Restarting in-memory Inventory erases its data; recreate test fixtures before retry. Separately verify PostgreSQL production-profile startup and TLS connectivity in AWS after deployment.

No Docker push, AWS login, AWS CLI mutation, cloud deployment, commit or merge until the user approves the corresponding stage.

## 8. Acceptance checklist

- [ ] Current local files reviewed; no unrelated modifications.
- [ ] Inventory Maven metadata corrected, existing JAR name retained.
- [ ] Local H2 defaults preserved and production profile added to Inventory.
- [ ] Both production profiles use external PostgreSQL credentials and disable the H2 console.
- [ ] Both Dockerfiles match runtime and manifest ports and run as non-root.
- [ ] Docker build contexts contain the executable JAR, not local credentials or source.
- [ ] RDS CA bundle included and future JDBC URL uses `verify-full`.
- [ ] Old ECS deployment workflow disabled or safely replaced before merging.
- [ ] Fresh Maven verification and Docker smoke tests pass after approval.
- [ ] No real password, secret value, access key, or session token written to any source file, image or log.

## 9. Separate known issues — do not silently change them now

The current Order client reads Inventory quantity, calculates a new value, then sends an absolute stock update. This works in the demonstrated sequential local tests but does not guarantee stock consistency when multiple replicas or direct Inventory writers update the same product. The Order-side row lock and unresolved flag protect individual order operations, not cross-order concurrent stock updates. Ambiguous writes may require reconciliation; retries of new-order POST requests are not deduplicated.

This is important for the flash-sale and horizontal scaling deliverables. Before claiming concurrent stock reservation correctness, coordinate an atomic, transactional stock reservation/release API in Inventory and an idempotent order-operation identifier with matching Order client changes and concurrency tests. The exact business-logic design should be reviewed and approved separately, not bundled into these platform configuration changes. Do not claim that the current implementation prevents overselling under horizontal scaling. Also, the existing APIs do not have application-level authentication; control network exposure and use synthetic test data. Elastic Beanstalk's default health and deployment configuration does not by itself establish zero downtime, global response-time targets or scale-to-zero. Those require separate deployment configuration and verification.

## 10. Official reference documentation

- AWS: [Docker platform branches](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/docker-platform.html)
- AWS: [Single-container Docker configuration and Dockerrun v1](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/single-container-docker-configuration.html)
- AWS: [ECR image authentication](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/docker-configuration.remote-repo.html)
- AWS: [Secrets as Beanstalk environment variables](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/AWSHowTo.secrets.env-vars.html)
- AWS: [Docker environment configuration](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/create_deploy_docker.container.console.html)
- AWS: [Beanstalk VPC networking](https://docs.aws.amazon.com/elasticbeanstalk/latest/dg/vpc.html)
- AWS: [RDS TLS certificates](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/UsingWithRDS.SSL.html)
- PostgreSQL JDBC: [Connection parameters, including sslmode and sslrootcert](https://jdbc.postgresql.org/documentation/use/)
- Docker: [Dockerfile reference, ADD and chmod](https://docs.docker.com/reference/dockerfile/)
- Docker: [Build context and .dockerignore](https://docs.docker.com/build/concepts/context/)

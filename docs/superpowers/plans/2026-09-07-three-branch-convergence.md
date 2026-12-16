# ddd4j-javalin Three-Branch Convergence Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.
> Steps use checkbox (`- [ ]`) syntax for tracking. Subagent execution and Git worktrees are prohibited for this change.

**Goal:** Converge the three official ddd4j-javalin branches onto their matching ddd4j/Javalin/Maven/JDK lines and prove
them with executable build contracts, full unit tests, Testcontainers round-trips, and branch-correct GitHub Actions.

**Architecture:** Preserve the existing Guice + Javalin adapter design and converge already implemented candidate work
instead of rebuilding it. Each branch has an explicit build contract: 6.7.x and 7.1.x use Maven 3/POM 4.0.0, while 7.2.x
uses Maven 4/POM 4.1.0; all functional verification is performed against the matching deployed ddd4j line.

**Tech Stack:** Java 17/21, Maven 3/4, Javalin 6.7.0/7.1.0/7.2.3, Google Guice, JUnit 5, AssertJ, Testcontainers 1.20.6,
GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-09-07-three-branch-convergence-design.md`

## Global Constraints

- `feature/6.7.x` = `6.7.x.20260630-SNAPSHOT` + ddd4j `1.0.x.20260630-SNAPSHOT` + Javalin `6.7.0` + Maven 3/POM 4.0.0 +
  JDK 17.
- `feature/7.1.x` = `7.1.x.20260630-SNAPSHOT` + ddd4j `2.0.x.20260630-SNAPSHOT` + Javalin `7.1.0` + Maven 3/POM 4.0.0 +
  JDK 17.
- `feature/7.2.x` = `7.2.x.20260630-SNAPSHOT` + ddd4j `3.0.x.20260630-SNAPSHOT` + Javalin `7.2.3` + Maven 4/POM 4.1.0 +
  JDK 21.
- Maven 3 branches use `<modules>/<module>`; only the Maven 4 branch uses `<subprojects>/<subproject>`.
- Keep Testcontainers at `1.20.6`; do not combine this convergence with a Testcontainers 2.x upgrade.
- Never use, create, simulate, or depend on a Git worktree.
- Preserve the dirty `ddd4j-boot` checkout; it is read-only reference material.
- Do not push without explicit authorization. Local commits are required before switching official branches and
  therefore have a separate authorization gate.
- Use a fresh temporary Maven local repository for publication-consumption proof; a developer's populated `~/.m2` is not
  release evidence.
- Treat source/POM checks, dependency resolution, unit tests, container IT, GitHub Actions, and remote SHA equality as
  separate evidence levels.
- Phase D changes only ddd4j-javalin; matching published ddd4j artifacts are read-only compatibility inputs, not
  implementation targets.

---

### Task 1: Add an executable build-line contract

**Files:**

- Create: `ddd4j-javalin-testcontainers/src/test/java/io/ddd4j/javalin/testcontainers/BuildLineContractTest.java`
- Modify: `ddd4j-javalin-testcontainers/pom.xml`

**Interfaces:**

- Consumes: root `pom.xml`, `ddd4j-javalin-dependencies/pom.xml`, `.mvn/wrapper/maven-wrapper.properties`,
  `.github/workflows/ci.yml`, `.github/workflows/integration-it.yml`.
- Produces: a JUnit 5 contract that derives the line from root `<revision>` and rejects incompatible ddd4j, Javalin,
  Maven model, aggregate element, wrapper, JDK, or workflow branch combinations.

- [x] **Step 1: Write the failing test for the current 6.7.x mismatch**

  Add a table-driven test with literal expectations:

  ```java
  private static final Map<String, BuildLine> LINES = Map.of(
          "6.7.x.20260630-SNAPSHOT", new BuildLine("1.0.x.20260630-SNAPSHOT", "6.7.0", "4.0.0", "modules", "17", "3."),
          "7.1.x.20260630-SNAPSHOT", new BuildLine("2.0.x.20260630-SNAPSHOT", "7.1.0", "4.0.0", "modules", "17", "3."),
          "7.2.x.20260630-SNAPSHOT", new BuildLine("3.0.x.20260630-SNAPSHOT", "7.2.3", "4.1.0", "subprojects", "21", "4.")
  );
  ```

  Parse POMs with JDK DOM APIs, not regex. Assert the root parent and `<ddd4j.version>` equal the expected ddd4j
  version, the dependencies POM exposes one unambiguous runtime Javalin property, and the aggregation/model match the
  line.

- [x] **Step 2: Run the contract and verify RED**

  Run:

  ```bash
  mvn -B -ntp -Denforcer.skip=true \
    -pl ddd4j-javalin-testcontainers -am \
    -DskipTests=false -Dsurefire.skip=false \
    -Dtest=BuildLineContractTest \
    -Dsurefire.failIfNoSpecifiedTests=false test
  ```

  Expected on the current formal 6.7.x branch: FAIL because the root parent/`ddd4j.version` is
  `2.0.x.20260730-SNAPSHOT`, not `1.0.x.20260630-SNAPSHOT`. If dependency resolution prevents the test JVM from
  starting, capture that as the earlier publication/configuration failure and run the test in the 1.0.x candidate after
  Task 2 establishes its reactor.

- [x] **Step 3: Add wrapper and workflow assertions**

  Assert observable configuration contracts:

    - Maven 3 lines' wrapper distribution contains `/apache-maven/3.`.
    - Maven 4 line's wrapper distribution contains `/apache-maven/4.`.
    - CI and IT YAML contain the current line's exact official branch and exact JDK.
    - Both workflows consume `secrets.MAVEN_SETTINGS_XML` through an environment variable.
    - Neither workflow contains job-level `continue-on-error: true`.

- [x] **Step 4: Re-run to preserve the expected RED state**

  Use the command from Step 2. Record the exact failing assertions; failures caused only by typos or inability to locate
  the repository root must be fixed before proceeding.

### Task 2: Converge `feature/6.7.x` with the 1.0.x retarget candidate

**Files:**

- Modify: `pom.xml`
- Modify: `ddd4j-javalin-dependencies/pom.xml`
- Modify: `ddd4j-javalin-bom/pom.xml`
- Modify: `.mvn/wrapper/maven-wrapper.properties`
- Modify: `.github/workflows/ci.yml`
- Modify: `.github/workflows/integration-it.yml`
- Review/merge: `ddd4j-javalin-guice-bridge/**`
- Review/merge: candidate changes under
  `ddd4j-javalin-{auth,cache,core,data,extensions,mq,samples,testcontainers,web}/**`

**Interfaces:**

- Consumes: `opt/retarget-1.0.x`, formal `feature/6.7.x`, ddd4j `feature/1.0.x` deployed artifacts.
- Produces: official `feature/6.7.x` with the 1.0.x compatibility bridge and later formal-branch auth/Web/test fixes.

- [x] **Step 1: Create a commit and conflict ledger without changing branches**

  Run:

  ```bash
  git log --left-right --cherry-pick --oneline feature/6.7.x...opt/retarget-1.0.x
  git diff --name-status feature/6.7.x..opt/retarget-1.0.x
  git merge-tree "$(git merge-base feature/6.7.x opt/retarget-1.0.x)" feature/6.7.x opt/retarget-1.0.x
  ```

  Classify each unique commit/file as candidate-required, formal-required, obsolete because upstream 1.0.x now supplies
  it, or documentation-only. Save the classification in the plan's validation record; do not create another
  specification.

- [x] **Step 2: Stop for local commit authorization**

  The repository currently contains the approved spec and plan as untracked changes. Obtain explicit authorization
  before making the local documentation checkpoint or any merge/cherry-pick commit. Do not stash, reset, clean, or use a
  worktree to bypass this gate.

- [x] **Step 3: Establish the integrated 6.7.x branch**

  After authorization, commit the approved spec/plan, integrate the candidate history into `feature/6.7.x`, and resolve
  conflicts according to the ledger. Preserve:

    - root/managed ddd4j version `1.0.x.20260630-SNAPSHOT`;
    - Javalin runtime `6.7.0` with a single clearly named runtime property;
    - Maven 3 `4.0.0/<modules>` structure;
    - JDK 17 build target;
    - Guice bridge types only when absent from the newly deployed 1.0.x artifacts.

- [x] **Step 4: Run the build contract and verify GREEN**

  Run the Task 1 focused command. Expected: `BuildLineContractTest` PASS.

- [x] **Step 5: Prove resolved versions**

  Run with Maven 3 and the configured settings:

  ```bash
  mvn -U -B -ntp -Denforcer.skip=true \
    -pl ddd4j-javalin-web -am \
    dependency:tree \
    -Dincludes=io.ddd4j:*,io.javalin:javalin
  ```

  Expected: only ddd4j `1.0.x.20260630-SNAPSHOT` and Javalin `6.7.0`; no ddd4j 2.x/3.x or Javalin 7.x artifact.

- [x] **Step 6: Run full unit tests**

  ```bash
  mvn -U -B -ntp -Denforcer.skip=true test \
    -DskipTests=false -Dsurefire.skip=false
  ```

  Expected: BUILD SUCCESS with actual executed-test counts; zero failures/errors. Do not reuse the historical 142-test
  result as current evidence.

### Task 3: Restore `feature/7.1.x` to Maven 3 and ddd4j 2.0.x

**Files:**

- Modify: every tracked `**/pom.xml` containing Maven model/schema or aggregate elements
- Modify: `.mvn/wrapper/maven-wrapper.properties`
- Modify: `.github/workflows/ci.yml`
- Modify: `.github/workflows/integration-it.yml`
- Modify: `README.md`
- Modify: `docs/javalin-version-matrix.md`

**Interfaces:**

- Consumes: integrated shared tests/fixes from Task 2 where source-compatible, ddd4j `2.0.x.20260630-SNAPSHOT`.
- Produces: Javalin 7.1.0 adapter built entirely with Maven 3/POM 4.0.0 semantics.

- [x] **Step 1: Apply the build contract and verify RED on 7.1.x**

  Expected failures:

    - ddd4j version is `2.0.x.20260730-SNAPSHOT`;
    - POMs use `modelVersion 4.1.0` and `<subprojects>`;
    - wrapper points at Maven 4;
    - workflows listen to `feature/7.2.x` and describe ddd4j 3.0.x.

- [x] **Step 2: Convert all POMs mechanically to Maven 3 model**

  For every production POM:

  ```xml
  <project xmlns="http://maven.apache.org/POM/4.0.0"
           xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
           xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
      <modelVersion>4.0.0</modelVersion>
  </project>
  ```

  Replace `<subprojects>/<subproject>` with `<modules>/<module>` without changing module order or membership. Validate
  every POM with `xmllint --noout`.

- [x] **Step 3: Correct versions and Maven wrapper**

  Set root parent and `<ddd4j.version>` to `2.0.x.20260630-SNAPSHOT`, keep project revision `7.1.x.20260630-SNAPSHOT`,
  keep Javalin `7.1.0`, and select the Maven 3 wrapper version proven by the current ddd4j 2.0.x workflow/wrapper rather
  than inventing a version.

- [x] **Step 4: Correct both workflows**

  Make both workflows explicitly target `feature/7.1.x`, JDK 17, Maven 3, ddd4j 2.0.x, and raw-XML `MAVEN_SETTINGS_XML`.
  Remove 7.2.x/3.0.x comments and job-level `continue-on-error`.

- [x] **Step 5: Run the build contract and verify GREEN**

  Execute the focused Task 1 test with Maven 3. Expected: PASS.

- [x] **Step 6: Prove dependency resolution and full tests**

  Run the Task 2 dependency-tree and unit-test commands. Expected: only ddd4j `2.0.x.20260630-SNAPSHOT`, Javalin
  `7.1.0`, and zero test failures/errors.

### Task 4: Harden the Maven 4 `feature/7.2.x` line

**Files:**

- Modify: `.github/workflows/ci.yml`
- Modify: `.github/workflows/integration-it.yml`
- Modify: `.mvn/wrapper/maven-wrapper.properties` only if it does not match the ddd4j 3.0.x wrapper
- Modify: POMs only when the contract finds a real Maven 3 residue

**Interfaces:**

- Consumes: ddd4j `3.0.x.20260630-SNAPSHOT`, Javalin `7.2.3`, Maven 4 wrapper.
- Produces: a JDK 21/Maven 4 branch with no production `<modules>` residue and branch-correct CI.

- [x] **Step 1: Apply the build contract and verify RED**

  Expected current failure: `integration-it.yml` configures JDK 17 instead of JDK 21. CI publication resolution may also
  fail while ddd4j 3.0.x remains unpublished.

- [x] **Step 2: Correct workflows**

  Use JDK 21 and `./mvnw` in both workflows, target only `feature/7.2.x`, consume `MAVEN_SETTINGS_XML`, and remove
  job-level `continue-on-error`.

- [x] **Step 3: Validate Maven 4 structure**

  ```bash
  rg -n '<modules>|<module>' --glob '**/pom.xml'
  rg -n '<subprojects>|<subproject>' --glob '**/pom.xml'
  find . -name pom.xml -print0 | xargs -0 -n1 xmllint --noout
  ```

  Expected: no actual Maven 3 aggregate elements; comments containing `<module>` are either clarified or excluded from
  the structural check. All POMs parse.

- [x] **Step 4: Run the contract and local reactor checks**

  ```bash
  ./mvnw -B -ntp -Denforcer.skip=true \
    -pl ddd4j-javalin-testcontainers -am \
    -DskipTests=false -Dsurefire.skip=false \
    -Dtest=BuildLineContractTest \
    -Dsurefire.failIfNoSpecifiedTests=false test
  ```

  Expected: configuration contract PASS. If parent resolution fails, record publication gate BLOCKED separately.

- [x] **Step 5: Prove clean-repository consumption after upstream deploy**

  Run:

  ```bash
  maven_repo_dir="$(mktemp -d /tmp/ddd4j-javalin-m2.XXXXXX)"
  ./mvnw -U -B -ntp -Denforcer.skip=true \
    -Dmaven.repo.local="$maven_repo_dir" \
    -pl ddd4j-javalin-web -am dependency:tree \
    -Dincludes=io.ddd4j:*,io.javalin:javalin
  ```

  Then run the full Maven 4 unit suite with the same `-Dmaven.repo.local` value. Remove only that validated temporary
  directory after recording results.

### Task 5: Align Testcontainers fixtures with the module catalog

**Files:**

- Modify: `ddd4j-javalin-testcontainers/pom.xml`
- Modify: `ddd4j-javalin-testcontainers/src/main/java/io/ddd4j/javalin/testcontainers/**/*TestContainerFixture.java`
- Modify: `ddd4j-javalin-testcontainers/src/test/java/io/ddd4j/javalin/testcontainers/FixtureContractTest.java`
- Modify: affected `**/*IT.java`

**Interfaces:**

- Consumes: Testcontainers BOM 1.20.6, existing pinned images, official/community module classifications from
  `https://testcontainers.com/modules/`.
- Produces: centralized fixtures with pinned image tags and real consumer-facing round-trip assertions.

- [x] **Step 1: Write failing fixture contract cases**

  For each fixture, instantiate the real container type and assert its configured Docker image name literal. Add
  negative assertions that no fixture uses `latest` or an unqualified major-less tag. The test must fail if a production
  change selects the wrong image family/tag.

- [x] **Step 2: Verify RED for current gaps**

  Expected failures should identify any unpinned image, wrong container type, duplicated per-IT container configuration,
  or the SQS fixture still using a plain `GenericContainer` when `LocalStackContainer` is compatible with 1.20.6.

- [x] **Step 3: Apply minimal fixture corrections**

  Prefer module-specific Java container classes available in 1.20.6 for MySQL, PostgreSQL, MariaDB, MongoDB, Kafka,
  RabbitMQ, and LocalStack. Retain `GenericContainer` for services without a compatible 1.20.6 module wrapper. Keep the
  currently proven ARM64-compatible broker tags unless a focused container startup test proves they are invalid.

- [x] **Step 4: Verify fixture contract GREEN**

  On `feature/6.7.x` and `feature/7.1.x`, run:

  ```bash
  mvn -B -ntp -Denforcer.skip=true \
    -pl ddd4j-javalin-testcontainers -am \
    -DskipTests=false -Dsurefire.skip=false \
    -Dtest=FixtureContractTest test
  ```

  On `feature/7.2.x`, run the same arguments through `./mvnw`.

- [x] **Step 5: Audit disabled tests**

  Ensure ONS and TDMQ are explicitly disabled with managed-service reasons. Ensure Mica is either actually annotated
  `@Disabled` with a current issue reason or is executed; a comment saying it is disabled is insufficient.

### Task 6: Execute real container round-trips on each branch

**Files:**

- Test: `ddd4j-javalin-data/**/src/test/**/*IT.java`
- Test: `ddd4j-javalin-auth/**/src/test/**/*IT.java`
- Test: `ddd4j-javalin-mq/**/src/test/**/*IT.java`
- Test: `ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox/src/test/**/*IT.java`

**Interfaces:**

- Consumes: centralized fixtures from Task 5 and the matching line's ddd4j clients.
- Produces: per-service evidence for startup, request/command, persistence/broker side effect, response/consume, and
  cleanup.

- [x] **Step 1: Run database and outbox IT**

  Run MySQL CRUD and PostgreSQL outbox modules with `-Pjavalin-integration-tests -am`. Expected: actual SQL
  write/read/transaction assertions, not only container startup.

- [x] **Step 2: Run auth IT**

  Run the OIDC Keycloak IT for real token acquisition and HTTP allow/deny. Run Sa-Token, Security, and Shiro
  Keycloak smoke tests separately to preserve their native-provider boundary; those smoke tests do not claim an OIDC
  bridge.

- [x] **Step 3: Run broker IT serially**

  Execute Kafka, RabbitMQ, Artemis, RocketMQ, Pulsar, NATS, SQS, Redis Stream, and MQTT in separate Maven invocations.
  For each, require publish → broker → consume → acknowledgment assertions.

- [x] **Step 4: Record failures without blanket exemptions**

  Classify failures as code defect, image/platform incompatibility, upstream client defect, private artifact resolution,
  or transient infrastructure. Only a reproducible upstream defect may justify an individual `@Disabled`; never enable
  job-level `continue-on-error`.

### Task 7: Synchronize documentation and validation records

**Files:**

- Modify: `README.md`
- Modify: `docs/architecture.md`
- Modify: `docs/javalin-version-matrix.md`
- Modify: `docs/testcontainers-guide.md`
- Create: `docs/superpowers/reports/2026-09-07-three-branch-convergence-status.md`
- Modify: this plan's checkbox/status and append a validation record

**Interfaces:**

- Consumes: actual final POMs, dependency trees, test reports, container runs, and CI URLs.
- Produces: source-backed documentation with no stale 6.3.x/7.2.2/2.0.x.20260730 claims.

- [x] **Step 1: Update version and Maven matrices**

  Document the exact matrix from Global Constraints and explicitly explain why 7.1.x is Maven 3 while 7.2.x is Maven 4.

- [x] **Step 2: Correct Testcontainers wording**

  Distinguish Testcontainers official modules, community modules, and images used through `GenericContainer`. Do not
  call every image “officially supported by Testcontainers.”

- [x] **Step 3: Record evidence by layer**

  For each branch record:

    - branch and commit SHA;
    - POM/model validation;
    - resolved ddd4j/Javalin versions;
    - unit test counts/failures/skips;
    - each container IT result;
    - GitHub Actions run URL and conclusion;
    - unresolved publication or platform blockers.

- [x] **Step 4: Run documentation consistency scan**

  ```bash
  rg -n 'feature/6\.3\.x|Javalin 7\.2\.2|2\.0\.x\.20260730|feature/7\.2\.x' \
    README.md docs .github/workflows
  ```

  Review every hit; retain only explicitly labeled history.

### Task 8: Final verification and remote execution gate

**Files:**

- No new production files; verification only.

**Interfaces:**

- Consumes: completed Tasks 1–7.
- Produces: final completion report or an explicit blocked report.

- [x] **Step 1: Run branch-local static gates**

  On each official branch run `git diff --check`, all-POM XML validation, forbidden Maven model/aggregate residue scan,
  and the focused build contract.

- [x] **Step 2: Run fresh full tests**

  Run the complete unit suite and all required Testcontainers IT with the line's prescribed Maven/JDK. Read complete
  summaries and count failures/errors/skips.

- [x] **Step 3: Obtain push authorization**

  Before pushing, show the exact local commits/files for all three branches and ask for explicit authorization. Do not
  infer push permission from implementation approval.

- [x] **Step 4: Trigger and wait for GitHub Actions**

  After authorized push, wait for the final SHA's CI and integration workflows. A workflow file existing locally is not
  completion evidence.

- [x] **Step 5: Compare local and remote SHAs**

  Compare each official branch against both configured remotes with `git ls-remote --heads`. Report any divergence
  without force-pushing.

- [ ] **Step 6: Complete the specification status only with evidence**【外部阻塞: 依赖上游 ddd4j 发布与必选 CI 全绿方可标记规格完成】

  Mark the spec implemented only when all mandatory gates pass. If ddd4j 3.0.x remains unpublished or a required CI job
  is red, leave the spec/plan incomplete and report the exact blocker.

## Validation Record

- 2026-09-07: Plan created from the approved design. No POM, production source, test, workflow, branch, commit, or
  remote was changed during planning.
- 2026-09-07 6.7.x RED: `BuildLineContractTest` failed 3/3 on core `2.0.x.20260730`, ambiguous Javalin properties, and
  Maven 4 wrapper.
- 2026-09-07 6.7.x candidate ledger: `opt/retarget-1.0.x` overlaps 185 Java types now present in ddd4j 1.0.x, so the
  candidate was not merged wholesale. Only still-missing compatibility behavior was applied to the formal branch.
- 2026-09-07 6.7.x GREEN: build contract passed 3/3; dependency tree resolved ddd4j `1.0.x.20260630-SNAPSHOT` and
  Javalin `6.7.0`; full 52-module unit Reactor passed with 77 tests, zero failures/errors/skips.
- 2026-09-07 6.7.x upstream exclusions: cqrs-person/rich-model artifacts are not published; ddd4j sample-order artifacts
  explicitly skip deploy and their published local POMs retain `${revision}`, so those cross-repository samples remain
  outside the official Reactor.
- 2026-09-07 Testcontainers: added the Testcontainers 1.20.6 LocalStack module and centralized SQS fixture, replaced the
  SQS IT's duplicated GenericContainer setup, and expanded the fixture contract to 13 pinned-image cases. ONS/TDMQ
  remain managed-service exclusions; Mica remains explicitly disabled for the recorded upstream AIO defect.
- 2026-09-07 container verification: on all three branches MySQL CRUD, Sa-Token/Security/Shiro Keycloak, and nine broker
  round-trips passed. PostgreSQL outbox is not a common gate because its sample artifacts are unavailable on part of the
  upstream matrix.
- 2026-09-07 clean unit verification: 6.7.x ran 79 tests, 7.1.x ran 72 tests, and 7.2.x ran 66 tests; all had zero
  failures, errors, and skips.
- 2026-09-07 remote execution: all three branches were pushed to `origin` and `github`; both remotes matched the local
  SHA. All six GitHub Actions runs reached failure before starting any step because the account payment failed or the
  Actions spending limit must be increased. Remote code execution therefore remains blocked by account state rather than
  a repository test failure.
- 2026-09-08 CodeGraph correction: the three Keycloak tests are container-start smoke tests, not token/allow/deny IT;
  Task 6 Step 2 is reopened. The 6.7.x local web adapter does not invoke its injected request lifecycle, while the
  shared production bootstrap bypasses the complete core Guice module on all lines.

### Task 9: Phase A — close the production runtime and Web lifecycle

**Files:**

- Modify: `ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinApplication.java`
- Modify: `ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinAutoConfiguration.java`
- Modify: `ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinProperties.java`
- Modify on 6.7.x: `ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinWeb.java`
- Create/modify: `ddd4j-javalin-web/src/test/java/io/ddd4j/javalin/web/*ContractTest.java`

- [x] **Step 1: Extend the existing specification and plan with the CodeGraph findings**

  Keep `2026-09-07-three-branch-convergence-design.md` as the sole specification source. Reopen any historical
  checkbox whose expected behavior was not actually tested.

- [x] **Step 2: RED — protected request without token returns 401 on 6.7.x**

  Start a real random-port Javalin application with the production Web module, register a protected route and send
  a request without Authorization. Expected current result: 200, proving the injected lifecycle is unused.

- [x] **Step 3: GREEN — implement the Javalin 6 request lifecycle**

  Port the framework-neutral behavior from ddd4j's Javalin adapter using only Javalin 6 APIs. Preserve context open,
  authentication, Subject binding, translated errors, response IDs and success/failure cleanup.

- [x] **Step 4: RED/GREEN — install the complete core runtime from production bootstrap**

  Add a consumer-visible test that starts through `Ddd4jJavalinApplication` and resolves/uses CommandBus,
  DomainEventPublisher and projection SPI. Replace `MinimalSpiModule` only after the test fails for the expected reason.

- [x] **Step 5: RED/GREEN — align Web properties and idempotency with boot**

  Add independent behavior tests for authentication mode, trusted proxy selection, idempotency enable/disable/cache/TTL,
  request IDs, trace IDs, duplicate request conflict and cleanup. Remove or implement every currently unused property.

- [x] **Step 6: Apply compatible Phase A behavior to 7.1.x and 7.2.x**

  Reuse the upstream complete Javalin adapter on 7.x; change only the Guice composition, properties and tests. Preserve
  Maven 3/JDK 17 for 7.1.x and Maven 4/JDK 21 for 7.2.x.

- [x] **Step 7: Run focused and full verification on all three branches**

  Run Web lifecycle contracts, core contracts, full unit reactors and affected real HTTP integration tests separately.

### Task 10: Phase B — replace smoke and test doubles with real framework contracts

- [x] **Step 1: Add shared OIDC module contracts and reactor wiring**

  Add `ddd4j-javalin-auth-oidc` to auth aggregation and BOM on all three lines. Start with compile-failing tests for
  `OidcProperties`, `OidcTokenVerifier`, `OidcSubjectProvider` and `Ddd4jOidcJavalinModule`; add Nimbus only after the
  public API and security invariants are fixed by tests.

- [x] **Step 2: Verify JWT security and claim mapping**

  Use locally generated RSA/JWKS fixtures to prove signature, issuer, audience, exp, nbf, algorithm allowlist,
  bounded clock skew, roles/permissions mapping, invalid-token 401 and JWKS-unavailable 503. Do not use mocks for JWT
  verification.

- [x] **Step 3: Keycloak token and HTTP allow/deny on all lines**

  Obtain a real RS256 access token from the Testcontainers realm public client, call a protected Javalin route and
  assert Principal visibility plus 200. Missing/tampered token must return 401 and ThreadContext must be empty
  afterward.

- [x] **Step 4: Preserve native auth-provider boundaries**

  Keep Sa-Token/Security/Shiro native token tests separate. Rename their current Keycloak container-start tests to smoke
  semantics unless they actually install an OIDC bridge; do not claim the native providers directly validate Keycloak
  JWT.

- [x] **Step 5: MyBatis ddd4j Repository contract on MySQL**
- [x] **Step 6: JPA transaction commit/rollback on PostgreSQL**
- [x] **Step 7: DataScope, External and Data Logs consumer behavior**
- [x] **Step 8: PostgreSQL Outbox as a three-line gate**

### Task 11: Phase C — durability and extension governance

- [x] **Step 1: MQ persistence, ACK, retry, dead-letter and recovery tests**
- [x] **Step 2: Decide every POM-only module: implement, direct-reuse proof, or removal**
- [x] **Step 3: Re-run Testcontainers matrix and document explicit managed-service exclusions**
- [ ] **Step 4: Final local, private-repository and GitHub Actions evidence convergence**【外部阻塞: 需 GitHub Actions 与私有仓库发布的最终证据汇聚】
- [x] **Step 5: Close protocol-specific durability evidence for every remaining MQ adapter**

  RabbitMQ is the reference but not a forced semantic template. For ActiveMQ, Kafka, NATS, Pulsar, Redis Stream,
  RocketMQ, SQS and MQTT, document each protocol's publish durability, success confirmation, ACK/NACK or equivalent,
  retry/requeue, dead-letter and restart recovery semantics. Add real fault-injection tests where the protocol supports
  them; explicitly fail closed or document unsupported operations instead of inferring parity from a happy-path
  round-trip.

- [x] **Step 6: Eliminate the ddd4j 3.0.x Maven 4 effective-model warning debt**

  Keep the existing exact conflict allowlist as a migration guard, but do not treat it as zero-warning completion.
  Split or layer the current 64 imported ecosystem BOMs so consumers do not receive thousands of ignored-import
  diagnostics. Do not hide Maven warnings in Javalin or replace dependency authority with accidental first-import wins.

### Task 12: Phase D — production configuration contract

**Files:**

- Create: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinRuntimeMode.java
- Create: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinPropertiesLoader.java
- Create: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinPropertiesValidator.java
- Modify: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinProperties.java
- Modify: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinApplication.java
- Test: ddd4j-javalin-web/src/test/java/io/ddd4j/javalin/web/Ddd4jJavalinPropertiesLoaderTest.java
- Test: ddd4j-javalin-web/src/test/java/io/ddd4j/javalin/web/Ddd4jJavalinPropertiesValidatorTest.java

**Interfaces:**

- Produce enum Ddd4jJavalinRuntimeMode with DEVELOPMENT and PRODUCTION.
- All three lines default to DEVELOPMENT for source and behavior compatibility; production deployments and Task 17
  acceptance must set PRODUCTION explicitly.
- Produce Ddd4jJavalinPropertiesLoader.load (String[] args).
- Produce Ddd4jJavalinPropertiesValidator.validate (Ddd4jJavalinProperties properties).
- Precedence is CLI, system property, environment variable, application.properties, Java default.
- Environment names use uppercase snake case, for example DDD4J_WEB_JAVALIN_CONTEXT_PATH.
- YAML is not silently claimed: correct the existing Javadoc to the formats actually implemented.

- [x] **Step 1: RED — prove the convenience bootstrap ignores external configuration**

  Add table-driven tests for host, port, context-path, cors, max-upload-size-bytes, request-timeout-ms,
  request-lifecycle, runtime-mode, public-paths and allowed-origins. Assert exact precedence and strict parsing.

- [x] **Step 2: Run the loader contract and verify RED**

  Run the web module with only Ddd4jJavalinPropertiesLoaderTest selected. Expected: compilation failure because the
  loader and runtime-mode types do not exist.

- [x] **Step 3: GREEN — implement deterministic property loading**

  Parse only documented keys, trim text, split lists on commas, accept booleans only as true or false, and reject
  malformed numbers. Keep the explicit-properties run overload unchanged; route only the convenience overload through
  the loader.

- [x] **Step 4: RED — define production validation failures**

  Test blank host, port outside 0..65535, malformed context path, non-positive upload/timeout/TTL values, null public
  paths, and PRODUCTION plus cors=true plus empty allowed origins.

- [x] **Step 5: GREEN — validate before creating Injector or server**

  Validate after configuration precedence is resolved and before Guice.createInjector. A validation failure must leave
  no Guice runtime, shutdown hook or listening socket.

- [x] **Step 6: Verify Task 12**

  Run both focused tests and the complete web reactor on the branch-correct JDK/Maven line. Do not commit or synchronize
  branches until the batch review gate.

### Task 13: Phase D — one owned Javalin runtime lifecycle

**Files:**

- Create: ddd4j-javalin-core/src/main/java/io/ddd4j/javalin/core/lifecycle/JavalinLifecycleParticipant.java
- Create: ddd4j-javalin-core/src/main/java/io/ddd4j/javalin/core/lifecycle/Ddd4jJavalinRuntime.java
- Create: ddd4j-javalin-core/src/main/java/io/ddd4j/javalin/core/lifecycle/JavalinRuntimeState.java
- Modify: ddd4j-javalin-core/src/main/java/io/ddd4j/javalin/core/Ddd4jCoreGuiceModule.java
- Modify: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinApplication.java
- Test: ddd4j-javalin-core/src/test/java/io/ddd4j/javalin/core/lifecycle/Ddd4jJavalinRuntimeTest.java
- Test: ddd4j-javalin-web/src/test/java/io/ddd4j/javalin/web/Ddd4jJavalinApplicationLifecycleTest.java

**Interfaces:**

- JavalinLifecycleParticipant exposes order, validate, start, readiness and close.
- Ddd4jJavalinRuntime exposes start, state, readiness and idempotent close.
- States are NEW, STARTING, RUNNING, DRAINING and STOPPED.
- Validate/start run in ascending order; rollback/close run in descending order.

- [x] **Step 1: RED — specify ordering, rollback and idempotent close**

  Use recording participants to prove start order, reverse close order, rollback after a middle participant fails,
  no later start after failure, and exactly-once close.

- [x] **Step 2: Run the lifecycle contract and verify RED**

  Expected: compilation failure because the lifecycle API does not exist.

- [x] **Step 3: GREEN — implement the lifecycle coordinator**

  Bind a Guice Multibinder of JavalinLifecycleParticipant, inject the ordered set, accumulate cleanup failures without
  skipping later cleanup, and make the coordinator own the upstream Ddd4jGuiceRuntime close boundary.

- [x] **Step 4: RED/GREEN — rollback before socket publication**

  Start with a failing participant through Ddd4jJavalinApplication. Require an exception, reverse cleanup and no
  returned
  server. Then integrate runtime start before Javalin socket start.

- [x] **Step 5: GREEN — govern the shutdown hook**

  Register one hook only after successful startup. Normal server stop closes the runtime once and removes the hook when
  the JVM is not already shutting down.

- [x] **Step 6: Verify Task 13**

  Run lifecycle, core and web tests, including repeated stop and startup-failure paths.

### Task 14: Phase D — MQ automatic initialization and production fail-closed behavior

**Files:**

- Create: ddd4j-javalin-mq/ddd4j-javalin-mq-core/src/main/java/io/ddd4j/javalin/mq/core/JavalinMqListenerScanner.java
- Create:
  ddd4j-javalin-mq/ddd4j-javalin-mq-core/src/main/java/io/ddd4j/javalin/mq/core/JavalinMqLifecycleParticipant.java
- Create: ddd4j-javalin-mq/ddd4j-javalin-mq-core/src/main/java/io/ddd4j/javalin/mq/core/Ddd4jJavalinMqProperties.java
- Modify: ddd4j-javalin-mq/ddd4j-javalin-mq-core/pom.xml
- Modify: ddd4j-javalin-mq/ddd4j-javalin-mq-core/src/main/java/io/ddd4j/javalin/mq/core/AbstractDdd4jMqGuiceModule.java
- Modify: every broker-specific Ddd4j*MqGuiceModule.java
- Test: ddd4j-javalin-mq/ddd4j-javalin-mq-core/src/test/java/io/ddd4j/javalin/mq/core/JavalinMqListenerScannerTest.java
- Test:
  ddd4j-javalin-mq/ddd4j-javalin-mq-core/src/test/java/io/ddd4j/javalin/mq/core/JavalinMqLifecycleParticipantTest.java
- Test: affected broker integration tests

**Interfaces:**

- JavalinMqListenerScanner.scan (Injector, Collection<String>) returns deterministic MQListener entries.
- The mq-core POM declares ClassGraph directly; listener discovery must not rely on a transitive dependency.
- Ddd4jJavalinMqProperties declares role PRODUCER_ONLY, CONSUMER_ONLY or BOTH and requireListeners.
- The participant consumes MQClient, MQProperties, MQEventSerialization, optional MQEventStorer and base packages.
- Javalin owns invoking init, start and close; it does not reimplement broker protocol behavior.

- [x] **Step 1: RED — production bootstrap currently never initializes MQ**

  Start with a recording MQ client and annotated listener through Ddd4jJavalinApplication. Assert init and start are
  currently never called.

- [x] **Step 2: RED — define startup rejection contracts**

  Cover enabled broker mismatch, consumer role with zero listeners, persist=true without MQEventStorer, duplicate route
  expressions and initConsumer failure. Prove PRODUCER_ONLY can legitimately have zero listeners.

- [x] **Step 3: GREEN — discover application listeners and initialize once**

  Scan configured base packages, obtain listener objects from Guice, reject duplicate routes, call client.init once and
  then client.start. Any production validation or initialization error aborts application startup.

- [x] **Step 4: GREEN — close through Javalin lifecycle**

  Invoke MQClient.close exactly once on normal stop and rollback. Report upstream clients whose close implementation is
  a no-op as an upstream boundary; do not modify ddd4j in this phase.

- [x] **Step 5: Real broker verification**

  Convert Kafka, RabbitMQ, NATS, Pulsar, ActiveMQ, RocketMQ, Redis Stream, MQTT and SQS ITs to start through the
  production lifecycle instead of calling MQClient.init directly. Preserve ONS/TDMQ and Mica governed exclusions.

- [x] **Step 6: Verify Task 14**

  Run MQ core plus every supported broker in isolated Testcontainers invocations. No new ungoverned skip is allowed.

### Task 15: Phase D — data component lifecycle ownership

**Files:**

- Modify:
  ddd4j-javalin-data/ddd4j-javalin-data-mybatisplus/src/main/java/io/ddd4j/javalin/data/mybatis/Ddd4jMybatisJavalinModule.java
- Create:
  ddd4j-javalin-data/ddd4j-javalin-data-mybatisplus/src/main/java/io/ddd4j/javalin/data/mybatis/MybatisRepositoryLifecycleParticipant.java
- Modify: ddd4j-javalin-data/ddd4j-javalin-data-jpa/src/main/java/io/ddd4j/javalin/data/jpa/Ddd4jJpaJavalinModule.java
- Create: ddd4j-javalin-data/ddd4j-javalin-data-jpa/src/main/java/io/ddd4j/javalin/data/jpa/JpaLifecycleParticipant.java
- Test:
  ddd4j-javalin-data/ddd4j-javalin-data-mybatisplus/src/test/java/io/ddd4j/javalin/data/mybatis/Ddd4jMybatisProductionLifecycleIT.java
- Test:
  ddd4j-javalin-data/ddd4j-javalin-data-jpa/src/test/java/io/ddd4j/javalin/data/jpa/Ddd4jJpaProductionLifecycleIT.java

**Interfaces:**

- MyBatis participant calls existing initRepositories (Injector) exactly once after Injector creation.
- Ddd4jJpaJavalinModule (String, Map) owns and closes the EMF it creates.
- Ddd4jJpaJavalinModule (EntityManagerFactory) treats the supplied EMF as caller-owned and never closes it.
- Both participants expose safe readiness checks without leaking connections or EntityManagers.

- [x] **Step 1: RED/GREEN — initialize MyBatis through production bootstrap**

  Remove direct test calls to initRepositories, prove the mapper is currently absent, then register a lifecycle
  participant that initializes repositories once.

- [x] **Step 2: RED — distinguish owned and external EMF shutdown**

  Assert internally created EMF closes once, external EMF remains open, and startup rollback follows the same ownership
  rule.

- [x] **Step 3: GREEN — implement explicit JPA ownership**

  Register JpaTransactionTemplate and JpaLifecycleParticipant from the same EMF; do not change existing transaction
  commit/rollback semantics.

- [x] **Step 4: Real database verification**

  Run MySQL BaseRepositoryImpl CRUD/pagination/delete and PostgreSQL JPA commit/rollback through the production
  application entry, then assert application-owned resources are closed.

- [x] **Step 5: Verify Task 15**

  Run both database modules with the integration profile and their complete unit reactors.

### Task 16: Phase D — truthful readiness, cluster idempotency and production CORS

**Files:**

- Create: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinReadinessRoutes.java
- Create: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/IdempotencyDeploymentMode.java
- Modify: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinProperties.java
- Modify: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinAutoConfiguration.java
- Modify: ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinApplication.java
- Test: ddd4j-javalin-web/src/test/java/io/ddd4j/javalin/web/Ddd4jJavalinProductionReadinessTest.java
- Test: ddd4j-javalin-web/src/test/java/io/ddd4j/javalin/web/Ddd4jJavalinCorsContractTest.java

**Interfaces:**

- /health/liveness reports process liveness.
- /health/readiness returns 200 only when runtime state is RUNNING and every required participant is ready; otherwise
  503.
- /health returns a safe aggregate without credentials or raw exceptions.
- LOCAL idempotency uses Caffeine. SHARED requires an injected shared IdempotencyGuard. Production rejects LOCAL.
- Ddd4jJavalinAutoConfiguration (Ddd4jJavalinProperties, IdempotencyGuard) is the explicit SHARED injection path;
  the existing constructor remains the DEVELOPMENT/LOCAL path.
- Production CORS accepts only explicit origins; development may opt into any-host behavior.

- [x] **Step 1: RED/GREEN — replace fixed READY**

  Start with an unavailable recording participant, observe the current 200, then route readiness through
  Ddd4jJavalinRuntime and require 503 with a safe response.

- [x] **Step 2: RED/GREEN — require shared idempotency in production**

  Prove PRODUCTION plus LOCAL fails before startup. Inject one shared recording guard into two application instances and
  prove they contend on the same idempotency key.

- [x] **Step 3: RED/GREEN — replace production anyHost CORS**

  Assert configured origins receive CORS headers, unknown origins do not, and production without origins fails.
  Credentials must never be combined with wildcard origin.

- [x] **Step 4: Verify Task 16**

  Run real HTTP contracts for 2xx, 4xx, 5xx and timeout paths. Assert ThreadContext, idempotency lease and OTel scope
  cleanup for every path.

### Task 17: Phase D — three-line production convergence and publication

**Files:**

- Modify: pom.xml
- Modify: ddd4j-javalin-testcontainers/src/test/java/io/ddd4j/javalin/testcontainers/BuildLineContractTest.java
- Modify: .github/workflows/ci.yml
- Modify: .github/workflows/integration-it.yml
- Modify: docs/architecture.md
- Modify: docs/testcontainers-guide.md
- Modify: docs/superpowers/reports/2026-09-07-three-branch-convergence-status.md
- Modify: this plan only after evidence exists.

**Interfaces:**

- 6.7.x and 7.1.x retain Maven 3, POM 4.0 and JDK 17.
- 7.2.x retains Maven 4, POM 4.1 and JDK 21.
- All lines expose the same production lifecycle API; differences are limited to Javalin 6 versus 7 APIs.
- Published ddd4j artifacts are consumed without source modification.

- [x] **Step 1: Synchronize compatible Phase D changes across official branches**

  Apply source-compatible changes individually. Resolve Javalin 6/7 differences without wholesale file replacement.
  Run xmllint and BuildLineContractTest before each branch checkpoint.

- [x] **Step 2: Run complete local gates**

  On each prescribed JDK/Maven line, run clean unit tests and the full javalin-integration-tests profile. Record
  executed
  test, failure, error and skip counts. The existing four ONS/TDMQ/Mica exclusions are the only accepted skips.
  Remove the root POM's unconditional Surefire skip so an ordinary `test` invocation executes child-module tests;
  retain explicit profile control for Testcontainers ITs and add a BuildLineContract assertion against regressions.

- [x] **Step 3: Run production-startup acceptance**

  Start through Ddd4jJavalinApplication in PRODUCTION mode with PostgreSQL/MySQL, one supported broker, OIDC and a
  shared
  idempotency guard. Assert startup validation, readiness transition, request handling, graceful drain and cleanup.

- [x] **Step 4: Verify workflows before push**

  Require exact branch JDK/Maven, MAVEN_SETTINGS_XML, lifecycle contracts, no job-level continue-on-error, and
  consistent
  workflow_dispatch support on all three branches.

- [x] **Step 5: Obtain separate commit and push authorization**

  Present exact files, local SHAs, test evidence and upstream boundaries. Do not commit, switch official branches or
  push until the corresponding authorization is explicit.

- [ ] **Step 6: Require real GitHub execution**【外部阻塞: 等待 GitHub Actions 在最终 SHA 上真实执行成功】

  Wait for CI and Integration on final SHAs. steps=0, billing annotations, queued jobs and skipped mandatory matrices
  are
  not success.

- [x] **Step 7: Publish and consume all three Javalin lines**

  Only after mandatory local and GitHub gates pass, run branch-correct clean deploy to the Aliyun snapshot repository.
  Use three independent empty Maven repositories to consume BOM, POM, JAR, sources and javadoc; compile, start Javalin,
  call readiness, then stop cleanly.

- [ ] **Step 8: Close the specification**【外部阻塞: 需 Actions/私有发布/clean-cache 消费等全部证据通过后关闭规格】

  Mark Task 8 Step 6, Task 11 Step 4 and Task 17 complete only when SHA equality, Actions, private publication,
  clean-cache startup and production lifecycle evidence all pass.

#### Phase D Planning Record

- 2026-09-10: Javalin-only production-hardening design approved. Phase D Tasks 12-17 were appended to this existing
  plan as the sole execution source. No production source, test, POM, workflow, branch, commit, remote or published
  artifact was changed during planning.
- 2026-09-10 Phase D Task 14: Javalin now discovers listeners deterministically, rejects duplicate routes and invalid
  production MQ configuration, performs strict producer/consumer initialization, and closes clients through the shared
  lifecycle. The MQ core gate ran 7 tests. Kafka, RabbitMQ, NATS, Pulsar, ActiveMQ, RocketMQ, Redis Stream, MQTT and
  SQS were each run in an isolated Testcontainers invocation through `JavalinMqLifecycleParticipant`; their broker ITs
  ran 2/3/2/2/2/2/3/2/2 tests respectively, with zero failures, errors or skips. A standalone broker Guice regression
  also proved modules remain resolvable without requiring the core bootstrap module.
- 2026-09-10 Phase D Task 15: MyBatis repository injection moved from manual test/bootstrap calls into a lifecycle
  participant with exactly-once initialization and SqlSession cleanup. JPA now distinguishes application-owned and
  caller-owned EntityManagerFactory instances, reports safe readiness and applies the ownership rule during normal
  shutdown and startup rollback. The combined data reactor ran 4 MyBatis unit contracts plus 2 MySQL CRUD/pagination
  ITs, and 4 JPA unit/rollback contracts plus 1 PostgreSQL commit/rollback IT, with zero failures, errors or skips.
- 2026-09-10 Phase D Task 16: health/readiness now reflects the unified runtime and returns 503 when a required
  participant is unavailable without exposing its diagnostic details. Production rejects LOCAL idempotency and accepts
  an explicitly injected shared IdempotencyGuard; two live application instances were proven to contend on the same
  key. Production CORS now uses an explicit origin allowlist while development retains the compatible any-host option.
  The complete core/web reactor ran 42 web tests plus 8 core tests with zero failures, errors or skips, including the
  existing success, authentication/error, timeout, ThreadContext, idempotency lease and OTel cleanup contracts.
- 2026-09-10 Phase D 6.7.x checkpoint: the root POM no longer disables Surefire globally; a new build-line contract
  prevents `skip=true` and `skipTests=true` regressions. Corretto 17 with Maven Wrapper 3.9.16 completed the 52-module
  ordinary `clean test` with 152 tests and zero failures/errors/skips. The complete integration profile then completed
  188 tests with zero failures/errors and exactly the four governed ONS/TDMQ/Mica skips. Completion review additionally
  proved and fixed core-runtime cleanup when SHARED idempotency provisioning fails before socket startup. Task 17
  remains open because
  compatible synchronization, validation and publication on 7.1.x and 7.2.x require the separate branch/commit/push
  authorization defined in Step 5.
- 2026-09-10 pre-push workflow audit: origin and github match at `9e4e18e` (6.7.x), `0c64209` (7.1.x) and
  `9d5571b` (7.2.x). Both workflows on all lines reference `MAVEN_SETTINGS_XML`, use the branch-correct JDK and contain
  no job-level `continue-on-error`. The 7.1.x `ci.yml` alone lacks `workflow_dispatch`; fix it during compatible branch
  synchronization before Task 17 Step 4 can be checked.
- 2026-09-10 Phase D three-line acceptance: 7.1.x retained Maven 3/POM 4.0/JDK 17 and 7.2.x retained Maven 4,
  Model 4.1, `<subprojects>` and JDK 21. Their full integration profiles each ran 166 tests with zero failures/errors
  and four governed skips; 6.7.x ran 188 with the same skip boundary. A new production composition gate then passed
  on Javalin 6.7.0, 7.1.0 and 7.2.3 with real Keycloak, PostgreSQL and RabbitMQ, shared idempotency contention,
  readiness, authenticated HTTP handling, message round-trip and graceful resource cleanup.
- 2026-09-10 manual publication override: after GitHub continued to reject every final-SHA job at `steps=0` for
  organization billing/spending-limit reasons, the user explicitly instructed the release to proceed manually from the
  local verified branches. Branch-correct `clean deploy` completed all 52 modules for 6.7.x, 7.1.x and 7.2.x. Three
  independent initially empty Maven repositories then resolved the BOM, Web POM/JAR, sources, javadoc and SNAPSHOT
  metadata from Aliyun; each consumer compiled, started Javalin, received readiness HTTP 200 and stopped cleanly.
  Sources and javadoc archives passed ZIP integrity checks. Step 7 is complete under this explicit override; Step 6 and
  Step 8 remain open because GitHub has still not executed repository steps.

#### Phase A Validation Record

- 2026-09-09 6.7.x RED: protected HTTP request returned 200 instead of 401 because the local Javalin 6 adapter never
  invoked `WebRequestLifecycle`.
- 2026-09-09 6.7.x dependency gate: upstream ddd4j 1.0.x build 17 consumer BOM stopped managing the standard
  `mybatis-plus-jsqlparser`; the Javalin JDK 17 line now centrally pins the upstream-compatible 3.5.9 version.
- 2026-09-09 6.7.x Web GREEN: real random-port HTTP contracts cover no-token 401, valid-token Subject binding,
  Request/Trace ID propagation, ThreadContext cleanup, configurable authentication mode, trusted forwarded client IP,
  duplicate idempotency 409 and disabled-idempotency behavior.
- 2026-09-09 6.7.x Runtime GREEN: production bootstrap installs the complete core Guice module, registers CommandBus,
  and closes the Guice runtime on Javalin stop.
- 2026-09-09 override contract: a business extra module can replace the default SubjectProvider through
  `Modules.override`; plain module ordering previously failed with duplicate bindings.
- 2026-09-09 idempotency configuration: custom cache names are registered, configured one-second TTL expires completed
  keys, and sub-second TTL is rejected because the core/Caffeine APIs only support whole seconds. The ddd4j core default
  Caffeine registration does not honor per-entry TTL, so Javalin configures global expire-after-write on its local
  fallback.
- 2026-09-09 final Phase A batch regression after override/TTL changes: 6.7.x ran 95 tests, 7.1.x ran 80 tests, and
  7.2.x ran 74 tests; every clean reactor completed with zero failures/errors/skips.
- 2026-09-09 Phase A complete: explicit properties bootstrap now applies context path (including public-path mapping),
  CORS, max request size, global future timeout and lifecycle disablement. Final clean regressions ran 100/85/79 tests
  on 6.7.x/7.1.x/7.2.x with zero failures/errors/skips.
- 2026-09-09 Phase B OIDC Steps 1-3: added the shared `ddd4j-javalin-auth-oidc` reactor/BOM module on all three lines.
  Local RSA/JWKS tests cover issuer, audience, expiry, nbf, RS256 verification and allowlisted principal mapping; HTTP
  contracts cover public/protected paths, generic 401, provider-unavailable 503 and request-scope cleanup. A real
  Keycloak 26.2 token was obtained through the realm public client and accepted by protected Javalin 6.7.0, 7.1.0 and
  7.2.3 routes. Each OIDC module ran 9 unit tests plus one Keycloak IT with zero failures/errors/skips. Full unit
  reactors passed on all three lines; upstream Maven 4 effective-model warnings on 7.2.x remain unchanged.
- 2026-09-09 Phase B auth boundary: renamed the Sa-Token, Spring Security and Shiro Keycloak checks to
  `*KeycloakSmokeIT` and removed references to a nonexistent sample bridge. These tests prove only container-fixture
  compatibility; only `ddd4j-javalin-auth-oidc` claims real token/JWKS/HTTP behavior.
- 2026-09-09 Phase B MyBatis RED/GREEN: replaced the hand-written repository and child injector with the real ddd4j
  `BaseRepositoryImpl` plus `bindRepository/initRepositories`. The first MySQL run failed because upstream
  `BaseRepositoryImpl` resolved generic index 0 as the domain type; ddd4j now overrides M/P/Q resolution at indexes
  1/2/3 on all three lines. After local installation, the Javalin MySQL CRUD, query, pagination and delete contract
  passed.
- 2026-09-09 Phase B JPA RED/GREEN: added `JpaTransactionTemplate` and a real PostgreSQL RESOURCE_LOCAL contract.
  Successful callbacks commit, failing callbacks roll back, and every invocation closes its EntityManager. The JPA
  module accepts explicit provider properties and centrally pins Jakarta-compatible JAXB runtime 4.0.6 for Hibernate
  bootstrap.
- 2026-09-09 Phase B Step 7 RED/GREEN: DataScope now injects the consumer policy, defaults fail-closed, and proves
  allow/deny decisions. External binds caller properties, requires explicit Snowflake node IDs when consumed, and
  supports an injectable offline/real `IpRegionTemplate`. Data Logs proves mutually exclusive success/failure callbacks
  with a consumer provider; the upstream aspect no longer double-records failures. The invalid empty
  `Ddd4jLogsJavalinModule` source was removed.
- 2026-09-09 Phase B Step 8: the PostgreSQL Outbox gate now proves both the successful HTTP
  order/write-model/read-model/outbox round trip and broker-failure recovery. Failed messages remain PENDING with
  `last_error`, retry succeeds, status becomes PUBLISHED, and attempts advances to two.
- 2026-09-09 Phase C Steps 1-3: `persist=true` now fails closed before business handling when `MQEventStorer` is missing
  or fails. MQ core tests cover ACK-facing persistence order, retry, exponential delivery policy, DEAD transition,
  lease-loss and Inbox idempotency. All three Javalin lines completed the full Testcontainers matrix; ONS and TDMQ
  remain explicit managed-service exclusions, and Mica MQTT retains its documented upstream limitation. POM-only
  governance removed the nonexistent Akka/Jackson wrappers, retained valid aggregators/BOMs and the Excel/Monitor/PF4J
  upstream-reuse coordinates, and added an exact inventory regression gate.
- 2026-09-09 Phase C RabbitMQ durability closure: publishing now uses persistent delivery, publisher confirms and
  `mandatory=true`; a broker `basic.return` for an unroutable message fails the publisher instead of allowing Outbox to
  mark it PUBLISHED. The real RabbitMQ Testcontainers gate now injects a first-attempt persistence failure and proves
  NACK/requeue, second-attempt storage, exactly-once business handling and final ACK behavior on 6.7.x, 7.1.x and 7.2.x.
  Upstream 1.0.x persistence/mandatory-return contracts were also executed under Corretto 8 (2 core + 3 RabbitMQ tests,
  zero skips), rather than relying on a newer-JDK compile.
- 2026-09-09 Phase C Step 4 local/publication evidence: 6.7.x, 7.1.x and 7.2.x completed clean-cache consumer
  compilation against the private repository. Full private-repository deploy succeeded directly for 6.7.x/7.1.x; Maven
  4's HTTP transporter failed on an RFC9457 metadata response for 7.2.x, so the already-built Maven 4 artifacts were
  uploaded with Maven 3.9 `deploy-file` and their Maven 4 generated consumer POMs. GitHub CI and Integration runs for
  all three final SHAs failed before any step (`steps=[]`), leaving the external Actions/billing gate open; Step 4 and
  the overall specification remain incomplete until that account-level condition changes.
- 2026-09-09 6.7.x regression: the 52-module clean unit reactor passed with 91 tests, zero failures/errors/skips. Custom
  idempotency cache/TTL and unused server-property decisions remain open in Task 9 Step 5.
- 2026-09-09 7.1.x compatibility: retained Maven 3/JDK 17 and the upstream Javalin 7 adapter; the full clean reactor
  passed 77 tests with zero failures/errors/skips (`3a0ea69`).
- 2026-09-09 7.2.x compatibility: retained Maven 4/POM 4.1.0/JDK 21 and the upstream Javalin 7 adapter; the full clean
  reactor passed 71 tests with zero failures/errors/skips (`ffecb3e`).
- 2026-09-10 Superpowers completion audit: Task 4 Step 5 and Task 6 Step 1 were implemented but left unchecked. They are
  now backed by fresh evidence and corrected to complete. Task 6 Step 2 wording was corrected to preserve the
  established boundary: OIDC proves real Keycloak token/HTTP allow-deny, while Sa-Token/Security/Shiro run independent
  container smoke contracts.
- 2026-09-10 build-line hardening: `BuildLineContractTest` now verifies root `java.version`, exact Maven
  Wrapper/property agreement, Maven 4 external-parent syntax, one test logging provider and direct public-BOM
  inheritance from `ddd4j-javalin-dependencies`. This exposed and fixed 7.2.x still declaring Java 17/Maven 3, two 6.7.x
  POMs missing their Maven namespace, all lines silently using NOP logging in tests, and the public BOM failing to
  export the line-specific Javalin version.
- 2026-09-10 full local matrix: final branch-correct runs executed 158 tests on 6.7.x, 136 on 7.1.x and 131 on 7.2.x,
  with zero failures/errors and four explicit skips per line (ONS, TDMQ and two Mica cases). MySQL Repository,
  PostgreSQL JPA, OIDC Keycloak, every supported broker and PostgreSQL Outbox were observed. The 7.2.x Outbox gate was
  also run explicitly with `-DskipTests=false`: three tests passed.
- 2026-09-10 private-repository closure: ddd4j 1.0/2.0/3.0 now publish POM, main JAR, sources and javadoc with valid
  SNAPSHOT metadata. The five shared sample-order artifacts and their parent POM were published on every line after the
  clean-cache Javalin reactor exposed the obsolete sample deploy exclusion. A Maven 4 build using a fresh local
  repository then completed dependency resolution and the entire 52-module unit reactor successfully.
- 2026-09-10 remaining external gate: repository workflow configuration still validates `MAVEN_SETTINGS_XML`, but the
  latest GitHub jobs have zero executed steps and an account annotation stating that recent payments failed or the
  Actions spending limit must be increased. Task 8 Step 6 and Phase C Step 4 remain open until final pushed SHAs execute
  successfully in GitHub Actions.
- 2026-09-10 Phase C Step 5 closure: Kafka now waits for broker confirmation and seeks without committing on consumer
  failure; NATS requires JetStream and the real container provisions a file-backed stream; Pulsar and RocketMQ wait for
  broker send results; MQTT uses manual ACK; Redis Stream uses synchronous XADD, ACK-after-handler and pending-first
  recovery. ActiveMQ and SQS retain their synchronous publish plus recover/visibility-reset contracts. The final
  branch-correct Testcontainers matrices executed 159/137/137 tests on 6.7.x/7.1.x/7.2.x with zero failures/errors and
  four governed skips per line.
- 2026-09-10 Phase C Step 6 closure: ddd4j 3.0.x replaced 64 inherited ecosystem BOM imports with explicit managed
  coordinates, converted all internal Model 4.1 parents to fixed GAV lookup, and added executable parent/effective-model
  gates. A clean Maven 4 debug validation reports zero `io.ddd4j` effective-model summaries and no imported BOMs;
  remaining summaries belong to third-party SmallRye, Narayana and Pulsar POMs. Quarkus test and augmentation are
  preserved through an explicit Mandrel builder setting, and the 121-module clean test plus resumed full install both
  completed successfully.
- 2026-09-10 final private publication: ddd4j 1.0.x/2.0.x/3.0.x and ddd4j-javalin 6.7.x/7.1.x/7.2.x all completed clean
  deploy to the Aliyun snapshot repository under their prescribed JDK/Maven lines. Three independent empty local
  repositories then consumed the published Javalin BOM/Web artifacts, compiled and ran a random-port health test against
  Javalin 6.7.0/7.1.0/7.2.3. The latest ddd4j-core and ddd4j-javalin-web POM/JAR metadata resolved, and all downloaded
  sources/javadoc archives passed ZIP integrity checks. Phase C Step 4 remains open only because final GitHub jobs still
  terminate before step execution at the organization billing gate.

## 2026-12-15 商品交易示例的本地验收

- [x] 按 [示例指南](../../../ddd4j-javalin-samples/README.md) 比对三条 DDD4J 维护线，在各自的 JDK 和 Maven Wrapper 下独立构建。交易沿用本线 MyBatis，商品维护和分页分别验证 JPA、增强后的 Panache 和 R2DBC。
- [x] 先构建 `catalog-panache` 可选模块，再对默认 53 个模块执行 `clean verify`，开启单元测试和 `javalin-integration-tests`。每条线选跑 22 个集成用例，覆盖真实 HTTP、MySQL、PostgreSQL、Outbox 和认证。另以隔离容器执行 `OidcKeycloakIT`、`Ddd4jSecurityKeycloakSmokeIT` 和 `ProductionStartupAcceptanceIT`，验证令牌、重复请求冲突、RabbitMQ 投递与停服清理。
- [x] 按 Surefire 与 Failsafe 报告去重统计，6.7.x 通过 173 个单元测试和 25 个集成测试，7.1.x、7.2.x 各通过 152 个单元测试和 25 个集成测试。以上用例无失败、错误和跳过。三线共享 `CatalogHttpIT.verifyManagement`，覆盖改价回滚、旧订单价格快照、库存竞争与取消释放。另验证 R2DBC 取消时回滚并释放行锁。
- 本次只验证本地构建和上述集成范围。未覆盖全部消息中间件、空缓存发布消费、远端 CI、集群压测和生产环境验收。

## 2026-12-16 共享模块与独立交易入口的本地验收

- [x] 以 DDD4J 2.0.x 本地工作区的 12 个共享模块为来源，替换原 `sample-catalog`，本线 6.7.x 使用 JDK 17、Maven 3、DDD4J 1.0.x。九个入口与五套交易仓储均进默认构建。调用路径、启动方式和重放步骤见[示例指南](../../../ddd4j-javalin-samples/README.md)。
- [x] 每个入口独立创建 MySQL，启动打包的应用进程。五套仓储分别覆盖商品与订单分页、批量改价失败回滚、历史快照、库存竞争与释放、支付重试、履约和租户隔离。另验证 CQRS 重建、Sa-Token 与 Shiro 权限、R2DBC 取消回滚。本线额外验证 JSqlParser 4.9 的锁查询和 javax 实体。Quarkus 1.13.7.Final 需扫描共用的 CatalogRows 接口，继承字段需使用父类 setter 才能触发 Hibernate 变更跟踪。修正前连续删除两个规格返回 200、200，修正后按原回归断言返回 200、400。
- [x] 在 73 个模块执行启用单元测试的 `clean verify` 与 `javalin-integration-tests` 选定用例。首次构建出现容器启动超时，拆分后补跑失败及受影响模块。按模块和用例去重，最终 248 个单元测试、33 个集成测试通过，无错误、失败或跳过。其中示例 77 个单元测试、25 个集成测试。运行包与报告通过 `scripts/verify-catalog-samples.py --reports`，Java 类型扫描和扫描器自测通过。
- [x] 额外的集成范围包括 MySQL、PostgreSQL、Keycloak 令牌及启动验收中的 RabbitMQ 投递和停服。Docker 可写层空间不足时为一次性容器使用临时内存盘，串行启动 Keycloak。仅在测试环境调整资源，不改变仓库的断言和超时。
- 本地结果不覆盖全部消息中间件、空缓存发布消费、远端 CI、生产身份源、数据库迁移、集群压测和上线验收。示例的本机演示账号、自动建表和请求头信任策略仅限隔离演示。

<h1 align="center">DDD4J Javalin</h1>

<p align="center">
  <strong>HTTP routes with Javalin. Repositories, commands and domain events with Guice.</strong>
</p>

<p align="center">
  <a href="pom.xml"><img src="https://img.shields.io/badge/Java-17-ED8B00" alt="Java 17"></a>
  <a href="ddd4j-javalin-dependencies/pom.xml"><img src="https://img.shields.io/badge/Javalin-6.7.0-1C60D3" alt="Javalin 6.7.0"></a>
  <a href="https://github.com/ddd-4-java/ddd4j-javalin/actions/workflows/ci.yml?query=branch%3Afeature%2F6.7.x"><img src="https://github.com/ddd-4-java/ddd4j-javalin/actions/workflows/ci.yml/badge.svg?branch=feature%2F6.7.x" alt="GitHub CI feature/6.7.x"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> ·
  <a href="#quickstart">Quickstart</a> ·
  <a href="#integration">Integration</a> ·
  <a href="#samples">Orders</a> ·
  <a href="#stores">Persistence</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#configuration">Configuration</a> ·
  <a href="#modules">Modules</a> ·
  <a href="#versions">Versions</a> ·
  <a href="#tests">Tests</a> ·
  <a href="#docs">Docs</a>
</p>

**DDD4J Javalin** connects [DDD4J](https://github.com/ddd-4-java/ddd4j) domain models to [Javalin](https://javalin.io/). Define routes in Java and inject application services with [Guice](https://github.com/google/guice). The order example reads a quote, checks availability and saves the order in one transaction. Switch repositories and send the same HTTP requests.

<p align="center">
  <img src="assets/ddd4j-javalin-layers.svg" width="100%" alt="A Javalin application defines HTTP routes and transactions. DDD4J Javalin wires domain contracts through Guice.">
</p>

**Current branch** · `feature/6.7.x` · JDK 17 · Javalin 6.7.0 · DDD4J 1.0.x · [Other versions](#versions)

To explore the business rules, [run the order example](#samples). For Spring applications, see [DDD4J Boot](https://github.com/ddd-4-java/ddd4j-boot).

<a id="quickstart"></a>

## Quickstart · Serve a route

Use JDK 17 and the bundled Maven 3.9.16 Wrapper to start a loopback server. This example needs no database. Maven must resolve DDD4J `1.0.x.20260630-SNAPSHOT` and its Easy4J dependencies. If your repository returns 401, check your local Maven settings.

From the root of this branch, install the web module and BOM. Use Bash and a fresh sibling directory named `ping-demo`.

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-bom,:ddd4j-javalin-web -am install
mkdir -p ../ping-demo/src/main/java/example
```

Save this file as `../ping-demo/pom.xml`.

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>example</groupId>
  <artifactId>ping</artifactId>
  <version>1.0.0</version>
  <properties>
    <maven.compiler.release>17</maven.compiler.release>
  </properties>
  <dependencies>
    <dependency>
      <groupId>io.ddd4j.javalin</groupId>
      <artifactId>ddd4j-javalin-web</artifactId>
      <version>6.7.x.20260630-SNAPSHOT</version>
    </dependency>
  </dependencies>
</project>
```

Save this file as `../ping-demo/src/main/java/example/Ping.java`. Javalin 6 registers routes through `config.router.mount`.

```java
package example;

import com.google.inject.Module;
import com.google.inject.multibindings.Multibinder;
import io.ddd4j.javalin.web.Ddd4jJavalinApplication;
import io.ddd4j.javalin.web.Ddd4jJavalinProperties;
import io.ddd4j.javalin.web.JavalinConfigCustomizer;

public final class Ping {
    public static void main(String[] args) {
        Ddd4jJavalinProperties web = new Ddd4jJavalinProperties();
        web.setHost("127.0.0.1");
        web.setPort(7070);
        web.setPublicPaths(new String[] {"/ping", "/health", "/health/liveness", "/health/readiness"});

        JavalinConfigCustomizer ping = (config, injector) ->
                config.router.mount(routes -> routes.get("/ping", ctx -> ctx.result("pong")));
        Module routes = binder -> Multibinder.newSetBinder(binder, JavalinConfigCustomizer.class)
                .addBinding().toInstance(ping);
        Ddd4jJavalinApplication.run(web, args, "example", routes);
    }
}
```

Run from the repository root. Maven writes the compiled classes and dependency classpath into the demo project.

```bash
./mvnw -B -ntp -f ../ping-demo/pom.xml compile dependency:build-classpath -Dmdep.outputFile=cp
java -cp "../ping-demo/target/classes:$(cat ../ping-demo/cp)" example.Ping
```

In a second terminal, call both public endpoints. Expect HTTP 200 with `pong` and `{"status":"LIVE"}` respectively. Stop the server with Ctrl+C to free port 7070.

```bash
curl -fsS http://127.0.0.1:7070/ping
curl -fsS http://127.0.0.1:7070/health/liveness
```

<a id="integration"></a>

## Integrate with an existing application

Add `io.ddd4j.javalin:ddd4j-javalin-web:6.7.x.20260630-SNAPSHOT` to an existing Maven project. For several modules, import [ddd4j-javalin-bom](ddd4j-javalin-bom/pom.xml) at the same version under `dependencyManagement` with type `pom` and scope `import`. Then declare the modules you need.

1. Register handlers with [JavalinConfigCustomizer](ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/JavalinConfigCustomizer.java). Bind services in the same Guice injector and resolve them with `injector.getInstance(...)`.
2. Pass the scan package and application modules to `run` on [Ddd4jJavalinApplication](ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinApplication.java). It returns a running Javalin instance. Your service controls the transaction boundary. Calling `app.stop()` closes the runtime.
3. Follow [Ddd4jJavalinApplicationTest](ddd4j-javalin-web/src/test/java/io/ddd4j/javalin/web/Ddd4jJavalinApplicationTest.java) to serve on a random port and assert actual HTTP responses.

<a id="samples"></a>

## Orders · Pricing, stock and payment retries

Run from the repository root with Docker, OpenSSL and curl. The `basic` entry uses MyBatis-Plus. The [launcher](ddd4j-javalin-samples/run-local.sh) starts an isolated `mysql:8.0.36` container with random credentials and a loopback database port. Ctrl+C removes the container and its data.

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-sample-basic -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh basic 7070
```

### Order two lunches

Once the server starts, run all the commands in this section in a second Bash terminal. Plain and CQRS modes trust the local `X-Tenant-Id` header for this demo only.

```bash
host=http://127.0.0.1:7070
api="$host/orders/catalog"
tenant='X-Tenant-Id: north'
json='Content-Type: application/json'
goods='{"spuName":"Lunch","skuCode":"S1","skuName":"Weekday","salePriceCent":1250,"shopId":7}'
order='{"shopId":7,"items":[{"skuCode":"S1","quantity":2}]}'
curl -siS "$host/health/readiness"
curl -siS -H "$tenant" -H "$json" -d "$goods" "$api/goods/G1"
curl -siS -H "$tenant" "$api/goods?name=Lunch&page=1&size=1"
curl -siS -H "$tenant" -H "$json" -d "$order" "$api/orders/T1"
curl -siS -H "$tenant" "$api/orders/T1"
```

Readiness returns `READY`. Both creates return 201. The page has `total` equal to 1. Order `T1` is `AWAITING_PAYMENT` with two items at 1,250 cents each and `grossAmountCent` of 2500.

### Check atomic price changes and stock limits

```bash
sku="$api/goods/G1/skus"
curl -siS -H "$tenant" -H "$json" -d '{"skus":[{"skuCode":"S2","skuName":"Weekend","salePriceCent":900}]}' "$sku"
curl -siS -X PUT -H "$tenant" -H "$json" -d '{"prices":{"S1":1600,"MISSING":1}}' "$sku/prices"
curl -siS -H "$tenant" "$api/goods/G1"
curl -siS -X PUT -H "$tenant" -H "$json" -d '{"prices":{"S1":1600,"S2":800}}' "$sku/prices"
curl -siS -H "$tenant" "$api/orders/T1"
curl -siS -X PUT -H "$tenant" -H "$json" -d '{"stockMode":"LIMITED","stockLimit":2}' "$sku/S1/stock"
curl -siS -H "$tenant" "$sku/S1/stock"
curl -siS -H "$tenant" -H "$json" -d "$order" "$api/orders/T2"
```

1. The first batch contains a missing SKU and returns 404. Read `G1` to confirm that `S1` still costs 1,250 cents.
2. The second batch succeeds. The new prices are 1,600 and 800 cents. Order `T1` retains its original unit price of 1,250 cents.
3. Set the limit for `S1` to two. Order `T1` already holds both units. The stock response shows `occupied=2` and `available=0`. Creating `T2` returns 409.

### Retry payment and fulfill the order

```bash
pay="$api/orders/T1/payment"
for attempt in 1 2; do
  curl -siS -H "$tenant" -H "$json" -H 'Idempotency-Key: pay-T1' \
    -d '{"paidAmountCent":2500}' "$pay"
done
curl -siS -H "$tenant" -H "$json" -H 'Idempotency-Key: pay-T1' \
  -d '{"paidAmountCent":2501}' "$pay"
curl -siS -X POST -H "$tenant" "$api/orders/T1/fulfill"
curl -siS -H 'X-Tenant-Id: south' "$api/orders/T1"
```

Repeating the same payment key and amount returns 200 and `CONFIRMED` both times. Changing the amount to 2501 returns 409. Fulfillment sets `fulfillmentState` to `FULFILLED`. A second tenant gets 404 for `T1`. To repeat the exercise, change tenants or restart the disposable database.

<a id="stores"></a>

## Switch persistence and query modes

Stop the running instance. Select one store, build its package, then repeat the same requests. The `basic`, `cqrs`, `satoken` and `shiro` entries use MyBatis-Plus by default. Each standalone entry below binds one trade repository implementation.

```bash
store=jpa
./mvnw -B -ntp -pl ":ddd4j-javalin-sample-$store" -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh "$store" 7070
```

| `store` | Trade session | What to look for |
| --- | --- | --- |
| `mybatis` | [MybatisTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatis/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatis/MybatisTradeSession.java) | One SQL session for the header and lines |
| `mybatisplus` | [MybatisPlusTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-mybatisplus/src/main/java/io/ddd4j/javalin/sample/infrastructure/mybatisplus/MybatisPlusTradeSession.java) | Tenant-scoped aggregates and updates to changed SKUs |
| `jpa` | [JpaTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-jpa/src/main/java/io/ddd4j/javalin/sample/infrastructure/jpa/JpaTradeSession.java) | Entity mappings, pessimistic locks and rollback |
| `panache` | [PanacheTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-panache/src/main/java/io/ddd4j/javalin/sample/infrastructure/panache/PanacheTradeSession.java) | Quarkus build-time enhancement, CDI and JTA with Javalin serving HTTP |
| `r2dbc` | [R2dbcTradeSession](ddd4j-javalin-samples/ddd4j-javalin-sample-infrastructure-r2dbc/src/main/java/io/ddd4j/javalin/sample/infrastructure/r2dbc/R2dbcTradeSession.java) | A transaction per subscription with rollback and lock release on cancellation |

### Observe when the CQRS projection changes

Use a fresh instance and repeat the [first batch of order requests](#samples). Creating `T1` still returns 201. The subsequent read returns 404 because order details come from a separate projection that is refreshed explicitly.

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-sample-cqrs -am clean package -DskipTests=false -Dsurefire.skip=false
bash ddd4j-javalin-samples/run-local.sh cqrs 7070
```

In the request terminal, reuse `tenant` and `api` to rebuild and query the projection. Expect 200 and `AWAITING_PAYMENT`. After payment, rebuild it again to see `CONFIRMED`.

```bash
curl -siS -X POST -H "$tenant" "$api/projections/orders/T1"
curl -siS -H "$tenant" "$api/orders/T1"
```

<a id="architecture"></a>

## From an HTTP request to a domain event

| Layer | Source | Responsibility |
| --- | --- | --- |
| Bootstrap | [CatalogApplication](ddd4j-javalin-samples/ddd4j-javalin-sample-bootstrap/src/main/java/io/ddd4j/javalin/sample/bootstrap/CatalogApplication.java) | Select the store, identity provider and routes |
| HTTP | [JavalinCatalogRoutes](ddd4j-javalin-samples/ddd4j-javalin-sample-adapter-http/src/main/java/io/ddd4j/javalin/sample/adapter/http/javalin/JavalinCatalogRoutes.java) | Resolve the tenant, path and payload, then return an HTTP status |
| Application | [CatalogService](ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/CatalogService.java) | Coordinate quoting and order writes within a transaction |
| Domain | [GoodsSpu](ddd4j-javalin-samples/ddd4j-javalin-sample-domain/src/main/java/io/ddd4j/javalin/sample/domain/goods/model/GoodsSpu.java) | Manage SKUs, prices and stock limits |
| Queries | [CatalogOrderView](ddd4j-javalin-samples/ddd4j-javalin-sample-app/src/main/java/io/ddd4j/javalin/sample/app/projection/CatalogOrderView.java) | Build a replaceable read model from order snapshots |

On a retry the order checks the amount and key against the first confirmation. A matching request returns the same receipt and emits `TradeOrderPaymentConfirmed` only once across both calls. For event persistence and redelivery, see the separate [Order Outbox example](ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox/). It uses a different order model with in-memory and PostgreSQL configurations.

<a id="configuration"></a>

## Configuration and authentication

`run(args, basePackages, ...)` loads settings via [Ddd4jJavalinPropertiesLoader](ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinPropertiesLoader.java). In increasing priority these are classpath `application.properties`, environment variables, JVM system properties and the CLI port. The quickstart passes a properties object directly. You can still override its port with `--port 7071`.

```properties
ddd4j.web.javalin.host=127.0.0.1
ddd4j.web.javalin.port=7070
ddd4j.web.javalin.health-endpoint=true
```

For example, set `DDD4J_WEB_JAVALIN_PORT` in the environment. Use `/health/liveness` to check the process and `/health/readiness` for a 200 or 503 response. The catalog checks database availability. In production, CORS requires explicit origins and idempotency protection requires `SHARED` mode with shared storage. See [Ddd4jJavalinPropertiesValidator](ddd4j-javalin-web/src/main/java/io/ddd4j/javalin/web/Ddd4jJavalinPropertiesValidator.java).

### Choose one identity provider

| Provider | Example or module | Behavior |
| --- | --- | --- |
| Sa-Token | [`satoken`](ddd4j-javalin-samples/ddd4j-javalin-sample-satoken/) | Session authorization and revocation at logout |
| Shiro | [`shiro`](ddd4j-javalin-samples/ddd4j-javalin-sample-shiro/) | Restore the thread-bound subject after every request |
| Native JWT | [`auth-jwt`](ddd4j-javalin-samples/ddd4j-javalin-sample-auth-jwt/README.md) | Verify bearer tokens locally. Discarding a token leaves other valid copies usable |
| OIDC | [`auth-oidc`](ddd4j-javalin-auth/ddd4j-javalin-auth-oidc/) | Standalone compatibility module using remote JWKS |

Run `satoken` and `shiro` separately using the [catalog guide](ddd4j-javalin-samples/README.md). The launcher prompts for distinct passwords for two temporary accounts. The authenticated principal supplies the tenant. Demo sessions are in memory and expire on restart.

**Migration** Replace `auth-security` and `sample-auth-security` with `auth-jwt` and `sample-auth-jwt` respectively. Move from Spring SecurityContext bridging to bearer validation and `SubjectKit`. PF4J keeps its Maven coordinates. Use `ExtensionPoint` and Javalin `Context` for extensions. Spring proxy and HTTP types are no longer transitive dependencies.

<a id="modules"></a>

## Maven modules

| Module | When to use it |
| --- | --- |
| [`ddd4j-javalin-bom`](ddd4j-javalin-bom/pom.xml) · [`ddd4j-javalin-dependencies`](ddd4j-javalin-dependencies/pom.xml) | Manage adapter and third-party versions |
| [`ddd4j-javalin-ddd`](ddd4j-javalin-ddd/pom.xml) · [`ddd4j-javalin-core`](ddd4j-javalin-core/pom.xml) | Use domain types and the Guice runtime |
| [`ddd4j-javalin-web`](ddd4j-javalin-web/pom.xml) | Start Javalin, customize routes and manage request scope |
| [`ddd4j-javalin-data`](ddd4j-javalin-data/pom.xml) · [`ddd4j-javalin-cache`](ddd4j-javalin-cache/pom.xml) | Wire persistence, data access policies and caching |
| [`ddd4j-javalin-auth`](ddd4j-javalin-auth/pom.xml) | Choose identity adapters and license checks |
| [`ddd4j-javalin-mq`](ddd4j-javalin-mq/pom.xml) | Select a messaging client and verify delivery |
| [`ddd4j-javalin-extensions`](ddd4j-javalin-extensions/pom.xml) | Integrate PF4J, QLExpress, QR codes or file validation |
| [`ddd4j-javalin-testcontainers`](ddd4j-javalin-testcontainers/pom.xml) · [`ddd4j-javalin-test-transport`](ddd4j-javalin-test-transport/pom.xml) | Use containers and Docker client transport in tests |
| [`ddd4j-javalin-parent`](ddd4j-javalin-parent/pom.xml) · [`ddd4j-javalin-samples`](ddd4j-javalin-samples/pom.xml) | Explore build conventions and runnable applications |

<a id="versions"></a>

## Compatibility matrix

| Branch | JDK | Javalin | Jetty | Guice | DDD4J | Maven Wrapper |
| --- | --- | --- | --- | --- | --- | --- |
| [`feature/6.7.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/6.7.x) | 17 | 6.7.0 | 11.0.26 | 5.1.0 | 1.0.x | 3.9.16 |
| [`feature/7.1.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.1.x) | 17 | 7.1.0 | 12.1.13 | 7.0.0 | 2.0.x | 3.9.16 |
| [`feature/7.2.x`](https://github.com/ddd-4-java/ddd4j-javalin/tree/feature/7.2.x) | 21 | 7.2.3 | 12.1.13 | 7.0.0 | 3.0.x | 4.0.0-rc-6 |

The 6.7.x and 7.1.x branches use Maven 3 and `<modules>`. The 7.2.x branch uses Maven 4, `<subprojects>` and POM 4.1.0. The table describes the standalone adapter. The examples inside the DDD4J repository have their own version matrix.

> **Jetty 11 risk** HTTP and WebSocket components remain on 11.0.26. Known issues include CVE-2026-2332 and CVE-2026-10050. Review the [Jetty advisories](https://jetty.org/security.html) and enabled components before deployment. If you have access to a maintained build, update `jetty11.version` consistently and repeat verification.

<a id="tests"></a>

## Build and test

For the full suite, prepare Docker, Python 3 and a dedicated local Redis instance. Set `TEST_REDIS_PORT` to its port. Inspect the default JWT_SIMPLE Sa-Token result first.

```bash
python3 -B -m unittest discover -s scripts -p 'test_*.py'
python3 scripts/check_no_records.py
./mvnw -B -ntp clean verify -Pjavalin-integration-tests \
  -DskipTests=false -Dsurefire.skip=false -DskipITs=false \
  -Dddd4j.test.redis.port="${TEST_REDIS_PORT:?}"
python3 scripts/verify_satoken_redis.py
python3 scripts/verify_mq_it.py
python3 scripts/verify-catalog-samples.py --reports
```

Save the JWT results before this separate Session check, which replaces the test reports.

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-auth-satoken -am test \
  -DskipTests=false -Dsurefire.skip=false -Dtest=SaTokenHttpRedisTest \
  -Dsurefire.failIfNoSpecifiedTests=false -Dddd4j.test.satoken.session=true \
  -Dddd4j.test.redis.port="${TEST_REDIS_PORT:?}"
```

Save integration evidence before running quality checks. Supply `NVD_API_KEY` through the environment when needed.

```bash
./mvnw -B -ntp clean verify -Pquality \
  -DskipTests=false -Dsurefire.skip=false \
  -Dddd4j.test.redis.port="${TEST_REDIS_PORT:?}"
python3 scripts/verify_satoken_redis.py
```

The full build repackages the samples. See the [catalog checks](scripts/verify-catalog-samples.py) for the storage isolation rules across the nine entry points. To investigate Kafka alone, add `-pl :ddd4j-javalin-mq-kafka -am` to the integration command and run `python3 scripts/verify_mq_it.py --broker kafka` afterwards.

Inspect JaCoCo coverage, high-priority SpotBugs findings and the OWASP report. Dependency-Check in `quality` uses `failBuildOnCVSS=11` for reporting. Analyzer failures still block the build. The [weekly workflow](.github/workflows/weekly-dependencies.yml) applies the separate CVSS 7 threshold in the [branch policy](.github/dependency-policy.json).

[GitHub CI](.github/workflows/ci.yml) builds the packages and uses Redis to verify login, renewal, revocation and tenant isolation. Nine jobs then check Kafka, RabbitMQ, ActiveMQ, Pulsar, NATS, SQS, Redis Stream, MQTT and RocketMQ. Each requires a send/receive report. SQS uses LocalStack. ONS and TDMQ need cloud resources. The known Mica MQTT issue is tracked separately.

RabbitMQ also checks negative acknowledgments and redelivery. Redis Stream checks recovery of pending messages. The [Sa-Token checks](scripts/verify_satoken_redis.py) inspect named cases and the runtime classpath, including matching jdk18on versions of Bouncy Castle `bcprov`, `bcpkix` and `bcutil`. See also the [dedicated integration workflow](.github/workflows/integration-it.yml).

<a id="docs"></a>

## Documentation and community

[Architecture](docs/architecture.md) · [Request lifecycle](docs/javalin-flow.md) · [Version selection](docs/javalin-version-matrix.md) · [Catalog examples](ddd4j-javalin-samples/README.md) · [Test containers and images](docs/testcontainers-guide.md) · [Design history](docs/superpowers/)

This project is in **internal beta**. Before release, check upstream artifacts, a clean-cache build, external services and deployment settings against the [release guide](RELEASE.md) and [production criteria](docs/superpowers/specs/2026-08-16-production-readiness-design.md).

### Contributing

Include the branch, JDK, reproduction commands and sanitized expected and actual results in [issues](https://github.com/ddd-4-java/ddd4j-javalin/issues). Target the matching maintenance branch and include a regression test in your [pull request](https://github.com/ddd-4-java/ddd4j-javalin/pulls).

### License

[Apache License 2.0](LICENSE)

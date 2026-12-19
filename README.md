# DDD4J Javalin

[DDD4J](https://github.com/ddd-4-java/ddd4j) 的 [Javalin](https://javalin.io/) 适配器。应用定义 HTTP 路由和业务事务，[Google Guice](https://github.com/google/guice) 负责装配仓储、命令总线和领域事件发布器。

<p align="center">
  <img src="assets/ddd4j-javalin-layers.svg" width="100%" alt="Javalin 应用定义路由和事务，DDD4J Javalin 通过 Guice 装配适配器，DDD4J 提供领域接口。">
</p>

**当前分支** · `feature/6.7.x` · Javalin 6.7.0 · JDK 17 · DDD4J 1.0.x · [商品交易示例](ddd4j-javalin-samples/README.md)

## 项目定位

本项目使用 DDD4J 的 Guice 运行时接入 Javalin。领域模型负责业务规则，应用通过适配器接入数据库和消息系统。使用 Spring Boot 的项目请参阅 [DDD4J Boot](https://github.com/ddd-4-java/ddd4j-boot)。

## 核心设计原则

1. **不引入 Spring** —— DI 容器统一为 Google Guice。
2. **不引入注解路由** —— 使用 Javalin 的路由 API 在应用启动时注册处理器。
3. **静态门面优先** —— `SubjectKit.login() / getSubject() / hasPermission()` 代替框架 API。
4. **ddd4j 核心 100% 复用** —— javalin 适配层只是 Guice Module 包装,不重新造底层。
5. **测试双轨** —— 单元测试用 H2 / Mockito / In-Memory;集成测试用 Testcontainers。

## 能力矩阵 (对齐 ddd4j-boot 状态)

| 能力                                        | ddd4j-boot 对标                       | ddd4j-javalin 模块                                  | 状态    |
|---------------------------------------------|---------------------------------------|-----------------------------------------------------|---------|
| **Web 启动入口**                            | `ddd4j-boot-web-webmvc`               | `ddd4j-javalin-web` (`Ddd4jJavalinApplication.run`) | ✅      |
| **Web 配置**                                | `Ddd4jWebMvcProperties`               | `Ddd4jJavalinProperties` (`ddd4j.web.javalin.*`)    | ✅      |
| **Javalin 测试基类**                        | `MockMvc` / `WebTestClient`           | `JavalinTestFixture` (`app.start(0)` + HttpClient)  | ✅      |
| **Cache**                                   | `Ddd4jCacheAutoConfiguration`         | 直接复用 `ddd4j-cache` 的 `CacheKit`                | ✅      |
| **MyBatis-Plus**                            | `Ddd4jMybatisAutoConfiguration`       | `Ddd4jMybatisJavalinModule` (H2 + MySQL IT)         | ✅      |
| **API 操作日志**                            | `Ddd4jApiLogAspectAutoConfiguration`  | `Ddd4jApiLogJavalinModule`                          | ✅      |
| **外部数据源(IP/天气)**                     | `Ddd4jExternalAutoConfiguration`      | `Ddd4jExternalJavalinModule`                        | ✅      |
| **数据权限**                                | `Ddd4jDataScopeAutoConfiguration`     | `Ddd4jDataScopeJavalinModule`                       | ✅      |
| **JPA/Hibernate**                           | `ddd4j-boot-data-jpa`                 | `Ddd4jJpaJavalinModule` (PostgreSQL IT 占位)        | ✅      |
| **License**                                 | `DefaultLicenseAutoConfiguration`     | `Ddd4jLicenseJavalinModule`                         | ✅      |
| **Sa-Token**                                | `SaTokenEnhanceAutoConfiguration`     | `Ddd4jSaTokenJavalinModule` (Keycloak IT)           | ✅      |
| **原生 JWT** | 本地验签或业务解析器 | Ddd4jJwtJavalinModule | ✅ |
| **Apache Shiro**                            | `ShiroEnhanceAutoConfiguration`       | `Ddd4jShiroJavalinModule` (Keycloak IT)             | ✅      |
| **MQ 14 broker**                            | `ddd4j-boot-mq-*`                     | `ddd4j-javalin-mq-*` (Testcontainers IT)            | ✅      |
| **二维码**                                  | `Ddd4jQrCodeBootAutoConfiguration`    | `Ddd4jQrCodeJavalinModule`                          | ✅      |
| **QLExpress 规则**                          | `Ddd4jQLExpressBootAutoConfiguration` | `Ddd4jQLExpressJavalinModule`                       | ✅      |
| **文件上传校验（Validator）**               | javalin 独有                          | `ddd4j-javalin-extension-validation`                | ✅      |
| **akka / excel / jackson / monitor** | 各 `Ddd4j*BootAutoConfiguration`      | 占位 pom                                            | ⚠️ 待补 |

## Testcontainers 集成测试镜像

| 类别 | 镜像（钉版） | Module |
|---|---|---|
| RDBMS | `mysql:8.0.46` / `postgres:16.15-alpine` / `mariadb:11.8.9` | `ddd4j-javalin-testcontainers` |
| NoSQL | `mongo:7.0.43` / `redis:7.4.11-alpine` | `ddd4j-javalin-testcontainers` |
| MQ | `confluentinc/cp-kafka:7.5.0` / `rabbitmq:3.13.7-management-alpine` / `apache/activemq-artemis:2.39.0` / `apache/rocketmq:5.3.2` / `apachepulsar/pulsar:3.2.0` / `nats:2.15.0-alpine` / `eclipse-mosquitto:2.0.22` / `localstack/localstack:3.4.0` | `ddd4j-javalin-testcontainers` |
| Auth | `quay.io/keycloak/keycloak:26.2.5` | `ddd4j-javalin-testcontainers` |
| HTTP Mock | `wiremock/wiremock:3.5.4` | `ddd4j-javalin-testcontainers` |

镜像出处统一参考 [Testcontainers 模块目录](https://testcontainers.com/modules/)（rocketmq 无模块页，按 Docker Hub 官方镜像页核对），全部为固定补丁标签，禁止 `latest`。

## 跑集成测试

[本地验收](#本地验收)包含全量命令、Redis 参数、消息用例和示例运行包检查。执行单测也需要 Docker。

## 模块结构

```
ddd4j-javalin/
├── ddd4j-javalin-bom                    # 版本 BOM
├── ddd4j-javalin-dependencies           # 第三方依赖管理
├── ddd4j-javalin-ddd                    # DDD 基础入口(fuinorg + ddd4j-core)
├── ddd4j-javalin-web                    # Web 启动入口(★新增)
├── ddd4j-javalin-testcontainers         # Testcontainers 基础设施(★新增)
├── ddd4j-javalin-cache                  # 缓存桥接(CacheKit)
├── ddd4j-javalin-data/                  # 数据层
│   ├── ddd4j-javalin-data-mybatisplus
│   ├── ddd4j-javalin-data-jpa           # ★从空壳补完
│   ├── ddd4j-javalin-data-panache
│   ├── ddd4j-javalin-data-crypto
│   ├── ddd4j-javalin-data-logs          # ★从空壳补完
│   ├── ddd4j-javalin-data-external      # ★从空壳补完
│   └── ddd4j-javalin-data-datascope     # ★从空壳补完
├── ddd4j-javalin-auth/                  # 鉴权层
│   ├── ddd4j-javalin-auth-license       # ★从空壳补完
│   ├── ddd4j-javalin-auth-satoken
│   ├── ddd4j-javalin-auth-jwt
│   └── ddd4j-javalin-auth-shiro
├── ddd4j-javalin-mq/                    # 14 个 MQ broker
│   ├── ddd4j-javalin-mq-core
│   ├── ddd4j-javalin-mq-{activemq,disruptor,kafka,rabbitmq,rocketmq,pulsar,nats,mqtt,mqtt-mica,sqs,redis-stream,ons,tdmq}
├── ddd4j-javalin-extensions/            # 扩展模块
│   ├── ddd4j-javalin-extension-qrcode
│   ├── ddd4j-javalin-extension-qlexpress # ★从空壳补完
│   ├── ddd4j-javalin-extension-validation  # ★文件上传校验
│   └── ddd4j-javalin-extension-{akka,excel,jackson,monitor}   # 仍为空
├── ddd4j-javalin-parent                 # Sample parent
└── ddd4j-javalin-samples/               # 示例
    ├── ddd4j-javalin-sample-{client,domain,app,adapter-http,bootstrap,testkit}
    ├── ddd4j-javalin-sample-infrastructure-{common,jpa,mybatis,mybatisplus,panache,r2dbc}
    ├── ddd4j-javalin-sample-{basic,cqrs,satoken,shiro}
    ├── ddd4j-javalin-sample-{jpa,mybatis,mybatisplus,panache,r2dbc}
    ├── ddd4j-javalin-sample-order-outbox            # 内存与 PostgreSQL 两套装配
    ├── ddd4j-javalin-sample-mybatis-testcontainers  # MyBatis-Plus 真实数据库回归
    └── ddd4j-javalin-sample-auth-{satoken,jwt,shiro}
```

从[商品交易示例](ddd4j-javalin-samples/README.md)开始。指南包含四种业务模式、JPA、MyBatis、MyBatis-Plus、Panache、R2DBC、分页、批量改价、库存、
租户隔离、事务回滚、事件与投影验证，以及旧版 Outbox 共享源码的来源。

## 一键启动

```java
public class MyApplication {
    public static void main(String[] args) {
        Ddd4jJavalinApplication.run(
            args,                              // 标准 CLI 参数: --port 9090 或裸端口
            "io.example.myapp",                // DDD 注解扫描 base package
            new MyGuiceModule(),               // 业务 Module
            new Ddd4jSaTokenJavalinModule(),   // 鉴权 Module
            new Ddd4jMybatisJavalinModule(ds)  // 数据 Module
        );
    }
}
```

## 一行集成测试

> `JavalinTestFixture` 位于 `io.ddd4j.javalin.testcontainers.web`（`ddd4j-javalin-testcontainers` 模块，test scope 依赖）。

```java
class MyIT extends JavalinTestFixture {
    @Container static MySQLContainer<?> MYSQL = new MySqlTestContainerFixture().newContainer();

    @Override protected String[] basePackages() { return new String[]{"io.example.myapp"}; }

    @Test void shouldGreet() throws Exception {
        HttpResponse<String> r = http(HttpRequest.newBuilder(url("/hello")).GET().build());
        assertThat(r.statusCode()).isEqualTo(200);
    }
}
```

## 三分支版本矩阵（2026-09 定版）

| ddd4j-javalin 分支 | 本项目版本                | ddd4j                     | Javalin | Maven / POM                         | JDK |
|--------------------|---------------------------|---------------------------|---------|-------------------------------------|-----|
| `feature/6.7.x`    | `6.7.x.20260630-SNAPSHOT` | `1.0.x.20260630-SNAPSHOT` | `6.7.0` | Maven 3 / `4.0.0` / `<modules>`     | 17  |
| `feature/7.1.x`    | `7.1.x.20260630-SNAPSHOT` | `2.0.x.20260630-SNAPSHOT` | `7.1.0` | Maven 3 / `4.0.0` / `<modules>`     | 17  |
| `feature/7.2.x`    | `7.2.x.20260630-SNAPSHOT` | `3.0.x.20260630-SNAPSHOT` | `7.2.3` | Maven 4 / `4.1.0` / `<subprojects>` | 21  |

`feature/7.1.x` 必须保持 Maven 3：它消费的 ddd4j 2.0.x 仍是 Maven 3 模型。只有消费 ddd4j 3.0.x 的 `feature/7.2.x` 使用
Maven 4。

## 生产就绪状态

当前阶段为 **internal beta**。按目标提交分别核对 GitHub Actions、本地全量验证和质量报告。生产环境的凭据、外部消息服务、正式制品与部署仍需单独验收。

本分支保留 Javalin 6.7.0，使用 Apache Shiro 3.0.2 和 MySQL Connector/J 26.10.0。Jetty HTTP 与 WebSocket 统一到 11.0.26，修复了 CVE-2025-5115。**此版本仍有已知安全风险**，包括 CVE-2026-2332 和 CVE-2026-10050。部署前请核对 [Jetty 安全公告](https://jetty.org/security.html) 和实际启用的组件。若使用维护版 Jetty 11，须在具备制品访问权限的环境中统一更新 `jetty11.version`，复核打包依赖并重新执行完整验证。

### GitHub Actions

三条维护线的推送、PR 和手动 CI 都先用对应分支的 JDK 与 Maven Wrapper 执行 `clean package`，再由九个独立的 Docker 作业执行 `clean verify`。单测和打包限时 30 分钟，每个消息作业限时 45 分钟，单项失败不取消其他作业。独立的 `Integration Tests` 工作流还保留手动、工作流文件变更和每周定时触发。

Kafka、RabbitMQ、ActiveMQ、Pulsar、NATS、SQS、Redis Stream、MQTT、RocketMQ 均须通过 Guice 装配和发布消费往返。RabbitMQ 还须验证拒绝确认和重投，Redis Stream 还须验证待处理消息恢复。缺少报告、错配、缺少具名用例、失败或跳过均会阻断对应作业。

打包作业启动独立 Redis，执行 Sa-Token 的 JWT_SIMPLE 登录、授权、续期、吊销、租户隔离和审计测试。脚本检查 Surefire 报告中的具名场景、运行模式和实际类路径。缺少测试、跳过、失败或 Bouncy Castle 的 bcprov、bcpkix、bcutil 三个 jdk18on 组件版本不一致都会阻断 CI。依赖管理沿用本线父 POM 的 `bcprov.version`。

### 本地验收

先准备可用的 Docker、Maven 私服配置和仅供测试的本地 Redis。设置 `TEST_REDIS_PORT` 为该实例的端口。JPA 单测也会启动 MySQL 容器。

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

两轮完整验收均使用默认 JWT_SIMPLE 模式。另行验证 Session 模式时，单独执行以下命令，避免用 Session 结果代替 JWT 签名回归。该命令会刷新 Sa-Token 测试报告，请在核对完对应的 JWT 报告后执行。

```bash
./mvnw -B -ntp -pl :ddd4j-javalin-auth-satoken -am test \
  -DskipTests=false -Dsurefire.skip=false -Dtest=SaTokenHttpRedisTest \
  -Dsurefire.failIfNoSpecifiedTests=false -Dddd4j.test.satoken.session=true \
  -Dddd4j.test.redis.port="${TEST_REDIS_PORT:?}"
```

单独检查一个消息模块时，例如 Kafka，可用 `-pl :ddd4j-javalin-mq-kafka -am` 限定上述 Maven 命令，再执行 `python3 scripts/verify_mq_it.py --broker kafka`。全量执行还会验证生产模式启动和九个交易示例入口。ONS、TDMQ 需要外部云服务，Mica MQTT 有已登记的客户端缺陷，三者保留原有禁用标记。

### 质量报告

在保存集成测试报告后单独执行以下命令。根 POM 与每周依赖检查统一使用 Dependency-Check 13.0.0。可通过环境变量 `NVD_API_KEY` 提供 API 密钥，或使用 Dependency-Check 的 `nvdDatafeedUrl` 指定 NVD 数据源。不同主版本的扫描器需使用独立的缓存目录。

```bash
./mvnw -B -ntp clean verify -Pquality \
  -DskipTests=false -Dsurefire.skip=false \
  -Dddd4j.test.redis.port="${TEST_REDIS_PORT:?}"
python3 scripts/verify_satoken_redis.py
```

在执行测试的模块核查 `target/jacoco.exec` 和 `target/site/jacoco/jacoco.xml`。在包含生产代码的模块核查 `target/spotbugsXml.xml`，并核对 `target/dependency-check/` 下的 HTML、JSON 和依赖清单。未执行测试的模块不能按已覆盖计算。

`quality` 保留 SpotBugs 的 Max / Low 分析设置，报告所有优先级，高优先级告警或分析错误阻断构建。OWASP 分析异常阻断构建，既有 `failBuildOnCVSS=11` 仅报告漏洞。每周依赖维护另按 [分支策略](.github/dependency-policy.json) 的 CVSS 7 阈值检查。查看构建结果时须同时审查发现项和数据源可用性。

正式发布前仍需核对上游 DDD4J 对应版本的 Verify / Deploy 与空 Maven 仓库消费结果。详见 [发布手册](RELEASE.md) 和 [生产就绪设计](docs/superpowers/specs/2026-08-16-production-readiness-design.md)。

## 详细文档

- [docs/architecture.md](docs/architecture.md) — 架构与模块关系
- [docs/javalin-version-matrix.md](docs/javalin-version-matrix.md) — Javalin 版本 × JDK 基线矩阵（选型依据与维护规则）
- [docs/javalin-flow.md](docs/javalin-flow.md) — 请求生命周期
- [docs/testcontainers-guide.md](docs/testcontainers-guide.md) — 集成测试镜像与等待策略

## 规划与历史（superpowers）

按 SDD（Spec-Driven Development）流程，所有新需求的设计、计划、状态报告统一在 `docs/superpowers/`：

- `docs/superpowers/specs/YYYY-MM-DD-<topic>-design.md` —— 设计文档
- `docs/superpowers/plans/YYYY-MM-DD-<topic>.md` —— 实施计划（checkbox 跟踪）
- `docs/superpowers/reports/YYYY-MM-DD-status.md` —— 真实状态报告

主要历史：

- [
  `specs/2026-07-29-javalin-capability-matrix-design.md`](docs/superpowers/specs/2026-07-29-javalin-capability-matrix-design.md) —
  能力矩阵对齐设计
- [`plans/2026-07-29-javalin-capability-matrix.md`](docs/superpowers/plans/2026-07-29-javalin-capability-matrix.md) —
  实施计划（4 阶段 + 容器级 IT 验收）
- [
  `specs/2026-07-30-testcontainers-foundation-design.md`](docs/superpowers/specs/2026-07-30-testcontainers-foundation-design.md) —
  Testcontainers Fixture 设计
- [
  `specs/2026-08-04-container-it-roundspec-design.md`](docs/superpowers/specs/2026-08-04-container-it-roundspec-design.md) —
  容器级 IT 真实 round-trip 修复设计
- [`reports/2026-08-05-status.md`](docs/superpowers/reports/2026-08-05-status.md) — 当前真实状态

## 许可证

Apache 2.0

### 三线测试基线实测（2026-09-03）

| 档位       | 测试数 | 说明                                                                      |
|------------|--------|---------------------------------------------------------------------------|
| 低档 6.7.x | 60     | 全模块解锁，与中/高档共享模块测试数一致                                   |
| 中档 7.1.x | 67     | +7 来自 5 个 core 2.0.x 专有模块（datascope/external/jpa/logs/qlexpress） |
| 高档 7.2.x | 60     | 与低档一致，5 个模块在 core 3.0.x 已移除（结构正确差异）                  |

**7 个测试差异解释**：5 个 core 2.0.x 专有模块（datascope/external/jpa/logs/qlexpress）在 7.1.x 上有测试，在 7.2.x
上模块已删除——这是正确的结构差异，不是测试遗漏。共享模块（auth/mq/web/core/cache 等）测试数逐模块对齐一致。

### 三线测试基线实测（2026-09-03，最终）

| 档位       | 测试数 | 说明                                                                |
|------------|--------|---------------------------------------------------------------------|
| 低档 6.7.x | 75     | surefire 解锁 + web J6 API 修复 + auth-core                         |
| 中档 7.1.x | 67     | auth-core + 5 模块 surefire 解锁；+7 来自 core 2.0.x 专有模块       |
| 高档 7.2.x | 60     | auth-core + surefire 解锁；5 个模块在 core 3.0.x 已移除（结构差异） |

**15 个测试差异解释**：

- 6.7.x vs 7.x 差异（75 vs 60/67）：6.7.x 包含更多模块（panache、testcontainers 额外测试等）
- 7.1.x vs 7.2.x 差异（67 vs 60）：5 个 core 2.0.x 专有模块（datascope/external/jpa/logs/qlexpress）在 3.0.x 已正确删除
- 共享模块测试数逐模块一致


## 不依赖 Spring 的认证和插件迁移

- 选择 Sa-Token、Shiro 或 [原生 JWT](ddd4j-javalin-samples/ddd4j-javalin-sample-auth-jwt/README.md)。每个应用只注册一个主体提供方。独立 OIDC 兼容入口继续支持远程 JWKS。
- 原 auth-security 和 sample-auth-security 已分别替换为 auth-jwt 和 sample-auth-jwt。原 Spring SecurityContext 桥接需迁移到 Bearer 请求校验和 SubjectKit。JWT 为无状态令牌，客户端丢弃令牌不会撤销仍在有效期内的副本。
- ddd4j-javalin-extension-pf4j 保持 POM 坐标，直接引入 org.pf4j 的插件管理、扩展点及加载 API。上游依赖 Spring 的 CglibProxy 和基于 RequestEntity、ResponseEntity 的接口不再传递提供。迁移时使用 PF4J ExtensionPoint 和 Javalin Context。

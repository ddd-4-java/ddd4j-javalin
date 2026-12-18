# ddd4j-javalin 三分支收敛与验证设计

- **日期**：2026-09-07
- **状态**：待实施（设计已在会话中批准，待文件审阅）
- **目标**：将 `feature/6.7.x`、`feature/7.1.x`、`feature/7.2.x` 分别收敛到 ddd4j
  1.0.x、2.0.x、3.0.x，并以版本解析、单元测试、Testcontainers round-trip 和 GitHub Actions 形成可复验的三线证据。
- **规格事实源**：本文件；历史能力矩阵、Testcontainers 和生产就绪文档作为背景资料，不覆盖本文件的三线版本约束。

## 1. 背景与现状

本仓库已有较完整的 Guice + Javalin 适配实现、共享 Testcontainers Fixture、MQ round-trip IT 和三个版本分支，但正式分支尚未形成一致、可构建、可由
CI 复验的版本矩阵。

2026-09-07 只读审计确认：

| 分支            | 当前问题                                                                                                                                                                                                                        |
|-----------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `feature/6.7.x` | 正式分支仍指向 `ddd4j 2.0.x.20260730-SNAPSHOT`；完成 1.0.x 改挂和兼容桥的成果位于 `opt/retarget-1.0.x`，尚未收敛进正式分支；`javalin.version=7.2.2` 仅用于父 BOM 解析、实际依赖另由 `javalin6.version=6.7.0` 覆盖，表达不清晰。 |
| `feature/7.1.x` | 指向过期的 `ddd4j 2.0.x.20260730-SNAPSHOT`；错误使用 Maven 4 `modelVersion 4.1.0` 和 `<subprojects>`；CI workflow 仍监听 `feature/7.2.x`，因此本分支没有 Actions 运行记录。                                                     |
| `feature/7.2.x` | ddd4j/Javalin/项目版本声明正确；Maven 4 聚合结构正确；独立 IT workflow 仍使用 JDK 17，而 ddd4j 3.0.x 基线要求 JDK 21；最新 CI 在上游 3.0.x 父 POM 解析阶段失败。                                                                |

上游 ddd4j 1.0.x、2.0.x 已出现成功 deploy 记录；3.0.x 最新 deploy 尚未成功。上游发布状态必须作为 7.2.x 远程消费验证的前置证据，不能以本地
Maven 缓存代替。

## 2. 目标版本矩阵

| ddd4j-javalin 分支 | 项目版本                  | Javalin | ddd4j                     | Maven 模型                          | 构建 JDK                   |
|--------------------|---------------------------|---------|---------------------------|-------------------------------------|----------------------------|
| `feature/6.7.x`    | `6.7.x.20260630-SNAPSHOT` | `6.7.0` | `1.0.x.20260630-SNAPSHOT` | Maven 3 / `4.0.0` / `<modules>`     | JDK 17（消费 Java 8 core） |
| `feature/7.1.x`    | `7.1.x.20260630-SNAPSHOT` | `7.1.0` | `2.0.x.20260630-SNAPSHOT` | Maven 3 / `4.0.0` / `<modules>`     | JDK 17                     |
| `feature/7.2.x`    | `7.2.x.20260630-SNAPSHOT` | `7.2.3` | `3.0.x.20260630-SNAPSHOT` | Maven 4 / `4.1.0` / `<subprojects>` | JDK 21                     |

### 2.1 强制约束

1. 使用 ddd4j 1.0.x 或 2.0.x 的分支必须采用 Maven 3 模型：命名空间/POM schema `4.0.0`、`modelVersion 4.0.0`、聚合元素
   `<modules>/<module>`。
2. 使用 ddd4j 3.0.x 的分支必须采用 Maven 4 模型：命名空间/POM schema `4.1.0`、`modelVersion 4.1.0`、聚合元素
   `<subprojects>/<subproject>`。
3. `feature/7.1.x` 不允许保留 Maven 4 wrapper、`4.1.0` schema 或 `<subprojects>`。
4. 每条分支只能声明一个清晰的 Javalin 运行版本；6.7.x 不得再用 `javalin.version=7.2.2` 表示一个非运行时版本。
5. 不使用 Git worktree，不创建新 worktree，不以已有 worktree 作为实现或验证目录。
6. 不覆盖 `ddd4j-boot` 当前未提交修改；该仓库仅作为能力参考。
7. 未经单独授权不 push；跨正式分支应用变更前需要可追踪的本地提交，因此在进入跨分支阶段前单独确认本地 commit 授权。

## 3. 收敛策略

采用“候选成果收敛”方案，保留已有验证过的实现，避免重新实现相同能力。

### 3.1 feature/6.7.x

以 `opt/retarget-1.0.x` 为 1.0.x 兼容候选基线，逐项吸收正式 `feature/6.7.x` 在候选分叉后新增的 Web、auth-core、Surefire
和文档修复。不得直接按分支头盲目覆盖；合并前先生成提交清单和冲突矩阵，按以下类别裁决：

- **必须保留候选实现**：`ddd4j-javalin-guice-bridge`、1.0.x 缺失契约的兼容实现、Javalin 6 API 适配、1.0.x 依赖版本。
- **必须吸收正式分支实现**：后续 Web 6 API 修复、auth-core 对称性修复、测试解锁。
- **需要人工审查**：README/历史状态、被内联的核心契约、与上游 1.0.x 新部署构件重复的兼容代码。

兼容桥仅用于填补 ddd4j 1.0.x 确实不存在的能力。若新部署的 1.0.x 已提供等价公共类型，应删除重复内联实现并改为依赖上游，避免形成第二套核心。

### 3.2 feature/7.1.x

保持现有 Javalin 7.1 API 适配和 core 2.0.x 专有模块，执行以下收敛：

- `ddd4j.version` 和父 POM统一为 `2.0.x.20260630-SNAPSHOT`。
- 所有 POM 从 Maven 4 语法恢复为 Maven 3 语法。
- Maven wrapper 固定到经 ddd4j 2.0.x 验证的 Maven 3 版本。
- workflow 名称、触发分支、JDK 和注释全部改为 7.1.x/ddd4j 2.0.x，不复用错误的 7.2.x 文案。

### 3.3 feature/7.2.x

保留 Maven 4 `4.1.0/<subprojects>` 和 Javalin 7.2.3，修正 CI/IT 为 JDK 21 + Maven 4 wrapper。远程消费验证必须等待 ddd4j
3.0.x deploy 成功并可从干净 Maven 仓库解析。

## 4. 能力对齐边界

ddd4j-javalin 对齐的是 ddd4j-boot 的业务能力，不复制 Spring Boot 自动配置实现：

```mermaid
flowchart TB
    S[Samples / Consumer Contract] --> J[ddd4j-javalin Guice Modules]
    J --> W[Web lifecycle<br/>context auth idempotency errors]
    J --> D[Data<br/>MyBatis JPA crypto logs]
    J --> A[Auth<br/>Sa-Token JWT Shiro License]
    J --> Q[MQ<br/>broker clients and delivery semantics]
    J --> X[Extensions<br/>QR validation rules]
    W & D & A & Q & X --> C[对应版本 ddd4j core]
    T[Testcontainers Fixtures] --> D
    T --> A
    T --> Q
```

三线共享能力以消费者可观察行为为准：

- 应用可启动和停止，配置端口生效。
- 请求上下文、认证、访问策略、异常翻译和幂等生命周期正确闭合。
- 数据模块执行真实 CRUD/事务 round-trip。
- MQ 模块执行 publish → broker → consume → acknowledgment round-trip。
- auth 模块验证实际登录/鉴权结果，而不是只验证 Guice binding 存在。
- 分支因上游版本缺失而排除模块时，必须在矩阵中记录原因，不能用空 POM 或跳过测试冒充实现。

## 5. Testcontainers 设计

### 5.1 版本策略

本次继续使用 `testcontainers-bom 1.20.6`，避免把三分支收敛与 Testcontainers 2.x 主版本升级混为一个变更。官方 modules
目录用于确认 Java 模块类别、推荐容器类型和镜像家族；实际 tag 必须结合 ARM64、上游客户端协议和既有 round-trip 证据锁定。

### 5.2 容器矩阵

| 能力       | 容器/API                                 | 镜像基线                                     | 验证行为                         |
|------------|------------------------------------------|----------------------------------------------|----------------------------------|
| MySQL      | `MySQLContainer`                         | `mysql:8.0`                                  | schema + CRUD + transaction      |
| PostgreSQL | `PostgreSQLContainer`                    | `postgres:16-alpine`                         | outbox/数据 round-trip           |
| MariaDB    | `MariaDBContainer`                       | `mariadb:11`                                 | JDBC readiness/CRUD              |
| MongoDB    | `MongoDBContainer`                       | `mongo:7`                                    | connection + document round-trip |
| Redis      | `GenericContainer`（1.20.6 兼容）        | `redis:7-alpine`                             | ping + stream/cache round-trip   |
| Kafka      | `KafkaContainer`                         | 先保留已验证的 `confluentinc/cp-kafka:7.5.0` | publish/consume/ack              |
| RabbitMQ   | `RabbitMQContainer`                      | `rabbitmq:3.13.7-management-alpine`          | exchange/bind/publish/consume    |
| Artemis    | `GenericContainer`                       | `apache/activemq-artemis:2.39.0`             | JMS round-trip                   |
| RocketMQ   | `GenericContainer`                       | `apache/rocketmq:5.3.2`                      | nameserver+broker round-trip     |
| Pulsar     | `GenericContainer`                       | `apachepulsar/pulsar:3.2.0`                  | namespace ready + round-trip     |
| NATS       | `GenericContainer`                       | `nats:2-alpine`                              | publish/subscribe                |
| MQTT       | `GenericContainer`                       | `eclipse-mosquitto:2.0`                      | publish/subscribe                |
| SQS        | `LocalStackContainer`，若 1.20.6 API兼容 | `localstack/localstack:3.4`                  | queue/send/receive/delete        |
| Keycloak   | `KeycloakContainer` 社区模块             | `quay.io/keycloak/keycloak:24.0`             | realm/token/auth decision        |
| WireMock   | 模块或兼容 `GenericContainer`            | `wiremock/wiremock:3.5.0`                    | stubbed HTTP response            |

ONS 和 TDMQ 是托管服务，没有本地开源等价镜像，继续作为明确排除项。Mica MQTT 只有在测试方法实际带有 `@Disabled`
或以独立可观察失败记录证明不兼容时才可跳过；注释不能代替禁用机制和测试报告。

## 6. GitHub Actions 与私服配置

组织级 `MAVEN_SETTINGS_XML` 是唯一必需的私服配置输入。workflow 必须：

1. 通过 `env` 读取 secret，按原始 XML 写入权限为 `0600` 的 `~/.m2/settings.xml`。
2. 校验文件非空且是可解析 XML，但不输出内容。
3. 使用 Maven 自身的只读解析命令验证私服访问；不得再依赖未配置的 `ALIYUN_PACKAGES_USERNAME/PASSWORD` 做独立 curl 自检。
4. 6.7.x/7.1.x 使用 JDK 17 + Maven 3；7.2.x 使用 JDK 21 + Maven 4 wrapper。
5. workflow 的 `push`、`pull_request`、concurrency group 和说明必须匹配所在分支。
6. Testcontainers 矩阵默认是验收门禁；只有已登记的上游缺陷可以针对单项显式豁免，不能对整个 job 使用
   `continue-on-error: true`。

## 7. TDD 与验证门禁

### 7.1 RED

先增加可执行的分支契约验证，确保当前状态失败，至少覆盖：

- 分支名 → 项目版本 → ddd4j 版本 → Javalin 版本 → Maven 模型 → JDK 的精确映射。
- 7.1.x 出现 `4.1.0`、`<subprojects>` 或 Maven 4 wrapper 时失败。
- 7.2.x 出现 `<modules>` 或非 JDK 21 workflow 时失败。
- workflow 监听错误分支、未消费 `MAVEN_SETTINGS_XML`、整体 `continue-on-error` 时失败。
- Fixture 镜像未锁版本、IT 仅启动容器而没有业务 round-trip 断言时失败。

### 7.2 GREEN

只实施使上述契约和对应功能测试通过的最小变更。版本迁移不得顺带升级无关依赖。

### 7.3 分层验证

```mermaid
flowchart LR
    A[POM/XML 与分支契约] --> B[干净仓库解析父 POM/BOM]
    B --> C[dependency:tree 证明 Javalin/core]
    C --> D[全 Reactor 单元测试]
    D --> E[Testcontainers 分模块 IT]
    E --> F[GitHub Actions 实际运行]
    F --> G[本地/远端 SHA 对齐]
```

每层只证明自身，不得互相替代：编译通过不等于测试通过；本地缓存通过不等于远程发布可消费；workflow 文件存在不等于 Actions 绿灯。

## 8. 验收标准

1. 三条正式分支的版本矩阵与第 2 节完全一致。
2. 6.7.x/7.1.x 所有生产 POM 均为 Maven 3 模型；7.2.x 所有生产 POM 均为 Maven 4 模型。
3. `dependency:tree` 分别解析到 Javalin `6.7.0`、`7.1.0`、`7.2.3`，不存在同一分支的 Javalin 主版本混用。
4. 从隔离的临时 Maven repository 解析对应 ddd4j SNAPSHOT，证明发布产物完整，不依赖开发机旧缓存。
5. 每条分支全 Reactor 单测实际执行且零失败；报告必须包含测试数量和跳过数量。
6. 数据库、Auth、MQ Testcontainers IT 按矩阵执行真实 round-trip；每个失败有独立根因，不能整体忽略。
7. 三条分支 GitHub Actions 均产生与最终提交 SHA 对应的运行记录；必需 job 全绿。
8. 文档中的能力、版本、镜像、测试数量和已知排除项与实际代码/报告一致。
9. `git diff --check`、XML 解析和旧版本/旧聚合标签残留扫描通过。
10. 未使用或创建 Git worktree，未覆盖 `ddd4j-boot` 用户修改。

## 9. 非目标

- 不把 Testcontainers 升级到 2.x。
- 不修改 ddd4j-boot 业务实现。
- 不重写 ddd4j 三条核心分支的领域能力；若发布产物不完整，只记录并回到上游修复/deploy。
- 不为 ONS/TDMQ 构造不真实的本地替代实现。
- 不在未获得授权时 push、重写历史或删除现有分支/worktree 元数据。

## 10. 风险与对策

| 风险                                          | 对策                                                                                 |
|-----------------------------------------------|--------------------------------------------------------------------------------------|
| 6.7 候选分支内联了已由新 1.0.x 发布提供的类型 | 先做类/构件清单差分，只保留真实缺口。                                                |
| Maven SNAPSHOT 元数据缓存导致假通过           | 使用独立临时 local repository 加 `-U` 验证。                                         |
| 三分支连续修改落错分支                        | 每次写入前后记录 branch、HEAD、status；跨分支依赖本地提交检查点，不使用 worktree。   |
| 容器并行导致 ARM64/OOM 不稳定                 | 按 broker 分批串行执行；保留已有内存和 readiness 策略。                              |
| 3.0.x 尚未成功 deploy                         | 7.2.x 本地结构验证可继续，远程消费/CI 完成状态保持阻塞，直到上游 deploy 有成功证据。 |
| 私服凭据泄漏                                  | workflow 不打印 settings；另行轮换本地 remote URL 中暴露过的 Codeup 凭据。           |

## Sa-Token P1 装配验收（Javalin）

当前 JDK 21 维护线复用 Ddd4j 3.0.x 的 Sa-Token 1.46.0 安全配置。应用可选启用
会话配置，提供 Redis DAO 与 `SubjectDataProvider`，并可显式提供原生 `StpInterface`。
真实 HTTP 请求中的原生角色和权限检查使用桥接后的授权数据。凭证缺失、无效、
注销和失效会话上的续期返回 HTTP 401，角色或权限不足返回 HTTP 403。
错误响应使用 Ddd4j `R` 格式，401 响应不包含原始令牌。

用真实 Redis 验证 JWT Simple 登录、账号体系隔离、Token 映射、Account-Session、
Token-Session 和 Last-Active。显式续期返回同一 Token 并延长四个键的 TTL，
注销清理对应键，旧 Token 随后无法鉴权和续期。

通过 `Ddd4jJavalinApplication.run` 的 Guice 扩展模块参数传入
`Ddd4jSaTokenJavalinModule`。自行创建 Javalin 的应用在配置回调中调用
`Ddd4jSaTokenJavalinModule.install(config, injector)`。绑定
`SaTokenSecurityProperties` 即启用 Ddd4j 会话配置，其他原生选项可用
`SaTokenConfig` 绑定。Jetty 的请求分派在处理前设置上下文，并在处理后清理。
路由内的鉴权调用使用 `StpUtil.checkLogin`、`checkRole` 或 `checkPermission`。
Javalin 应用自行创建的异步任务不继承 Servlet 线程上的 Sa-Token 上下文。

## Sa-Token P2 数据权限与审计

- 显式启用后，登录使用服务端授权的 `AuthPrincipal`。租户来自 `profile["tenant_id"]`，
  应用与用户来自 `appId` 和 `userId`。同一账号的多次登录使用独立令牌，各自绑定 Token-Session。
- 当前请求只有在令牌有效且具备完整身份时，才能建立可信的数据上下文。通过数据权限 SPI 校验
  `tenant`、`application` 和 `user`；未知数据类型默认拒绝。
- 对照会话身份校验客户端声明的 `X-Tenant-Id`、`X-App-Id` 和 `X-User-Id`。目标冲突返回
  HTTP 403，缺失、无效或撤销的凭证访问受保护端点返回 401。
- 审计采集真实会话的三个标识、HTTP 方法、可用的注册路由或处理方法、最终响应状态。
  使用真实 HTTP 和 Redis 回归同一账号跨租户与应用的隔离、越权拒绝和审计脱敏。

通过 `Ddd4jSaTokenJavalinModule(true)` 启用，并安装 `Ddd4jDataScopeJavalinModule`。
无参认证模块保留原有登录路径。可以向数据权限模块显式传入业务策略替换默认规则。
数据查询使用 `SaTokenDataIdentity.current()` 获取可信标识。通过 Guice 绑定
`Consumer<SaTokenDataAccessAudit>` 可以接收同步 Servlet 请求的审计投影。

## 7.2.x 商品交易示例

- 使用本线 JDK 21、Javalin 7、Guice 和 DDD4J 3.0.x 的共享商品交易工件。普通、CQRS、
  Sa-Token 和 Shiro 入口共享商品、订单、支付、取消、履约及查询契约。宿主复用上游聚合、交易映射和投影，新增维护查询和限量报价按下节验收。
- HTTP 路由接入本仓运行时。普通和 CQRS 入口演示显式租户，认证入口从服务端授权的会话取租户，
  拒绝冲突声明、无权限写入及退出后的旧会话。仅允许在本机演示，缺少数据库配置时不启动。
- 用隔离的 MySQL 实例验证真实 HTTP、租户隔离、失败回滚和支付幂等，核对事件与查询结果。
  保留原内存与 PostgreSQL Outbox 契约和测试。文档列明实际进入反应堆的模块、首次运行命令、
  上游工件版本和未覆盖的适配器。各维护线独立适配，本次不发布工件或部署服务。
- MyBatis-Plus 独立示例沿用现有用户表与 JSON 契约。通过本机 HTTP 验证新增、按主键读取、
  按用户名筛选、修改及删除，使用框架的聚合仓储和声明式查询。数据源的关闭由调用方负责。

## 三条版本线的商品维护、库存与持久化

- 宿主 6.7.x、7.1.x、7.2.x 分别使用 DDD4J 1.0.x、2.0.x、3.0.x。保留各自的 Maven 模型、JDK、Servlet 和 Javalin 路由接线。交易仍使用本线共享商品、订单、明细、状态机及事件。
- 商品及订单分页按租户、名称或订单状态过滤，按稳定键排序，单页上限 100。批量查询、改名、上下架、增删规格、批量改价及逻辑删除不得跨租户。整批改价要么全部生效，要么全部回滚，历史订单保留原价快照。
- 库存沿用上游三态。限量上限与有效订单占用分开计算，禁止负库存及超卖，取消释放对应数量。并发、重复下单、失败回滚和租户隔离均须有真实存储断言。
- JPA 使用本地事务，Panache 通过真实 Quarkus 增强与 JTA，R2DBC 使用响应式连接和事务。各自执行同一商品管理契约，R2DBC 保留错误和取消信号。显式选择后端，缺失时拒绝启动。
- 各线执行相同 HTTP 正向与反向测试、构建和可运行的质量检查。独立记录生产配置、外部 CI、发布和生产验收状态，不以本地测试替代。

## 2026-12-16 独立交易示例（取代上述按业务操作分流存储的约定）

- 取 DDD4J 2.0.x 当前工作区的 client、domain、app、adapter-http、bootstrap、testkit、infrastructure-common 与五套持久化源码。在本仓使用独立坐标和包名。删除旧 catalog 的通用 SQL 层，保留原 HTTP、库存、租户和授权契约。
- 普通、CQRS、Sa-Token 和 Shiro 以 MyBatis-Plus 装配，另提供 MyBatis、MyBatis-Plus、JPA、Panache、R2DBC 五个独立入口。每个入口只有一种交易仓储，能从建档贯通分页、整批改价、下单、支付、取消和履约。Panache 必须在增强进程验证，R2DBC 订阅内绑定连接，取消回滚。
- 聚合负责改价和库存规则。同一事务锁定报价、计算有效占用并检查整单总量。取消释放，失败不留主从记录或事件。同步实现必须只有一个 SPI。运行包与 HTTP 结果均须验证，三条维护线分别执行并记录结果。

### 2026-12-16 三条维护线的 CI 与质量验收

- 三条线的 push、PR 和手动 CI 均先用本线 JDK 和 Maven Wrapper 执行全量单测并打包。保留 30 分钟时限。每个消息作业独立使用 Ubuntu 和 Docker，依赖单测作业成功，45 分钟超时，禁用矩阵快速失败。独立定时工作流保持手动、路径和定时触发。
- Kafka、RabbitMQ、ActiveMQ、Pulsar、NATS、SQS、Redis Stream、MQTT、RocketMQ 各一项。每项要求 Failsafe 报告中 Guice 装配与发布消费往返均成功。RabbitMQ 另验持久化失败后拒绝确认与重投，Redis Stream 另验待处理消息恢复。报告缺失、错配、失败、报错或跳过均阻断。继承的测试按最终执行类核对。
- 本地全量验收从 clean 开始，启用 javalin-integration-tests 和 Sa-Token Redis 会话，覆盖生产模式启动、五种持久化及九个独立入口。保留 ONS、TDMQ、Mica MQTT 的既有环境限制。
- 单独执行 quality 的 clean verify 和 SpotBugs 检查。核查 JaCoCo 执行数据、有效 XML 覆盖率、依赖检查的 HTML 与非空 JSON、SpotBugs XML 和分析错误。保持原有报告阈值，报告分析发现和验证限制。每周依赖更新的 CVSS 策略独立保留。

## 2026-12-17 依赖与质量验收

- 三条线的 `quality` 使用 OWASP Dependency-Check 13.0.0。保留扫描异常阻断、CVSS 报告策略、独立的每周阈值和 JaCoCo 检查。
- SpotBugs 以 Max / Low 生成完整报告。高优先级告警阻断构建。Panache 从网卡派生节点号失败时复用安全随机源，节点位数、序列和时间戳规则保持一致。
- 三条线的 JDBC 运行时使用 MySQL Connector/J 26.10.0。6.7.x 保留 Javalin 6.7.0，对齐 Jetty 11.0.26 和 Apache Shiro 3.0.2。Jetty 11 的公开修订版仍有已知风险，交付时保留并列明扫描发现。
- 分别验证完整集成测试、生产模式启动、消息矩阵和质量报告。检查实际解析及打包的依赖，禁止通过排除扫描项消除告警。
- RocketMQ 测试夹具从 JAR 解压无密钥的 broker.conf 后，以 0444 复制到容器。即使宿主使用 umask 077，非文件属主的 Broker 也能读取配置并完成消息往返。

## 2026-12-18 Javalin 认证和运行依赖边界

- 每周 OWASP 聚合扫描须包含子模块及测试和 provided 依赖，按指定目录输出 HTML、JSON，CVSS 7 阻断。不能将仅含根模块的扫描视为通过。
- 三条线的编译、运行、测试及 provided 依赖均不得解析 Spring Framework、Spring Boot 或 Spring Security。插件接入使用原生 PF4J。
- 用 auth-jwt 与 sample-auth-jwt 替代原 Security 模块。业务认证入口仅选 Sa-Token、Shiro 或自定义 JWT。保留独立 OIDC 兼容入口及其生产启动验收。
- JWT 示例使用本地密钥验签，不信任请求提供的身份。验证签名、算法、签发者、受众、时效和主体，覆盖认证失败、授权拒绝、请求结束身份清理和 Keycloak 容器兼容测试。
- 保留三条线的 Redis、消息矩阵、MySQL CRUD、示例、质量与周扫门禁。

# 框架工程协作规范

## Javalin 新项目与业务变更

当前 feature/7.2.x 使用 JDK 21、DDD4J 3.0.x.20260630-SNAPSHOT。先核对 [POM](pom.xml) 和[宿主样例](ddd4j-javalin-samples/README.md)。可用时读取 `ddd4j-development`。当前主仓 2.0.x 的生成模板采用 JDK 17。这里只复用其业务标准，依赖、包名、Wrapper 和接线以本仓 JDK 21 对应版本为准。

以 [订单入口](ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox/src/main/java/io/ddd4j/javalin/sample/orderoutbox/OrderController.java) 为起点。[内存装配](ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox/src/main/java/io/ddd4j/javalin/sample/orderoutbox/OrderOutboxGuiceModule.java) 与 [PostgreSQL 装配](ddd4j-javalin-samples/ddd4j-javalin-sample-order-outbox/src/main/java/io/ddd4j/javalin/sample/orderoutbox/OrderPostgresGuiceModule.java) 分别绑定同一业务需要的端口。不要根据目录存在推断某样例已列入 Maven 反应堆。

[MyBatis-Plus 模块](ddd4j-javalin-data/ddd4j-javalin-data-mybatisplus/src/main/java/io/ddd4j/javalin/data/mybatis/Ddd4jMybatisJavalinModule.java) 负责 Guice 装配。核对目标版本的 Mapper 绑定、仓储注册和会话所有者，避免把单请求的租户或会话缓存到单例。HTTP 层在所有出口恢复上下文。[运行时](ddd4j-javalin-core/src/main/java/io/ddd4j/javalin/core/lifecycle/Ddd4jJavalinRuntime.java) 的启动失败清理与业务数据库回滚应各有断言。

### 八条核心设计原则

| 编号 | 开发要求 |
|---|---|
| DDD4J-01 | **聚合根表达业务行为。** 聚合继承 `AggregateRoot<ID>` 并实现 `id()`。把状态转换和不变量放回聚合，值对象、明细和 DTO 按各自职责建模。 |
| DDD4J-02 | **声明业务查询。** 具体 Query 继承 `Query<M>`，用有值的同名属性表达普通条件。区分取首条、严格唯一、分页与投影查询。 |
| DDD4J-03 | **按表结构复用基础实体。** 先核对主键生成、租户、审计和逻辑删除，再选择技术基类。ORM 注解留在持久化行。 |
| DDD4J-04 | **复用对应的聚合仓储。** 领域端口只表达业务需求。技术接口按需继承该端口与本技术的 `*AggregateRepository`，实现类继承对应 `BaseRepositoryImpl` 并实现技术接口。 |
| DDD4J-05 | **由框架接通充血模型和充血查询。** 资源就绪后由适配器注册。同步模型按类型、查询按具体 Query 反查实例。事务局部实例只在回调内可见，响应式实例跟随订阅。 |
| DDD4J-06 | **普通 CRUD 从空实现起步。** 先用默认映射和父类方法。只补当前数据访问技术需要的资源、SQL 或特殊转换。 |
| DDD4J-07 | **按业务需要加载关联并界定事务。** 可选关联按页批量 `fill`，决定业务是否合法的明细在返回聚合前完整恢复。事务覆盖同一租户下的读、锁、主从写入和失败回滚。 |
| DDD4J-08 | **同一领域模型接入不同技术。** 宿主负责资源、上下文、事务和生命周期，适配器负责映射及调用形式。保持规则、参数含义、错误和可观察结果一致。 |

### 十条审查标准

| 编号 | 合并前核对 |
|---|---|
| R01 | 普通仓储能否留空？ |
| R02 | 声明查询字段能否得到正确结果？ |
| R03 | 业务变化能否用聚合方法表达？ |
| R04 | 是否选对了实体和仓储基类？ |
| R05 | 泛型、映射与注册是否重复实现？ |
| R06 | 关联读取是否按需且成批？ |
| R07 | 事务、租户和失败行为是否一致？ |
| R08 | 换 ORM 或 Runtime 是否要重写业务？ |
| R09 | **新增抽象减少了下游哪些工作？** |
| R10 | 新开发者能否只照样例完成业务？ |

### 交付证据

- [Ddd4jJavalinRuntimeTest](ddd4j-javalin-core/src/test/java/io/ddd4j/javalin/core/lifecycle/Ddd4jJavalinRuntimeTest.java) 检查 `shouldStartAscendingAndCloseDescendingExactlyOnce`、`shouldRollbackStartedParticipantsWhenLaterStartFails`、`shouldReportParticipantReadinessOnlyWhileRunning`。

核对启动顺序、失败后的逆序清理、就绪状态和重复关闭。新增模块要指明减少的手工注册。首次接入还须用真实业务验证 Mapper 写入、租户边界和事务回滚。 在合并请求中给出变更前后的调用、首次接入命令和未验证的场景。将本项目的实际装配点与失败用例保留到下游指南，不能把宿主测试视为所有业务都已验收。

`python3 scripts/verify-project-standards.py` 检查版本、文档与用例来源。按[本线 CI](.github/workflows/ci.yml) 用 `./mvnw` 运行构建后，再执行 `python3 scripts/verify-project-standards.py --reports`。替换样例时先补齐等价行为与断言，再同步指南和具名门禁。

## Java 类型统一规范（所有分支）

- 本框架所有版本分支严禁声明 Java `record` 类型，范围包含生产源码、测试、示例、局部类型与嵌套类型。
- 值对象和 DTO 使用普通类；需要不可变语义时使用 `final` 类与 `private final` 字段，保持各 JDK 分支的类型布局一致。
- 从 record 迁移时保留构造器校验、组件访问方法、值相等性、哈希值、字符串表示、泛型、接口及序列化契约；嵌套类型显式保留 `static` 语义。
- JSON 类型显式声明属性及构造器映射；字段校验和接口文档注解按适用位置保留。禁止依赖 Record 反射或 record pattern。
- 提交前扫描当前分支所有受 Git 管理的 Java 文件并验证不存在 record 声明，执行受影响类型及 JSON/校验链路测试；报告构建和测试的实际限制。

执行门禁：`python3 scripts/check_no_records.py`；扫描器自测：`python3 -m unittest discover -s scripts -p test_check_no_records.py`。

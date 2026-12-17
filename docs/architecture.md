# ddd4j-javalin 架构

## 架构定位

`ddd4j-javalin` 是框架适配层，不复制 ddd4j 的领域模型、Repository 或 MQ 实现。它通过 Guice 将
ddd4j 的运行时端口装配到 Javalin，并补齐 Boot 自动配置在非 Spring 场景中的消费者体验。

```mermaid
flowchart TB
    App[业务应用与 samples] --> Bootstrap[Ddd4jJavalinApplication]
    Bootstrap --> Guice[Guice Injector]
    Guice --> Core[Ddd4jCoreGuiceModule]
    Guice --> Web[Web 生命周期适配]
    Guice --> Auth[认证 Provider 适配]
    Guice --> Data[数据与事务适配]
    Guice --> MQ[MQ Broker Module]
    Guice --> Ext[Extension Module]

    Core --> DCore[ddd4j core/runtime-guice]
    Web --> DWeb[ddd4j web-core/web-javalin]
    Auth --> DAuth[ddd4j auth-*]
    Data --> DData[ddd4j data-*]
    MQ --> DMQ[ddd4j mq-*]
    Ext --> DExt[ddd4j extensions]

    Tests[Testcontainers 合同与真实 IT] -.验证.-> Web
    Tests -.验证.-> Auth
    Tests -.验证.-> Data
    Tests -.验证.-> MQ
```

## 模块边界

| 边界       | Javalin 层职责                                                                              | ddd4j 权威实现                                      |
|------------|---------------------------------------------------------------------------------------------|-----------------------------------------------------|
| Core       | 安装完整 `Ddd4jGuiceModule`，管理 Injector 与关闭生命周期                                   | CommandBus、事件、投影和全局 SPI                    |
| Web        | 请求上下文、鉴权策略、异常翻译、幂等、CORS、上传限制与超时                                  | `WebRequestLifecycle`、`Ddd4jJavalinWeb`            |
| Auth       | 将 SubjectProvider 装入 Guice；OIDC 提供通用 JWT/JWKS 资源服务器能力                        | Sa-Token、Security、Shiro 原生 Provider             |
| Data       | Repository 注册、JPA EntityManagerFactory 与事务模板、DataScope/External/Data Logs 消费装配 | MyBatis/JPA/日志与数据端口                          |
| MQ         | 每个 Broker 的 Client/Properties 单例绑定                                                   | 发布、消费、ACK/NACK、持久化与投递策略              |
| Extensions | 对有效上游扩展提供直接复用或轻量装配                                                        | Excel、Monitor、PF4J、QLExpress、QRCode、Validation |

OIDC 与原生认证模块具有不同边界：只有 `ddd4j-javalin-auth-oidc` 负责 Keycloak JWT 验签与 HTTP
allow/deny；Sa-Token、Spring Security 和 Shiro 的 Keycloak 测试只证明容器兼容性，不宣称原生模块
直接消费 OIDC token。

### OIDC 首次验签与故障处理

首次访问受保护路由或密钥轮换时，Nimbus 从配置的 JWKS 地址获取公钥。
`OidcProperties.builder()` 的 `jwksConnectTimeoutMs` 和 `jwksReadTimeoutMs` 分别默认 2000 和
3000 毫秒，均须大于零。两者按单次连接和读取生效，设置网关超时时应为取钥重试预留时间。
保留 Nimbus 的一次取钥重试、缓存、刷新限流和 50 KiB 响应上限。

- 缺少令牌、签名或声明无效、成功刷新后仍无匹配公钥时返回 `401 UNAUTHORIZED`。
- 取钥超时、密钥集无法解析或刷新受限时返回 `503 OIDC_PROVIDER_UNAVAILABLE`，请求不会进入业务处理。
  客户端无需因 503 清除有效令牌。检查提供方可用性后可按退避策略重试。
- 两类拒绝都保留 Javalin 的 `after` 清理流程，释放未完成的幂等租约。请求成功后，同一个幂等键再次
  提交返回 409。响应不回显令牌或提供方错误详情。

## 可靠消息链路

```mermaid
sequenceDiagram
    participant Tx as 业务事务
    participant Outbox as PostgreSQL Outbox
    participant Relay as Outbox Relay
    participant Broker as MQ Broker
    participant Store as MQEventStorer
    participant Handler as 业务 Handler

    Tx->>Outbox: 同事务写入 PENDING
    Relay->>Broker: 持久化发布
    alt broker 确认成功
        Broker-->>Relay: confirm/成功响应
        Relay->>Outbox: 标记 PUBLISHED
    else 发布失败或不可路由
        Broker-->>Relay: error/basic.return
        Relay->>Outbox: 保留 PENDING + last_error
    end
    Broker->>Store: 投递后先持久化
    alt 持久化或处理失败
        Store-->>Broker: NACK/requeue
    else 持久化与处理成功
        Store->>Handler: 调用业务处理
        Handler-->>Broker: ACK
    end
```

RabbitMQ 已具备 persistent delivery、publisher confirm、`mandatory=true`、不可路由 return 失败、
持久化失败 NACK/requeue 与恢复后 ACK 的真实容器契约。其余适配器按协议保留不同但明确的失败语义：

| 适配器       | 发布确认                       | 消费失败与恢复                                   | Dead-letter 边界                        |
|--------------|--------------------------------|--------------------------------------------------|-----------------------------------------|
| ActiveMQ     | persistent synchronous send    | 处理失败触发 `session.recover()` 重投            | 由 broker redelivery/DLQ policy 管理    |
| Kafka        | 等待 broker Future；失败抛出   | 失败不提交 offset，并 seek 当前记录              | 由业务 retry/DLT topic 策略管理         |
| NATS         | 默认强制 JetStream publish ACK | JetStream durable consumer；不可用时 fail closed | 由 stream/consumer policy 管理          |
| Pulsar       | 等待 `sendAsync().get()`       | 成功 ACK，失败 negative ACK                      | 由 subscription dead-letter policy 管理 |
| Redis Stream | 同步 XADD                      | 成功后 XACK；失败保留 PEL，并优先恢复 pending    | 无原生 DLQ，使用核心 DEAD/业务 stream   |
| RocketMQ     | synchronous send；失败抛出     | listener 失败返回 broker retry 结果              | 由 broker retry/DLQ 管理                |
| SQS          | synchronous `sendMessage`      | 失败重置 visibility 以便重投                     | 由 queue redrive policy 管理            |
| MQTT         | QoS publish                    | manual ACK；处理失败不确认                       | 协议无统一 DLQ，交由业务主题/核心 DEAD  |

这些适配器继续共享 ddd4j MQ 核心的 Inbox、Outbox、重试与 DEAD 状态机；ONS/TDMQ 为托管服务排除项，
Mica MQTT 为明确的上游限制，均不由普通 round-trip 推断生产能力。

## 测试基础设施边界

Testcontainers 固定为 `1.20.6`。MySQL、PostgreSQL、MariaDB、MongoDB、Kafka、RabbitMQ 与
LocalStack 优先使用 Testcontainers Java 的专用容器类型；无兼容专用模块的服务使用固定镜像标签的
`GenericContainer`。ONS 与 TDMQ 属于托管服务排除项，Mica MQTT 保留已记录的上游限制。Testcontainers
目录对“官方模块”和“社区模块”有明确区分，不能把任意 Docker 镜像称为官方模块。

## 启动序列

```mermaid
sequenceDiagram
    participant Main as main()
    participant App as Ddd4jJavalinApplication
    participant Guice as Guice Injector
    participant Runtime as Ddd4jJavalinRuntime
    participant Parts as Lifecycle Participants
    participant Web as Ddd4jJavalinWeb
    participant Javalin as Javalin 6/7

    Main->>App: run(args, basePkg, modules...)
    App->>App: 加载 Properties(CLI 覆盖)
    App->>Guice: createInjector(Ddd4jCoreGuiceModule + DddAnnotationModule + WebModule + extraModules)
    Note right of Guice: extraModules 通过 Modules.override 覆盖默认绑定
    Guice-->>App: Injector 就绪
    App->>Web: 解析 Web 与共享幂等依赖
    App->>Runtime: start()
    Runtime->>Parts: validate()（升序）
    Runtime->>Parts: start()（升序）
    Note right of Parts: MyBatis/JPA/MQ 在监听端口前完成初始化
    App->>Javalin: Javalin.create(config -> web.configure(config))
    Note right of Javalin: web.configure 注册 before/after/exception 钩子
    Javalin->>Javalin: app.start(host, port)
    App-->>Main: 返回 Javalin 实例
    Javalin-->>Runtime: STOPPED 时 close()
    Runtime->>Parts: close()（逆序、最多一次）
    Runtime->>Guice: 关闭 Ddd4jGuiceRuntime
```

任一属性校验、Web Provision 或参与者启动失败都会在绑定端口前失败并回滚。MQ 参与者不调用会吞掉
消费者异常的便利初始化入口，而是严格执行 producer/consumer 初始化；MyBatis Repository mapper 由
生命周期自动注入；JPA 仅关闭模块内部创建的 `EntityManagerFactory`，调用方传入的工厂仍由调用方管理。

生产模式的 `/health/readiness` 汇总所有参与者，仅在 Runtime 为 `RUNNING` 且全部就绪时返回 200；
失败响应不包含原始异常、凭证或连接串。生产 CORS 必须配置明确 origin，生产幂等必须注入多实例共享、
具备原子 CAS 语义的 `IdempotencyGuard`；默认 Caffeine 仅用于开发或单实例。

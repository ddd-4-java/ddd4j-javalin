"""为固定上游快照补齐 JDK 17 的文档要求。只在摘要验证后对生成目录应用。"""

import re


# 同一份旧版源码的构造器、领域行为和 JDBC 端口。注释按声明定位，不改动原方法体。
SUMMARIES = {
    "ResilientIdempotencyPort": "组合幂等端口", "TransactionalOutboxPublisher": "创建事务消息发布器",
    "UnavailableIntegrationEventPublisher": "标记发布服务不可用", "JdbcOutboxPort": "创建订单消息存储",
    "publishPending": "发布待处理的消息",
    "OutboxPublisher": "创建消息发布器",
    "AddOrderLineCommand": "创建添加订单行的命令", "CreateOrderCommand": "创建下单命令",
    "OrderReadModel": "根据持久化字段恢复订单读模型", "OutboxMessage": "构造待发布的集成消息",
    "OutboxDispatchResult": "汇总本轮消息的尝试、发布与失败数量",
    "cny": "创建人民币金额", "zero": "按指定币种创建零金额",
    "add": "相加同币种的金额", "multiply": "按非负系数计算金额",
    "renameBuyer": "修改订单中的买家姓名", "create": "创建订单并记录事件",
    "addLine": "为订单添加商品明细", "cancel": "取消订单", "ship": "登记订单发货",
    "find": "按标识查找订单", "findByOrderNo": "按订单号查找订单", "query": "分页查询订单",
}

CONSTRUCTORS = {
    "JdbcMQOutboxStore": ("创建 JDBC 消息存储", "transaction 共享事务端口"),
    "JdbcOrderReadModelPort": ("创建订单读模型适配器", "transaction 共享事务端口"),
    "JdbcOrderRepository": ("创建订单仓储", "transaction 共享事务端口"),
    "JdbcOrderTransactionPort": ("创建订单事务端口", "dataSource 业务数据源"),
    "JdbcOutboxPort": ("创建订单消息存储", "transaction 共享事务端口", "objectMapper 消息序列化器"),
    "OutboxPublisher": ("创建消息发布器", "outbox 消息存储", "publisher 集成事件发布器"),
    "ResilientIdempotencyPort": ("组合幂等端口", "primary 首选端口", "fallback 后备端口"),
    "TransactionalOutboxPublisher": ("创建事务消息发布器", "transaction 共享事务端口", "publisher 消息发布器"),
    "UnavailableIntegrationEventPublisher": ("标记发布服务不可用", "reason 不可用原因"),
}


# 1.0.x 归档的端口和领域事件没有 Javadoc。按声明名定位，不替换任何语句。
TYPES = {
    'IdempotencyPort': '订单操作的幂等控制端口。',
    'OutboxPort': '待发布订单事件的持久化端口。',
    'OrderReadModelPort': '订单投影的写入和查询端口。',
    'OrderRepository': '订单聚合的读写仓储。',
    'OrderPersistenceMapper': '订单聚合与持久化对象间的转换。\n * @param <P> 持久化对象类型',
    'OrderStatus': '订单状态。',
    'OrderDomainEvent': '订单聚合产生的领域事件。',
    'OrderCreatedEvent': '订单已创建。', 'OrderLineAddedEvent': '已添加订单行。',
    'OrderPaidEvent': '订单已支付。', 'OrderShippedEvent': '订单已发货。', 'OrderCancelledEvent': '订单已取消。',
}
METHODS = {
    'acquire': '申请幂等键。\n@param key 幂等键\n@param ttl 有效期\n@return 是否取得处理权',
    'complete': '保存成功处理结果。\n@param key 幂等键\n@param result 处理结果',
    'release': '释放幂等键。\n@param key 幂等键',
    'append': '保存待发消息。\n@param messages 待发消息',
    'pending': '查询待发消息。\n@param limit 最大条数\n@return 待发消息',
    'markPublished': '标记消息已发布。\n@param messageId 消息标识',
    'markFailed': '记录发布失败。\n@param messageId 消息标识\n@param reason 失败原因',
    'project': '写入订单投影。\n@param order 订单读模型',
    'findProjectionById': '查询订单投影。\n@param orderId 订单标识\n@return 匹配的投影',
    'query': '按条件读取投影。\n@param query 查询条件\n@return 订单读模型列表',
    'save': '保存订单。\n@param order 订单聚合',
    'findById': '按标识读取订单。\n@param orderId 订单标识\n@return 匹配的订单',
    'findByOrderNo': '按订单号读取订单。\n@param orderNo 订单号\n@return 匹配的订单',
    'findAll': '分页读取订单。\n@param offset 起始位置\n@param limit 最大条数\n@return 当前页订单',
    'count': '统计订单数。\n@return 订单总数',
    'toPersistence': '转换为持久化对象。\n@param order 订单聚合\n@return 持久化对象',
    'toDomain': '恢复订单。\n@param persistenceObject 持久化对象\n@return 订单聚合',
    'publishPending': '发布待发消息。\n@param limit 最大条数\n@return 成功发布数量',
}


def document_ports(text, name):
    if name in TYPES:
        text = re.sub(r'(?m)^public ', '/** ' + TYPES[name] + ' */\npublic ', text, count=1)
    if name == 'OrderStatus':
        for status, label in {'DRAFT': '草稿', 'PAID': '已支付', 'CANCELLED': '已取消', 'SHIPPED': '已发货'}.items():
            text = text.replace('    ' + status, '    /** ' + label + '。 */\n    ' + status)
    if name in TYPES or name == 'OutboxPublisher':
        for method, doc in METHODS.items():
            pattern = r'(?m)^    (?=(?:public )?[\w<>]+ ' + method + r'\()'
            text = re.sub(pattern, '    /** ' + doc.replace('\n', '\n     * ') + ' */\n    ', text)
    return text


def documented(content: bytes, name: str) -> bytes:
    """将已有返回值说明补为正文，并为旧快照缺失的签名添加文档。"""
    text = document_ports(content.decode("utf-8"), name)
    text = re.sub(r'(?m)^([ \t]*)/\*\* @return (.*?) \*/',
                  lambda m: f'{m[1]}/**\n{m[1]} * 返回{m[2].rstrip("。")}。\n{m[1]} * @return {m[2]}\n{m[1]} */', text)

    def summary(match):
        body, method = match.groups()
        return '/** ' + SUMMARIES[method] + '。\n     * ' + body

    text = re.sub(r'/\*\*\s+\*?\s*(@param .*?\*/\s*(?:@JsonCreator\(\)\s*)?(?:public|protected) .*?(\w+)\()',
                  summary, text, flags=re.S)
    constructor = CONSTRUCTORS.get(name)
    if name.endswith('Event'):
        constructor = ("创建订单领域事件", "orderId 订单标识")
    if constructor:
        doc = '/**\n     * ' + constructor[0] + '。\n'
        doc += ''.join('     * @param ' + param + '\n' for param in constructor[1:]) + '     */\n    '
        text = re.sub(r'(?m)^    (?=(?:public|protected) ' + name + r'\()', '    ' + doc, text)
    if name == 'OrderPersistenceMapper':
        text = text.replace(' * 类型说明。', ' * 在订单聚合与持久化表示间转换。\n * @param <P> 持久化类型')
    elif name == 'InMemoryOrderAdapters':
        text = text.replace('        OrderTransactionPort {', '''        OrderTransactionPort {

    /** 创建持有独立订单与待发消息集合的适配器。 */
    public InMemoryOrderAdapters() {
    }''')
    elif name == 'JdbcOrderTransactionPort':
        text = text.replace('    @FunctionalInterface', '''    /**
     * 在当前事务连接上执行查询。
     * @param <T> 查询结果类型
     */
    @FunctionalInterface''').replace('        T apply(', '''        /**
         * 使用调用方管理的连接返回数据。
         * @param connection 事务连接
         * @return 查询结果
         * @throws SQLException 查询失败时抛出
         */
        T apply(''')
    elif name == 'OrderLine':
        text = text.replace('public final class OrderLine', '/** 订单中具有独立标识的商品明细。 */\npublic final class OrderLine')
        fields = dict(id='订单行标识', goodsId='商品标识', goodsName='商品名称', quantity='购买数量', unitPrice='商品单价')
        for field, description in fields.items():
            text = re.sub(r'(?m)^    (?=private (?:final )?\w+ ' + field + ';)', '    /** ' + description + '。 */\n    ', text)
        for method, description in {**fields, "subtotal": "订单行小计"}.items():
            text = re.sub(r'(?m)^    (?=public \w+ ' + method + r'\(\))',
                          '    /**\n     * 返回' + description + '。\n     * @return ' + description + '\n     */\n    ', text)
        params = ''.join('     * @param ' + k + ' ' + v + '\n' for k, v in fields.items() if k != 'id')
        text = text.replace('    public OrderLine(', '    /**\n     * 恢复订单行。\n     * @param id 订单行标识\n'
                            + params + '     */\n    public OrderLine(')
        text = text.replace('    public static OrderLine create(', '    /**\n     * 分配新标识并创建订单行。\n'
                            + params + '     * @return 新订单行\n     */\n    public static OrderLine create(')
        text = text.replace('    public void changeQuantity(', '''    /**
     * 更新购买数量。
     * @param quantity 正整数数量
     */
    public void changeQuantity(''')
    # 默认无参构造器只有显式声明后才能附加 Javadoc。除此之外不允许修改 Java 声明或方法体。
    def implementation(source):
        without_docs = re.sub(r'/\*\*.*?\*/', '', source, flags=re.S)
        return [line for line in without_docs.splitlines() if line.strip()]

    comparable = text.replace('    public InMemoryOrderAdapters() {\n    }', '')
    if implementation(comparable) != implementation(content.decode("utf-8")):
        raise ValueError(f"Unexpected change to the original implementation of {name}")
    return text.encode("utf-8")

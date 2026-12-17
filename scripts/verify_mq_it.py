"""核对选定消息模块的 Failsafe 结果，排除只执行上游测试或容器用例被跳过。"""
import argparse
from pathlib import Path
from xml.etree import ElementTree as ET

SUITES = {
    "activemq": "io.ddd4j.javalin.mq.activemq.it.Ddd4jActiveMqIT",
    "kafka": "io.ddd4j.javalin.mq.kafka.it.Ddd4jKafkaMqIT",
    "mqtt": "io.ddd4j.javalin.mq.mqtt.it.Ddd4jMqttMqIT",
    "nats": "io.ddd4j.javalin.mq.nats.it.Ddd4jNatsMqIT",
    "pulsar": "io.ddd4j.javalin.mq.pulsar.it.Ddd4jPulsarMqIT",
    "rabbitmq": "io.ddd4j.javalin.mq.rabbit.it.Ddd4jRabbitMqIT",
    "redis-stream": "io.ddd4j.javalin.mq.redisstream.it.Ddd4jRedisStreamMqIT",
    "rocketmq": "io.ddd4j.javalin.mq.rocket.it.Ddd4jRocketMqIT",
    "sqs": "io.ddd4j.javalin.mq.sqs.it.Ddd4jSqsMqIT",
}


def module(broker):
    return f"ddd4j-javalin-mq/ddd4j-javalin-mq-{broker}"


def required_cases(broker):
    names = {"shouldResolveCoreContractsFromGuice", "shouldPublishAndConsumeRoundTrip"}
    if broker == "rabbitmq":
        names.add("shouldNackAndRedeliverWhenPersistenceFailsBeforeAcknowledgment")
    if broker == "redis-stream":
        names.add("shouldRecoverPendingMessageAfterPersistenceFailure")
    return names


def verify(root, broker):
    suite = SUITES[broker]
    directory = root / module(broker) / "target/failsafe-reports"
    report = ET.parse(directory / f"TEST-{suite}.xml").getroot()
    cases = report.findall("testcase")
    if report.get("name") != suite or int(report.get("tests", "-1")) != len(cases):
        raise ValueError(f"{broker} 的测试类或用例数不匹配")
    if any(report.get(key) != "0" for key in ("errors", "failures", "skipped")):
        raise ValueError(f"{broker} 存在失败、报错或跳过的集成用例")
    for case in cases:
        if case.get("classname") != suite or case.findall("skipped") + case.findall("failure") + case.findall("error"):
            raise ValueError(f"{broker} 未通过目标用例 {case.get('name')}")
    missing = required_cases(broker) - {case.get("name") for case in cases}
    if missing:
        raise ValueError(f"{broker} 缺少场景 {sorted(missing)}")
    return len(cases)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--broker", choices=SUITES, help="省略时核对全部九个模块")
    args = parser.parse_args()
    for selected in [args.broker] if args.broker else SUITES:
        count = verify(Path(__file__).resolve().parents[1], selected)
        print(f"{selected} 通过 {count} 个消息集成测试")

"""从真实 Redis 登录测试的 Surefire 报告校验 JWT 场景和运行时依赖。"""
import os
import re
from pathlib import Path
from xml.etree import ElementTree as ET

SUITE = "io.ddd4j.javalin.auth.satoken.SaTokenHttpRedisTest"
REQUIRED = {
    "rejectsMissingAndMalformedCredentials",
    "logsInAuthorizesRenewsAndRevokesUsingRedis",
    "verifiedDataScopeKeepsSharedAccountSessionsIsolated",
    "rejectsForgedScopeHeadersAndRevokedTokens",
    "auditContainsOnlyTrustedIdentityAndRequestOutcome",
}


def verify(report):
    suite = ET.parse(report).getroot()
    props = {p.get("name"): p.get("value") for p in suite.findall("properties/property")}
    versions = {}
    for path in props.get("surefire.test.class.path", "").split(os.pathsep):
        match = re.fullmatch(r"(bcprov|bcpkix|bcutil)-jdk18on-(.+)\.jar", Path(path).name)
        if match:
            versions.setdefault(match[1], []).append(match[2])
    if (set(versions) != {"bcprov", "bcpkix", "bcutil"}
            or any(len(items) != 1 for items in versions.values())
            or len({items[0] for items in versions.values()}) != 1):
        raise ValueError(f"Bouncy Castle 组件缺失、重复或版本冲突 {versions}")
    if (not props.get("ddd4j.test.redis.port", "").isdigit()
            or props.get("ddd4j.test.satoken.session", "false").lower() != "false"):
        raise ValueError("必须通过真实 Redis 验证 JWT_SIMPLE 登录")
    cases = suite.findall("testcase")
    if suite.get("name") != SUITE or int(suite.get("tests", "-1")) != len(cases):
        raise ValueError("Sa-Token 测试类或用例数不匹配")
    if any(suite.get(key) != "0" for key in ("failures", "errors", "skipped")):
        raise ValueError("Sa-Token Redis 测试存在失败、报错或跳过")
    for case in cases:
        if case.get("classname") != SUITE or any(case.find(key) is not None for key in ("failure", "error", "skipped")):
            raise ValueError(f"未通过目标用例 {case.get('name')}")
    missing = REQUIRED - {case.get("name") for case in cases}
    if missing:
        raise ValueError(f"缺少 Sa-Token Redis 场景 {sorted(missing)}")
    return versions["bcprov"][0]


if __name__ == "__main__":
    directory = Path("ddd4j-javalin-auth/ddd4j-javalin-auth-satoken/target/surefire-reports")
    version = verify(directory / f"TEST-{SUITE}.xml")
    print(f"Sa-Token JWT_SIMPLE 真实 Redis 场景通过，Bouncy Castle {version}")

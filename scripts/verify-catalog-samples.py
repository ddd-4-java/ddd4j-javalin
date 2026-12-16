#!/usr/bin/env python3
"""在源码或打包目录中核对 Javalin 示例的依赖方向、仓储提供者和实际测试报告。"""
from pathlib import Path
import argparse
import subprocess
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1] / 'ddd4j-javalin-samples'
PREFIX = 'ddd4j-javalin-sample-'
STORES = ('mybatisplus', 'mybatis', 'jpa', 'panache', 'r2dbc')
HOSTS = ('basic', 'cqrs', 'satoken', 'shiro') + STORES
SPI = 'META-INF/services/io.ddd4j.javalin.sample.infrastructure.CatalogDatabase$Adapter'


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def compare(ref):
    """比较对方维护线的业务源码和全部交易测试，保留平台适配差异。"""
    repo = ROOT.parent
    commit = subprocess.check_output(
        ['git', 'rev-parse', '--verify', '--end-of-options', ref + '^{commit}'],
        cwd=repo, text=True).strip()
    paths = []
    for name in (*HOSTS, 'client', 'domain', 'app', 'testkit', 'adapter-http', 'bootstrap',
                 'infrastructure-common', *('infrastructure-' + s for s in STORES)):
        base = ROOT.name + '/' + PREFIX + name + '/src/'
        paths.append(base + 'test')
        if name in ('client', 'domain', 'app', 'testkit', 'infrastructure-common',
                    'infrastructure-mybatis', 'infrastructure-r2dbc'):
            paths.append(base + 'main')
    # 消息载荷节点的 Jackson 2/3 类名不同，归一后仍逐行比较映射逻辑。
    mapper = (ROOT.name + '/' + PREFIX + 'app/src/main/java/io/ddd4j/javalin/sample/app/integration/'
              'TradeOrderIntegrationEventMapper.java')
    changed = subprocess.check_output(['git', 'diff', '--name-only', '--no-renames', commit, '--', *paths],
                                      cwd=repo, text=True).splitlines()
    if mapper in changed and (repo / mapper).is_file() and subprocess.run(
            ['git', 'cat-file', '-e', commit + ':' + mapper], cwd=repo, stderr=subprocess.DEVNULL).returncode == 0:
        other = subprocess.check_output(['git', 'show', commit + ':' + mapper], cwd=repo, text=True)
        current = (repo / mapper).read_text(encoding='utf-8')
        jackson2 = 'import com.fasterxml.jackson.databind.'
        jackson3 = 'import tools.jackson.databind.'
        if other.replace(jackson3, jackson2) == current.replace(jackson3, jackson2):
            changed.remove(mapper)
    require(not changed, f'业务或测试存在 {len(changed)} 处差异，需核对 ' + ', '.join(changed[:5]))
    print('已比对业务源码与交易测试 ' + ref + ' ' + commit[:12])


def verify(reports):
    parent = ET.parse(ROOT / 'pom.xml')
    modules = {e.text for e in parent.findall('./{*}modules/{*}module')
               + parent.findall('./{*}subprojects/{*}subproject')}
    require(PREFIX + 'catalog' not in modules and not (ROOT / (PREFIX + 'catalog') / 'pom.xml').exists(),
            '旧版单体商品示例仍然存在')
    for name in ('client', 'domain', 'app', 'testkit', 'adapter-http', 'bootstrap',
                 'infrastructure-common', *('infrastructure-' + s for s in STORES), *HOSTS):
        artifact = PREFIX + name
        require(artifact in modules, '缺少默认构建模块 ' + artifact)
        folder = ROOT / artifact
        pom = ET.parse(folder / 'pom.xml')
        require(pom.findtext('./{*}artifactId') == artifact, artifact + ' 坐标错误')
        deps = {d.findtext('{*}artifactId') for d in pom.findall('./{*}dependencies/{*}dependency')
                if d.findtext('{*}scope') != 'test'}
        require(not any(d.startswith('ddd4j-sample-') for d in deps), artifact + ' 依赖上游示例')
        providers = {s for s in STORES if PREFIX + 'infrastructure-' + s in deps}
        expected = name if name in STORES else 'mybatisplus'
        require(providers == ({expected} if name in HOSTS else set()), artifact + ' 持久化依赖有误')
        if name in ('client', 'domain', 'app'):
            require(not any('infrastructure-' in d or 'javalin-web' in d or d.startswith('ddd4j-data-')
                            for d in deps), artifact + ' 业务层依赖基础设施')
        if name not in HOSTS or not reports:
            continue
        target = folder / 'target'
        lib = target / ('quarkus-app' if name == 'panache' else 'lib')
        jars = list(lib.rglob('*.jar'))
        require(jars, name + ' 未打包')
        stores = {s for s in STORES if any(PREFIX + 'infrastructure-' + s + '-' in j.name for j in jars)}
        require(stores == {expected}, name + ' 运行时仓储不唯一 ' + str(stores))
        if name == 'r2dbc':
            require(not any('mysql-connector-j-' in j.name or 'mybatis-' in j.name for j in jars),
                    'R2DBC 意外引入 JDBC 或 MyBatis')
        providers = []
        for jar in jars:
            with zipfile.ZipFile(jar) as archive:
                if SPI in archive.namelist():
                    providers.extend(archive.read(SPI).decode().strip().splitlines())
        if name == 'r2dbc':
            require(not providers, 'R2DBC 不应装配同步交易 SPI')
        else:
            session = 'MybatisPlus' if expected == 'mybatisplus' else expected.capitalize()
            provider = 'io.ddd4j.javalin.sample.infrastructure.' + expected + '.' + session + 'TradeSession'
            require(providers == [provider], name + ' SPI 与入口不匹配 ' + str(providers))
        suites = list((target / 'failsafe-reports').glob('TEST-*CatalogHostIT.xml'))
        require(len(suites) == 1, name + ' 缺少应用集成测试')
        suite = ET.parse(suites[0]).getroot()
        require(int(suite.get('tests')) > 0 and all(suite.get(key) == '0' for key in
                ('errors', 'failures', 'skipped')), name + ' 集成测试失败或跳过')
    print('已核对 12 个共享模块和 9 个独立入口' + ('的运行依赖及测试报告' if reports else '的源码依赖'))


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--reports', action='store_true')
    parser.add_argument('--compare', action='append', default=[], metavar='REF',
                        help='与另一条本地维护线比较共享业务和交易测试，可重复指定')
    args = parser.parse_args()
    verify(args.reports)
    for ref in args.compare:
        compare(ref)

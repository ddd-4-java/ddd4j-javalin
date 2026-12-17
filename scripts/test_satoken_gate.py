"""验证真实 Redis 回归门禁拒绝依赖错配、模式替换和漏跑。"""
import os
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

import verify_satoken_redis as gate


class SaTokenGateTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.report = Path(directory.name) / "suite.xml"
        self.root = ET.Element("testsuite", name=gate.SUITE, tests=str(len(gate.REQUIRED)),
                               failures="0", errors="0", skipped="0")
        self.props = ET.SubElement(self.root, "properties")
        ET.SubElement(self.props, "property", name="ddd4j.test.redis.port", value="6379")
        self.cp = ET.SubElement(self.props, "property", name="surefire.test.class.path")
        self.cp.set("value", os.pathsep.join(f"{name}-jdk18on-1.86.jar" for name in ("bcprov", "bcutil", "bcpkix")))
        for name in gate.REQUIRED:
            ET.SubElement(self.root, "testcase", classname=gate.SUITE, name=name)

    def verify(self):
        ET.ElementTree(self.root).write(self.report)
        return gate.verify(self.report)

    def test_aligned_jwt(self):
        self.assertEqual("1.86", self.verify())

    def test_missing_duplicate_or_downgraded_dependency(self):
        aligned = self.cp.get("value")
        for value in (aligned.split(os.pathsep)[0], aligned + os.pathsep + aligned,
                      aligned.replace("bcutil-jdk18on-1.86", "bcutil-jdk18on-1.84")):
            with self.subTest(value=value), self.assertRaises(ValueError):
                self.cp.set("value", value)
                self.verify()

    def test_session_cannot_replace_jwt(self):
        ET.SubElement(self.props, "property", name="ddd4j.test.satoken.session", value="true")
        with self.assertRaises(ValueError):
            self.verify()

    def test_missing_or_skipped_login(self):
        case = self.root.find("testcase[@name='logsInAuthorizesRenewsAndRevokesUsingRedis']")
        ET.SubElement(case, "skipped")
        with self.assertRaises(ValueError):
            self.verify()
        self.root.remove(case)
        self.root.set("tests", str(len(gate.REQUIRED) - 1))
        with self.assertRaises(ValueError):
            self.verify()

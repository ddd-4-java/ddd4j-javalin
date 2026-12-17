"""测试 CI 两个入口的消息矩阵，并验证报告缺失、跳过和伪成功都会失败。"""
import re
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

import verify_mq_it as gate


class MatrixTest(unittest.TestCase):
    def test_both_workflows_require_the_same_nine_brokers(self):
        self.assertEqual(9, len(gate.SUITES))
        workflows = Path(__file__).resolve().parents[1] / ".github/workflows"
        for name in ("ci.yml", "integration-it.yml"):
            with self.subTest(workflow=name):
                text = (workflows / name).read_text()
                entries = re.findall(r"- broker: ([\w-]+)\s+module: (\S+)", text)
                self.assertCountEqual([(b, gate.module(b)) for b in gate.SUITES], entries)
                self.assertIn("fail-fast: false", text)
                self.assertNotIn("continue-on-error:", text)
                self.assertNotIn("-Denforcer.skip=true", text)
                self.assertIn("-Pjavalin-integration-tests", text)
                self.assertIn("scripts/verify_mq_it.py", text)
                if name == "ci.yml":
                    self.assertIn("needs: [ unit-tests ]", text)

    def test_requires_all_named_cases_for_the_selected_broker(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for broker, suite in gate.SUITES.items():
                with self.subTest(broker=broker):
                    with self.assertRaises(FileNotFoundError):
                        gate.verify(root, broker)
                    names = gate.required_cases(broker)
                    self.assertEqual(3 if broker in {"redis-stream", "rabbitmq"} else 2, len(names))
                    path = root / gate.module(broker) / "target/failsafe-reports" / f"TEST-{suite}.xml"
                    path.parent.mkdir(parents=True)
                    report = ET.Element("testsuite", name=suite, tests=str(len(names)),
                                        failures="0", errors="0", skipped="0")
                    for name in names:
                        case = ET.SubElement(report, "testcase", classname=suite, name=name)
                    tree = ET.ElementTree(report)
                    tree.write(path)
                    self.assertEqual(len(names), gate.verify(root, broker))
                    for status in ("skipped", "failure", "error"):
                        detail = ET.SubElement(case, status)
                        tree.write(path)
                        with self.assertRaises(ValueError):
                            gate.verify(root, broker)
                        case.remove(detail)
                    case.set("name", "differentScenario")
                    tree.write(path)
                    with self.assertRaises(ValueError):
                        gate.verify(root, broker)
                    report.set("name", "unrelated.Test")
                    tree.write(path)
                    with self.assertRaises(ValueError):
                        gate.verify(root, broker)

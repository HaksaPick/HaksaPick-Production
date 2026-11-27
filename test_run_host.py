import os
from argparse import Namespace
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import run_host


class HostConfigTest(unittest.TestCase):
    def test_paid_integration_requires_explicit_guest(self):
        owner = "89caaadd-1f2a-4ae1-9147-1f476339c29e"
        self.assertEqual(run_host.integration_owner(Namespace(paid_integration=True, test_owner=owner)), owner)
        self.assertIsNone(run_host.integration_owner(Namespace(paid_integration=False, test_owner=None)))
        for enabled, value in ((True, None), (True, ""), (True, "demo-user"),
                               (True, "*"), (False, owner)):
            with self.assertRaises(ValueError):
                run_host.integration_owner(Namespace(paid_integration=enabled, test_owner=value))

    def test_config_no_execution_and_no_duplicate_keys(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / ".env.host"
            path.write_text('ANTHROPIC_API_KEY="literal $(not executed)"\nCORE_PORT=18000\n', encoding="utf-8")
            self.assertEqual(run_host.read_config(path)["ANTHROPIC_API_KEY"], "literal $(not executed)")
            path.write_text("CORE_PORT=18000\nCORE_PORT=18001\n", encoding="utf-8")
            with self.assertRaises(ValueError):
                run_host.read_config(path)

    def test_db_requires_tls_and_restricted_role(self):
        url = f"jdbc:postgresql://db.{run_host.PROJECT}.supabase.co:5432/postgres?sslmode=require"
        run_host.validate_db(url, "haksapick_b", "test")
        for invalid_url, user in ((url, "postgres"), (url.replace("require", "disable"), "haksapick_b"),
                                  ("jdbc:h2:mem:test", "haksapick_b"), (url + "&password=bad", "haksapick_b")):
            with self.assertRaises(ValueError):
                run_host.validate_db(invalid_url, user, "test")

    def test_secrets_and_overrides_are_not_inherited(self):
        with patch.dict(os.environ, {"ANTHROPIC_API_KEY": "secret", "CAMPUS_DB_PASSWORD": "secret",
                                     "B_DB_PASSWORD": "secret", "SPRING_DATASOURCE_URL": "override",
                                     "VITE_SECRET": "secret", "B_RECOMMENDATION_WORKER_ENABLED": "true"}):
            env = run_host.base_env()
            for key in ("ANTHROPIC_API_KEY", "CAMPUS_DB_PASSWORD", "B_DB_PASSWORD",
                        "SPRING_DATASOURCE_URL", "VITE_SECRET"):
                self.assertNotIn(key, env)
            self.assertEqual(env["B_RECOMMENDATION_WORKER_ENABLED"], "false")

    def test_test_reports_fail_closed(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            report = root / "backend/build/test-results/test/TEST-test.xml"
            report.parent.mkdir(parents=True)
            with patch.object(run_host, "ROOT", root):
                report.write_text('<testsuite tests="1" skipped="1" failures="0" errors="0"/>')
                with self.assertRaises(RuntimeError):
                    run_host.assert_report("test")
                report.write_text('<testsuite tests="1" skipped="0" failures="0" errors="0"/>')
                run_host.assert_report("test")
 
    def test_archive_survives_next_gradle_test(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "backend/build/test-results/test/TEST-test.xml"
            source.parent.mkdir(parents=True)
            source.write_text('<testsuite tests="1" failures="1"/>')
            with patch.object(run_host, "ROOT", root), patch.object(run_host, "RUNTIME", root / ".runtime"):
                run_host.archive_test_report("test")
                source.unlink()
                self.assertIn('failures="1"', (root / ".runtime/test-reports/TEST-test.xml").read_text())


if __name__ == "__main__":
    unittest.main()

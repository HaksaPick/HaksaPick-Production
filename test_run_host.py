import os
import socket
import subprocess
import sys
import time
from argparse import Namespace
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import run_host


@unittest.skipUnless(os.name == "nt", "Windows process ownership regression")
class ServiceCleanupTest(unittest.TestCase):
    def wait_file(self, path, timeout=10):
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            if path.exists() and path.read_text():
                return path.read_text()
            time.sleep(0.05)
        self.fail("Synthetic service did not start")

    def assert_port_free(self, port):
        deadline = time.monotonic() + 5
        while time.monotonic() < deadline:
            with socket.socket() as probe:
                if probe.connect_ex(("127.0.0.1", port)) != 0:
                    return
            time.sleep(0.05)
        self.fail("Synthetic child still owns its port after launcher cleanup")

    def test_close_releases_child_port_after_wrapper_exited(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            ready, gate = root / "port", root / "go"
            child = ("import socket,time;from pathlib import Path;"
                     "s=socket.socket();s.bind(('127.0.0.1',0));s.listen();"
                     f"Path({str(ready)!r}).write_text(str(s.getsockname()[1]));time.sleep(60)")
            wrapper = ("import subprocess,sys,time;from pathlib import Path\n"
                       f"while not Path({str(gate)!r}).exists(): time.sleep(0.02)\n"
                       f"subprocess.Popen([sys.executable,'-c',{child!r}])\n")
            with patch.object(run_host, "RUNTIME", root / "logs"):
                services = run_host.Services()
                try:
                    parent = services.start("synthetic", [sys.executable, "-c", wrapper], ".", os.environ.copy())
                    gate.touch()  # The wrapper creates its child only after job assignment.
                    port = int(self.wait_file(ready))
                    parent.wait(timeout=10)
                    self.assertEqual(parent.returncode, 0)
                    services.close()
                    self.assert_port_free(port)
                    services.close()  # Cleanup is safe to call twice.
                finally:
                    services.close()

    def test_abrupt_launcher_exit_also_releases_child_port(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            ready, gate, finish = root / "port", root / "go", root / "finish"
            child = ("import socket,time;from pathlib import Path\n"
                     f"while not Path({str(gate)!r}).exists(): time.sleep(0.02)\n"
                     "s=socket.socket();s.bind(('127.0.0.1',0));s.listen()\n"
                     f"Path({str(ready)!r}).write_text(str(s.getsockname()[1]))\n"
                     "time.sleep(60)\n")
            launcher = ("import os,sys,time;from pathlib import Path;import run_host\n"
                        f"run_host.RUNTIME=Path({str(root / 'logs')!r})\n"
                        "services=run_host.Services()\n"
                        f"services.start('synthetic',[sys.executable,'-c',{child!r}],'.',os.environ.copy())\n"
                        f"Path({str(gate)!r}).touch()\n"
                        f"while not Path({str(finish)!r}).exists(): time.sleep(0.02)\n"
                        "os._exit(0)\n")
            manager = subprocess.Popen([sys.executable, "-c", launcher], cwd=run_host.ROOT)
            try:
                port = int(self.wait_file(ready))
                finish.touch()
                manager.wait(timeout=10)
                self.assertEqual(manager.returncode, 0)
                self.assert_port_free(port)
            finally:
                if manager.poll() is None:
                    manager.kill()
                    manager.wait(timeout=5)


class HostConfigTest(unittest.TestCase):
    def test_service_mode_accepts_multiple_authenticated_users_without_manual_id(self):
        args=Namespace(paid_service=True,paid_integration=False,test_owner=None,max_notice_attempts=5)
        owner=run_host.integration_owner(args)
        enabled, arguments, label=run_host.recommendation_worker_options(args,owner,run_host.integration_attempt_limit(args))
        self.assertIsNone(owner)
        self.assertTrue(enabled)
        self.assertFalse(any("test-owner" in value or "test-attempt-limit" in value for value in arguments))
        self.assertIn("--haksapick.recommendation.recovery-enabled=false",arguments)
        self.assertIn("all server-identified users",label)
        with self.assertRaises(ValueError):
            run_host.integration_owner(Namespace(paid_service=True,paid_integration=False,test_owner="89caaadd-1f2a-4ae1-9147-1f476339c29e"))

    def test_one_user_mode_stays_scoped_and_nonpaid_modes_leave_worker_off(self):
        owner="89caaadd-1f2a-4ae1-9147-1f476339c29e"
        enabled, arguments, _=run_host.recommendation_worker_options(Namespace(paid_service=False,test_owner=owner),owner,20)
        self.assertTrue(enabled)
        self.assertIn("--haksapick.recommendation.test-owner="+owner,arguments)
        self.assertIn("--haksapick.recommendation.test-attempt-limit=20",arguments)
        self.assertEqual(run_host.recommendation_worker_options(Namespace(paid_service=False,test_owner=None),None,5),(False,[],"Worker OFF."))

    def test_service_daily_notice_limit_is_explicit_bounded_and_does_not_replace_core_cost_or_call_caps(self):
        args=Namespace(paid_service=True,test_owner=None,daily_notice_limit=100)
        enabled,arguments,label=run_host.recommendation_worker_options(args,None,5)
        self.assertTrue(enabled)
        self.assertIn("--haksapick.recommendation.daily-evaluation-limit=100",arguments)
        self.assertIn("Core daily/cost caps unchanged",label)
        for invalid in (0,201,True):
            args.daily_notice_limit=invalid
            with self.assertRaises(ValueError):run_host.recommendation_worker_options(args,None,5)
        with self.assertRaises(ValueError):
            run_host.recommendation_worker_options(Namespace(paid_service=False,test_owner=None,daily_notice_limit=100),None,5)

    def test_integration_attempt_limit_is_bounded_and_opt_in(self):
        for limit in (1, 5, 20, 30):
            self.assertEqual(run_host.integration_attempt_limit(
                Namespace(paid_integration=True, max_notice_attempts=limit)), limit)
        for limit in (0, -1, 31, True):
            with self.assertRaises(ValueError):
                run_host.integration_attempt_limit(Namespace(paid_integration=True,max_notice_attempts=limit))
        with self.assertRaises(ValueError):
            run_host.integration_attempt_limit(Namespace(paid_integration=False,max_notice_attempts=20))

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
                                     "VITE_SECRET": "secret", "B_RECOMMENDATION_WORKER_ENABLED": "true",
                                     "B_RECOMMENDATION_TEST_OWNER": "previous-user"}):
            env = run_host.base_env()
            for key in ("ANTHROPIC_API_KEY", "CAMPUS_DB_PASSWORD", "B_DB_PASSWORD",
                        "SPRING_DATASOURCE_URL", "VITE_SECRET", "B_RECOMMENDATION_TEST_OWNER"):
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

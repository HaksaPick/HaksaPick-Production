"""Portable single-host integration launcher. No secrets in commands or source."""
from __future__ import annotations

import argparse
import getpass
import os
from pathlib import Path
import re
import secrets
import shutil
import signal
import socket
import subprocess
import sys
import time
from uuid import UUID
from urllib.error import HTTPError, URLError
from urllib.request import urlopen
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
RUNTIME = ROOT / ".runtime"
KEYS = {
    "CAMPUS_DB_URL", "CAMPUS_DB_USER", "CAMPUS_DB_PASSWORD",
    "ANTHROPIC_API_KEY", "HAKSAPICK_DAILY_MAX_CALLS", "HAKSAPICK_DAILY_BUDGET_USD",
    "HAKSAPICK_BUDGET_LEDGER_PATH", "HAKSAPICK_CORE_INTERNAL_TOKEN",
    "CORE_PORT", "BACKEND_PORT", "FRONTEND_PORT",
}
ALIASES = {"CAMPUS_DB_URL": "B_JDBC_URL", "CAMPUS_DB_USER": "B_DB_USER",
           "CAMPUS_DB_PASSWORD": "B_DB_PASSWORD"}
PROJECT = "rvodfcmygatyxgxqmsoo"


def read_config(path: Path) -> dict[str, str]:
    values = {}
    if not path.exists():
        return values
    for number, raw in enumerate(path.read_text(encoding="utf-8-sig").splitlines(), 1):
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        key, sep, value = line.partition("=")
        key, value = key.strip(), value.strip()
        if not sep or key not in KEYS or key in values:
            raise ValueError(f"Invalid or duplicate host config key at line {number}")
        if value[:1] in ("'", '"'):
            if len(value) < 2 or value[-1] != value[0]:
                raise ValueError(f"Unclosed host config quote at line {number}")
            value = value[1:-1]
        values[key] = value
    return values


def config_value(values, key, default=""):
    return os.environ.get(key) or values.get(key) or os.environ.get(ALIASES.get(key, ""), "") or default


def validate_db(url, user, password):
    direct = re.fullmatch(
        rf"jdbc:postgresql://db\.{PROJECT}\.supabase\.co:5432/postgres\?[^#\s]+", url)
    pool = re.fullmatch(
        r"jdbc:postgresql://[a-z0-9.-]+\.pooler\.supabase\.com:5432/postgres\?[^#\s]+", url)
    if not ((direct and user == "haksapick_b") or
            (pool and user == f"haksapick_b.{PROJECT}")):
        raise ValueError("Use the restricted HaksaPick Supabase JDBC session connection, never H2/admin.")
    if not re.search(r"[?&]sslmode=(require|verify-ca|verify-full)(&|$)", url) or \
            re.search(r"[?&](user|password|sslpassword)=", url, re.I) or not password:
        raise ValueError("TLS and separate DB credentials are required.")


def base_env():
    # Runtime secrets are injected into only the processes that need them.
    # Also remove inherited Spring and Vite overrides that could bypass the test mode.
    blocked = ("ANTHROPIC_", "CAMPUS_", "B_", "HAKSAPICK_", "SPRING_", "VITE_",
               "LANGCHAIN_", "LANGSMITH_", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS",
               "GRADLE_OPTS", "_JAVA_OPTIONS")
    result = {k: v for k, v in os.environ.items() if not k.upper().startswith(blocked)}
    result.update(HAKSAPICK_PAID_ENABLED="0", HAKSAPICK_RECOMMENDATION_ENABLED="0",
                  B_RECOMMENDATION_WORKER_ENABLED="false", LANGSMITH_TRACING="false",
                  LANGCHAIN_TRACING_V2="false")
    return result


def tool(name):
    found = shutil.which(name)
    if not found:
        raise RuntimeError(f"Required tool missing: {name}")
    return found


def gradle(*args):
    return ([str(ROOT / "backend" / "gradlew.bat")] if os.name == "nt"
            else ["sh", str(ROOT / "backend" / "gradlew")]) + ["--no-daemon", *args]


def checked(command, directory, env):
    # Commands are fixed argument arrays; credentials are passed only in env.
    subprocess.run(command, cwd=ROOT / directory, env=env, check=True)


def assert_report(name):
    file = ROOT / "backend" / "build/test-results/test" / f"TEST-{name}.xml"
    report = ET.parse(file).getroot()
    if int(report.get("tests", "0")) < 1 or any(
            int(report.get(key, "0")) for key in ("failures", "errors", "skipped")):
        raise RuntimeError(f"Required test did not pass: {name}")


def archive_test_report(name):
    # Preserve the report even when another Gradle test replaces test-results/test.
    source = ROOT / "backend" / "build/test-results/test" / f"TEST-{name}.xml"
    if source.is_file():
        target = RUNTIME / "test-reports"
        target.mkdir(mode=0o700, parents=True, exist_ok=True)
        shutil.copy2(source, target / source.name)
        print(f"Test report saved: {target / source.name}", flush=True)


def db_test(name, flag, env):
    try:
        checked(gradle("test", "--tests", name, "--rerun-tasks", "--console=plain"),
                "backend", {**env, flag: "1"})
        assert_report(name)
    finally:
        archive_test_report(name)


def verify_ports(ports):
    if len(set(ports)) != len(ports) or any(not 1024 <= p <= 65535 for p in ports):
        raise ValueError("Ports must be distinct and between 1024 and 65535.")
    for port in ports:
        with socket.socket() as sock:
            try:
                sock.bind(("127.0.0.1", port))
            except OSError:
                raise RuntimeError(f"Port {port} unavailable; stop the previous service.") from None


def wait_http(url, expected, process, timeout=90):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if process.poll() is not None:
            raise RuntimeError(f"Service exited before readiness: {url}")
        try:
            with urlopen(url, timeout=2) as response:
                if response.status == expected:
                    return
        except HTTPError as error:
            if error.code == expected:
                return
        except (URLError, TimeoutError, OSError):
            pass
        time.sleep(0.5)
    raise RuntimeError(f"Readiness check failed: {url}")


class Services:
    def __init__(self):
        self.processes = []
        self.job = None
        if os.name == "nt":
            from windows_process_job import WindowsProcessJob
            self.job = WindowsProcessJob()

    def start(self, name, command, directory, env):
        RUNTIME.mkdir(mode=0o700, exist_ok=True)
        with (RUNTIME / f"{name}.log").open("ab") as log:
            kwargs = ({"creationflags": subprocess.CREATE_NEW_PROCESS_GROUP} if os.name == "nt"
                      else {"start_new_session": True})
            process = subprocess.Popen(command, cwd=ROOT / directory, env=env,
                                       stdout=log, stderr=subprocess.STDOUT, **kwargs)
        self.processes.append(process)
        if self.job:
            try:
                self.job.assign(process)
            except BaseException:
                # Never continue with an untracked service if job assignment fails.
                subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=False)
                raise
        return process

    def close(self):
        if self.job:
            # Closing the job also stops descendants whose Poetry/npm parent exited.
            # A second Ctrl+C must not interrupt cleanup halfway through.
            previous = signal.signal(signal.SIGINT, signal.SIG_IGN)
            try:
                self.job.close()
                for process in reversed(self.processes):
                    process.wait(timeout=10)
            finally:
                signal.signal(signal.SIGINT, previous)
            return
        for process in reversed(self.processes):
            if process.poll() is not None:
                continue
            if os.name == "nt":
                # Only terminate the tree launched by this invocation.
                subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"],
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=False)
            else:
                try:
                    os.killpg(process.pid, signal.SIGTERM)
                except ProcessLookupError:
                    pass
                try:
                    process.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    os.killpg(process.pid, signal.SIGKILL)
            try:
                process.wait(timeout=5)
            except subprocess.TimeoutExpired:
                process.kill()


def build(env, local=False):
    checked(gradle("bootJar", "--console=plain"), "backend", env)
    command = [tool("npm"), "run", "build"]
    if local:
        command += ["--", "--mode", "local-integration", "--outDir", "dist-local"]
    checked(command, "frontend", env)


def integration_owner(args):
    if not args.paid_integration:
        if args.test_owner is not None:
            raise ValueError("--test-owner requires --paid-integration")
        return None
    try:
        owner = str(UUID(args.test_owner or ""))
    except ValueError:
        raise ValueError("--paid-integration requires --test-owner with the current guest user UUID") from None
    if owner != args.test_owner:
        raise ValueError("Use the exact guest user UUID.")
    return owner


def integration_attempt_limit(args):
    maximum = getattr(args, "max_notice_attempts", 5)
    if type(maximum) is not int or not 1 <= maximum <= 30:
        raise ValueError("--max-notice-attempts must be between 1 and 30")
    if maximum != 5 and not args.paid_integration:
        raise ValueError("--max-notice-attempts requires --paid-integration")
    return maximum


def recommendation_worker_options(args, owner, maximum):
    """Keep one-user QA opt-in separate from the normal authenticated multi-user service."""
    daily = getattr(args, "daily_notice_limit", 30)
    if type(daily) is not int or not 1 <= daily <= 200:
        raise ValueError("--daily-notice-limit must be between 1 and 200")
    if daily != 30 and not getattr(args,"paid_service",False):
        raise ValueError("--daily-notice-limit requires --paid-service")
    if getattr(args, "paid_service", False):
        if owner or args.test_owner:
            raise ValueError("--paid-service does not accept --test-owner")
        return True, ["--haksapick.recommendation.recovery-enabled=false",
                      f"--haksapick.recommendation.daily-evaluation-limit={daily}"], (
            f"Service worker ON (all server-identified users; shared daily notice cap {daily}; Core daily/cost caps unchanged; periodic recovery OFF).")
    if owner:
        return True, [f"--haksapick.recommendation.test-owner={owner}",
                      f"--haksapick.recommendation.test-attempt-limit={maximum}"], (
            f"Scoped worker ON (recipient {owner}, max {maximum} paid notice attempts per launch; recovery OFF).")
    return False, [], "Worker OFF."


def run(args):
    owner = integration_owner(args)
    attempt_limit = integration_attempt_limit(args)
    worker_enabled, worker_args, mode_label = recommendation_worker_options(args,owner,attempt_limit)
    if owner:
        print(f"Recommendation recipient: {owner} | launch cap: {attempt_limit} notice attempts; "
              "the shared daily cap and Core cost limits still apply.", flush=True)
    elif worker_enabled:
        print("Recommendation recipients: all server-identified users; no manual user ID. "
              "Shared daily/cost caps apply; periodic background recovery is OFF.", flush=True)
    env = base_env()
    if args.build_only:
        build(env)
        print("Production artifacts: backend/build/libs and frontend/dist (platform integration required).")
        return
    config = read_config(ROOT / ".env.host")
    url = config_value(config, "CAMPUS_DB_URL") or input("Supabase JDBC URL: ").strip()
    user = config_value(config, "CAMPUS_DB_USER") or input("Restricted DB user: ").strip()
    password = config_value(config, "CAMPUS_DB_PASSWORD") or getpass.getpass("DB password: ")
    validate_db(url, user, password)
    db = {**env, "CAMPUS_DB_URL": url, "CAMPUS_DB_USER": user, "CAMPUS_DB_PASSWORD": password}
    if args.smoke_only:
        db_test("com.haksapick.SharedDatabaseRollbackTest", "HAKSAPICK_RUN_SHARED_DB_SMOKE", db)
        db_test("com.haksapick.chat.SharedRecommendationProgressDatabaseTest", "HAKSAPICK_RUN_SHARED_DB_SMOKE", db)
        print("PASS: shared DB rollback")
        return

    ports = [int(config_value(config, k, d)) for k, d in
             (("CORE_PORT", "18000"), ("BACKEND_PORT", "18080"), ("FRONTEND_PORT", "5175"))]
    verify_ports(ports)
    core_port, backend_port, frontend_port = ports
    paid = args.paid_chat or args.paid_smoke or args.paid_integration or getattr(args,"paid_service",False)
    token = config_value(config, "HAKSAPICK_CORE_INTERNAL_TOKEN") or secrets.token_hex(32)
    if len(token) < 32:
        raise ValueError("Internal token must be at least 32 characters.")
    core = {**env, "HAKSAPICK_CORE_INTERNAL_TOKEN": token,
            "HAKSAPICK_TRACE_ENABLED": "1", "PYTHONUNBUFFERED": "1"}
    if paid:
        from decimal import Decimal
        key = config_value(config, "ANTHROPIC_API_KEY") or getpass.getpass("Claude API key: ")
        calls = int(config_value(config, "HAKSAPICK_DAILY_MAX_CALLS", "10"))
        budget = Decimal(config_value(config, "HAKSAPICK_DAILY_BUDGET_USD", "1"))
        if not key or not budget.is_finite() or not Decimal("0.44096") <= budget <= 20 or not 1 <= calls <= 600:
            raise ValueError("A key and bounded daily budget (USD 0.44096–20, 1–600 calls) are required.")
        ledger = config_value(config, "HAKSAPICK_BUDGET_LEDGER_PATH", str(RUNTIME / "ai-budget.sqlite3"))
        core.update(ANTHROPIC_API_KEY=key, HAKSAPICK_PAID_ENABLED="1",
                    HAKSAPICK_RECOMMENDATION_ENABLED="1" if args.paid_smoke or worker_enabled else "0",
                    HAKSAPICK_DAILY_MAX_CALLS=str(calls), HAKSAPICK_DAILY_BUDGET_USD=str(budget),
                    HAKSAPICK_BUDGET_LEDGER_PATH=str(Path(ledger).expanduser().resolve()))
    db_test("com.haksapick.SharedDatabaseRollbackTest", "HAKSAPICK_RUN_SHARED_DB_SMOKE", db)
    print("PASS: shared DB rollback", flush=True)
    if not args.paid_smoke:
        build(env, local=True)
    internal = f"http://127.0.0.1:{core_port}/internal/haksapick"
    backend = {**db, "HAKSAPICK_CORE_INTERNAL_TOKEN": token,
               "B_CORE_URL": internal + "/interpret", "B_CORE_RANK_URL": internal + "/rank",
               "B_CORE_RECOMMEND_URL": internal + "/recommend"}
    services = Services()
    try:
        core_proc = services.start("core", [tool("poetry"), "run", "uvicorn", "app.main:app",
                                   "--host", "127.0.0.1", "--port", str(core_port)], "core", core)
        wait_http(f"http://127.0.0.1:{core_port}/health", 200, core_proc)
        if args.paid_smoke:
            # Verify the exact protected POST route and token with invalid input.
            # Validation rejects it before inference, so this cannot incur API cost.
            from urllib.request import Request
            probe = Request(internal + "/interpret", data=b"{}", method="POST",
                            headers={"Content-Type": "application/json",
                                     "X-HaksaPick-Internal-Token": token})
            try:
                with urlopen(probe, timeout=5) as response:
                    raise RuntimeError(f"Unexpected Core contract probe HTTP {response.status}")
            except HTTPError as error:
                if error.code != 422:
                    raise RuntimeError(f"Core contract probe failed: HTTP {error.code}") from None
            print("PASS: authenticated Core POST validation (no provider call)", flush=True)
            db_test("com.haksapick.chat.PaidSharedFlowTest", "HAKSAPICK_RUN_PAID_SHARED_SMOKE", backend)
            print("PASS: paid shared flow (test-owner rows rolled back)")
            return
        jars = [p for p in (ROOT / "backend/build/libs").glob("*.jar") if not p.name.endswith("-plain.jar")]
        if len(jars) != 1:
            raise RuntimeError("Expected exactly one executable backend JAR; clean stale build artifacts.")
        if worker_enabled:
            backend["B_RECOMMENDATION_WORKER_ENABLED"] = "true"
        backend_proc = services.start("backend", [tool("java"), "-jar", str(jars[0]),
            "--spring.profiles.active=dev,supabase", "--server.address=127.0.0.1",
            f"--server.port={backend_port}", *worker_args], "backend", backend)
        wait_http(f"http://127.0.0.1:{backend_port}/api/tools/haksapick/me", 401, backend_proc)
        front = services.start("frontend", [tool("npm"), "run", "preview", "--", "--host",
            "127.0.0.1", "--port", str(frontend_port), "--strictPort", "--outDir", "dist-local"],
            "frontend", {**env, "CAMPUS_BACKEND_URL": f"http://127.0.0.1:{backend_port}"})
        address = f"http://localhost:{frontend_port}/tools/haksapick/"
        wait_http(address, 200, front)
        wait_http(f"http://127.0.0.1:{frontend_port}/api/tools/haksapick/me", 401, front)
        print(f"READY: {address}\nLoopback integration only; real shared DB. {mode_label}\n"
              "Logs: .runtime/*.log | Ctrl+C stops all three services.", flush=True)
        while all(p.poll() is None for p in services.processes):
            time.sleep(1)
        raise RuntimeError("A service exited; see .runtime logs.")
    finally:
        services.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--build-only", action="store_true", help="build deployable artifacts without secrets")
    mode.add_argument("--smoke-only", action="store_true", help="real DB rollback, no paid calls")
    mode.add_argument("--paid-smoke", action="store_true", help="bounded real Claude test, no shared worker")
    mode.add_argument("--paid-chat", action="store_true", help="start local built UI with real Claude chat")
    mode.add_argument("--paid-integration", action="store_true", help="real chat and recommendation for one explicit guest only")
    mode.add_argument("--paid-service", action="store_true", help="real chat, recommendation and notification for all server-identified users; no manual user ID")
    parser.add_argument("--test-owner", help="exact guest user UUID, required for --paid-integration")
    parser.add_argument("--max-notice-attempts", type=int, default=5,
                        help="1-30 notice attempts per integration launch (default 5); daily/cost caps unchanged")
    parser.add_argument("--daily-notice-limit",type=int,default=30,
                        help="1-200 shared notice attempts per KST day in service mode (default 30); existing usage and Core cost/call caps unchanged")
    args = parser.parse_args()
    try:
        run(args)
    except KeyboardInterrupt:
        print("\nStopped.")
    except (ValueError, RuntimeError, OSError, subprocess.CalledProcessError, ET.ParseError) as exc:
        # Do not print subprocess environments or credential values.
        print(f"Failed: {type(exc).__name__}: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

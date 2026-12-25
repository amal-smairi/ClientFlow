#!/usr/bin/env python3
"""Run a localhost-only acceptance stack against separately named MySQL schemas.

This tool never selects the application's existing database names. It does not
drop schemas, migrate production data, or enable external provider delivery.
"""
import argparse
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import signal
import subprocess
import sys
import time
import urllib.error
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SERVICES = ["auth", "customer", "sales", "marketing", "support", "analytics",
            "workflow", "integration", "notification", "platform", "inventory"]


def ready(port, path="/api/v1/not-a-route"):
    try:
        with urllib.request.urlopen(f"http://127.0.0.1:{port}{path}", timeout=2):
            return True
    except urllib.error.HTTPError as error:
        return error.code in (401, 404)
    except (OSError, urllib.error.URLError):
        return False


def is_bootable_jar(path):
    try:
        with zipfile.ZipFile(path) as archive:
            manifest = archive.read("META-INF/MANIFEST.MF").decode("utf-8")
        return "Main-Class: org.springframework.boot.loader.JarLauncher" in manifest
    except (OSError, KeyError, UnicodeDecodeError, zipfile.BadZipFile):
        return False


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["start", "stop", "status"])
    parser.add_argument("--namespace", default="uniq_acceptance")
    parser.add_argument("--db-port", type=int, default=13306)
    parser.add_argument("--base-port", type=int, default=18080)
    parser.add_argument("--mysql", default="mysql")
    parser.add_argument("--only", help="Comma-separated services to start or stop; gateway is also accepted.")
    args = parser.parse_args()
    selected=set(args.only.split(",")) if args.only else set(["gateway"]+SERVICES)
    if not selected.issubset(set(["gateway"]+SERVICES)):
        parser.error("Unknown service in --only.")
    if not re.fullmatch(r"uniq_(acceptance|test)[a-z0-9_]{0,20}", args.namespace):
        parser.error("Use a dedicated uniq_acceptance* or uniq_test* namespace.")
    if args.db_port == 3306:
        parser.error("The acceptance runner requires a separate MySQL server port.")
    state = ROOT / ".runtime" / args.namespace
    state.mkdir(parents=True, exist_ok=True)
    state.chmod(0o700)
    manifest = state / "processes.json"
    if args.action == "stop":
        rows = json.loads(manifest.read_text()) if manifest.exists() else []
        targets=[]
        for row in reversed(rows):
            if row["service"] not in selected:
                continue
            result = subprocess.run(["ps", "-p", str(row["pid"]), "-o", "args="], capture_output=True, text=True)
            if f"-Duniq.crm.teststack={args.namespace}" in result.stdout:
                os.kill(row["pid"], signal.SIGTERM)
                targets.append(row)
        deadline=time.monotonic()+20
        while targets:
            remaining=[]
            for row in targets:
                result=subprocess.run(["ps","-p",str(row["pid"]),"-o","args="],capture_output=True,text=True)
                if f"-Duniq.crm.teststack={args.namespace}" in result.stdout:
                    remaining.append(row)
            if not remaining:break
            if time.monotonic()>=deadline:
                raise SystemExit("Test services are still stopping; wait before backup: "+", ".join(row["service"] for row in remaining))
            targets=remaining
            time.sleep(0.25)
        print("Stopped matching test-stack processes; test databases were retained.")
        return
    if args.action == "status":
        for index, service in enumerate(["gateway"] + SERVICES):
            print(f"{service}: {'ready' if ready(args.base_port + index) else 'stopped'}")
        return
    if any(ready(args.base_port + index) for index,service in enumerate(["gateway"]+SERVICES) if service in selected):
        parser.error("An acceptance port is already in use. Check status or stop that stack first.")
    secret_path = state / "jwt-secret"
    if not secret_path.exists():
        secret_path.write_text(secrets.token_urlsafe(72))
        secret_path.chmod(0o600)
    jwt_secret = secret_path.read_text().strip()
    mysql_config = state / "mysql-client.cnf"
    user = os.environ.get("CRM_TEST_DB_USER", "root")
    password = os.environ.get("CRM_TEST_DB_PASSWORD", "")
    if any(c in user + password for c in "\r\n\0"):
        parser.error("Invalid database credentials.")
    mysql_config.write_text(f"[client]\nuser={user}\npassword=\"{password.replace(chr(92), chr(92)*2).replace(chr(34), chr(92)+chr(34))}\"\nhost=127.0.0.1\nport={args.db_port}\nprotocol=TCP\n")
    mysql_config.chmod(0o600)
    sql = "\n".join(f"CREATE DATABASE IF NOT EXISTS `{args.namespace}_{service}` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;" for service in SERVICES)
    subprocess.run([args.mysql, f"--defaults-file={mysql_config}"], input=sql, text=True, check=True)
    instances = {f"{service}-service": [{"uri": f"http://127.0.0.1:{args.base_port + index + 1}"}]
                 for index, service in enumerate(SERVICES)}
    common = {
        "server.address": "127.0.0.1",
        "eureka.client.enabled": False,
        "spring.cloud.discovery.client.simple.instances": instances,
        "spring.datasource.username": user,
        "spring.datasource.password": password,
        "spring.datasource.hikari.maximum-pool-size": 3,
        "spring.datasource.hikari.minimum-idle": 0,
        "server.tomcat.threads.max": 25,
        "spring.jpa.hibernate.ddl-auto": "validate",
        "crm.integrations.live-enabled": False,
        "app.mail.dispatch-enabled": os.environ.get("CRM_TEST_MAIL_ENABLED", "false") == "true",
        "app.mail.mode": "smtp" if os.environ.get("CRM_TEST_MAIL_ENABLED") == "true" else "disabled",
        "spring.mail.host": "127.0.0.1",
        "spring.mail.port": 11025,
        "spring.mail.properties.mail.smtp.auth": False,
        "spring.mail.properties.mail.smtp.starttls.enable": False,
        "logging.level.root": "WARN",
    }
    base_env = os.environ.copy()
    base_env.update(CRM_JWT_SECRET=jwt_secret, CRM_GATEWAY_URL=f"http://127.0.0.1:{args.base_port}",
                    CRM_PUBLIC_URL=os.environ.get("CRM_TEST_PUBLIC_URL", "http://localhost:5173"),
                    CRM_DOCUMENT_ROOT=str(state / "documents"),
                    CRM_REPORT_EXPORT_ROOT=str(state / "report-exports"),
                    CRM_AI_LIVE_ENABLED="false")
    for index, service in enumerate(SERVICES):
        base_env[f"{service.upper()}_SERVICE_URL"] = f"http://127.0.0.1:{args.base_port + index + 1}"
        base_env[f"{service.upper()}_SERVICE_URI"] = f"http://127.0.0.1:{args.base_port + index + 1}"
    processes = [row for row in json.loads(manifest.read_text()) if row["service"] not in selected] if manifest.exists() else []
    try:
        for index, service in enumerate(["gateway"] + SERVICES):
            if service not in selected:
                continue
            module = "api-gateway" if service == "gateway" else f"{service}-service"
            jar = ROOT / module / "target" / f"{module}-1.0.0.jar"
            container_jar = ROOT / module / "target" / f"{module}-1.0.0-container.jar"
            if not is_bootable_jar(jar) and is_bootable_jar(container_jar):
                jar = container_jar
            if not is_bootable_jar(jar):
                raise RuntimeError(f"Build a bootable JAR for {module} before starting the acceptance stack.")
            # Maven can rebuild target/ while acceptance runs. Each process uses
            # its own immutable artifact, preventing lazy class-loading failures.
            artifact_dir=state/"jars"
            artifact_dir.mkdir(exist_ok=True)
            runtime_jar=artifact_dir/f"{module}-{secrets.token_hex(5)}.jar"
            shutil.copyfile(jar,runtime_jar)
            properties = dict(common, **{"server.port": args.base_port + index})
            if service != "gateway":
                properties["spring.datasource.url"] = f"jdbc:mysql://127.0.0.1:{args.db_port}/{args.namespace}_{service}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
            env = dict(base_env, SPRING_APPLICATION_JSON=json.dumps(properties))
            with (state / f"{service}.log").open("wb") as log:
                child = subprocess.Popen(["java", "-Xmx192m", "-XX:MaxMetaspaceSize=192m",
                                          f"-Duniq.crm.teststack={args.namespace}", "-jar", str(runtime_jar)],
                                         cwd=ROOT, env=env, stdout=log, stderr=subprocess.STDOUT,
                                         start_new_session=True)
            processes.append({"service": service, "pid": child.pid, "port": args.base_port + index})
            manifest.write_text(json.dumps(processes, indent=2))
        deadline = time.monotonic() + 120
        while time.monotonic() < deadline:
            missing = [row["service"] for row in processes if row["service"] in selected and not ready(row["port"], "/api/auth/bootstrap" if row["service"] in ("auth", "gateway") else "/api/v1/not-a-route")]
            if not missing:
                print(f"Acceptance stack ready: http://127.0.0.1:{args.base_port}; logs {state}")
                return
            time.sleep(2)
        raise RuntimeError("Services not ready: " + ", ".join(missing) + "; inspect the private test logs.")
    except Exception:
        print(f"Process manifest saved at {manifest}; stop with this runner's stop action.", file=sys.stderr)
        raise


if __name__ == "__main__":
    main()

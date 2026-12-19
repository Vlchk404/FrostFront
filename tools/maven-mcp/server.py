"""Maven/FrostFront build MCP server (stdio).

Gives Claude tools to build the plugin, run JUnit tests, read surefire
reports, deploy the jar to the local Paper test server and talk to the
server console (via _mods/srvctl.py on TCP 127.0.0.1:25599).

Run: python -B tools/maven-mcp/server.py
"""
from __future__ import annotations

import os
import re
import shutil
import socket
import subprocess
import time
from pathlib import Path

from mcp.server.fastmcp import FastMCP

ROOT = Path(__file__).resolve().parents[2]            # winter-server/
MODULE = ROOT / "frostfront"
SERVER_DIR = ROOT / "server"
SERVER_PLUGINS = SERVER_DIR / "plugins"
JAR = MODULE / "target" / "FrostFront-0.2.0.jar"
JAVA_HOME = r"C:\Program Files\Eclipse Adoptium\jdk-25.0.2.10-hotspot"
MVN = r"C:\ProgramData\chocolatey\lib\maven\apache-maven-3.9.16\bin\mvn.cmd"
SRVCTL_PORT = 25599
GAME_PORT = 25565

mcp = FastMCP("maven-frostfront")


def _env() -> dict:
    env = os.environ.copy()
    env["JAVA_HOME"] = JAVA_HOME
    # never let a configured HTTP proxy break maven (offline mode is used anyway)
    for k in ("HTTP_PROXY", "HTTPS_PROXY", "http_proxy", "https_proxy"):
        env.pop(k, None)
    return env


def _run(args: list[str], timeout: int = 300) -> dict:
    try:
        p = subprocess.run([MVN, "-o", "-B"] + args, cwd=str(MODULE), env=_env(),
                           capture_output=True, text=True, encoding="utf-8", errors="replace",
                           timeout=timeout)
        out = (p.stdout or "") + (("\n" + p.stderr) if p.stderr else "")
        return {"exit": p.returncode, "output": out[-8000:]}
    except subprocess.TimeoutExpired as e:
        return {"exit": -1, "output": "TIMEOUT after %ss\n%s" % (timeout, (e.stdout or "")[-2000:])}
    except FileNotFoundError as e:
        return {"exit": -2, "output": "mvn not found: %s" % e}


def _test_summary(output: str) -> dict:
    tests = int(sum(int(m) for m in re.findall(r"Tests run: (\d+),", output)))
    fails = int(sum(int(m) for m in re.findall(r"Tests run: \d+, Failures: (\d+),", output)))
    errors = int(sum(int(m) for m in re.findall(r"Failures: \d+, Errors: (\d+),", output)))
    skipped = int(sum(int(m) for m in re.findall(r"Errors: \d+, Skipped: (\d+)", output)))
    return {"tests": tests, "failures": fails, "errors": errors, "skipped": skipped}


@mcp.tool()
def mvn_package(clean: bool = False, skip_tests: bool = False, timeout_s: int = 300) -> str:
    """Build the FrostFront plugin jar offline (mvn -o package). Returns exit code, jar path/size and build output tail."""
    args = []
    if clean:
        args.append("clean")
    args.append("package")
    if skip_tests:
        args.append("-DskipTests")
    r = _run(args, timeout=timeout_s)
    jar = MODULE / "target" / "FrostFront-0.2.0.jar"
    info = f"exit={r['exit']}"
    if jar.exists():
        info += f" jar={jar} size={jar.stat().st_size}"
    return info + "\n" + r["output"]


@mcp.tool()
def mvn_test(test_filter: str = "", timeout_s: int = 300) -> str:
    """Run JUnit tests offline (mvn -o test). Optional test_filter like 'WarmthMathTest' or 'WarmthMathTest#fireAlwaysWarms'."""
    args = ["test"]
    if test_filter:
        args.append(f"-Dtest={test_filter}")
    r = _run(args, timeout=timeout_s)
    summary = _test_summary(r["output"])
    lines = [l for l in r["output"].splitlines() if "Tests run:" in l or "FAIL" in l or "ERROR" in l]
    return f"exit={r['exit']} summary={summary}\n" + "\n".join(lines[-30:])


@mcp.tool()
def surefire_report() -> str:
    """Read target/surefire-reports and return passed/failed tests per class."""
    d = MODULE / "target" / "surefire-reports"
    if not d.exists():
        return "no surefire-reports yet; run mvn_test first"
    out = []
    for f in sorted(d.glob("*.txt")):
        txt = f.read_text(encoding="utf-8", errors="replace")
        lines = txt.splitlines()
        first = next((l for l in lines if "Tests run" in l), lines[0] if lines else "")
        out.append(f"{f.stem}: {first.strip()}")
        for l in txt.splitlines():
            if "<<< FAILURE" in l or "<<< ERROR" in l:
                out.append("   " + l.strip())
    return "\n".join(out) if out else "empty"


@mcp.tool()
def deploy_jar(copy_config: bool = True) -> str:
    """Copy the built FrostFront jar (and optionally config.yml) into the local Paper test server plugins folder."""
    if not JAR.exists():
        return f"jar not found: {JAR}; run mvn_package first"
    dest = SERVER_PLUGINS / JAR.name
    shutil.copy2(JAR, dest)
    msg = f"deployed {dest} ({dest.stat().st_size} bytes)"
    if copy_config:
        cfg = MODULE / "src" / "main" / "resources" / "config.yml"
        dd = SERVER_PLUGINS / "FrostFront" / "config.yml"
        if dd.parent.exists():
            shutil.copy2(cfg, dd)
            msg += f"; config copied to {dd}"
    return msg


def _console(cmd: str) -> str:
    try:
        with socket.create_connection(("127.0.0.1", SRVCTL_PORT), timeout=4) as s:
            s.sendall((cmd + "\n").encode("utf-8"))
        return "sent"
    except OSError as e:
        return f"server console not reachable on {SRVCTL_PORT}: {e}"


@mcp.tool()
def server_command(command: str) -> str:
    """Send a console command to the running Paper test server via srvctl (TCP 127.0.0.1:25599)."""
    return _console(command)


@mcp.tool()
def server_status() -> str:
    """Report whether the Paper test server (25565) and its control port (25599) are listening and show the last log lines."""
    def listening(port: int) -> bool:
        try:
            with socket.create_connection(("127.0.0.1", port), timeout=1.5):
                return True
        except OSError:
            return False
    parts = [f"game 25565: {'up' if listening(GAME_PORT) else 'down'}",
             f"control 25599: {'up' if listening(SRVCTL_PORT) else 'down'}"]
    log = ROOT / "_mods" / "srv_out.log"
    if log.exists():
        tail = log.read_text(encoding="utf-8", errors="replace").splitlines()[-15:]
        tail = [re.sub(r"\x1b\[[0-9;]*m", "", l) for l in tail]
        parts.append("--- srv_out.log tail ---\n" + "\n".join(tail))
    return "\n".join(parts)


@mcp.tool()
def server_players() -> str:
    """Ask the running test server for its player list (console command 'list')."""
    return _console("list")


if __name__ == "__main__":
    mcp.run(transport="stdio")

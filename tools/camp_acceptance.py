#!/usr/bin/env python3
"""Six-start camp settlement acceptance, with evidence-based verdicts.

Creates a new isolated acceptance directory, then starts a real dedicated Minecraft server six
times through the `campAcceptance` Gradle run. Each start corresponds to one phase:

  1  charge landed, authorization failed
  2  restart + JOIN finishes it (first login)
  2  a second login changes nothing, then advances
  3  charge again and drop the world receipt before the save
  4  restart rebuilds the receipt from the player save; the pending intent is kept
  5  restart again: the receipt is complete in the loaded save, so pending is cleared

A start only counts if it printed at least one `ACCEPTANCE PASS` and no
`ACCEPTANCE FAIL`; after all six, the result file must contain the exact phase
sequence with `pendingKept=true` and `pendingCleared=true`. A run that never reaches
the harness therefore fails instead of reporting success.

Cross-platform on purpose (cloud review on 00bd033): it uses `python` and the Gradle
wrapper, and lets the wrapper find Java through `JAVA_HOME` or `PATH`.
"""

import os
import uuid
import signal
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RUN_ID = uuid.uuid4().hex
RUN = ROOT / "run" / "camp-acceptance" / RUN_ID
PHASE = RUN / "g2-camp-acceptance.phase"
RESULT = RUN / "g2-camp-acceptance.result"

EXPECTED_PHASES = ["1", "2", "2", "3", "4", "5"]
SERVER_PROPERTIES = [
    "online-mode=false",
    "server-ip=127.0.0.1",
    "server-port=0",
    "level-type=minecraft:flat",
    "level-name=world",
    "spawn-protection=0",
    "max-players=4",
    "view-distance=4",
    "simulation-distance=4",
    "difficulty=peaceful",
    "allow-nether=false",
    "enable-command-block=false",
    "sync-chunk-writes=false",
]


def reset() -> None:
    source = Path(os.environ.get("CAMP_EULA_FILE", ROOT / "run" / "server" / "eula.txt"))
    if not source.is_file() or "eula=true" not in source.read_text(encoding="utf8").splitlines():
        raise SystemExit("Set CAMP_EULA_FILE to your existing accepted development-server eula.txt")
    RUN.mkdir(parents=True, exist_ok=False)
    print(f"camp acceptance evidence: {RUN}", flush=True)
    (RUN / "eula.txt").write_bytes(source.read_bytes())
    (RUN / "server.properties").write_text("\n".join(SERVER_PROPERTIES) + "\n", encoding="ascii")
    PHASE.write_text("1\n", encoding="ascii")


def gradlew() -> Path:
    return ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")


def run_start(number: int) -> str:
    print(f"=== camp acceptance start {number} (phase {PHASE.read_text().splitlines()[0]}) ===",
          flush=True)
    timeout = int(os.environ.get("CAMP_ACCEPTANCE_TIMEOUT", "600"))
    process = subprocess.Popen(
        [str(gradlew()), "runCampAcceptance", f"-PcampRun={RUN_ID}", "--console=plain"],
        cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
        text=True, encoding="utf-8", errors="replace",
        # A new session/process group lets the timeout kill the Gradle wrapper and the game
        # JVM it spawned; killing only the wrapper would leave the server running on Linux.
        start_new_session=(os.name != "nt"),
    )
    try:
        output, _ = process.communicate(timeout=timeout)
    except subprocess.TimeoutExpired:
        # A harness that never runs (for example because the JVM gate is missing) leaves
        # the server running forever. Kill the wrapper's whole tree so it cannot linger.
        print(f"start {number} failed: no result within {timeout}s (the harness did not stop the server)")
        if os.name == "nt":
            subprocess.run(["taskkill", "/F", "/T", "/PID", str(process.pid)],
                           capture_output=True)
        else:
            try:
                os.killpg(os.getpgid(process.pid), signal.SIGKILL)
            except ProcessLookupError:
                pass
        return "timeout"
    output = output or ""
    relevant = [line for line in output.splitlines() if "ACCEPTANCE " in line]
    for line in relevant:
        print(line)
    if process.returncode != 0:
        print(f"start {number} failed: gradle exit {process.returncode}")
        print(output)
        return "exit"
    if any("ACCEPTANCE FAIL" in line for line in relevant):
        print(f"start {number} failed: FAIL line")
        print(output)
        return "fail"
    if not any("ACCEPTANCE PASS" in line for line in relevant):
        print(f"start {number} failed: no PASS line (the harness did not run)")
        print(output)
        return "nopass"
    return "ok"


def check_result() -> list[str]:
    problems = []
    if not RESULT.exists():
        return ["result file is missing"]
    lines = [line.strip() for line in RESULT.read_text(encoding="utf-8").splitlines()
             if line.strip()]
    failures = [line for line in lines if line.startswith("FAIL")]
    if failures:
        problems.append("result contains FAIL lines: " + "; ".join(failures))

    def phase_lines(phase: str) -> list[str]:
        return [line for line in lines if line.startswith("PASS phase" + phase + " ")]

    if len(phase_lines("1")) != 1:
        problems.append(f"expected one PASS phase1 line, found {len(phase_lines('1'))}")
    if len(phase_lines("2")) < 2:
        problems.append("expected two PASS phase2 lines, found " + str(len(phase_lines("2"))))
    if not any("second login" in line for line in phase_lines("2")):
        problems.append("phase2 never advanced (missing 'second login' line)")
    if len(phase_lines("3")) != 1:
        problems.append(f"expected one PASS phase3 line, found {len(phase_lines('3'))}")
    phase4 = phase_lines("4")
    if len(phase4) != 1 or "pendingKept=true" not in phase4[0]:
        problems.append("phase4 must pass with pendingKept=true")
    phase5 = phase_lines("5")
    if len(phase5) != 1 or "pendingCleared=true" not in phase5[0]:
        problems.append("phase5 must pass with pendingCleared=true")
    return problems


def main() -> int:
    reset()
    if sys.argv[1:] == ["--ecology"]:
        # Deliberately separate save from the payment/recovery protocol.
        phases = ["ecology-write", "ecology-read"]
        for index, phase in enumerate(phases, start=1):
            PHASE.write_text(phase + "\n", encoding="ascii")
            if run_start(index) != "ok":
                return 1
        return 0 if RESULT.read_text(encoding="utf-8").splitlines() == ["PASS " + p for p in phases] else 1
    for index, expected in enumerate(EXPECTED_PHASES, start=1):
        actual = PHASE.read_text().splitlines()[0].strip()
        if actual != expected:
            print(f"start {index}: phase file says {actual}, expected {expected}")
            return 1
        outcome = run_start(index)
        if outcome != "ok":
            return 1

    problems = check_result()
    print("=== result file ===")
    if RESULT.exists():
        print(RESULT.read_text(encoding="utf-8"))
    if problems:
        for problem in problems:
            print("ACCEPTANCE RUN FAIL: " + problem)
        return 1
    print("camp acceptance: all six starts passed with the expected phase sequence")
    return 0


if __name__ == "__main__":
    sys.exit(main())

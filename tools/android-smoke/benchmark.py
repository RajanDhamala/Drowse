"""Build the smoke fixture in a dedicated Linux systemd scope."""

import hashlib
import shutil
import subprocess
import sys
import tempfile
import time
import uuid
from pathlib import Path


FIXTURE = Path(__file__).resolve().parent
REPO = FIXTURE.parents[1]
WRAPPER_SHA = "ad16bca46cb71bb5887c546860d93992aeee35c1fdaf4a242b0a612375d937e0"
MIB = 1024 * 1024


def measure(label, command, apk, memory_current, output):
    log = output / f"{label}.log"
    peak = int(memory_current.read_text())
    started = time.monotonic()
    with log.open("wb") as stream, subprocess.Popen(command, stdout=stream, stderr=subprocess.STDOUT) as build:
        while True:
            peak = max(peak, int(memory_current.read_text()))
            try:
                status = build.wait(timeout=0.1)
                break
            except subprocess.TimeoutExpired:
                pass
    elapsed = time.monotonic() - started
    if status:
        for line in log.read_text(errors="replace").splitlines()[-25:]:
            print(line, file=sys.stderr)
        raise SystemExit(f"{label} failed. See {log}")
    print(f"{label}: {elapsed:.2f} s, {peak / MIB:.1f} MiB sampled peak, {apk.stat().st_size} APK bytes", flush=True)
    return hashlib.sha256(apk.read_bytes()).hexdigest()


def benchmark(unit):
    cgroup = next(line.removeprefix("0::/") for line in Path("/proc/self/cgroup").read_text().splitlines() if line.startswith("0::/"))
    if Path(cgroup).name != unit:
        raise SystemExit("The build must run in its own systemd scope to measure aggregate memory.")
    memory = Path("/sys/fs/cgroup") / cgroup
    memory_current = memory / "memory.current"
    wrapper = REPO / "gradlew"
    wrapper_jar = REPO / "gradle/wrapper/gradle-wrapper.jar"
    if not wrapper.is_file() or not wrapper_jar.is_file():
        raise SystemExit("Generate the pinned Gradle Wrapper before benchmarking.")
    if hashlib.sha256(wrapper_jar.read_bytes()).hexdigest() != WRAPPER_SHA:
        raise SystemExit("The Gradle Wrapper JAR does not match its published SHA-256.")

    reports = FIXTURE / "build/benchmarks"
    reports.mkdir(parents=True, exist_ok=True)
    output = Path(tempfile.mkdtemp(prefix="run-", dir=reports))
    print(f"Logs and APK: {output}", flush=True)
    with tempfile.TemporaryDirectory(prefix="drowse-smoke-") as workspace:
        stage = Path(workspace)
        project = stage / "tools/android-smoke"
        shutil.copytree(FIXTURE, project, ignore=shutil.ignore_patterns("build", ".gradle", ".kotlin", "local.properties", "__pycache__"))
        (stage / "gradle").mkdir()
        shutil.copy2(REPO / "gradle/libs.versions.toml", stage / "gradle")

        command = [
            str(wrapper), "--project-dir", str(project), "--no-daemon", "--no-build-cache", "--console=plain", "--info",
            f"-Dkotlin.daemon.options=runFilesPath={stage / 'kotlin-daemon'},autoshutdownIdleSeconds=30",
            "-Pkotlin.build.report.output=file", "assembleDebug",
        ]
        message = project / "src/main/java/local/drowse/toolchainsmoke/SmokeMessage.kt"
        apk = project / "build/outputs/apk/debug/android-smoke-debug.apk"
        original_apk = measure("clean-project", command, apk, memory_current, output)
        measure("no-change", command, apk, memory_current, output)
        original_message = message.read_text()
        changed_message = original_message.replace("Compose toolchain smoke test", "Compose incremental smoke test")
        if changed_message == original_message:
            raise SystemExit("The benchmark did not find the expected source text to edit.")
        message.write_text(changed_message)
        changed_apk = measure("one-file-edit", command, apk, memory_current, output)
        if changed_apk == original_apk:
            raise SystemExit("The APK was unchanged after the source edit.")
        shutil.copy2(apk, output)
        shutil.copytree(project / "build/reports/kotlin-build", output / "kotlin-build")

    peak = int((memory / "memory.peak").read_text())
    print(f"Kernel peak for the complete benchmark scope: {peak / MIB:.1f} MiB")


if __name__ == "__main__":
    if len(sys.argv) == 2:
        benchmark(sys.argv[1])
    else:
        unit = f"drowse-android-smoke-{uuid.uuid4().hex}.scope"
        try:
            command = ["systemd-run", "--user", "--scope", "--quiet", f"--unit={unit}", "-p", "MemoryAccounting=yes",
                       sys.executable, str(Path(__file__).resolve()), unit]
            raise SystemExit(subprocess.call(command))
        finally:
            subprocess.run(["systemctl", "--user", "stop", unit], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)

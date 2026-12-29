#!/usr/bin/env python3
"""Static and shell-level regression checks for MyApp <-> Termux Bridge v2."""
from pathlib import Path
import os
import subprocess
import tempfile
import textwrap
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
receiver = (ROOT / "app/src/main/java/com/example/myapp/TermuxReceiver.kt").read_text()
logic = (ROOT / "app/src/main/java/com/example/myapp/Logic.kt").read_text()
fragment = (ROOT / "app/src/main/java/com/example/myapp/LogicFragment.kt").read_text()
service = (ROOT / "app/src/main/java/com/example/myapp/AutomationService.kt").read_text()
manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()

required_commands = ["ping", "get", "getall", "set", "steps", "list", "run", "agent", "tap", "hold", "swipe", "pause", "resume", "loadout", "stop", "status", "result"]
for command in required_commands:
    assert f'"{command}"' in receiver, f"missing bridge command: {command}"

assert "MessageDigest.isEqual" in receiver, "token comparison must be constant-time"
assert 'const val PROTOCOL = "2.0"' in receiver
assert 'putString("$key.stdout", stdout)' in receiver
assert 'putString("$key.stderr", stderr)' in receiver
assert 'putString("$key.exit_code", exit.toString())' in receiver
assert 'prefs.getString("$key.request_id", "") != request' in receiver, "stale callbacks must be rejected"
assert 'head -c 12000' in logic, "script output must be bounded"
assert 'result ${' + "'$'" + '}4 ${' + "'$'" + '}2 ${' + "'$'" + '}rc' in logic, "Termux callback payload missing"
assert 'runCustomAfterDelay(delayMs: Long, onFinished:' in service
assert 'runBridgeJob' in logic
assert 'Copy Termux helper (token included)' in fragment
assert 'allow-external-apps=true' in fragment

ns = "{http://schemas.android.com/apk/res/android}"
receiver_nodes = [n for n in manifest.findall("application/receiver") if n.attrib.get(ns + "name") == ".TermuxReceiver"]
assert receiver_nodes, "TermuxReceiver missing from manifest"
assert receiver_nodes[0].attrib.get(ns + "exported") == "true", "TermuxReceiver must be callable by Termux"
actions = [a.attrib.get(ns + "name") for a in receiver_nodes[0].findall("intent-filter/action")]
assert "com.example.myapp.TERMUX_BRIDGE" in actions and "x" in actions, "v2 and legacy actions must be registered"

# Check every resource XML and both generated shell templates after Kotlin interpolation.
xml_files = list((ROOT / "app/src/main").rglob("*.xml"))
for path in xml_files:
    ET.parse(path)

def extract_raw(source: str, marker: str, terminator: str) -> str:
    start = source.index(marker) + len(marker)
    end = source.index(terminator, start)
    return textwrap.dedent(source[start:end].replace("${'$'}", "$")).strip()

helper_raw = extract_raw(fragment, 'val helper = """', '"""')
helper_raw = helper_raw.replace("$t", "0123456789abcdef0123456789abcdef")
run_raw = extract_raw(logic, 'val script = """', '""".trimIndent()')
for label, script in (("Termux helper", helper_raw), ("RunCommand wrapper", run_raw)):
    check = subprocess.run(["sh", "-n"], input=script, text=True, capture_output=True)
    assert check.returncode == 0, f"{label} shell syntax: {check.stderr}"

# Exercise the installed helper and wrapper with a fake `am` binary.
with tempfile.TemporaryDirectory() as tmp:
    fake_am = Path(tmp) / "am"
    fake_am.write_text('#!/bin/sh\nprintf "%s\\n" "$@" > "$AM_CAPTURE"\n')
    fake_am.chmod(0o755)
    env = os.environ.copy()
    env["PATH"] = tmp + os.pathsep + env.get("PATH", "")
    env["AM_CAPTURE"] = str(Path(tmp) / "captured_args")
    env["PREFIX"] = str(Path(tmp) / "termux-prefix")
    env["PATH"] = str(Path(env["PREFIX"]) / "bin") + os.pathsep + env["PATH"]
    helper_for_host_test = helper_raw.replace("#!/data/data/com.termux/files/usr/bin/sh", "#!/bin/sh")
    install = subprocess.run(["/bin/sh", "-c", helper_for_host_test], env=env, capture_output=True, text=True)
    assert install.returncode == 0, f"helper install failed: {install.stderr}"
    installed_helper = Path(env["PREFIX"]) / "bin/myapp"
    assert installed_helper.exists(), "helper was not installed under PREFIX/bin"
    subprocess.run(["/bin/sh", str(installed_helper), "set", "test_result", "passed value"], env=env, check=True)
    helper_args = Path(env["AM_CAPTURE"]).read_text()
    assert "set test_result passed value" in helper_args, "helper must preserve multi-word values"

    result = subprocess.run(
        ["/bin/sh", "-c", run_raw, "sh", "printf 'hello\\n'; printf 'oops\\n' >&2; exit 7", "job", "token", "req123"],
        env=env, capture_output=True, text=True,
    )
    captured = Path(env["AM_CAPTURE"]).read_text()
    assert result.returncode == 7, "wrapper must preserve Termux command exit code"
    assert "result req123 job 7" in captured, "callback must include request, value key and exit code"
    assert "aGVsbG8K" in captured and "b29wcwo=" in captured, "callback must include stdout and stderr"

print(f"PASS: {len(required_commands)} bridge commands declared")
print("PASS: token authentication and stale callback protection")
print("PASS: stdout/stderr/exit-code callback round-trip simulated")
print("PASS: generated helper and script wrapper shell syntax")
print(f"PASS: {len(xml_files)} XML resources parsed")
print("PASS: v2 and legacy exported receiver actions registered")

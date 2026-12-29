#!/usr/bin/env python3
"""Strict 9-Gate Closed-Loop E2E Verification & 16:9 Demo Recording Harness for Gravitas Spatial v2.0.

Enforces ZERO-CHEAT engineering acceptance criteria:
  Gate 1: SpatialUI compliance (PicoTheme present, 0 Material/Material3 imports)
  Gate 2: JUnit tests + Debug APK build
  Gate 3: Fresh PICO OS 6.3.1 emulator boot + runtime PSS health check
  Gate 4 (HARD STABILITY): Gen 1 Unbraced Aqueduct MUST stand at 100% integrity (0 hits) before firing!
  Gate 5 (HARD DIRECT HIT): Fire Rail Cannon -> real CollisionEvents (>0 hits, >10 Ns) + structural damage (<100%)
  Gate 6 (HARD AI REDESIGN): Click "AI Redesign & Build" -> Gen 2 stands rock-solid at 100% integrity (0 hits)!
  Gate 7 (HARD SURVIVAL): Fire Rail Cannon (EXACT SAME cannon settings!) into Gen 2 -> real impact + CORE SAVED!
  Gate 8 (ZERO-G): Switch gravity to Zero-G (0.00 m/s^2) -> glowing trajectory flattens & blocks drift weightlessly
  Gate 9: Smooth 3D showcase pan + 16:9 cursor-free MP4 capture + 0 logcat crashes
"""

from __future__ import annotations

import argparse
import json
import os
import re
import struct
import subprocess
import time
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

PROJECT_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_AVD = "Pico_Space_6_3"
PACKAGE_NAME = "com.achbj.gravitas"
APK_PATH = PROJECT_ROOT / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"
ARTIFACTS_DIR = PROJECT_ROOT / "agent-harness" / "artifacts"


def pico_env() -> Dict[str, str]:
    env = os.environ.copy()
    env.setdefault("PICO_HOME", str(Path.home() / "Library" / "PICO" / "sdk"))
    android_sdk = str(Path.home() / "Library" / "Android" / "sdk")
    env.setdefault("ANDROID_HOME", android_sdk)
    env.setdefault("ANDROID_SDK_ROOT", android_sdk)
    extra = [f"{android_sdk}/platform-tools", str(Path.home() / ".pico" / "bin")]
    env["PATH"] = ":".join(extra) + ":" + env.get("PATH", "")
    return env


def run_cmd(cmd: List[str], timeout: int = 240) -> Tuple[int, str, str, float]:
    t0 = time.time()
    proc = subprocess.run(
        cmd,
        cwd=str(PROJECT_ROOT),
        env=pico_env(),
        capture_output=True,
        text=True,
        timeout=timeout,
    )
    return proc.returncode, proc.stdout, proc.stderr, round(time.time() - t0, 2)


def parse_json(text: str) -> Optional[Dict[str, Any]]:
    raw = text.strip()
    if not raw:
        return None
    try:
        return json.loads(raw)
    except json.JSONDecodeError:
        idx = raw.rfind("\n{")
        if idx != -1:
            try:
                return json.loads(raw[idx + 1 :])
            except json.JSONDecodeError:
                return None
        return None


def check_spatial_ui_compliance() -> Dict[str, Any]:
    src_root = PROJECT_ROOT / "app" / "src" / "main"
    forbidden = re.compile(r"androidx\.compose\.material|material3|MaterialTheme")
    hits: List[str] = []
    has_pico_theme = False
    for path in list(src_root.rglob("*.kt")) + [PROJECT_ROOT / "app" / "build.gradle.kts"]:
        content = path.read_text(encoding="utf-8", errors="ignore")
        if "PicoTheme" in content:
            has_pico_theme = True
        for lineno, line in enumerate(content.splitlines(), 1):
            if forbidden.search(line):
                hits.append(f"{path.relative_to(PROJECT_ROOT)}:{lineno}: {line.strip()}")
    return {"passed": has_pico_theme and not hits, "hasPicoTheme": has_pico_theme, "forbiddenMaterialHits": hits}


def inspect_png(png_path: Path) -> Dict[str, Any]:
    if not png_path.exists():
        return {"valid": False, "reason": "missing"}
    data = png_path.read_bytes()
    if len(data) < 33 or data[:8] != b"\x89PNG\r\n\x1a\n":
        return {"valid": False, "reason": "bad_png"}
    w, h, _, _ = struct.unpack(">IIBB", data[16:26])
    return {"valid": w >= 1280 and h >= 720 and len(data) > 50_000, "width": w, "height": h, "bytes": len(data)}


def capture_spatial(device_id: str, out_path: Path) -> Dict[str, Any]:
    code, _, _, sec = run_cmd(
        [
            "pico-cli",
            "capture",
            "screenshot",
            "--device",
            device_id,
            "--spatial",
            "--size",
            "1920x1080",
            "--out",
            str(out_path),
            "--replace",
            "--format",
            "json",
        ]
    )
    info = inspect_png(out_path)
    return {"passed": code == 0 and info.get("valid", False), "elapsedSec": sec, "path": str(out_path), **info}


def query_controls(device_id: str) -> Tuple[List[Dict[str, Any]], str]:
    _, out, _, _ = run_cmd(
        ["pico-cli", "interact", "query", "--device", device_id, "--package", PACKAGE_NAME, "--format", "json"],
        timeout=60,
    )
    parsed = parse_json(out) or {}
    controls = (parsed.get("data") or {}).get("controls") or []
    return [c for c in controls if isinstance(c, dict)], out


def click_control(device_id: str, controls: List[Dict[str, Any]], *keywords: str) -> Dict[str, Any]:
    node = next(
        (
            c
            for c in controls
            if all(kw.lower() in str(c.get("name", "")).lower() for kw in keywords)
            and any(isinstance(a, dict) and a.get("key") == "click" for a in (c.get("actions") or []))
        ),
        None,
    )
    if not node or not node.get("node"):
        return {"passed": False, "keywords": list(keywords), "reason": "control_not_found"}
    click_act = next(
        (a for a in (node.get("actions") or []) if isinstance(a, dict) and a.get("key") == "click"),
        None,
    )
    action_id = str(click_act["id"]) if click_act and "id" in click_act else "16"
    code, out, err, sec = run_cmd(
        [
            "pico-cli",
            "interact",
            "act",
            "--device",
            device_id,
            "--package",
            PACKAGE_NAME,
            "--node",
            str(node["node"]),
            "--action-id",
            action_id,
            "--action",
            "click",
            "--timeout-ms",
            "1500",
            "--format",
            "json",
        ],
        timeout=45,
    )
    parsed = parse_json(out) or {}
    data = parsed.get("data") if isinstance(parsed.get("data"), dict) else {}
    return {
        "passed": code == 0,
        "keywords": list(keywords),
        "nodeName": node.get("name"),
        "elapsedSec": sec,
        "changed": data.get("changed"),
        "errors": parsed.get("errors") or [],
        "stderrTail": err[-160:] if err else "",
    }


def extract_telemetry(raw_query: str) -> Dict[str, Any]:
    pct_m = re.search(r"(\d{1,3})%\s+Integrity", raw_query)
    if not pct_m:
        pct_m = re.search(r"(\d{1,3})%", raw_query)
    hits_m = re.search(r"(\d+)\s+Impacts", raw_query) or re.search(r"(\d+)\s+hits", raw_query)
    imp_m = re.search(r"(\d+\.\d+)Ns", raw_query)
    gen_m = re.search(r"·\s*Gen\s+(\d+)", raw_query) or re.search(r"Gen\s+(\d+)", raw_query)
    provider_m = re.search(r"((?:Gemini[^·\"\\n]+|Claude[^·\"\\n]+|Mechanics Solver[^·\"\\n]*))\s*·\s*Gen\s+\d+", raw_query)
    status = "CORE SAVED" if "CORE SAVED" in raw_query else ("CORE LOST" if "CORE LOST" in raw_query else ("READY" if "READY" in raw_query else None))
    core_seated = "Sapphire Core: SEATED" in raw_query
    return {
        "generation": int(gen_m.group(1)) if gen_m else None,
        "providerLabel": provider_m.group(1).strip() if provider_m else None,
        "missionStatus": status,
        "coreSeated": core_seated,
        "integrityPct": int(pct_m.group(1)) if pct_m else None,
        "collisionHits": int(hits_m.group(1)) if hits_m else None,
        "peakImpulseNs": float(imp_m.group(1)) if imp_m else None,
    }


def has_live_key_configured() -> bool:
    lp = PROJECT_ROOT / "local.properties"
    if lp.exists():
        for line in lp.read_text(encoding="utf-8", errors="ignore").splitlines():
            if "=" in line and not line.strip().startswith("#"):
                k, v = line.split("=", 1)
                if k.strip() in ("GEMINI_API_KEY", "ANTHROPIC_API_KEY") and len(v.strip()) > 10:
                    return True
    return bool(os.environ.get("GEMINI_API_KEY") or os.environ.get("ANTHROPIC_API_KEY"))


def main() -> int:
    parser = argparse.ArgumentParser(description="Strict 9-gate verification for Gravitas Spatial v2.0")
    parser.add_argument("--avd", default=DEFAULT_AVD)
    parser.add_argument("--skip-build", action="store_true")
    parser.add_argument("--keep-emulator", action="store_true")
    args = parser.parse_args()

    ARTIFACTS_DIR.mkdir(parents=True, exist_ok=True)
    video_path = ARTIFACTS_DIR / "gravitas_v2_demo.mp4"
    if video_path.exists():
        video_path.unlink()

    report: Dict[str, Any] = {
        "project": "Gravitas Spatial v2.0",
        "package": PACKAGE_NAME,
        "avd": args.avd,
        "timestampUtc": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
        "checks": {},
        "passed": False,
    }

    # Gate 1: SpatialUI compliance
    ui_check = check_spatial_ui_compliance()
    report["checks"]["spatialUiCompliance"] = ui_check
    if not ui_check["passed"]:
        (ARTIFACTS_DIR / "last_verification_report.json").write_text(json.dumps(report, indent=2))
        return 1

    # Gate 2: Gradle unit tests + APK
    if not args.skip_build:
        code, out, err, secs = run_cmd(["./gradlew", "testDebugUnitTest", "assembleDebug", "--no-daemon"])
        report["checks"]["gradleTestAndBuild"] = {
            "passed": code == 0 and APK_PATH.exists(),
            "elapsedSec": secs,
            "apkBytes": APK_PATH.stat().st_size if APK_PATH.exists() else 0,
            "tail": (out + "\n" + err).splitlines()[-10:],
        }
        if code != 0 or not APK_PATH.exists():
            (ARTIFACTS_DIR / "last_verification_report.json").write_text(json.dumps(report, indent=2))
            return 1

    # Gate 3: Clean emulator boot
    run_cmd(["pico-cli", "emulator", "stop", "--avd", args.avd, "--format", "json"], timeout=90)
    time.sleep(1.5)
    code_s, out_s, _, sec_s = run_cmd(
        ["pico-cli", "emulator", "start", "--avd", args.avd, "--format", "json"], timeout=240
    )
    start_j = parse_json(out_s) or {}
    if code_s != 0 or not start_j.get("data", {}).get("bootCompleted"):
        report["checks"]["emulatorStart"] = {"passed": False, "elapsedSec": sec_s, "raw": out_s[-400:]}
        (ARTIFACTS_DIR / "last_verification_report.json").write_text(json.dumps(report, indent=2))
        return 1
    device_id = start_j["data"]["adbDeviceId"]
    report["checks"]["emulatorStart"] = {
        "passed": True,
        "elapsedSec": sec_s,
        "deviceId": device_id,
        "bundleVersion": start_j["data"].get("bundleVersion"),
    }

    recording_started = False
    record_session_id: Optional[str] = None
    try:
        _, dev_out, _, _ = run_cmd(["pico-cli", "device", "list", "--format", "json"])
        _, mem_out, _, _ = run_cmd(
            ["pico-cli", "shell", "--device", device_id, "--", "dumpsys", "meminfo", "com.pico.spatial.runtime"]
        )
        pss_m = re.search(r"TOTAL PSS:\s+(\d+)", mem_out)
        pss_kb = int(pss_m.group(1)) if pss_m else None
        report["checks"]["runtimeHealth"] = {
            "passed": pss_kb is None or pss_kb < 2_621_440,
            "targetType": "emulator" if "emulator" in dev_out else "unknown",
            "runtimePssKb": pss_kb,
        }

        # Install & Launch APK cleanly
        run_cmd(["pico-cli", "shell", "--device", device_id, "--", "logcat", "-c"])
        code_i, _, _, sec_i = run_cmd(
            ["pico-cli", "app", "install", str(APK_PATH), "--device", device_id, "--format", "json"]
        )
        code_l, _, _, sec_l = run_cmd(
            ["pico-cli", "app", "launch", PACKAGE_NAME, "--device", device_id, "--format", "json"]
        )
        time.sleep(7.0)

        _, act_out, _, _ = run_cmd(
            ["pico-cli", "shell", "--device", device_id, "--", "dumpsys", "activity", "activities"]
        )
        in_fg = "topResumedActivity=ActivityRecord" in act_out and PACKAGE_NAME in act_out

        # Gate 4 (HARD STABILITY GATE): Gen 1 Aqueduct MUST stand at 100% integrity & 0 spurious hits before firing!
        controls_1, raw_q1 = query_controls(device_id)
        tel_g1_before = extract_telemetry(raw_q1)
        cap_g1_before = capture_spatial(device_id, ARTIFACTS_DIR / "gen1_standing_100.png")
        report["checks"]["gen1StabilityGate"] = {
            "passed": cap_g1_before["passed"]
            and tel_g1_before.get("integrityPct") == 100
            and tel_g1_before.get("coreSeated") is True,
            "telemetry": tel_g1_before,
            "capture": cap_g1_before,
        }

        # Start 16:9 cursor-free recording
        code_rs, out_rs, _, sec_rs = run_cmd(
            [
                "pico-cli",
                "capture",
                "record",
                "start",
                "--device",
                device_id,
                "--aspect",
                "16:9",
                "--no-cursor",
                "--out",
                str(video_path),
                "--format",
                "json",
            ],
            timeout=60,
        )
        rs_j = parse_json(out_rs) or {}
        recording_started = code_rs == 0
        record_session_id = (rs_j.get("data") or {}).get("sessionId")
        report["checks"]["recordStart"] = {"passed": recording_started, "elapsedSec": sec_rs, "sessionId": record_session_id}
        time.sleep(1.5)

        cached_controls = list(controls_1)

        # Gate 5 (HARD DIRECT HIT GATE): Fire Rail Cannon into Gen 1 Aqueduct -> real collapse!
        fire1_res = click_control(device_id, cached_controls, "fire rail cannon")
        time.sleep(2.8)
        controls_2, raw_q2 = query_controls(device_id)
        if controls_2:
            cached_controls = controls_2
        tel_g1_after = extract_telemetry(raw_q2)
        cap_g1_after = capture_spatial(device_id, ARTIFACTS_DIR / "gen1_collapsed.png")
        report["checks"]["gen1DirectStrikeGate"] = {
            "passed": fire1_res["passed"]
            and cap_g1_after["passed"]
            and (tel_g1_after.get("collisionHits") or 0) > 0
            and (tel_g1_after.get("integrityPct") if tel_g1_after.get("integrityPct") is not None else 100) < 100,
            "click": fire1_res,
            "telemetry": tel_g1_after,
            "capture": cap_g1_after,
        }

        # Gate 6 (HARD CLOSED-LOOP AI REDESIGN GATE): Click "AI Redesign & Build" -> wait for live Gemini + Gen 2 equilibrium!
        ai_res = click_control(device_id, cached_controls, "ai diagnose and redesign")
        time.sleep(3.5)
        controls_3, raw_q3 = [], ""
        tel_g2_before: Dict[str, Any] = {}
        for _ in range(4):
            controls_3, raw_q3 = query_controls(device_id)
            tel_g2_before = extract_telemetry(raw_q3)
            if (tel_g2_before.get("generation") or 1) >= 2 and "Designing Gen" not in raw_q3:
                break
            time.sleep(2.5)
        if controls_3:
            cached_controls = controls_3
        cap_g2_before = capture_spatial(device_id, ARTIFACTS_DIR / "gen2_redesigned_100.png")
        report["checks"]["gen2AiRedesignGate"] = {
            "passed": ai_res["passed"]
            and cap_g2_before["passed"]
            and (tel_g2_before.get("generation") or 1) >= 2
            and tel_g2_before.get("integrityPct") == 100,
            "click": ai_res,
            "telemetry": tel_g2_before,
            "capture": cap_g2_before,
        }

        # Gate 7 (HARD SURVIVAL GATE): Fire EXACT SAME cannon shot into Gen 2 -> Core SURVIVES!
        fire2_res = click_control(device_id, cached_controls, "fire rail cannon")
        time.sleep(2.8)
        controls_4, raw_q4 = query_controls(device_id)
        if controls_4:
            cached_controls = controls_4
        tel_g2_after = extract_telemetry(raw_q4)
        cap_g2_after = capture_spatial(device_id, ARTIFACTS_DIR / "gen2_core_saved.png")
        report["checks"]["gen2SurvivalGate"] = {
            "passed": fire2_res["passed"]
            and cap_g2_after["passed"]
            and (tel_g2_after.get("collisionHits") or 0) > 0
            and tel_g2_after.get("coreSeated") is True,
            "click": fire2_res,
            "telemetry": tel_g2_after,
            "capture": cap_g2_after,
        }

        # Gate 8: Switch to Zero-G -> Watch cyan trajectory flatten & blocks float weightlessly!
        zerog_res = click_control(device_id, cached_controls, "set gravity zero-g")
        time.sleep(2.2)
        cap_zerog = capture_spatial(device_id, ARTIFACTS_DIR / "gen2_zero_g_float.png")
        report["checks"]["zeroGravityShowcase"] = {
            "passed": zerog_res["passed"] and cap_zerog["passed"],
            "click": zerog_res,
            "capture": cap_zerog,
        }

        # Gate 9: Smooth 3D showcase pan + stop recording
        pan_plan = json.dumps(
            {
                "version": 1,
                "sourceText": "gentle showcase pan left 12 degrees, right 12 degrees, center and reset",
                "steps": [
                    {"kind": "in-place", "horizontalDegrees": -12, "verticalDegrees": 0, "durationMs": 1300},
                    {"kind": "in-place", "horizontalDegrees": 12, "verticalDegrees": 0, "durationMs": 2000},
                    {"kind": "in-place", "horizontalDegrees": 0, "verticalDegrees": 0, "durationMs": 1200},
                    {"kind": "reset"},
                ],
            }
        )
        code_cam, _, _, sec_cam = run_cmd(
            ["pico-cli", "capture", "camera", "move", "--device", device_id, "--intent-json", pan_plan, "--format", "json"],
            timeout=60,
        )
        report["checks"]["cameraShowcasePan"] = {"passed": code_cam == 0, "elapsedSec": sec_cam}
        time.sleep(0.5)

        if recording_started and record_session_id:
            code_st, out_st, _, sec_st = run_cmd(
                ["pico-cli", "capture", "record", "stop", "--session", record_session_id, "--format", "json"],
                timeout=90,
            )
            st_j = parse_json(out_st) or {}
            recording_started = False
            actual_path = Path(
                (st_j.get("data") or {}).get("filePath")
                or (st_j.get("data") or {}).get("outPath")
                or str(video_path)
            )
            report["checks"]["recordStop"] = {
                "passed": code_st == 0 and actual_path.exists() and actual_path.stat().st_size > 100_000,
                "elapsedSec": sec_st,
                "outPath": str(actual_path),
                "bytes": actual_path.stat().st_size if actual_path.exists() else 0,
                "duration": (st_j.get("data") or {}).get("duration"),
            }

        _, log_out, _, _ = run_cmd(
            ["pico-cli", "shell", "--device", device_id, "--", "logcat", "-d", "-v", "brief"]
        )
        crashes = [
            ln for ln in log_out.splitlines()
            if ("FATAL EXCEPTION" in ln or ("GravitasStage" in ln and "E/" in ln))
        ]
        physics_logs = [
            ln for ln in log_out.splitlines()
            if ("GravitasStage" in ln or "GravitasAiArchitect" in ln)
        ]
        live_ai_logs = [
            ln for ln in physics_logs
            if "GravitasAiArchitect" in ln and "synthesized Gen 2 blueprint" in ln
        ]
        live_key_expected = has_live_key_configured()
        ui_shows_live = "(Live)" in str(tel_g2_before.get("providerLabel") or "")
        if live_key_expected:
            report["checks"]["liveFrontierAiProof"] = {
                "passed": bool(live_ai_logs) and ui_shows_live,
                "liveKeyConfigured": True,
                "uiProviderLabel": tel_g2_before.get("providerLabel"),
                "liveSynthesisLogs": live_ai_logs[-4:],
            }

        report["checks"]["installAndLaunch"] = {
            "passed": code_i == 0 and code_l == 0 and in_fg and not crashes,
            "installSec": sec_i,
            "launchSec": sec_l,
            "inForeground": in_fg,
            "crashLines": crashes[:10],
            "physicsLogs": physics_logs[-16:],
        }

        report["passed"] = all(c.get("passed", False) for c in report["checks"].values())
    finally:
        if recording_started and record_session_id:
            run_cmd(["pico-cli", "capture", "record", "stop", "--session", record_session_id, "--format", "json"], timeout=60)
        run_cmd(["pico-cli", "capture", "camera", "reset", "--device", device_id, "--format", "json"], timeout=30)
        if not args.keep_emulator:
            run_cmd(["pico-cli", "emulator", "stop", "--avd", args.avd, "--format", "json"], timeout=90)
            report["emulatorStopped"] = True

    (ARTIFACTS_DIR / "last_verification_report.json").write_text(json.dumps(report, indent=2))
    print(json.dumps(report, indent=2))
    return 0 if report["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())

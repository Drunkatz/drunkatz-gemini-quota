#!/usr/bin/env python3
"""Unified Google AI Quota Usage Dashboard + Playwright Reader + Mobile Alerts.

Combines quota and usage metrics from all Google AI pools:
1. Google Antigravity CLI (`agy usage --json`) — 5-hour / weekly pools & AI credits
2. Google Cloud Monitoring API — Vertex AI (`aiplatform.googleapis.com`) &
   Gemini API (`generativelanguage.googleapis.com`) rate quota usage, limits, and tokens
3. Playwright Web Reader (optional `--with-web`) — Gemini App (`gemini.google.com/usage`)
   and NotebookLM / Gemini Notebook (`notebooklm.google.com`) using a local persistent
   Chrome/Chromium profile on your PC
4. Mobile Push Alerts (Android/iOS) — sends notifications via ntfy.sh or Telegram Bot
   when any pool exceeds `--alert-threshold` (or on every run with `--notify-always`)

Quick Start:
    # 1) Preview layout with sample data
    python3 google_ai_quota_dashboard.py --demo

    # 2) First-time Google sign-in for Gemini App + NotebookLM (Playwright)
    pip install playwright rich
    # Uses your installed Google Chrome (no need to download Chromium)
    python3 google_ai_quota_dashboard.py --web-login

    # 3) Run live check across all pools & alert Android via ntfy.sh when >= 80%
    python3 google_ai_quota_dashboard.py --with-web --project YOUR_GCP_PROJECT \\
        --ntfy-topic my-secret-ai-quota-topic --alert-threshold 80 --watch 900
"""

from __future__ import annotations

import argparse
from datetime import datetime, timedelta, timezone
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
from typing import Any
import urllib.error
import urllib.parse
import urllib.request

try:
    from rich.console import Console
    from rich.panel import Panel
    from rich.table import Table
    from rich.text import Text

    HAS_RICH = True
except ImportError:
    HAS_RICH = False


MONITORING_BASE_URL = "https://monitoring.googleapis.com/v3"
DEFAULT_SERVICES = (
    ("Vertex AI", "aiplatform.googleapis.com"),
    ("Gemini API (GCP)", "generativelanguage.googleapis.com"),
)
DEFAULT_PW_PROFILE = str(Path.home() / ".google_ai_quota_chrome_profile")


def detect_system_chrome_user_data() -> str:
    if os.name == "nt":
        local_app = os.environ.get("LOCALAPPDATA", str(Path.home() / "AppData" / "Local"))
        return str(Path(local_app) / "Google" / "Chrome" / "User Data")
    if sys.platform == "darwin":
        return str(Path.home() / "Library" / "Application Support" / "Google" / "Chrome")
    return str(Path.home() / ".config" / "google-chrome")


def detect_chrome_executable(explicit_exe: str | None = None) -> str | None:
    """Locate the real installed Google Chrome binary (never Playwright bundled Chromium)."""
    if explicit_exe:
        return explicit_exe if Path(explicit_exe).exists() else None

    candidates: list[Path] = []
    if os.name == "nt":
        for env_key in ("PROGRAMFILES", "PROGRAMFILES(X86)", "LOCALAPPDATA"):
            base = os.environ.get(env_key)
            if base:
                candidates.append(Path(base) / "Google" / "Chrome" / "Application" / "chrome.exe")
        candidates.append(Path(r"C:\Program Files\Google\Chrome\Application\chrome.exe"))
        candidates.append(Path(r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe"))
    elif sys.platform == "darwin":
        candidates.append(Path("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"))
    else:
        for name in ("google-chrome", "google-chrome-stable"):
            found = shutil.which(name)
            if found:
                return found

    for path in candidates:
        if path.exists():
            return str(path)
    return None


# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------


def now_utc() -> datetime:
    return datetime.now(timezone.utc)


def format_iso(dt: datetime) -> str:
    return dt.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def format_number(value: float | int | None) -> str:
    if value is None:
        return "-"
    if isinstance(value, float):
        if value.is_integer():
            return f"{int(value):,}"
        return f"{value:,.2f}"
    return f"{value:,}"


def make_bar(pct_used: float | None, width: int = 16) -> str:
    if pct_used is None:
        return "[" + "-" * width + "]  N/A"
    clamped = max(0.0, min(100.0, pct_used))
    filled = int(round((clamped / 100.0) * width))
    return f"[{'#' * filled}{'.' * (width - filled)}] {clamped:5.1f}%"


def status_color(pct_used: float | None) -> str:
    if pct_used is None:
        return "dim"
    if pct_used >= 85:
        return "bold red"
    if pct_used >= 65:
        return "yellow"
    return "green"


def run_cmd(cmd: list[str], timeout: int = 20) -> tuple[int, str, str]:
    try:
        proc = subprocess.run(
            cmd,
            capture_output=True,
            text=True,
            timeout=timeout,
            check=False,
        )
        return proc.returncode, proc.stdout.strip(), proc.stderr.strip()
    except FileNotFoundError:
        return 127, "", f"Command not found: {cmd[0]}"
    except subprocess.TimeoutExpired:
        return 124, "", f"Command timed out after {timeout}s: {' '.join(cmd)}"


# ---------------------------------------------------------------------------
# Pool 1: Antigravity CLI (`agy usage --json`)
# ---------------------------------------------------------------------------


def _extract_pct_used(entry: dict[str, Any]) -> tuple[float | None, float | None]:
    for key in ("remainingFraction", "remaining_fraction", "remainingRatio", "remaining_ratio"):
        val = entry.get(key)
        if isinstance(val, (int, float)):
            rem = val * 100.0 if val <= 1.0 else float(val)
            return round(max(0.0, 100.0 - rem), 1), round(rem, 1)

    for key in ("remainingPercent", "remaining_percent", "remainingPercentage", "remaining_percentage", "remainingPct"):
        val = entry.get(key)
        if isinstance(val, (int, float)):
            rem = float(val)
            return round(max(0.0, 100.0 - rem), 1), round(rem, 1)

    for key in ("usedPercent", "used_percent", "usagePercent", "usage_percent"):
        val = entry.get(key)
        if isinstance(val, (int, float)):
            used = float(val)
            return round(used, 1), round(max(0.0, 100.0 - used), 1)

    used_val = entry.get("used")
    limit_val = entry.get("limit") or entry.get("total")
    if isinstance(used_val, (int, float)) and isinstance(limit_val, (int, float)) and limit_val > 0:
        used = (used_val / limit_val) * 100.0
        return round(used, 1), round(max(0.0, 100.0 - used), 1)

    return None, None


def _normalize_agy_payload(raw: Any) -> dict[str, Any]:
    pools: list[dict[str, Any]] = []
    credits_info: dict[str, Any] = {}

    if isinstance(raw, list):
        candidates = raw
    elif isinstance(raw, dict):
        candidates = (
            raw.get("modelGroups")
            or raw.get("model_groups")
            or raw.get("quotas")
            or raw.get("pools")
            or raw.get("models")
            or []
        )
        for ckey in ("aiCredits", "ai_credits", "credits"):
            if isinstance(raw.get(ckey), dict):
                credits_info = raw[ckey]
                break
            if isinstance(raw.get(ckey), (int, float)):
                credits_info = {"available": raw[ckey]}
                break
    else:
        candidates = []

    if isinstance(candidates, dict):
        items = [{"name": k, **(v if isinstance(v, dict) else {"value": v})} for k, v in candidates.items()]
    elif isinstance(candidates, list):
        items = [x for x in candidates if isinstance(x, dict)]
    else:
        items = []

    for item in items:
        name = (
            item.get("name")
            or item.get("group")
            or item.get("modelGroup")
            or item.get("model_group")
            or item.get("model")
            or item.get("id")
            or "Unknown Pool"
        )
        pct_used, pct_rem = _extract_pct_used(item)
        reset_time = (
            item.get("resetTime")
            or item.get("reset_time")
            or item.get("resetAt")
            or item.get("reset_at")
            or item.get("nextReset")
            or item.get("next_reset")
            or "-"
        )
        window = item.get("window") or item.get("period") or "5h / Weekly"
        pools.append(
            {
                "pool": str(name),
                "window": str(window),
                "pct_used": pct_used,
                "pct_remaining": pct_rem,
                "reset_at": str(reset_time),
            }
        )

    return {"pools": pools, "credits": credits_info, "raw": raw}


def fetch_antigravity_usage() -> dict[str, Any]:
    agy_bin = shutil.which("agy")
    if not agy_bin:
        return {
            "status": "unavailable",
            "error": "ไม่พบคำสั่ง `agy` ใน PATH (ติดตั้งด้วย `irm https://antigravity.google/cli/install.ps1 | iex`)",
            "pools": [],
            "credits": {},
        }

    code, stdout, stderr = run_cmd([agy_bin, "usage", "--json"], timeout=25)
    if code != 0:
        return {
            "status": "error",
            "error": stderr or stdout or f"`agy usage --json` exited with code {code}",
            "pools": [],
            "credits": {},
        }

    try:
        parsed = json.loads(stdout)
    except json.JSONDecodeError as exc:
        return {
            "status": "error",
            "error": f"ไม่สามารถแปลง JSON จาก `agy usage --json` ได้: {exc}",
            "pools": [],
            "credits": {},
        }

    return {"status": "ok", "error": None, **_normalize_agy_payload(parsed)}


# ---------------------------------------------------------------------------
# Pool 2 & 3: Google Cloud Monitoring API (Vertex AI & Gemini API)
# ---------------------------------------------------------------------------


def detect_gcp_project(explicit_project: str | None) -> str | None:
    if explicit_project:
        return explicit_project
    for env_key in ("GOOGLE_CLOUD_PROJECT", "GCLOUD_PROJECT", "GCP_PROJECT"):
        val = os.environ.get(env_key)
        if val:
            return val
    gcloud_bin = shutil.which("gcloud")
    if gcloud_bin:
        code, stdout, _ = run_cmd([gcloud_bin, "config", "get-value", "project"], timeout=10)
        if code == 0 and stdout and stdout != "(unset)":
            return stdout.splitlines()[0].strip()
    return None


def get_gcp_access_token() -> tuple[str | None, str | None]:
    try:
        import google.auth  # type: ignore
        from google.auth.transport.requests import Request  # type: ignore

        creds, _ = google.auth.default(scopes=["https://www.googleapis.com/auth/monitoring.read"])
        creds.refresh(Request())
        if creds.token:
            return str(creds.token), None
    except Exception:
        pass

    gcloud_bin = shutil.which("gcloud")
    if not gcloud_bin:
        return None, "ไม่พบทั้ง `google-auth` และ `gcloud` CLI"

    for cmd in (
        [gcloud_bin, "auth", "application-default", "print-access-token"],
        [gcloud_bin, "auth", "print-access-token"],
    ):
        code, stdout, _ = run_cmd(cmd, timeout=15)
        if code == 0 and stdout:
            return stdout.splitlines()[0].strip(), None

    return None, "ยังไม่ได้ยืนยันตัวตน GCP (รัน `gcloud auth application-default login`)"


def query_monitoring_timeseries(
    project_id: str,
    token: str,
    metric_filter: str,
    minutes: int,
    alignment_period: str = "60s",
    per_series_aligner: str = "ALIGN_MAX",
) -> list[dict[str, Any]]:
    end = now_utc()
    start = end - timedelta(minutes=minutes)

    params = {
        "filter": metric_filter,
        "interval.startTime": format_iso(start),
        "interval.endTime": format_iso(end),
        "aggregation.alignmentPeriod": alignment_period,
        "aggregation.perSeriesAligner": per_series_aligner,
        "pageSize": "200",
    }
    url = f"{MONITORING_BASE_URL}/projects/{urllib.parse.quote(project_id)}/timeSeries?{urllib.parse.urlencode(params)}"

    series: list[dict[str, Any]] = []
    next_token: str | None = None
    while True:
        page_url = url if not next_token else f"{url}&pageToken={urllib.parse.quote(next_token)}"
        req = urllib.request.Request(
            page_url,
            headers={"Authorization": f"Bearer {token}", "Accept": "application/json"},
        )
        with urllib.request.urlopen(req, timeout=25) as resp:
            payload = json.loads(resp.read().decode("utf-8"))
        series.extend(payload.get("timeSeries", []))
        next_token = payload.get("nextPageToken")
        if not next_token:
            break
    return series


def _extract_latest_point(ts: dict[str, Any]) -> tuple[float | None, str]:
    points = ts.get("points") or []
    if not points:
        return None, "-"
    latest = points[0]
    val_obj = latest.get("value", {})
    for key in ("doubleValue", "int64Value"):
        if key in val_obj:
            return float(val_obj[key]), latest.get("interval", {}).get("endTime", "-")
    return None, "-"


def _sum_points(ts: dict[str, Any]) -> float:
    total = 0.0
    for pt in ts.get("points") or []:
        val_obj = pt.get("value", {})
        if "doubleValue" in val_obj:
            total += float(val_obj["doubleValue"])
        elif "int64Value" in val_obj:
            total += float(val_obj["int64Value"])
    return total


def fetch_gcp_quota_data(project_id: str | None, minutes: int) -> dict[str, Any]:
    resolved_project = detect_gcp_project(project_id)
    if not resolved_project:
        return {
            "status": "unavailable",
            "project_id": None,
            "window_minutes": minutes,
            "error": "ไม่พบ GCP Project ID (ระบุ `--project YOUR_PROJECT_ID` หรือ `GOOGLE_CLOUD_PROJECT`)",
            "quotas": [],
            "tokens": [],
        }

    token, auth_err = get_gcp_access_token()
    if not token:
        return {
            "status": "unavailable",
            "project_id": resolved_project,
            "window_minutes": minutes,
            "error": auth_err,
            "quotas": [],
            "tokens": [],
        }

    quota_rows: list[dict[str, Any]] = []
    token_rows: list[dict[str, Any]] = []
    errors: list[str] = []

    for label, service in DEFAULT_SERVICES:
        try:
            usage_filter = (
                'metric.type="serviceruntime.googleapis.com/quota/rate/net_usage" '
                'AND resource.type="consumer_quota" '
                f'AND resource.labels.service="{service}"'
            )
            limit_filter = (
                'metric.type="serviceruntime.googleapis.com/quota/limit" '
                'AND resource.type="consumer_quota" '
                f'AND resource.labels.service="{service}"'
            )

            usage_series = query_monitoring_timeseries(
                resolved_project, token, usage_filter, minutes=minutes, alignment_period="60s", per_series_aligner="ALIGN_SUM"
            )
            limit_series = query_monitoring_timeseries(
                resolved_project, token, limit_filter, minutes=max(minutes, 1440), alignment_period="3600s", per_series_aligner="ALIGN_MAX"
            )

            limit_map: dict[tuple[str, str], float] = {}
            for ts in limit_series:
                m_labels = ts.get("metric", {}).get("labels", {})
                r_labels = ts.get("resource", {}).get("labels", {})
                key = (m_labels.get("quota_metric", ""), r_labels.get("location", "global"))
                val, _ = _extract_latest_point(ts)
                if val is not None and val > 0:
                    if key not in limit_map or val < limit_map[key]:
                        limit_map[key] = val

            for ts in usage_series:
                m_labels = ts.get("metric", {}).get("labels", {})
                r_labels = ts.get("resource", {}).get("labels", {})
                quota_metric = m_labels.get("quota_metric", "unknown")
                location = r_labels.get("location", "global")
                latest_usage, updated_at = _extract_latest_point(ts)
                peak_usage = max((_extract_latest_point({"points": [p]})[0] or 0.0) for p in ts.get("points", [])) if ts.get("points") else 0.0
                limit_val = limit_map.get((quota_metric, location))
                pct_used = round((peak_usage / limit_val) * 100.0, 1) if (limit_val and limit_val > 0) else None
                quota_rows.append(
                    {
                        "service_label": label,
                        "service": service,
                        "metric": quota_metric.replace(f"{service}/", ""),
                        "location": location,
                        "latest_rpm": latest_usage or 0.0,
                        "peak_rpm": peak_usage,
                        "limit": limit_val,
                        "pct_used": pct_used,
                        "updated_at": updated_at,
                    }
                )
        except urllib.error.HTTPError as exc:
            body = exc.read().decode("utf-8", errors="replace")
            errors.append(f"{label} ({service}): HTTP {exc.code} — {body[:140]}")
        except Exception as exc:
            errors.append(f"{label} ({service}): {exc}")

    try:
        token_filter = 'metric.type="aiplatform.googleapis.com/publisher/online_serving/token_count"'
        token_series = query_monitoring_timeseries(
            resolved_project, token, token_filter, minutes=minutes, alignment_period="60s", per_series_aligner="ALIGN_SUM"
        )
        agg: dict[tuple[str, str, str], float] = {}
        for ts in token_series:
            m_labels = ts.get("metric", {}).get("labels", {})
            r_labels = ts.get("resource", {}).get("labels", {})
            model = r_labels.get("model_user_id") or m_labels.get("model_id") or "unknown"
            token_type = m_labels.get("type", "total")
            location = r_labels.get("location", "global")
            agg[(model, location, token_type)] = agg.get((model, location, token_type), 0.0) + _sum_points(ts)

        for (model, location, token_type), total in sorted(agg.items(), key=lambda x: -x[1]):
            token_rows.append({"model": model, "location": location, "type": token_type, "tokens": int(round(total))})
    except urllib.error.HTTPError as exc:
        if exc.code != 404:
            errors.append(f"Vertex AI token_count: HTTP {exc.code}")
    except Exception as exc:
        errors.append(f"Vertex AI token_count: {exc}")

    quota_rows.sort(key=lambda r: (-(r["pct_used"] or -1.0), -r["peak_rpm"]))
    return {
        "status": "ok" if not errors or quota_rows or token_rows else "error",
        "project_id": resolved_project,
        "window_minutes": minutes,
        "error": "; ".join(errors) if errors else None,
        "quotas": quota_rows,
        "tokens": token_rows,
    }


# ---------------------------------------------------------------------------
# Pool 4 & 5: Playwright Web Usage Reader (Gemini App & NotebookLM)
# ---------------------------------------------------------------------------


def _parse_web_usage_text(body_text: str) -> tuple[float | None, str, str]:
    """Extract (pct_used, reset_text, snippet) heuristically from rendered page text."""
    lines = [ln.strip() for ln in body_text.splitlines() if ln.strip()]

    # 1. Look for explicit percentage near usage/limit keywords
    pct_used: float | None = None
    for idx, line in enumerate(lines):
        low = line.lower()
        if any(k in low for k in ("usage", "limit", "used", "remaining", "โควตา", "การใช้งาน", "ขีดจำกัด")):
            window_text = " ".join(lines[max(0, idx - 1) : min(len(lines), idx + 3)])
            m_rem = re.search(r"(\d{1,3}(?:\.\d+)?)\s*%\s*(?:remaining|left|คงเหลือ)", window_text, re.I)
            if m_rem:
                pct_used = round(max(0.0, 100.0 - float(m_rem.group(1))), 1)
                break
            m_used = re.search(r"(\d{1,3}(?:\.\d+)?)\s*%", window_text)
            if m_used:
                val = float(m_used.group(1))
                if 0.0 <= val <= 100.0:
                    pct_used = round(val, 1)
                    break

    # 2. Look for reset time / refresh countdown
    reset_text = "-"
    for line in lines:
        if re.search(r"(reset|refresh|available after|รีเซ็ต|รีเฟรช)", line, re.I):
            reset_text = line[:80]
            break

    # 3. Extract short status snippet (e.g. "Limit reached", "almost at your AI usage limit")
    snippet = "-"
    for line in lines:
        if re.search(r"(limit reached|almost at|usage limit|weekly limit|ขีดจำกัด|ใช้งานแล้ว)", line, re.I):
            snippet = line[:90]
            break

    return pct_used, reset_text, snippet


def _chrome_launch_kwargs(
    headless: bool,
    chrome_exe: str,
    profile_name: str | None = None,
) -> dict[str, Any]:
    args = ["--disable-blink-features=AutomationControlled"]
    if profile_name:
        args.append(f"--profile-directory={profile_name}")
    return {
        "executable_path": chrome_exe,
        "headless": headless,
        "viewport": {"width": 1280, "height": 860},
        "args": args,
        "ignore_default_args": ["--enable-automation"],
    }


def run_web_login_flow(
    profile_dir: str,
    profile_name: str | None = None,
    explicit_chrome_exe: str | None = None,
) -> int:
    """Open your real installed Google Chrome once so you can sign into Google."""
    try:
        from playwright.sync_api import sync_playwright  # type: ignore
    except ImportError:
        print("กรุณาติดตั้ง Playwright ก่อน: pip install playwright")
        return 1

    chrome_exe = detect_chrome_executable(explicit_chrome_exe)
    if not chrome_exe:
        print("ไม่พบไฟล์ Google Chrome (chrome.exe) ในเครื่อง — ระบุพาธด้วย `--chrome-exe`")
        return 1

    Path(profile_dir).mkdir(parents=True, exist_ok=True)
    print(f"Chrome Executable : {chrome_exe}")
    print(f"Chrome Profile Dir: {profile_dir}")
    print("1) ล็อกอินบัญชี Google ในหน้า Gemini และเปิดแท็บ NotebookLM ให้เรียบร้อย")
    print("2) เมื่อเห็นหน้า Usage ของทั้ง 2 เว็บแล้ว ให้ปิดหน้าต่าง Chrome เพื่อบันทึก Session")

    with sync_playwright() as p:
        ctx = p.chromium.launch_persistent_context(
            user_data_dir=profile_dir,
            **_chrome_launch_kwargs(headless=False, chrome_exe=chrome_exe, profile_name=profile_name),
        )
        page1 = ctx.pages[0] if ctx.pages else ctx.new_page()
        page1.goto("https://gemini.google.com/usage", wait_until="domcontentloaded")
        page2 = ctx.new_page()
        page2.goto("https://notebooklm.google.com/", wait_until="domcontentloaded")
        try:
            ctx.wait_for_event("close", timeout=0)
        except Exception:
            pass
    print("บันทึก Chrome Session เรียบร้อยแล้ว สามารถรันพร้อมแฟล็ก `--with-web` ได้ทันที")
    return 0


def _read_gemini_and_notebooklm(page: Any) -> tuple[list[dict[str, Any]], list[str]]:
    items: list[dict[str, Any]] = []
    errors: list[str] = []

    # 1) Gemini App Usage page
    try:
        page.goto("https://gemini.google.com/usage", wait_until="domcontentloaded", timeout=30000)
        page.wait_for_timeout(4000)
        if "accounts.google.com" in page.url:
            items.append(
                {
                    "service": "Gemini App",
                    "status": "needs_login",
                    "pct_used": None,
                    "reset_at": "-",
                    "note": "Session หมดอายุ — รัน `--web-login` ใหม่",
                }
            )
        else:
            body = page.inner_text("body")
            pct, reset_txt, snippet = _parse_web_usage_text(body)
            if pct is None:
                for b in page.locator('[role="progressbar"][aria-valuenow]').all():
                    val = b.get_attribute("aria-valuenow")
                    if val and re.match(r"^\d+(\.\d+)?$", val):
                        pct = round(float(val), 1)
                        break
            items.append(
                {
                    "service": "Gemini App",
                    "status": "ok",
                    "pct_used": pct,
                    "reset_at": reset_txt,
                    "note": snippet,
                }
            )
    except Exception as exc:
        errors.append(f"Gemini App: {exc}")

    # 2) NotebookLM / Gemini Notebook (Settings > Usage)
    try:
        page.goto("https://notebooklm.google.com/", wait_until="domcontentloaded", timeout=30000)
        page.wait_for_timeout(4000)
        if "accounts.google.com" in page.url:
            items.append(
                {
                    "service": "NotebookLM",
                    "status": "needs_login",
                    "pct_used": None,
                    "reset_at": "-",
                    "note": "Session หมดอายุ — รัน `--web-login` ใหม่",
                }
            )
        else:
            for settings_sel in (
                'button[aria-label*="Settings" i]',
                'button[aria-label*="การตั้งค่า"]',
                'button:has-text("Settings")',
            ):
                loc = page.locator(settings_sel).first
                if loc.count() > 0:
                    loc.click(timeout=3000)
                    page.wait_for_timeout(1200)
                    break

            for usage_sel in (
                'text=/การใช้งานและขีดจำกัดของ\\s*AI/i',
                'text=/^Usage$/i',
                'text=/การใช้งาน/',
                '[role="menuitem"]:has-text("Usage")',
                '[role="tab"]:has-text("การใช้งาน")',
                'button:has-text("Usage")',
            ):
                loc = page.locator(usage_sel).first
                if loc.count() > 0:
                    loc.click(timeout=3000)
                    page.wait_for_timeout(2000)
                    break

            body = page.inner_text("body")
            pct, reset_txt, snippet = _parse_web_usage_text(body)
            if pct is None:
                for b in page.locator('[role="progressbar"][aria-valuenow]').all():
                    val = b.get_attribute("aria-valuenow")
                    if val and re.match(r"^\d+(\.\d+)?$", val):
                        pct = round(float(val), 1)
                        break
            items.append(
                {
                    "service": "NotebookLM",
                    "status": "ok",
                    "pct_used": pct,
                    "reset_at": reset_txt,
                    "note": snippet,
                }
            )
    except Exception as exc:
        errors.append(f"NotebookLM: {exc}")

    return items, errors


def fetch_web_usage_playwright(
    profile_dir: str,
    headless: bool = True,
    profile_name: str | None = None,
    cdp_url: str | None = None,
    explicit_chrome_exe: str | None = None,
) -> dict[str, Any]:
    """Read Gemini App & NotebookLM usage pages using installed Google Chrome."""
    try:
        from playwright.sync_api import sync_playwright  # type: ignore
    except ImportError:
        return {
            "status": "unavailable",
            "error": "ยังไม่ได้ติดตั้ง Playwright (รัน `pip install playwright` — ใช้ Google Chrome ในเครื่องได้ทันที)",
            "items": [],
        }

    if not cdp_url and not Path(profile_dir).exists():
        return {
            "status": "needs_login",
            "error": f"ยังไม่พบโปรไฟล์ Chrome ที่ {profile_dir} (รัน `--web-login` 1 ครั้ง หรือใช้ `--chrome-cdp`)",
            "items": [],
        }

    items: list[dict[str, Any]] = []
    errors: list[str] = []

    try:
        with sync_playwright() as p:
            if cdp_url:
                # Mode B: Attach to an already-open Google Chrome with --remote-debugging-port
                browser = p.chromium.connect_over_cdp(cdp_url)
                ctx = browser.contexts[0] if browser.contexts else browser.new_context()
                page = ctx.new_page()
                try:
                    items, errors = _read_gemini_and_notebooklm(page)
                finally:
                    page.close()
            else:
                chrome_exe = detect_chrome_executable(explicit_chrome_exe)
                if not chrome_exe:
                    return {
                        "status": "unavailable",
                        "error": "ไม่พบไฟล์ Google Chrome (chrome.exe) ในเครื่อง — ระบุพาธผ่าน `--chrome-exe`",
                        "items": [],
                    }
                # Mode A / C: Launch your real installed Google Chrome binary directly
                ctx = p.chromium.launch_persistent_context(
                    user_data_dir=profile_dir,
                    **_chrome_launch_kwargs(headless=headless, chrome_exe=chrome_exe, profile_name=profile_name),
                )
                try:
                    page = ctx.pages[0] if ctx.pages else ctx.new_page()
                    items, errors = _read_gemini_and_notebooklm(page)
                finally:
                    ctx.close()
    except Exception as exc:
        msg = str(exc)
        if "Target page, context or browser has been closed" in msg or "SingletonLock" in msg or "profile" in msg.lower():
            msg += " (หากใช้ `--use-system-chrome-profile` ให้ปิด Chrome ทั้งหมดก่อน หรือใช้ `--chrome-cdp http://127.0.0.1:9222` แทน)"
        errors.append(f"Chrome error: {msg}")

    return {
        "status": "ok" if items and not errors else ("partial" if items else "error"),
        "error": "; ".join(errors) if errors else None,
        "items": items,
    }


# ---------------------------------------------------------------------------
# Mobile Push Notifications (ntfy.sh & Telegram Bot)
# ---------------------------------------------------------------------------


def collect_alerts(data: dict[str, Any], threshold: float, include_all: bool = False) -> list[str]:
    lines: list[str] = []

    for row in data.get("antigravity", {}).get("pools", []):
        pct = row.get("pct_used")
        if include_all or (pct is not None and pct >= threshold):
            p_str = f"{pct:.0f}%" if pct is not None else "N/A"
            lines.append(f"Antigravity [{row['pool']}]: {p_str} (Reset: {row['reset_at']})")

    for row in data.get("gcp", {}).get("quotas", []):
        pct = row.get("pct_used")
        if include_all or (pct is not None and pct >= threshold):
            p_str = f"{pct:.0f}%" if pct is not None else "N/A"
            lines.append(f"{row['service_label']} [{row['metric']}]: {p_str}")

    for row in data.get("web", {}).get("items", []):
        pct = row.get("pct_used")
        note = row.get("note", "")
        is_warn = "limit" in note.lower() or "ขีดจำกัด" in note
        if include_all or (pct is not None and pct >= threshold) or is_warn:
            p_str = f"{pct:.0f}%" if pct is not None else note
            lines.append(f"{row['service']}: {p_str} (Reset: {row['reset_at']})")

    return lines


def send_mobile_alerts(
    lines: list[str],
    ntfy_topic: str | None,
    ntfy_server: str,
    telegram_token: str | None,
    telegram_chat_id: str | None,
    title: str,
) -> list[str]:
    sent: list[str] = []
    if not lines:
        return sent

    body = "\n".join(lines)

    if ntfy_topic:
        url = f"{ntfy_server.rstrip('/')}/{urllib.parse.quote(ntfy_topic)}"
        req = urllib.request.Request(
            url,
            data=body.encode("utf-8"),
            method="POST",
            headers={
                "Title": title,
                "Priority": "high",
                "Tags": "warning,robot",
            },
        )
        try:
            with urllib.request.urlopen(req, timeout=15) as resp:
                if 200 <= resp.status < 300:
                    sent.append(f"ntfy ({ntfy_topic})")
        except Exception as exc:
            sent.append(f"ntfy error: {exc}")

    if telegram_token and telegram_chat_id:
        tg_url = f"https://api.telegram.org/bot{telegram_token}/sendMessage"
        payload = json.dumps({"chat_id": telegram_chat_id, "text": f"{title}\n\n{body}"}).encode("utf-8")
        req = urllib.request.Request(
            tg_url,
            data=payload,
            method="POST",
            headers={"Content-Type": "application/json"},
        )
        try:
            with urllib.request.urlopen(req, timeout=15) as resp:
                if 200 <= resp.status < 300:
                    sent.append("Telegram")
        except Exception as exc:
            sent.append(f"Telegram error: {exc}")

    return sent


# ---------------------------------------------------------------------------
# Demo Data (--demo)
# ---------------------------------------------------------------------------


def build_demo_data(minutes: int) -> dict[str, Any]:
    reset_5h = (now_utc() + timedelta(hours=2, minutes=15)).strftime("%Y-%m-%d %H:%M UTC")
    return {
        "generated_at": format_iso(now_utc()),
        "antigravity": {
            "status": "ok (demo)",
            "error": None,
            "pools": [
                {"pool": "Gemini Models (Flash / Pro)", "window": "5h / Weekly", "pct_used": 42.0, "pct_remaining": 58.0, "reset_at": reset_5h},
                {"pool": "Partner Models (Claude / GPT)", "window": "5h / Weekly", "pct_used": 84.5, "pct_remaining": 15.5, "reset_at": reset_5h},
            ],
            "credits": {"available": 850, "overages_enabled": True},
        },
        "gcp": {
            "status": "ok (demo)",
            "project_id": "demo-ai-project",
            "window_minutes": minutes,
            "error": None,
            "quotas": [
                {"service_label": "Vertex AI", "service": "aiplatform.googleapis.com", "metric": "online_prediction_requests_per_base_model", "location": "us-central1", "latest_rpm": 145.0, "peak_rpm": 210.0, "limit": 300.0, "pct_used": 70.0, "updated_at": format_iso(now_utc())},
                {"service_label": "Gemini API (GCP)", "service": "generativelanguage.googleapis.com", "metric": "generate_content_paid_tier_input_token_count", "location": "global", "latest_rpm": 120000.0, "peak_rpm": 240000.0, "limit": 1000000.0, "pct_used": 24.0, "updated_at": format_iso(now_utc())},
            ],
            "tokens": [
                {"model": "gemini-3.1-pro", "location": "us-central1", "type": "input", "tokens": 482100},
                {"model": "gemini-3.6-flash", "location": "global", "type": "input", "tokens": 1150400},
            ],
        },
        "web": {
            "status": "ok (demo)",
            "error": None,
            "items": [
                {"service": "Gemini App", "status": "ok", "pct_used": 64.0, "reset_at": "Resets in 2h 15m", "note": "5-hour compute window active"},
                {"service": "NotebookLM", "status": "ok", "pct_used": 88.0, "reset_at": "Limit resets at 14:15", "note": "Almost at your AI usage limit"},
            ],
        },
    }


# ---------------------------------------------------------------------------
# Rendering (Rich or Plain Text)
# ---------------------------------------------------------------------------


def render_rich(data: dict[str, Any]) -> None:
    console = Console()
    console.print(Panel(Text(f"Google AI Quota Dashboard  |  Updated: {data['generated_at']}", style="bold cyan"), expand=False))

    # 1. Antigravity
    agy = data.get("antigravity", {})
    agy_table = Table(title=f"1. Google Antigravity CLI ({agy.get('status', '-')})")
    agy_table.add_column("Model Pool", style="bold")
    agy_table.add_column("Window")
    agy_table.add_column("Usage")
    agy_table.add_column("Remaining", justify="right")
    agy_table.add_column("Next Reset")
    if agy.get("pools"):
        for row in agy["pools"]:
            color = status_color(row.get("pct_used"))
            rem = f"{row['pct_remaining']:.1f}%" if row.get("pct_remaining") is not None else "-"
            agy_table.add_row(row["pool"], row["window"], Text(make_bar(row.get("pct_used")), style=color), rem, row["reset_at"])
        console.print(agy_table)
        if agy.get("credits"):
            console.print(f"   AI Credits: {agy['credits']}")
    else:
        console.print(f"[yellow]Antigravity:[/yellow] {agy.get('error') or 'ไม่มีข้อมูลโควตา'}")

    # 2. Web Pools (Gemini App & NotebookLM via Playwright)
    web = data.get("web", {})
    if web.get("status") != "skipped":
        web_table = Table(title=f"2. Gemini App & NotebookLM — Chrome ({web.get('status', '-')})")
        web_table.add_column("Service", style="bold")
        web_table.add_column("Usage")
        web_table.add_column("Reset Info")
        web_table.add_column("Status / Note")
        if web.get("items"):
            for row in web["items"]:
                color = status_color(row.get("pct_used"))
                web_table.add_row(row["service"], Text(make_bar(row.get("pct_used")), style=color), row["reset_at"], row["note"])
            console.print(web_table)
        else:
            console.print(f"[yellow]Web Pools (Playwright):[/yellow] {web.get('error') or 'ไม่มีข้อมูล'}")

    # 3. GCP Quotas
    gcp = data.get("gcp", {})
    proj = gcp.get("project_id") or "-"
    win = gcp.get("window_minutes", 60)
    gcp_table = Table(title=f"3. Google Cloud Quotas — Project: {proj} (Last {win}m | {gcp.get('status', '-')})")
    gcp_table.add_column("Service", style="bold")
    gcp_table.add_column("Quota Metric")
    gcp_table.add_column("Location")
    gcp_table.add_column("Peak / Limit", justify="right")
    gcp_table.add_column("Utilization")
    if gcp.get("quotas"):
        for row in gcp["quotas"]:
            color = status_color(row.get("pct_used"))
            gcp_table.add_row(
                row["service_label"],
                row["metric"],
                row["location"],
                f"{format_number(row['peak_rpm'])} / {format_number(row['limit'])}",
                Text(make_bar(row.get("pct_used")), style=color),
            )
        console.print(gcp_table)
    else:
        console.print(f"[yellow]GCP Quotas:[/yellow] {gcp.get('error') or 'ยังไม่มีทราฟฟิกในช่วงเวลาที่เลือก'}")

    # 4. Vertex AI Tokens
    if gcp.get("tokens"):
        tok_table = Table(title=f"4. Vertex AI Generative Tokens (Last {win}m)")
        tok_table.add_column("Model", style="bold")
        tok_table.add_column("Location")
        tok_table.add_column("Type")
        tok_table.add_column("Tokens", justify="right")
        for row in gcp["tokens"]:
            tok_table.add_row(row["model"], row["location"], row["type"], format_number(row["tokens"]))
        console.print(tok_table)


def render_plain(data: dict[str, Any]) -> None:
    print("=" * 78)
    print(f"Google AI Quota Dashboard | Updated: {data['generated_at']}")
    print("=" * 78)

    agy = data.get("antigravity", {})
    print(f"\n[1] Google Antigravity CLI ({agy.get('status', '-')})")
    for row in agy.get("pools", []):
        print(f"  - {row['pool']:<30} {make_bar(row.get('pct_used'))} | Reset: {row['reset_at']}")
    if not agy.get("pools"):
        print(f"  {agy.get('error') or 'ไม่มีข้อมูลโควตา'}")

    web = data.get("web", {})
    if web.get("status") != "skipped":
        print(f"\n[2] Gemini App & NotebookLM — Chrome ({web.get('status', '-')})")
        for row in web.get("items", []):
            print(f"  - {row['service']:<14} {make_bar(row.get('pct_used'))} | {row['reset_at']} | {row['note']}")
        if not web.get("items"):
            print(f"  {web.get('error') or 'ไม่มีข้อมูล'}")

    gcp = data.get("gcp", {})
    print(f"\n[3] Google Cloud Quotas — Project: {gcp.get('project_id') or '-'} (Last {gcp.get('window_minutes', 60)}m)")
    for row in gcp.get("quotas", []):
        print(f"  - [{row['service_label']}] {row['metric']} ({row['location']}): {format_number(row['peak_rpm'])} / {format_number(row['limit'])} {make_bar(row.get('pct_used'))}")
    if not gcp.get("quotas"):
        print(f"  {gcp.get('error') or 'ยังไม่มีทราฟฟิกในช่วงเวลาที่เลือก'}")
    print()


# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------


def collect_all(args: argparse.Namespace) -> dict[str, Any]:
    if args.demo:
        return build_demo_data(args.minutes)

    agy_data = {"status": "skipped", "error": None, "pools": [], "credits": {}} if args.skip_agy else fetch_antigravity_usage()
    gcp_data = (
        {"status": "skipped", "project_id": None, "window_minutes": args.minutes, "error": None, "quotas": [], "tokens": []}
        if args.skip_gcp
        else fetch_gcp_quota_data(args.project, args.minutes)
    )
    profile_dir = detect_system_chrome_user_data() if args.use_system_chrome_profile else args.browser_profile
    profile_name = args.chrome_profile_name if args.use_system_chrome_profile else None
    web_data = (
        fetch_web_usage_playwright(
            profile_dir=profile_dir,
            headless=not args.show_browser,
            profile_name=profile_name,
            cdp_url=args.chrome_cdp,
            explicit_chrome_exe=args.chrome_exe,
        )
        if (args.with_web or args.chrome_cdp or args.use_system_chrome_profile)
        else {"status": "skipped", "error": None, "items": []}
    )
    return {"generated_at": format_iso(now_utc()), "antigravity": agy_data, "gcp": gcp_data, "web": web_data}


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Unified Google AI Quota Dashboard + Playwright + Mobile Alerts")
    parser.add_argument("--project", help="GCP Project ID (auto-detected from env/gcloud if omitted)")
    parser.add_argument("--minutes", type=int, default=60, help="Cloud Monitoring lookback window in minutes (default: 60)")
    parser.add_argument("--watch", type=int, default=0, help="Auto-refresh interval in seconds (recommended >= 900 with --with-web)")
    parser.add_argument("--json", action="store_true", dest="as_json", help="Output unified data as JSON")
    parser.add_argument("--skip-agy", action="store_true", help="Skip Antigravity CLI check")
    parser.add_argument("--skip-gcp", action="store_true", help="Skip Google Cloud Monitoring check")
    parser.add_argument("--with-web", action="store_true", help="Read Gemini App & NotebookLM usage via Playwright")
    parser.add_argument("--web-login", action="store_true", help="Open browser once to sign into Google for Playwright")
    parser.add_argument("--show-browser", action="store_true", help="Run Playwright with visible browser window (non-headless)")
    parser.add_argument("--browser-profile", default=DEFAULT_PW_PROFILE, help="Persistent Chrome profile directory (default: ~/.google_ai_quota_chrome_profile)")
    parser.add_argument("--use-system-chrome-profile", action="store_true", help="Use your existing Google Chrome User Data directory (close Chrome first)")
    parser.add_argument("--chrome-profile-name", default="Default", help="Chrome profile folder name when using --use-system-chrome-profile (e.g. Default, Profile 1)")
    parser.add_argument("--chrome-exe", help="Explicit path to Google Chrome executable (auto-detected if omitted)")
    parser.add_argument("--chrome-cdp", help="Attach to an already-open Chrome via CDP (e.g. http://127.0.0.1:9222)")
    parser.add_argument("--alert-threshold", type=float, default=80.0, help="Send mobile push alert when any pool >= this %% (default: 80)")
    parser.add_argument("--notify-always", action="store_true", help="Send mobile push summary even if below threshold")
    parser.add_argument("--ntfy-topic", default=os.environ.get("NTFY_TOPIC"), help="ntfy.sh topic name for Android/iOS push alerts")
    parser.add_argument("--ntfy-server", default=os.environ.get("NTFY_SERVER", "https://ntfy.sh"), help="Custom ntfy server URL")
    parser.add_argument("--telegram-token", default=os.environ.get("TELEGRAM_BOT_TOKEN"), help="Telegram Bot token")
    parser.add_argument("--telegram-chat-id", default=os.environ.get("TELEGRAM_CHAT_ID"), help="Telegram chat ID")
    parser.add_argument("--demo", action="store_true", help="Run with sample data to preview dashboard & alert logic")
    return parser.parse_args()


def main() -> int:
    args = parse_args()

    if args.web_login:
        p_dir = detect_system_chrome_user_data() if args.use_system_chrome_profile else args.browser_profile
        p_name = args.chrome_profile_name if args.use_system_chrome_profile else None
        return run_web_login_flow(p_dir, profile_name=p_name, explicit_chrome_exe=args.chrome_exe)

    last_alert_sig = ""
    try:
        while True:
            data = collect_all(args)
            if args.watch > 0 and not args.as_json:
                os.system("cls" if os.name == "nt" else "clear")

            if args.as_json:
                clean = {
                    "generated_at": data["generated_at"],
                    "antigravity": {k: v for k, v in data["antigravity"].items() if k != "raw"},
                    "web": data["web"],
                    "gcp": data["gcp"],
                }
                print(json.dumps(clean, ensure_ascii=False, indent=2))
            elif HAS_RICH:
                render_rich(data)
            else:
                render_plain(data)

            alert_lines = collect_alerts(data, threshold=args.alert_threshold, include_all=args.notify_always)
            sig = "|".join(alert_lines)
            if alert_lines and (args.notify_always or sig != last_alert_sig):
                title = "Google AI Quota Summary" if args.notify_always else f"Google AI Quota Alert (>= {args.alert_threshold:.0f}%)"
                if args.ntfy_topic or (args.telegram_token and args.telegram_chat_id):
                    sent = send_mobile_alerts(
                        alert_lines,
                        ntfy_topic=args.ntfy_topic,
                        ntfy_server=args.ntfy_server,
                        telegram_token=args.telegram_token,
                        telegram_chat_id=args.telegram_chat_id,
                        title=title,
                    )
                    if not args.as_json:
                        print(f"[Mobile Alert Sent] {', '.join(sent)}")
                    last_alert_sig = sig
                elif args.demo and not args.as_json:
                    print(f"[Alert Preview >= {args.alert_threshold:.0f}%] " + " | ".join(alert_lines))

            if args.watch <= 0:
                break
            time.sleep(args.watch)
    except KeyboardInterrupt:
        return 0
    return 0


if __name__ == "__main__":
    sys.exit(main())
#!/usr/bin/env python3
"""Unified Google AI Quota Usage Dashboard + Playwright Reader + Mobile Alerts.

Bundled companion script for Catnip Quota Jar v2.1.0.
Combines:
1. Google Antigravity CLI (`agy usage --json`) — 5-hour / weekly pools & AI credits
2. Google Cloud Monitoring API — Vertex AI & Gemini API rate quota usage, limits, and tokens
3. Playwright Web Reader (`--with-web`) — Gemini App (`gemini.google.com/usage`) &
   NotebookLM (`notebooklm.google.com`) via persistent Chrome/Chromium profile on PC
4. Mobile Push Alerts — ntfy.sh or Telegram Bot when any pool >= `--alert-threshold`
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
DEFAULT_PW_PROFILE = str(Path.home() / ".google_ai_quota_browser_profile")


def now_utc() -> datetime:
    return datetime.now(timezone.utc)


def format_iso(dt: datetime) -> str:
    return dt.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def _parse_web_usage_text(body_text: str) -> tuple[float | None, str, str]:
    lines = [ln.strip() for ln in body_text.splitlines() if ln.strip()]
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
    reset_text = "-"
    for line in lines:
        if re.search(r"(reset|refresh|available after|รีเซ็ต|รีเฟรช)", line, re.I):
            reset_text = line[:80]
            break
    snippet = "-"
    for line in lines:
        if re.search(r"(limit reached|almost at|usage limit|weekly limit|ขีดจำกัด|ใช้งานแล้ว)", line, re.I):
            snippet = line[:90]
            break
    return pct_used, reset_text, snippet


def run_web_login_flow(profile_dir: str) -> int:
    try:
        from playwright.sync_api import sync_playwright  # type: ignore
    except ImportError:
        print("กรุณาติดตั้ง Playwright ก่อน: pip install playwright && playwright install chromium")
        return 1
    Path(profile_dir).mkdir(parents=True, exist_ok=True)
    print(f"กำลังเปิดเบราว์เซอร์ด้วยโปรไฟล์: {profile_dir}")
    print("1) ล็อกอินบัญชี Google ในหน้า Gemini และเปิดแท็บ NotebookLM ให้เรียบร้อย")
    print("2) เมื่อเห็นหน้า Usage ของทั้ง 2 เว็บแล้ว ให้ปิดหน้าต่างเบราว์เซอร์เพื่อบันทึก Session")
    with sync_playwright() as p:
        ctx = p.chromium.launch_persistent_context(
            user_data_dir=profile_dir,
            headless=False,
            viewport={"width": 1280, "height": 860},
        )
        page1 = ctx.pages[0] if ctx.pages else ctx.new_page()
        page1.goto("https://gemini.google.com/usage", wait_until="domcontentloaded")
        page2 = ctx.new_page()
        page2.goto("https://notebooklm.google.com/", wait_until="domcontentloaded")
        try:
            ctx.wait_for_event("close", timeout=0)
        except Exception:
            pass
    print("บันทึก Session เรียบร้อยแล้ว สามารถรันพร้อมแฟล็ก `--with-web` ได้ทันที")
    return 0


def fetch_web_usage_playwright(profile_dir: str, headless: bool = True) -> dict[str, Any]:
    try:
        from playwright.sync_api import sync_playwright  # type: ignore
    except ImportError:
        return {"status": "unavailable", "error": "ยังไม่ได้ติดตั้ง Playwright", "items": []}
    if not Path(profile_dir).exists():
        return {"status": "needs_login", "error": f"ยังไม่พบโปรไฟล์ที่ {profile_dir} (รัน --web-login ก่อน)", "items": []}
    items: list[dict[str, Any]] = []
    errors: list[str] = []
    try:
        with sync_playwright() as p:
            ctx = p.chromium.launch_persistent_context(
                user_data_dir=profile_dir,
                headless=headless,
                viewport={"width": 1280, "height": 860},
            )
            page = ctx.pages[0] if ctx.pages else ctx.new_page()
            for svc, url in (("Gemini App", "https://gemini.google.com/usage"), ("NotebookLM", "https://notebooklm.google.com/")):
                try:
                    page.goto(url, wait_until="domcontentloaded", timeout=30000)
                    page.wait_for_timeout(4000)
                    if "accounts.google.com" in page.url:
                        items.append({"service": svc, "status": "needs_login", "pct_used": None, "reset_at": "-", "note": "Session หมดอายุ — รัน --web-login ใหม่"})
                        continue
                    if svc == "NotebookLM":
                        for sel in ('button[aria-label*="Settings" i]', 'button[aria-label*="การตั้งค่า"]', 'button:has-text("Settings")'):
                            loc = page.locator(sel).first
                            if loc.count() > 0:
                                loc.click(timeout=3000)
                                page.wait_for_timeout(1200)
                                break
                        for sel in ('text=/^Usage$/i', 'text=/การใช้งาน/', '[role="menuitem"]:has-text("Usage")', 'button:has-text("Usage")'):
                            loc = page.locator(sel).first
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
                    items.append({"service": svc, "status": "ok", "pct_used": pct, "reset_at": reset_txt, "note": snippet})
                except Exception as exc:
                    errors.append(f"{svc}: {exc}")
            ctx.close()
    except Exception as exc:
        errors.append(f"Playwright error: {exc}")
    return {"status": "ok" if items and not errors else ("partial" if items else "error"), "error": "; ".join(errors) if errors else None, "items": items}


def push_to_catnip_bridge(web_data: dict[str, Any], bridge_url: str = "http://127.0.0.1:47821/sync") -> bool:
    items = web_data.get("items") or []
    if not items:
        return False
    lines = []
    for it in items:
        pct_used = it.get("pct_used")
        if pct_used is None:
            continue
        rem = round(max(0.0, 100.0 - float(pct_used)), 1)
        svc = it.get("service", "")
        reset_at = it.get("reset_at", "")
        if "Gemini" in svc:
            lines.append(f"Gemini {rem}% remaining {reset_at if reset_at != '-' else ''}".strip())
        elif "NotebookLM" in svc:
            lines.append(f"NotebookLM {rem}% remaining {reset_at if reset_at != '-' else ''}".strip())
    if not lines:
        return False
    payload = json.dumps({"url": "https://gemini.google.com/usage", "text": "\n".join(lines), "sourceLabel": "🎭 Playwright Web Reader"}).encode("utf-8")
    try:
        req = urllib.request.Request(bridge_url, data=payload, method="POST", headers={"Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=5) as resp:
            return 200 <= resp.status < 300
    except Exception:
        return False


def send_ntfy(topic: str, title: str, body: str, server: str = "https://ntfy.sh") -> bool:
    url = f"{server.rstrip('/')}/{urllib.parse.quote(topic)}"
    req = urllib.request.Request(url, data=body.encode("utf-8"), method="POST", headers={"Title": title, "Priority": "high", "Tags": "warning,robot"})
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return 200 <= resp.status < 300
    except Exception:
        return False


def main() -> int:
    parser = argparse.ArgumentParser(description="Catnip Companion: Playwright Reader (Gemini + NotebookLM) & ntfy Alerts")
    parser.add_argument("--web-login", action="store_true")
    parser.add_argument("--with-web", action="store_true")
    parser.add_argument("--show-browser", action="store_true")
    parser.add_argument("--browser-profile", default=DEFAULT_PW_PROFILE)
    parser.add_argument("--watch", type=int, default=0)
    parser.add_argument("--alert-threshold", type=float, default=80.0)
    parser.add_argument("--ntfy-topic", default=os.environ.get("NTFY_TOPIC"))
    parser.add_argument("--ntfy-server", default=os.environ.get("NTFY_SERVER", "https://ntfy.sh"))
    parser.add_argument("--json", action="store_true", dest="as_json")
    args = parser.parse_args()

    if args.web_login:
        return run_web_login_flow(args.browser_profile)

    while True:
        web_data = fetch_web_usage_playwright(args.browser_profile, headless=not args.show_browser) if args.with_web else {"status": "skipped", "items": []}
        pushed = push_to_catnip_bridge(web_data)
        if args.as_json:
            print(json.dumps({"generated_at": format_iso(now_utc()), "web": web_data, "pushed_to_catnip": pushed}, ensure_ascii=False, indent=2))
        else:
            print(f"[{format_iso(now_utc())}] Playwright status={web_data.get('status')} pushed_to_catnip={pushed}")
            for it in web_data.get("items", []):
                print(f"  - {it.get('service')}: used={it.get('pct_used')}% | reset={it.get('reset_at')} | {it.get('note')}")
            if web_data.get("error"):
                print(f"  ! {web_data['error']}")
        if args.ntfy_topic:
            alerts = [f"{it['service']}: {it['pct_used']:.0f}% used" for it in web_data.get("items", []) if it.get("pct_used") is not None and it["pct_used"] >= args.alert_threshold]
            if alerts:
                send_ntfy(args.ntfy_topic, f"Catnip Quota Alert (>= {args.alert_threshold:.0f}%)", "\n".join(alerts), args.ntfy_server)
        if args.watch <= 0:
            break
        time.sleep(args.watch)
    return 0


if __name__ == "__main__":
    sys.exit(main())

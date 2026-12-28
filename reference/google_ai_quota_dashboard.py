#!/usr/bin/env python3
"""Unified Google AI Quota Usage Dashboard.

Combines quota and usage metrics from:
1. Google Antigravity CLI (`agy usage --json`) — per-model-group 5-hour / weekly pools & AI credits
2. Google Cloud Monitoring API — Vertex AI (`aiplatform.googleapis.com`) &
   Gemini API (`generativelanguage.googleapis.com`) rate quota usage, limits, and token counts

Usage:
    python3 google_ai_quota_dashboard.py
    python3 google_ai_quota_dashboard.py --project my-gcp-project --minutes 60
    python3 google_ai_quota_dashboard.py --watch 60
    python3 google_ai_quota_dashboard.py --json
    python3 google_ai_quota_dashboard.py --demo

Optional packages (script works with Python stdlib + gcloud CLI even without them):
    pip install rich google-cloud-monitoring
"""

from __future__ import annotations

import argparse
from datetime import datetime, timedelta, timezone
import json
import os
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
    """Return (pct_used, pct_remaining) from common Antigravity JSON field names."""
    # Explicit remaining fraction (0..1) or percentage (0..100)
    for key in (
        "remainingFraction",
        "remaining_fraction",
        "remainingRatio",
        "remaining_ratio",
    ):
        val = entry.get(key)
        if isinstance(val, (int, float)):
            rem = val * 100.0 if val <= 1.0 else float(val)
            return round(max(0.0, 100.0 - rem), 1), round(rem, 1)

    for key in (
        "remainingPercent",
        "remaining_percent",
        "remainingPercentage",
        "remaining_percentage",
        "remainingPct",
    ):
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
    """Normalize `agy usage --json` output into a predictable structure."""
    pools: list[dict[str, Any]] = []
    credits_info: dict[str, Any] = {}

    if isinstance(raw, list):
        candidates = raw
    elif isinstance(raw, dict):
        # Look for known container keys
        candidates = (
            raw.get("modelGroups")
            or raw.get("model_groups")
            or raw.get("quotas")
            or raw.get("pools")
            or raw.get("models")
            or []
        )
        # Extract AI credits if present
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

    return {
        "pools": pools,
        "credits": credits_info,
        "raw": raw,
    }


def fetch_antigravity_usage() -> dict[str, Any]:
    agy_bin = shutil.which("agy")
    if not agy_bin:
        return {
            "status": "unavailable",
            "error": "ไม่พบคำสั่ง `agy` ใน PATH (ต้องติดตั้ง Antigravity CLI และล็อกอินบัญชี Google AI)",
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
            "raw_text": stdout[:500],
            "pools": [],
            "credits": {},
        }

    normalized = _normalize_agy_payload(parsed)
    return {
        "status": "ok",
        "error": None,
        **normalized,
    }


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
    """Obtain an OAuth2 access token via google-auth or gcloud CLI."""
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
        return None, "ไม่พบทั้ง `google-auth` และ `gcloud` CLI (รัน `gcloud auth application-default login` ก่อนใช้งาน)"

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
    req = urllib.request.Request(
        url,
        headers={
            "Authorization": f"Bearer {token}",
            "Accept": "application/json",
        },
    )

    series: list[dict[str, Any]] = []
    next_token: str | None = None

    while True:
        page_url = url if not next_token else f"{url}&pageToken={urllib.parse.quote(next_token)}"
        req = urllib.request.Request(
            page_url,
            headers={
                "Authorization": f"Bearer {token}",
                "Accept": "application/json",
            },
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
    # Cloud Monitoring returns points in reverse chronological order (newest first)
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
            "error": "ไม่พบ GCP Project ID (ระบุผ่าน `--project YOUR_PROJECT_ID` หรือ `GOOGLE_CLOUD_PROJECT`)",
            "quotas": [],
            "tokens": [],
        }

    token, auth_err = get_gcp_access_token()
    if not token:
        return {
            "status": "unavailable",
            "project_id": resolved_project,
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

            # Index limits by (quota_metric, location) — avoids mismatch when usage lacks limit_name
            limit_map: dict[tuple[str, str], float] = {}
            for ts in limit_series:
                m_labels = ts.get("metric", {}).get("labels", {})
                r_labels = ts.get("resource", {}).get("labels", {})
                key = (m_labels.get("quota_metric", ""), r_labels.get("location", "global"))
                val, _ = _extract_latest_point(ts)
                if val is not None and val > 0:
                    # Keep the smallest positive limit if multiple apply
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

                short_metric = quota_metric.replace(f"{service}/", "")
                quota_rows.append(
                    {
                        "service_label": label,
                        "service": service,
                        "metric": short_metric,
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
            errors.append(f"{label} ({service}): HTTP {exc.code} — {body[:160]}")
        except Exception as exc:
            errors.append(f"{label} ({service}): {exc}")

    # Vertex AI generative token count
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
            token_rows.append(
                {
                    "model": model,
                    "location": location,
                    "type": token_type,
                    "tokens": int(round(total)),
                }
            )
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
                {
                    "pool": "Gemini Models (Flash / Pro)",
                    "window": "5h / Weekly",
                    "pct_used": 42.0,
                    "pct_remaining": 58.0,
                    "reset_at": reset_5h,
                },
                {
                    "pool": "Partner Models (Claude / GPT)",
                    "window": "5h / Weekly",
                    "pct_used": 78.5,
                    "pct_remaining": 21.5,
                    "reset_at": reset_5h,
                },
            ],
            "credits": {"available": 850, "overages_enabled": True},
        },
        "gcp": {
            "status": "ok (demo)",
            "project_id": "demo-ai-project",
            "window_minutes": minutes,
            "error": None,
            "quotas": [
                {
                    "service_label": "Vertex AI",
                    "service": "aiplatform.googleapis.com",
                    "metric": "online_prediction_requests_per_base_model",
                    "location": "us-central1",
                    "latest_rpm": 145.0,
                    "peak_rpm": 210.0,
                    "limit": 300.0,
                    "pct_used": 70.0,
                    "updated_at": format_iso(now_utc()),
                },
                {
                    "service_label": "Gemini API (GCP)",
                    "service": "generativelanguage.googleapis.com",
                    "metric": "generate_content_paid_tier_input_token_count",
                    "location": "global",
                    "latest_rpm": 120000.0,
                    "peak_rpm": 240000.0,
                    "limit": 1000000.0,
                    "pct_used": 24.0,
                    "updated_at": format_iso(now_utc()),
                },
            ],
            "tokens": [
                {"model": "gemini-3.1-pro", "location": "us-central1", "type": "input", "tokens": 482100},
                {"model": "gemini-3.1-pro", "location": "us-central1", "type": "output", "tokens": 94350},
                {"model": "gemini-3.6-flash", "location": "global", "type": "input", "tokens": 1150400},
            ],
        },
    }


# ---------------------------------------------------------------------------
# Rendering (Rich or Plain Text)
# ---------------------------------------------------------------------------


def render_rich(data: dict[str, Any]) -> None:
    console = Console()
    console.print(
        Panel(
            Text(
                f"Google AI Quota Dashboard  |  Updated: {data['generated_at']}",
                style="bold cyan",
            ),
            expand=False,
        )
    )

    # 1. Antigravity
    agy = data.get("antigravity", {})
    agy_table = Table(title=f"1. Google Antigravity CLI ({agy.get('status', '-')})", show_lines=False)
    agy_table.add_column("Model Pool", style="bold")
    agy_table.add_column("Window")
    agy_table.add_column("Usage")
    agy_table.add_column("Remaining", justify="right")
    agy_table.add_column("Next Reset")

    if agy.get("pools"):
        for row in agy["pools"]:
            color = status_color(row.get("pct_used"))
            rem = f"{row['pct_remaining']:.1f}%" if row.get("pct_remaining") is not None else "-"
            agy_table.add_row(
                row["pool"],
                row["window"],
                Text(make_bar(row.get("pct_used")), style=color),
                rem,
                row["reset_at"],
            )
        console.print(agy_table)
        if agy.get("credits"):
            console.print(f"   AI Credits: {agy['credits']}")
    else:
        console.print(f"[yellow]Antigravity:[/yellow] {agy.get('error') or 'ไม่มีข้อมูลโควตา'}")

    # 2. GCP Quotas (Vertex AI & Gemini API)
    gcp = data.get("gcp", {})
    proj = gcp.get("project_id") or "-"
    win = gcp.get("window_minutes", 60)
    gcp_table = Table(
        title=f"2. Google Cloud Quotas — Project: {proj} (Last {win}m | {gcp.get('status', '-')})",
        show_lines=False,
    )
    gcp_table.add_column("Service", style="bold")
    gcp_table.add_column("Quota Metric")
    gcp_table.add_column("Location")
    gcp_table.add_column("Peak / Limit", justify="right")
    gcp_table.add_column("Utilization")

    if gcp.get("quotas"):
        for row in gcp["quotas"]:
            color = status_color(row.get("pct_used"))
            peak_limit = f"{format_number(row['peak_rpm'])} / {format_number(row['limit'])}"
            gcp_table.add_row(
                row["service_label"],
                row["metric"],
                row["location"],
                peak_limit,
                Text(make_bar(row.get("pct_used")), style=color),
            )
        console.print(gcp_table)
    else:
        console.print(f"[yellow]GCP Quotas:[/yellow] {gcp.get('error') or 'ยังไม่มีทราฟฟิกในช่วงเวลาที่เลือก'}")

    # 3. Vertex AI Token Usage
    if gcp.get("tokens"):
        tok_table = Table(title=f"3. Vertex AI Generative Tokens (Last {win}m)", show_lines=False)
        tok_table.add_column("Model", style="bold")
        tok_table.add_column("Location")
        tok_table.add_column("Type")
        tok_table.add_column("Tokens", justify="right")
        for row in gcp["tokens"]:
            tok_table.add_row(row["model"], row["location"], row["type"], format_number(row["tokens"]))
        console.print(tok_table)

    if gcp.get("error") and (gcp.get("quotas") or gcp.get("tokens")):
        console.print(f"[dim]Warnings: {gcp['error']}[/dim]")


def render_plain(data: dict[str, Any]) -> None:
    print("=" * 78)
    print(f"Google AI Quota Dashboard | Updated: {data['generated_at']}")
    print("=" * 78)

    agy = data.get("antigravity", {})
    print(f"\n[1] Google Antigravity CLI ({agy.get('status', '-')})")
    if agy.get("pools"):
        for row in agy["pools"]:
            rem = f"{row['pct_remaining']:.1f}%" if row.get("pct_remaining") is not None else "-"
            print(
                f"  - {row['pool']:<32} {make_bar(row.get('pct_used'))} "
                f"| Rem: {rem:<6} | Reset: {row['reset_at']}"
            )
        if agy.get("credits"):
            print(f"  AI Credits: {agy['credits']}")
    else:
        print(f"  {agy.get('error') or 'ไม่มีข้อมูลโควตา'}")

    gcp = data.get("gcp", {})
    print(f"\n[2] Google Cloud Quotas — Project: {gcp.get('project_id') or '-'} (Last {gcp.get('window_minutes', 60)}m)")
    if gcp.get("quotas"):
        for row in gcp["quotas"]:
            print(
                f"  - [{row['service_label']}] {row['metric']} ({row['location']})\n"
                f"    Peak/Limit: {format_number(row['peak_rpm'])} / {format_number(row['limit'])} "
                f"  {make_bar(row.get('pct_used'))}"
            )
    else:
        print(f"  {gcp.get('error') or 'ยังไม่มีทราฟฟิกในช่วงเวลาที่เลือก'}")

    if gcp.get("tokens"):
        print(f"\n[3] Vertex AI Generative Tokens (Last {gcp.get('window_minutes', 60)}m)")
        for row in gcp["tokens"]:
            print(f"  - {row['model']:<24} ({row['location']}, {row['type']}): {format_number(row['tokens'])} tokens")

    if gcp.get("error") and (gcp.get("quotas") or gcp.get("tokens")):
        print(f"\nWarnings: {gcp['error']}")
    print()


# ---------------------------------------------------------------------------
# Main Entry Point
# ---------------------------------------------------------------------------


def collect_all(args: argparse.Namespace) -> dict[str, Any]:
    if args.demo:
        return build_demo_data(args.minutes)

    agy_data = (
        {"status": "skipped", "error": None, "pools": [], "credits": {}}
        if args.skip_agy
        else fetch_antigravity_usage()
    )
    gcp_data = (
        {"status": "skipped", "project_id": None, "window_minutes": args.minutes, "error": None, "quotas": [], "tokens": []}
        if args.skip_gcp
        else fetch_gcp_quota_data(args.project, args.minutes)
    )
    return {
        "generated_at": format_iso(now_utc()),
        "antigravity": agy_data,
        "gcp": gcp_data,
    }


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Unified Google AI Quota Dashboard (Antigravity CLI + Vertex AI / Gemini API via Cloud Monitoring)."
    )
    parser.add_argument("--project", help="GCP Project ID (auto-detected from env/gcloud if omitted)")
    parser.add_argument("--minutes", type=int, default=60, help="Cloud Monitoring lookback window in minutes (default: 60)")
    parser.add_argument("--watch", type=int, default=0, help="Auto-refresh interval in seconds (0 = run once)")
    parser.add_argument("--json", action="store_true", dest="as_json", help="Output unified data as JSON")
    parser.add_argument("--skip-agy", action="store_true", help="Skip Antigravity CLI check")
    parser.add_argument("--skip-gcp", action="store_true", help="Skip Google Cloud Monitoring check")
    parser.add_argument("--demo", action="store_true", help="Run with sample data to preview the dashboard")
    return parser.parse_args()


def main() -> int:
    args = parse_args()

    try:
        while True:
            data = collect_all(args)
            if args.watch > 0 and not args.as_json:
                os.system("cls" if os.name == "nt" else "clear")

            if args.as_json:
                # Omit raw payload duplication unless needed
                clean = {
                    "generated_at": data["generated_at"],
                    "antigravity": {k: v for k, v in data["antigravity"].items() if k != "raw"},
                    "gcp": data["gcp"],
                }
                print(json.dumps(clean, ensure_ascii=False, indent=2))
            elif HAS_RICH:
                render_rich(data)
            else:
                render_plain(data)

            if args.watch <= 0:
                break
            time.sleep(args.watch)
    except KeyboardInterrupt:
        return 0
    return 0


if __name__ == "__main__":
    sys.exit(main())

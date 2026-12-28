#!/data/data/com.termux/files/usr/bin/bash
# Fallback for standard Linux/macOS shells: run with `bash android_google_ai_quota.sh`
#
# Unified Google AI Quota Aggregator for Android (Termux / Termux:Widget)
# Collects & summarizes Google AI quota across pools on a mobile-width screen:
#   1. Antigravity CLI (`agy usage --json`) — local or via SSH to your PC
#   2. Vertex AI & Gemini API (GCP) — via Google Cloud Monitoring REST API
#   3. Gemini App & AI Studio — quick-open official usage pages on Android (--open)
#
# Setup in Android Termux:
#   pkg install curl jq python openssh termux-api
#   chmod +x android_google_ai_quota.sh
#   # Optional: copy to ~/.shortcuts/ to run from Android Home Screen via Termux:Widget
#
# Optional Environment Variables (~/.bashrc or ~/.env):
#   GCP_PROJECT_ID="your-gcp-project-id"
#   GCP_ACCESS_TOKEN="..."        # Or use gcloud / service account if configured
#   AGY_SSH_HOST="user@192.168.1.10"   # Optional: pull `agy usage --json` from your PC
#
# Usage:
#   bash android_google_ai_quota.sh
#   bash android_google_ai_quota.sh --demo
#   bash android_google_ai_quota.sh --open
#   bash android_google_ai_quota.sh --notify

set -uo pipefail

DEMO_MODE=0
OPEN_LINKS=0
SEND_NOTIFY=0
WINDOW_MINUTES=60
GCP_PROJECT="${GCP_PROJECT_ID:-${GOOGLE_CLOUD_PROJECT:-}}"
AGY_HOST="${AGY_SSH_HOST:-}"

for arg in "$@"; do
  case "$arg" in
    --demo) DEMO_MODE=1 ;;
    --open) OPEN_LINKS=1 ;;
    --notify) SEND_NOTIFY=1 ;;
    --project=*) GCP_PROJECT="${arg#*=}" ;;
    --ssh=*) AGY_HOST="${arg#*=}" ;;
    --minutes=*) WINDOW_MINUTES="${arg#*=}" ;;
    -h|--help)
      sed -n '3,26p' "$0"
      exit 0
      ;;
  esac
done

NOW_LOCAL="$(date '+%Y-%m-%d %H:%M %Z')"
SUMMARY_LINES=()

hr() {
  printf '%s\n' "----------------------------------------"
}

bar() {
  local pct="${1:-}"
  if [[ -z "$pct" || "$pct" == "null" ]]; then
    printf "[----------]  N/A"
    return
  fi
  awk -v p="$pct" 'BEGIN {
    if (p < 0) p = 0;
    if (p > 100) p = 100;
    filled = int((p / 100.0) * 10 + 0.5);
    out = "[";
    for (i = 0; i < 10; i++) out = out (i < filled ? "#" : ".");
    printf "%s] %4.0f%%", out, p;
  }'
}

echo "========================================"
echo " Google AI Quota (Android Collector)"
echo " $NOW_LOCAL"
echo "========================================"

# ---------------------------------------------------------------------------
# 1. Antigravity Pool (`agy usage --json` local or via SSH)
# ---------------------------------------------------------------------------
echo ""
echo "[1] Antigravity Pool"
hr

AGY_JSON=""
AGY_ERR=""

if [[ "$DEMO_MODE" -eq 1 ]]; then
  AGY_JSON='{
    "modelGroups": [
      {"name": "Gemini Models (Flash/Pro)", "remainingFraction": 0.58, "resetAt": "14:15"},
      {"name": "Partner Models (Claude/GPT)", "remainingFraction": 0.22, "resetAt": "14:15"}
    ],
    "aiCredits": {"available": 850}
  }'
elif command -v agy >/dev/null 2>&1; then
  AGY_JSON="$(agy usage --json 2>/dev/null)" || AGY_ERR="รัน agy usage --json ไม่สำเร็จ"
elif [[ -n "$AGY_HOST" ]]; then
  AGY_JSON="$(ssh -o ConnectTimeout=6 -o BatchMode=yes "$AGY_HOST" "agy usage --json" 2>/dev/null)" \
    || AGY_ERR="เชื่อมต่อ SSH ไปยัง $AGY_HOST เพื่อดึง agy ไม่สำเร็จ"
else
  AGY_ERR="ไม่พบ agy ในเครื่อง (ตั้ง AGY_SSH_HOST=user@pc-ip เพื่อดึงจากคอม หรือดูในแอป Antigravity Mobile > Settings > Usage)"
fi

if [[ -n "$AGY_JSON" ]] && command -v jq >/dev/null 2>&1; then
  AGY_PARSED="$(printf '%s' "$AGY_JSON" | jq -r '
    (.modelGroups // .model_groups // .quotas // .pools // .models // (if type=="array" then . else [] end))
    | if type=="object" then to_entries | map(.value + {name: .key}) else . end
    | .[]
    | [
        (.name // .group // .modelGroup // .model // "Pool"),
        (
          if .remainingFraction != null then (100 - (.remainingFraction * 100))
          elif .remaining_fraction != null then (100 - (.remaining_fraction * 100))
          elif .remainingPercent != null then (100 - .remainingPercent)
          elif .usedPercent != null then .usedPercent
          else "null" end
        ),
        (.resetAt // .resetTime // .reset_at // "-")
      ]
    | @tsv
  ' 2>/dev/null || true)"

  if [[ -n "$AGY_PARSED" ]]; then
    while IFS=$'\t' read -r name used_pct reset_at; do
      b="$(bar "$used_pct")"
      printf " %-22.22s %s\n" "$name" "$b"
      printf "   Reset: %s\n" "$reset_at"
      SUMMARY_LINES+=("AGY $name: ${used_pct%.*}% used")
    done <<< "$AGY_PARSED"

    CREDITS="$(printf '%s' "$AGY_JSON" | jq -r '(.aiCredits.available // .ai_credits.available // .credits // empty)' 2>/dev/null || true)"
    [[ -n "$CREDITS" ]] && echo " AI Credits: $CREDITS"
  else
    echo " ได้รับ JSON แต่รูปแบบไม่ตรง Schema เดิม"
  fi
else
  echo " ${AGY_ERR:-ต้องติดตั้ง jq (pkg install jq) เพื่ออ่าน JSON}"
fi

# ---------------------------------------------------------------------------
# 2. Vertex AI & Gemini API (Google Cloud Monitoring REST API)
# ---------------------------------------------------------------------------
echo ""
echo "[2] Vertex AI & Gemini API (GCP)"
hr

fetch_gcp_token() {
  if [[ -n "${GCP_ACCESS_TOKEN:-}" ]]; then
    printf '%s' "$GCP_ACCESS_TOKEN"
    return 0
  fi
  if command -v gcloud >/dev/null 2>&1; then
    gcloud auth application-default print-access-token 2>/dev/null \
      || gcloud auth print-access-token 2>/dev/null || true
    return 0
  fi
  return 1
}

if [[ "$DEMO_MODE" -eq 1 ]]; then
  printf " %-22.22s %s\n" "Vertex AI (us-central1)" "$(bar 70)"
  echo "   Peak: 210 / 300 RPM"
  printf " %-22.22s %s\n" "Gemini API (global)" "$(bar 24)"
  echo "   Peak: 240,000 / 1,000,000 TPM"
  SUMMARY_LINES+=("Vertex AI: 70% | Gemini API: 24%")
else
  if [[ -z "$GCP_PROJECT" ]] && command -v gcloud >/dev/null 2>&1; then
    GCP_PROJECT="$(gcloud config get-value project 2>/dev/null | head -n 1)"
    [[ "$GCP_PROJECT" == "(unset)" ]] && GCP_PROJECT=""
  fi
  TOKEN="$(fetch_gcp_token || true)"

  if [[ -z "$GCP_PROJECT" || -z "$TOKEN" ]]; then
    echo " ยังไม่ได้ตั้ง GCP_PROJECT_ID หรือ Token"
    echo " ตั้งค่า: export GCP_PROJECT_ID=... && export GCP_ACCESS_TOKEN=..."
  elif ! command -v curl >/dev/null 2>&1 || ! command -v jq >/dev/null 2>&1; then
    echo " ต้องติดตั้ง curl และ jq (pkg install curl jq)"
  else
    END_TIME="$(date -u '+%Y-%m-%dT%H:%M:%SZ')"
    START_TIME="$(date -u -d "${WINDOW_MINUTES} minutes ago" '+%Y-%m-%dT%H:%M:%SZ' 2>/dev/null \
      || python3 -c "from datetime import datetime,timedelta,timezone; print((datetime.now(timezone.utc)-timedelta(minutes=${WINDOW_MINUTES})).strftime('%Y-%m-%dT%H:%M:%SZ'))")"

    for svc in "aiplatform.googleapis.com" "generativelanguage.googleapis.com"; do
      LABEL="Vertex AI"
      [[ "$svc" == "generativelanguage.googleapis.com" ]] && LABEL="Gemini API"

      FILTER="metric.type=\"serviceruntime.googleapis.com/quota/rate/net_usage\" AND resource.type=\"consumer_quota\" AND resource.labels.service=\"${svc}\""
      RESP="$(curl -sS -G "https://monitoring.googleapis.com/v3/projects/${GCP_PROJECT}/timeSeries" \
        -H "Authorization: Bearer ${TOKEN}" \
        --data-urlencode "filter=${FILTER}" \
        --data-urlencode "interval.startTime=${START_TIME}" \
        --data-urlencode "interval.endTime=${END_TIME}" \
        --data-urlencode "aggregation.alignmentPeriod=60s" \
        --data-urlencode "aggregation.perSeriesAligner=ALIGN_SUM" 2>/dev/null || true)"

      COUNT="$(printf '%s' "$RESP" | jq '.timeSeries | length // 0' 2>/dev/null || echo 0)"
      if [[ "$COUNT" -gt 0 ]]; then
        printf '%s' "$RESP" | jq -r --arg lbl "$LABEL" --arg svc "$svc" '
          .timeSeries[:4][]
          | [
              $lbl,
              (.metric.labels.quota_metric | sub($svc + "/"; "")),
              (.resource.labels.location // "global"),
              ([.points[].value | (.doubleValue // (.int64Value | tonumber? // 0))] | max)
            ]
          | @tsv
        ' | while IFS=$'\t' read -r lbl metric loc peak; do
          printf " [%s] %s (%s)\n" "$lbl" "$metric" "$loc"
          printf "   Peak (${WINDOW_MINUTES}m): %s\n" "$peak"
          SUMMARY_LINES+=("$lbl $metric: peak $peak")
        done
      else
        echo " [$LABEL] ไม่มีทราฟฟิกในช่วง ${WINDOW_MINUTES} นาทีที่ผ่านมา"
      fi
    done
  fi
fi

# ---------------------------------------------------------------------------
# 3. UI-Only Pools (Gemini App & AI Studio — No Public API)
# ---------------------------------------------------------------------------
echo ""
echo "[3] UI-Only Pools (ไม่มี Public API)"
hr
echo " - Gemini App : https://gemini.google.com/usage"
echo " - AI Studio  : https://aistudio.google.com/projects"
echo " - Antigravity: แอป Antigravity Mobile > Settings > Usage"

if [[ "$OPEN_LINKS" -eq 1 ]]; then
  if command -v termux-open-url >/dev/null 2>&1; then
    termux-open-url "https://gemini.google.com/usage"
    termux-open-url "https://aistudio.google.com/projects"
  else
    echo " (ไม่พบ termux-open-url — เปิดลิงก์ด้านบนด้วยเบราว์เซอร์แทน)"
  fi
fi

# ---------------------------------------------------------------------------
# 4. Optional Android Notification (Termux:API)
# ---------------------------------------------------------------------------
if [[ "$SEND_NOTIFY" -eq 1 ]] && command -v termux-notification >/dev/null 2>&1; then
  BODY="$(printf '%s\n' "${SUMMARY_LINES[@]:-แตะดูรายละเอียดใน Termux}")"
  termux-notification \
    --id "google-ai-quota" \
    --title "Google AI Quota ($NOW_LOCAL)" \
    --content "$BODY"
fi

echo "========================================"

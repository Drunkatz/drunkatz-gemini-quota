package main

import (
	"encoding/json"
	"fmt"
	"math"
	"os"
	"path/filepath"
	"sort"
	"strings"
	"time"
)

type QuotaPool struct {
	PoolID              string  `json:"poolId"`
	TitleTh             string  `json:"titleTh"`
	WindowLabel         string  `json:"windowLabel"`
	LimitUnits          float64 `json:"limitUnits"`
	UsedUnits           float64 `json:"usedUnits"`
	ResetAt             int64   `json:"resetAt"`
	PrimaryDurationMs   int64   `json:"primaryDurationMs"`
	SecondaryLimitUnits float64 `json:"secondaryLimitUnits"`
	SecondaryUsedUnits  float64 `json:"secondaryUsedUnits"`
	SecondaryResetAt    int64   `json:"secondaryResetAt"`
	SecondaryDurationMs int64   `json:"secondaryDurationMs"`
	Locked              bool    `json:"locked"`
}

type PersistedState struct {
	PlanID         string      `json:"planId"`
	Email          string      `json:"email"`
	SyncSource     string      `json:"syncSource"`
	LastSyncedAt   int64       `json:"lastSyncedAt"`
	EnabledPoolIDs []string    `json:"enabledPoolIds"`
	Pools          []QuotaPool `json:"pools"`
}

type PoolSummary struct {
	PoolID      string
	ShortName   string
	WindowLabel string
	Pct         int
	ResetAtMs   int64
}

type QuotaSnapshot struct {
	OverallRatio float64
	OverallPct   int
	MoodLabel    string
	PlanBadge    string
	SyncLabel    string
	NextPoolName string
	NextWindow   string
	NextPoolPct  int
	NextResetAt  int64
	AllFull      bool
	TrackedPools []PoolSummary
}

func DefaultStatePath() string {
	appData := os.Getenv("APPDATA")
	if appData == "" {
		home, _ := os.UserHomeDir()
		appData = filepath.Join(home, "AppData", "Roaming")
	}
	return filepath.Join(appData, "catnip-quota-windows", "catnip-quota-state.json")
}

func LoadQuotaSnapshot(path string, nowMs int64) QuotaSnapshot {
	if path == "" {
		path = DefaultStatePath()
	}
	raw, err := os.ReadFile(path)
	if err != nil {
		return fallbackSnapshot(nowMs)
	}
	var st PersistedState
	if err := json.Unmarshal(raw, &st); err != nil || len(st.Pools) == 0 {
		return fallbackSnapshot(nowMs)
	}
	return AnalyzePersistedState(st, nowMs)
}

func fallbackSnapshot(nowMs int64) QuotaSnapshot {
	reset := nowMs + int64(3*time.Hour/time.Millisecond) + int64(24*time.Minute/time.Millisecond)
	return QuotaSnapshot{
		OverallRatio: 0.76,
		OverallPct:   76,
		MoodLabel:    "Chill Catnip Mode • Ready to Create!",
		PlanBadge:    "CATNIP QUOTA JAR",
		SyncLabel:    "Standalone Screen Saver Mode",
		NextPoolName: "Gemini + Antigravity",
		NextWindow:   "5h Window",
		NextPoolPct:  76,
		NextResetAt:  reset,
		AllFull:      false,
		TrackedPools: []PoolSummary{
			{PoolID: "gemini_app", ShortName: "Gemini", WindowLabel: "24h", Pct: 76, ResetAtMs: reset},
			{PoolID: "agy_gemini", ShortName: "Antigravity", WindowLabel: "5h", Pct: 72, ResetAtMs: reset},
			{PoolID: "flow_credits", ShortName: "Flow Veo", WindowLabel: "Monthly", Pct: 82, ResetAtMs: nowMs + int64(7*24*time.Hour/time.Millisecond)},
		},
	}
}

func poolRatio(p QuotaPool) float64 {
	if p.Locked || p.LimitUnits <= 0 {
		return 0
	}
	prim := (p.LimitUnits - p.UsedUnits) / p.LimitUnits
	if prim < 0 {
		prim = 0
	} else if prim > 1 {
		prim = 1
	}
	if p.SecondaryLimitUnits > 0 {
		sec := (p.SecondaryLimitUnits - p.SecondaryUsedUnits) / p.SecondaryLimitUnits
		if sec < 0 {
			sec = 0
		} else if sec > 1 {
			sec = 1
		}
		if sec < prim {
			return sec
		}
	}
	return prim
}

func shortPoolName(p QuotaPool) string {
	switch p.PoolID {
	case "gemini_app":
		return "Gemini App"
	case "agy_gemini":
		return "AGY Google"
	case "agy_claude":
		return "AGY Claude"
	case "flow_credits":
		return "Flow & Whisk"
	case "notebooklm":
		return "NotebookLM"
	case "ai_studio":
		return "AI Studio API"
	case "android_studio":
		return "Android Studio"
	}
	name := p.TitleTh
	if idx := strings.Index(name, "("); idx > 0 {
		name = name[:idx]
	}
	name = strings.TrimSpace(strings.TrimPrefix(name, "Pool รวม"))
	if name == "" {
		return p.PoolID
	}
	return name
}

func AnalyzePersistedState(st PersistedState, nowMs int64) QuotaSnapshot {
	enabledSet := map[string]bool{}
	for _, id := range st.EnabledPoolIDs {
		if id != "" {
			enabledSet[id] = true
		}
	}

	var active []QuotaPool
	for _, p := range st.Pools {
		if len(enabledSet) > 0 && !enabledSet[p.PoolID] {
			continue
		}
		if p.Locked {
			continue
		}
		// Advance expired reset windows automatically just like JS engine
		if p.ResetAt > 0 && p.ResetAt <= nowMs {
			dur := p.PrimaryDurationMs
			if dur <= 0 {
				dur = int64(5 * time.Hour / time.Millisecond)
			}
			p.UsedUnits = 0
			for p.ResetAt <= nowMs {
				p.ResetAt += dur
			}
		}
		if p.SecondaryLimitUnits > 0 && p.SecondaryResetAt > 0 && p.SecondaryResetAt <= nowMs {
			dur := p.SecondaryDurationMs
			if dur <= 0 {
				dur = int64(7 * 24 * time.Hour / time.Millisecond)
			}
			p.SecondaryUsedUnits = 0
			for p.SecondaryResetAt <= nowMs {
				p.SecondaryResetAt += dur
			}
		}
		active = append(active, p)
	}

	if len(active) == 0 {
		return fallbackSnapshot(nowMs)
	}

	var sum float64
	tracked := make([]PoolSummary, 0, len(active))
	for _, p := range active {
		r := poolRatio(p)
		sum += r
		pct := int(math.Round(r * 100))
		resetAt := p.ResetAt
		if resetAt <= 0 {
			resetAt = nowMs + int64(5*time.Hour/time.Millisecond)
		}
		win := p.WindowLabel
		if win == "" {
			win = "Primary"
		}
		tracked = append(tracked, PoolSummary{
			PoolID:      p.PoolID,
			ShortName:   shortPoolName(p),
			WindowLabel: win,
			Pct:         pct,
			ResetAtMs:   resetAt,
		})
	}

	overall := sum / float64(len(active))
	overallPct := int(math.Round(overall * 100))

	// Find earliest refilling pool that isn't already 100%
	var needRefill []PoolSummary
	for _, t := range tracked {
		if t.Pct < 100 && t.ResetAtMs > nowMs {
			needRefill = append(needRefill, t)
		}
	}

	snap := QuotaSnapshot{
		OverallRatio: overall,
		OverallPct:   overallPct,
		MoodLabel:    moodForRatio(overall),
		PlanBadge:    planBadge(st.PlanID),
		SyncLabel:    st.SyncSource,
		TrackedPools: tracked,
	}
	if snap.SyncLabel == "" {
		snap.SyncLabel = "Catnip Quota Jar Live"
	}

	if len(needRefill) > 0 {
		sort.Slice(needRefill, func(i, j int) bool {
			return needRefill[i].ResetAtMs < needRefill[j].ResetAtMs
		})
		next := needRefill[0]
		snap.NextPoolName = next.ShortName
		snap.NextWindow = next.WindowLabel
		snap.NextPoolPct = next.Pct
		snap.NextResetAt = next.ResetAtMs
		snap.AllFull = false
	} else {
		snap.AllFull = true
		if len(tracked) > 0 {
			snap.NextPoolName = tracked[0].ShortName
			snap.NextWindow = tracked[0].WindowLabel
			snap.NextPoolPct = 100
			snap.NextResetAt = tracked[0].ResetAtMs
		}
	}

	return snap
}

func moodForRatio(r float64) string {
	switch {
	case r >= 0.85:
		return "Catnip Overflow!! 100% High Energy"
	case r >= 0.55:
		return "Chill Catnip Mode • Keep Creating~"
	case r >= 0.25:
		return "Low Catnip Alert • Save Big Prompts!"
	case r >= 0.10:
		return "Withdrawal Mode!! Almost Out of Catnip"
	default:
		return "K.O.!! Out of Catnip — Waiting for Refill..."
	}
}

func planBadge(planID string) string {
	switch strings.ToUpper(planID) {
	case "AI_ULTRA":
		return "GOOGLE AI ULTRA"
	case "AI_PRO":
		return "GOOGLE AI PRO"
	case "FREE":
		return "GOOGLE FREE TIER"
	default:
		return "CATNIP QUOTA JAR"
	}
}

func FormatCountdownHMS(diffMs int64) string {
	if diffMs <= 0 {
		return "00:00:00"
	}
	totalSec := diffMs / 1000
	days := totalSec / 86400
	hrs := (totalSec % 86400) / 3600
	mins := (totalSec % 3600) / 60
	secs := totalSec % 60
	if days > 0 {
		return fmt.Sprintf("%dd %02d:%02d:%02d", days, hrs, mins, secs)
	}
	return fmt.Sprintf("%02d:%02d:%02d", hrs, mins, secs)
}

func FormatShortCountdown(diffMs int64) string {
	if diffMs <= 0 {
		return "FULL"
	}
	mins := diffMs / 60000
	hrs := mins / 60
	days := hrs / 24
	if days > 0 {
		return fmt.Sprintf("%dd %dh", days, hrs%24)
	}
	if hrs > 0 {
		return fmt.Sprintf("%dh %dm", hrs, mins%60)
	}
	if mins < 1 {
		mins = 1
	}
	return fmt.Sprintf("%dm", mins)
}

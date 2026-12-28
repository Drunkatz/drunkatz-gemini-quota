package main

import "testing"

func TestParseScrArgs(t *testing.T) {
	cases := []struct {
		args []string
		mode ScrMode
		hwnd uintptr
		gdi  bool
	}{
		{nil, ModeFullscreen, 0, false},
		{[]string{"/s"}, ModeFullscreen, 0, false},
		{[]string{"-S", "/native"}, ModeFullscreen, 0, true},
		{[]string{"/p", "123456"}, ModePreview, 123456, false},
		{[]string{"/p:987654"}, ModePreview, 987654, false},
		{[]string{"/c"}, ModeConfig, 0, false},
		{[]string{"/c:555"}, ModeConfig, 555, false},
		{[]string{"/install", "/timeout:300"}, ModeInstall, 0, false},
	}

	for _, tc := range cases {
		got := ParseScrArgs(tc.args)
		if got.Mode != tc.mode || got.ParentHWND != tc.hwnd || got.ForceGDI != tc.gdi {
			t.Errorf("ParseScrArgs(%v) = %+v, want mode=%v hwnd=%v gdi=%v", tc.args, got, tc.mode, tc.hwnd, tc.gdi)
		}
	}
}

func TestAnalyzeEnabledPoolIdsAndCountdown(t *testing.T) {
	now := int64(1_700_000_000_000)
	st := PersistedState{
		PlanID:         "AI_PRO",
		SyncSource:     "Google Live",
		EnabledPoolIDs: []string{"gemini_app", "agy_gemini"},
		Pools: []QuotaPool{
			{PoolID: "gemini_app", TitleTh: "Gemini App", WindowLabel: "24h", LimitUnits: 100, UsedUnits: 40, ResetAt: now + 7_200_000},
			{PoolID: "agy_gemini", TitleTh: "AGY Google", WindowLabel: "5h", LimitUnits: 100, UsedUnits: 20, ResetAt: now + 3_600_000},
			{PoolID: "notebooklm", TitleTh: "NotebookLM", WindowLabel: "24h", LimitUnits: 100, UsedUnits: 100, ResetAt: now + 600_000},
		},
	}

	snap := AnalyzePersistedState(st, now)
	// notebooklm is unchecked -> excluded! Only gemini (60%) + agy (80%) => 70%
	if snap.OverallPct != 70 {
		t.Fatalf("OverallPct = %d, want 70", snap.OverallPct)
	}
	if len(snap.TrackedPools) != 2 {
		t.Fatalf("TrackedPools len = %d, want 2", len(snap.TrackedPools))
	}
	// Earliest refilling enabled pool is agy_gemini (+1h)
	if snap.NextPoolName != "AGY Google" {
		t.Fatalf("NextPoolName = %q, want AGY Google", snap.NextPoolName)
	}
	if got := FormatCountdownHMS(snap.NextResetAt - now); got != "01:00:00" {
		t.Fatalf("FormatCountdownHMS = %q, want 01:00:00", got)
	}
}

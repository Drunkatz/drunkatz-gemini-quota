//go:build !windows

package main

import (
	"fmt"
	"os"
	"time"
)

func main() {
	parsed := ParseScrArgs(os.Args[1:])
	snap := LoadQuotaSnapshot("", time.Now().UnixMilli())
	fmt.Printf("CatnipQuota.scr (non-Windows test stub): mode=%d overall=%d%% next=%s (%s)\n",
		parsed.Mode, snap.OverallPct, snap.NextPoolName, FormatCountdownHMS(snap.NextResetAt-time.Now().UnixMilli()))
}

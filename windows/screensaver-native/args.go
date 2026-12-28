package main

import (
	"strconv"
	"strings"
)

type ScrMode int

const (
	ModeFullscreen ScrMode = iota
	ModePreview
	ModeConfig
	ModeInstall
)

type ParsedArgs struct {
	Mode       ScrMode
	ParentHWND uintptr
	ForceGDI   bool
	TimeoutSec int
}

// ParseScrArgs parses standard Windows Screen Saver command-line flags:
//   /s, -s                     -> Fullscreen Screen Saver
//   /p <HWND>, /p:<HWND>       -> Mini Preview inside Windows Screen Saver Settings
//   /c, /c:<HWND>, -c          -> Configure / Settings
//   /install [/timeout:<sec>]  -> Register as active Windows Screen Saver
//   /native                    -> Force pure Win32 GDI renderer instead of Electron
func ParseScrArgs(args []string) ParsedArgs {
	res := ParsedArgs{
		Mode:       ModeFullscreen,
		TimeoutSec: 180,
	}
	if len(args) == 0 {
		return res
	}

	modeSet := false
	for i := 0; i < len(args); i++ {
		raw := strings.TrimSpace(args[i])
		if raw == "" {
			continue
		}
		lower := strings.ToLower(raw)
		if lower == "/native" || lower == "-native" || lower == "--native" {
			res.ForceGDI = true
			continue
		}
		if strings.HasPrefix(lower, "/timeout:") || strings.HasPrefix(lower, "-timeout:") {
			if v, err := strconv.Atoi(strings.SplitN(lower, ":", 2)[1]); err == nil && v >= 30 {
				res.TimeoutSec = v
			}
			continue
		}
		if lower == "/install" || lower == "-install" || lower == "--install" {
			res.Mode = ModeInstall
			modeSet = true
			continue
		}

		// Standard Windows flags: /s, /p <hwnd>, /p:<hwnd>, /c, /c:<hwnd>
		trimmed := strings.TrimLeft(lower, "/-")
		if trimmed == "" {
			continue
		}
		switch {
		case trimmed == "s":
			if !modeSet {
				res.Mode = ModeFullscreen
				modeSet = true
			}
		case trimmed == "c" || strings.HasPrefix(trimmed, "c:"):
			if !modeSet {
				res.Mode = ModeConfig
				modeSet = true
				if strings.HasPrefix(trimmed, "c:") {
					res.ParentHWND = parseHWND(trimmed[2:])
				}
			}
		case trimmed == "p" || strings.HasPrefix(trimmed, "p:"):
			if !modeSet {
				res.Mode = ModePreview
				modeSet = true
				if strings.HasPrefix(trimmed, "p:") {
					res.ParentHWND = parseHWND(trimmed[2:])
				} else if i+1 < len(args) {
					res.ParentHWND = parseHWND(args[i+1])
					i++
				}
			}
		}
	}
	return res
}

func parseHWND(s string) uintptr {
	s = strings.TrimSpace(s)
	if s == "" {
		return 0
	}
	if strings.HasPrefix(strings.ToLower(s), "0x") {
		if v, err := strconv.ParseUint(s[2:], 16, 64); err == nil {
			return uintptr(v)
		}
		return 0
	}
	if v, err := strconv.ParseUint(s, 10, 64); err == nil {
		return uintptr(v)
	}
	return 0
}

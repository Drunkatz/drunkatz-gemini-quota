//go:build windows

package main

import (
	"fmt"
	"io"
	"math"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strconv"
	"strings"
	"syscall"
	"time"
	"unsafe"
)

var (
	user32   = syscall.NewLazyDLL("user32.dll")
	gdi32    = syscall.NewLazyDLL("gdi32.dll")
	kernel32 = syscall.NewLazyDLL("kernel32.dll")
	advapi32 = syscall.NewLazyDLL("advapi32.dll")

	procGetModuleHandleW        = kernel32.NewProc("GetModuleHandleW")
	procRegisterClassExW        = user32.NewProc("RegisterClassExW")
	procCreateWindowExW         = user32.NewProc("CreateWindowExW")
	procDefWindowProcW          = user32.NewProc("DefWindowProcW")
	procGetMessageW             = user32.NewProc("GetMessageW")
	procTranslateMessage        = user32.NewProc("TranslateMessage")
	procDispatchMessageW        = user32.NewProc("DispatchMessageW")
	procPostQuitMessage         = user32.NewProc("PostQuitMessage")
	procDestroyWindow           = user32.NewProc("DestroyWindow")
	procShowWindow              = user32.NewProc("ShowWindow")
	procUpdateWindow            = user32.NewProc("UpdateWindow")
	procSetTimer                = user32.NewProc("SetTimer")
	procKillTimer               = user32.NewProc("KillTimer")
	procInvalidateRect          = user32.NewProc("InvalidateRect")
	procBeginPaint              = user32.NewProc("BeginPaint")
	procEndPaint                = user32.NewProc("EndPaint")
	procGetClientRect           = user32.NewProc("GetClientRect")
	procGetSystemMetrics        = user32.NewProc("GetSystemMetrics")
	procShowCursor              = user32.NewProc("ShowCursor")
	procGetCursorPos            = user32.NewProc("GetCursorPos")
	procIsWindow                = user32.NewProc("IsWindow")
	procMessageBoxW             = user32.NewProc("MessageBoxW")
	procSystemParametersInfoW   = user32.NewProc("SystemParametersInfoW")
	procFillRect                = user32.NewProc("FillRect")
	procDrawTextW               = user32.NewProc("DrawTextW")
	procSetProcessDPIAware      = user32.NewProc("SetProcessDPIAware")

	procCreateCompatibleDC     = gdi32.NewProc("CreateCompatibleDC")
	procCreateCompatibleBitmap = gdi32.NewProc("CreateCompatibleBitmap")
	procSelectObject           = gdi32.NewProc("SelectObject")
	procDeleteObject           = gdi32.NewProc("DeleteObject")
	procDeleteDC               = gdi32.NewProc("DeleteDC")
	procBitBlt                 = gdi32.NewProc("BitBlt")
	procCreateSolidBrush       = gdi32.NewProc("CreateSolidBrush")
	procCreatePen              = gdi32.NewProc("CreatePen")
	procRoundRect              = gdi32.NewProc("RoundRect")
	procEllipse                = gdi32.NewProc("Ellipse")
	procPolygon                = gdi32.NewProc("Polygon")
	procMoveToEx               = gdi32.NewProc("MoveToEx")
	procLineTo                 = gdi32.NewProc("LineTo")
	procSetBkMode              = gdi32.NewProc("SetBkMode")
	procSetTextColor           = gdi32.NewProc("SetTextColor")
	procCreateFontW            = gdi32.NewProc("CreateFontW")
	procGetStockObject         = gdi32.NewProc("GetStockObject")

	procRegOpenKeyExW     = advapi32.NewProc("RegOpenKeyExW")
	procRegCreateKeyExW   = advapi32.NewProc("RegCreateKeyExW")
	procRegQueryValueExW  = advapi32.NewProc("RegQueryValueExW")
	procRegSetValueExW    = advapi32.NewProc("RegSetValueExW")
	procRegCloseKey       = advapi32.NewProc("RegCloseKey")
)

const (
	wsPopup       = 0x80000000
	wsChild       = 0x40000000
	wsVisible     = 0x10000000
	wsClipSib     = 0x04000000
	wsExTopmost   = 0x00000008
	wsExToolWin   = 0x00000080
	swShow        = 5

	wmDestroy     = 0x0002
	wmPaint       = 0x000F
	wmEraseBkgnd  = 0x0014
	wmTimer       = 0x0113
	wmKeyDown     = 0x0100
	wmSysKeyDown  = 0x0104
	wmMouseMove   = 0x0200
	wmLButtonDown = 0x0201
	wmRButtonDown = 0x0204
	wmMButtonDown = 0x0207

	smCxScreen        = 0
	smCyScreen        = 1
	smXVirtualScreen  = 76
	smYVirtualScreen  = 77
	smCxVirtualScreen = 78
	smCyVirtualScreen = 79

	srccopy         = 0x00CC0020
	transparentMode = 1
	psSolid         = 0
	nullBrush       = 5

	dtCenter     = 0x00000001
	dtVCenter    = 0x00000004
	dtSingleLine = 0x00000020
	dtEndEllip   = 0x00008000

	fwRegular = 400
	fwBold    = 700
	fwHeavy   = 900

	hkeyCurrentUser = 0x80000001
	keyRead         = 0x20019
	keyWrite        = 0x20006
	regSZ           = 1

	spiSetScreenSaveTimeout = 0x000F
	spiSetScreenSaveActive  = 0x0011
	spifUpdateAndSend       = 0x0003
)

type point struct {
	x int32
	y int32
}

type rect struct {
	left   int32
	top    int32
	right  int32
	bottom int32
}

type wndClassExW struct {
	cbSize        uint32
	style         uint32
	lpfnWndProc   uintptr
	cbClsExtra    int32
	cbWndExtra    int32
	hInstance     uintptr
	hIcon         uintptr
	hCursor       uintptr
	hbrBackground uintptr
	lpszMenuName  *uint16
	lpszClassName *uint16
	hIconSm       uintptr
}

type winMsg struct {
	hwnd    uintptr
	message uint32
	wParam  uintptr
	lParam  uintptr
	time    uint32
	pt      point
}

type paintStruct struct {
	hdc        uintptr
	fErase     int32
	rcPaint    rect
	fRestore   int32
	fIncUpdate int32
	reserved   [32]byte
}

type star struct {
	fx, fy float64
	r      int32
	phase  float64
}

type scrRuntime struct {
	isPreview    bool
	parentHWND   uintptr
	startedAt    time.Time
	lastReloadAt time.Time
	startMouse   point
	hasMouseInit bool
	primaryW     int32
	primaryH     int32
	virtX        int32
	virtY        int32
	snap         QuotaSnapshot
	stars        []star
}

var gRuntime *scrRuntime

func rgb(r, g, b uint8) uint32 {
	return uint32(r) | (uint32(g) << 8) | (uint32(b) << 16)
}

func ratioColorRGB(ratio float64) uint32 {
	switch {
	case ratio >= 0.75:
		return rgb(52, 245, 181) // Mint
	case ratio >= 0.45:
		return rgb(34, 211, 238) // Cyan
	case ratio >= 0.20:
		return rgb(251, 191, 36) // Amber
	default:
		return rgb(255, 94, 126) // Coral
	}
}

func utf16Ptr(s string) *uint16 {
	p, _ := syscall.UTF16PtrFromString(s)
	return p
}

func readRegString(subKey, valueName string) string {
	var hKey uintptr
	ret, _, _ := procRegOpenKeyExW.Call(
		uintptr(hkeyCurrentUser),
		uintptr(unsafe.Pointer(utf16Ptr(subKey))),
		0,
		uintptr(keyRead),
		uintptr(unsafe.Pointer(&hKey)),
	)
	if ret != 0 {
		return ""
	}
	defer procRegCloseKey.Call(hKey)

	var typ uint32
	var buf [520]uint16
	bufBytes := uint32(len(buf) * 2)
	ret, _, _ = procRegQueryValueExW.Call(
		hKey,
		uintptr(unsafe.Pointer(utf16Ptr(valueName))),
		0,
		uintptr(unsafe.Pointer(&typ)),
		uintptr(unsafe.Pointer(&buf[0])),
		uintptr(unsafe.Pointer(&bufBytes)),
	)
	if ret != 0 {
		return ""
	}
	return syscall.UTF16ToString(buf[:])
}

func writeRegString(subKey, valueName, value string) error {
	var hKey uintptr
	ret, _, _ := procRegCreateKeyExW.Call(
		uintptr(hkeyCurrentUser),
		uintptr(unsafe.Pointer(utf16Ptr(subKey))),
		0,
		0,
		0,
		uintptr(keyWrite),
		0,
		uintptr(unsafe.Pointer(&hKey)),
		0,
	)
	if ret != 0 {
		return fmt.Errorf("RegCreateKeyExW failed: %d", ret)
	}
	defer procRegCloseKey.Call(hKey)

	u16, err := syscall.UTF16FromString(value)
	if err != nil {
		return err
	}
	ret, _, _ = procRegSetValueExW.Call(
		hKey,
		uintptr(unsafe.Pointer(utf16Ptr(valueName))),
		0,
		uintptr(regSZ),
		uintptr(unsafe.Pointer(&u16[0])),
		uintptr(len(u16)*2),
	)
	if ret != 0 {
		return fmt.Errorf("RegSetValueExW failed: %d", ret)
	}
	return nil
}

func findElectronAppExe() string {
	candidates := []string{}
	if self, err := os.Executable(); err == nil {
		dir := filepath.Dir(self)
		candidates = append(candidates, filepath.Join(dir, "Catnip Quota Jar.exe"))
	}
	if regDir := strings.TrimSpace(readRegString(`Software\CatnipQuotaJar`, "InstallDir")); regDir != "" {
		candidates = append(candidates, filepath.Join(regDir, "Catnip Quota Jar.exe"))
	}
	if localApp := os.Getenv("LOCALAPPDATA"); localApp != "" {
		candidates = append(candidates, filepath.Join(localApp, "Programs", "Catnip Quota Jar", "Catnip Quota Jar.exe"))
	}
	for _, p := range candidates {
		if st, err := os.Stat(p); err == nil && !st.IsDir() {
			return p
		}
	}
	return ""
}

func installAsWindowsScreenSaver(timeoutSec int) error {
	if timeoutSec < 60 {
		timeoutSec = 180
	}
	selfPath, err := os.Executable()
	if err != nil {
		return err
	}
	localApp := os.Getenv("LOCALAPPDATA")
	if localApp == "" {
		home, _ := os.UserHomeDir()
		localApp = filepath.Join(home, "AppData", "Local")
	}
	// Space-free path guarantees compatibility with Windows desk.cpl & winlogon
	targetDir := filepath.Join(localApp, "CatnipQuota")
	if err := os.MkdirAll(targetDir, 0o755); err != nil {
		return err
	}
	targetPath := filepath.Join(targetDir, "CatnipQuota.scr")

	if !strings.EqualFold(filepath.Clean(selfPath), filepath.Clean(targetPath)) {
		src, err := os.Open(selfPath)
		if err != nil {
			return err
		}
		defer src.Close()
		dst, err := os.Create(targetPath)
		if err != nil {
			return err
		}
		_, copyErr := io.Copy(dst, src)
		closeErr := dst.Close()
		if copyErr != nil {
			return copyErr
		}
		if closeErr != nil {
			return closeErr
		}
	}

	if err := writeRegString(`Control Panel\Desktop`, "SCRNSAVE.EXE", targetPath); err != nil {
		return err
	}
	_ = writeRegString(`Control Panel\Desktop`, "ScreenSaveActive", "1")
	_ = writeRegString(`Control Panel\Desktop`, "ScreenSaveTimeOut", strconv.Itoa(timeoutSec))

	procSystemParametersInfoW.Call(uintptr(spiSetScreenSaveActive), 1, 0, uintptr(spifUpdateAndSend))
	procSystemParametersInfoW.Call(uintptr(spiSetScreenSaveTimeout), uintptr(timeoutSec), 0, uintptr(spifUpdateAndSend))
	return nil
}

func showMessageBox(hwnd uintptr, title, body string) {
	procMessageBoxW.Call(
		hwnd,
		uintptr(unsafe.Pointer(utf16Ptr(body))),
		uintptr(unsafe.Pointer(utf16Ptr(title))),
		0x00000040, // MB_ICONINFORMATION
	)
}

func makeStars(n int) []star {
	out := make([]star, n)
	var seed uint64 = 0x517CC1B727220A95
	nextRand := func() float64 {
		seed ^= seed << 13
		seed ^= seed >> 7
		seed ^= seed << 17
		return float64(seed%10000) / 10000.0
	}
	for i := 0; i < n; i++ {
		out[i] = star{
			fx:    nextRand(),
			fy:    nextRand(),
			r:     1 + int32(i%2),
			phase: nextRand() * math.Pi * 2,
		}
	}
	return out
}

func createGdiFont(heightPx int32, weight int32, face string) uintptr {
	h, _, _ := procCreateFontW.Call(
		uintptr(int32(-heightPx)),
		0, 0, 0,
		uintptr(weight),
		0, 0, 0,
		1, // DEFAULT_CHARSET
		0, 0,
		5, // CLEARTYPE_QUALITY
		0,
		uintptr(unsafe.Pointer(utf16Ptr(face))),
	)
	return h
}

func drawCenteredText(hdc uintptr, text string, r rect, font uintptr, color uint32) {
	oldFont, _, _ := procSelectObject.Call(hdc, font)
	procSetBkMode.Call(hdc, uintptr(transparentMode))
	procSetTextColor.Call(hdc, uintptr(color))
	u16, _ := syscall.UTF16FromString(text)
	if len(u16) > 1 {
		procDrawTextW.Call(
			hdc,
			uintptr(unsafe.Pointer(&u16[0])),
			uintptr(len(u16)-1),
			uintptr(unsafe.Pointer(&r)),
			uintptr(dtCenter|dtVCenter|dtSingleLine|dtEndEllip),
		)
	}
	procSelectObject.Call(hdc, oldFont)
}

func drawRoundedBox(hdc uintptr, left, top, right, bottom, radius int32, fillColor, borderColor uint32, borderWidth int32) {
	brush, _, _ := procCreateSolidBrush.Call(uintptr(fillColor))
	pen, _, _ := procCreatePen.Call(uintptr(psSolid), uintptr(borderWidth), uintptr(borderColor))
	oldBrush, _, _ := procSelectObject.Call(hdc, brush)
	oldPen, _, _ := procSelectObject.Call(hdc, pen)
	procRoundRect.Call(hdc, uintptr(left), uintptr(top), uintptr(right), uintptr(bottom), uintptr(radius), uintptr(radius))
	procSelectObject.Call(hdc, oldBrush)
	procSelectObject.Call(hdc, oldPen)
	procDeleteObject.Call(brush)
	procDeleteObject.Call(pen)
}

func drawCatnipJarVector(hdc uintptr, cx, cy, size int32, ratio float64, tSec float64) {
	accent := ratioColorRGB(ratio)
	jarW := int32(float64(size) * 0.68)
	jarH := int32(float64(size) * 0.64)
	jarL := cx - jarW/2
	jarT := cy - jarH/2 + int32(float64(size)*0.12)
	jarR := jarL + jarW
	jarB := jarT + jarH

	// Outer glass jar
	drawRoundedBox(hdc, jarL, jarT, jarR, jarB, size/5, rgb(18, 28, 52), accent, 2)

	// Catnip fill level inside jar
	innerPad := int32(4)
	if ratio > 0.02 {
		fillH := int32(float64(jarH-innerPad*2) * ratio)
		if fillH < 6 {
			fillH = 6
		}
		fillT := jarB - innerPad - fillH
		drawRoundedBox(hdc, jarL+innerPad, fillT, jarR-innerPad, jarB-innerPad, size/7, accent, accent, 1)
	}

	// Cute Cat head peeking over the top of the jar!
	headR := int32(float64(size) * 0.25)
	headY := jarT - headR/4 + int32(math.Sin(tSec*2.5)*2.0)

	// Left & right cat ears
	earBrush, _, _ := procCreateSolidBrush.Call(uintptr(rgb(241, 245, 249)))
	earPen, _, _ := procCreatePen.Call(uintptr(psSolid), 2, uintptr(accent))
	oldB, _, _ := procSelectObject.Call(hdc, earBrush)
	oldP, _, _ := procSelectObject.Call(hdc, earPen)

	leftEar := [3]point{
		{x: cx - headR, y: headY - headR/5},
		{x: cx - headR - headR/4, y: headY - headR - headR/4},
		{x: cx - headR/4, y: headY - headR + headR/6},
	}
	rightEar := [3]point{
		{x: cx + headR, y: headY - headR/5},
		{x: cx + headR + headR/4, y: headY - headR - headR/4},
		{x: cx + headR/4, y: headY - headR + headR/6},
	}
	procPolygon.Call(hdc, uintptr(unsafe.Pointer(&leftEar[0])), 3)
	procPolygon.Call(hdc, uintptr(unsafe.Pointer(&rightEar[0])), 3)

	// Cat head circle
	procEllipse.Call(hdc, uintptr(cx-headR), uintptr(headY-headR), uintptr(cx+headR), uintptr(headY+headR))
	procSelectObject.Call(hdc, oldB)
	procSelectObject.Call(hdc, oldP)
	procDeleteObject.Call(earBrush)
	procDeleteObject.Call(earPen)

	// Eyes (happy/chill dots or X_X when KO)
	eyeOffX := headR / 3
	eyeY := headY - headR/10
	eyePen, _, _ := procCreatePen.Call(uintptr(psSolid), 2, uintptr(rgb(15, 23, 42)))
	eyeBrush, _, _ := procCreateSolidBrush.Call(uintptr(rgb(15, 23, 42)))
	oldP, _, _ = procSelectObject.Call(hdc, eyePen)
	oldB, _, _ = procSelectObject.Call(hdc, eyeBrush)
	if ratio < 0.15 {
		// X_X KO eyes
		d := maxInt32(3, headR/6)
		for _, ex := range []int32{cx - eyeOffX, cx + eyeOffX} {
			procMoveToEx.Call(hdc, uintptr(ex-d), uintptr(eyeY-d), 0)
			procLineTo.Call(hdc, uintptr(ex+d), uintptr(eyeY+d))
			procMoveToEx.Call(hdc, uintptr(ex+d), uintptr(eyeY-d), 0)
			procLineTo.Call(hdc, uintptr(ex-d), uintptr(eyeY+d))
		}
	} else {
		er := maxInt32(2, headR/7)
		procEllipse.Call(hdc, uintptr(cx-eyeOffX-er), uintptr(eyeY-er), uintptr(cx-eyeOffX+er), uintptr(eyeY+er))
		procEllipse.Call(hdc, uintptr(cx+eyeOffX-er), uintptr(eyeY-er), uintptr(cx+eyeOffX+er), uintptr(eyeY+er))
	}
	// Cute little whiskers
	wy := headY + headR/6
	procMoveToEx.Call(hdc, uintptr(cx-headR-4), uintptr(wy-2), 0)
	procLineTo.Call(hdc, uintptr(cx-headR/2), uintptr(wy))
	procMoveToEx.Call(hdc, uintptr(cx+headR+4), uintptr(wy-2), 0)
	procLineTo.Call(hdc, uintptr(cx+headR/2), uintptr(wy))

	procSelectObject.Call(hdc, oldP)
	procSelectObject.Call(hdc, oldB)
	procDeleteObject.Call(eyePen)
	procDeleteObject.Call(eyeBrush)
}

func maxInt32(a, b int32) int32 {
	if a > b {
		return a
	}
	return b
}

func renderFrame(hdc uintptr, w, h int32) {
	rt := gRuntime
	if rt == nil || w <= 0 || h <= 0 {
		return
	}

	now := time.Now()
	nowMs := now.UnixMilli()
	if now.Sub(rt.lastReloadAt) >= 5*time.Second {
		rt.snap = LoadQuotaSnapshot("", nowMs)
		rt.lastReloadAt = now
	}
	tSec := now.Sub(rt.startedAt).Seconds()
	accent := ratioColorRGB(rt.snap.OverallRatio)

	// Double buffer
	memDC, _, _ := procCreateCompatibleDC.Call(hdc)
	memBmp, _, _ := procCreateCompatibleBitmap.Call(hdc, uintptr(w), uintptr(h))
	oldBmp, _, _ := procSelectObject.Call(memDC, memBmp)
	defer func() {
		procSelectObject.Call(memDC, oldBmp)
		procDeleteObject.Call(memBmp)
		procDeleteDC.Call(memDC)
	}()

	// Background deep space fill
	bgBrush, _, _ := procCreateSolidBrush.Call(uintptr(rgb(7, 11, 22)))
	fullRect := rect{0, 0, w, h}
	procFillRect.Call(memDC, uintptr(unsafe.Pointer(&fullRect)), bgBrush)
	procDeleteObject.Call(bgBrush)

	// Twinkling stars
	for _, st := range rt.stars {
		sx := int32(st.fx * float64(w))
		sy := int32(st.fy * float64(h))
		bright := uint8(90 + 130*(0.5+0.5*math.Sin(tSec*1.4+st.phase)))
		sb, _, _ := procCreateSolidBrush.Call(uintptr(rgb(bright/2, bright, bright)))
		sr := rect{sx, sy, sx + st.r, sy + st.r}
		procFillRect.Call(memDC, uintptr(unsafe.Pointer(&sr)), sb)
		procDeleteObject.Call(sb)
	}

	countdownText := "100% FULL"
	if !rt.snap.AllFull && rt.snap.NextResetAt > nowMs {
		countdownText = FormatCountdownHMS(rt.snap.NextResetAt - nowMs)
	}

	if rt.isPreview {
		// Miniature Windows Screen Saver Settings preview pane (~152x112)
		pad := maxInt32(6, w/18)
		drawRoundedBox(memDC, pad, pad, w-pad, h-pad, 14, rgb(13, 21, 40), accent, 2)

		fTitle := createGdiFont(maxInt32(10, h/10), fwBold, "Segoe UI")
		fClock := createGdiFont(maxInt32(16, h/4), fwHeavy, "Consolas")
		fPct := createGdiFont(maxInt32(12, h/8), fwBold, "Segoe UI")
		defer procDeleteObject.Call(fTitle)
		defer procDeleteObject.Call(fClock)
		defer procDeleteObject.Call(fPct)

		drawCenteredText(memDC, "CATNIP QUOTA", rect{pad, pad + 4, w - pad, pad + h/4}, fTitle, rgb(34, 211, 238))
		drawCenteredText(memDC, countdownText, rect{pad, h/4 + 2, w - pad, h*62/100}, fClock, rgb(52, 245, 181))
		drawCenteredText(memDC, fmt.Sprintf("%d%% • %s", rt.snap.OverallPct, rt.snap.NextPoolName),
			rect{pad, h * 62 / 100, w - pad, h - pad - 4}, fPct, rgb(226, 232, 240))
	} else {
		// Fullscreen Burn-In-Safe Drifting Stage on primary display area
		stageW := int32(720)
		stageH := int32(470)
		if stageW > rt.primaryW-48 {
			stageW = rt.primaryW - 48
		}
		if stageH > rt.primaryH-48 {
			stageH = rt.primaryH - 48
		}
		// Offset relative to virtual screen origin so card stays on primary monitor
		primOffX := -rt.virtX
		primOffY := -rt.virtY
		maxDriftX := float64(maxInt32(16, (rt.primaryW-stageW)*34/100))
		maxDriftY := float64(maxInt32(16, (rt.primaryH-stageH)*30/100))
		cx := primOffX + (rt.primaryW-stageW)/2 + int32(math.Sin(tSec/9.5)*maxDriftX)
		cy := primOffY + (rt.primaryH-stageH)/2 + int32(math.Cos(tSec/12.5)*maxDriftY)

		drawRoundedBox(memDC, cx, cy, cx+stageW, cy+stageH, 28, rgb(11, 18, 35), accent, 2)

		// Top bar: current clock
		fMeta := createGdiFont(15, fwBold, "Segoe UI")
		fEyebrow := createGdiFont(16, fwBold, "Segoe UI")
		fGiant := createGdiFont(76, fwHeavy, "Consolas")
		fSub := createGdiFont(17, fwBold, "Segoe UI")
		fPct := createGdiFont(58, fwHeavy, "Segoe UI")
		fChip := createGdiFont(14, fwBold, "Segoe UI")
		fHint := createGdiFont(14, fwRegular, "Segoe UI")
		defer procDeleteObject.Call(fMeta)
		defer procDeleteObject.Call(fEyebrow)
		defer procDeleteObject.Call(fGiant)
		defer procDeleteObject.Call(fSub)
		defer procDeleteObject.Call(fPct)
		defer procDeleteObject.Call(fChip)
		defer procDeleteObject.Call(fHint)

		topMeta := fmt.Sprintf("Catnip Quota Jar Screen Saver  •  %s  •  %s", now.Format("15:04:05"), rt.snap.PlanBadge)
		drawCenteredText(memDC, topMeta, rect{cx + 20, cy + 14, cx + stageW - 20, cy + 38}, fMeta, rgb(148, 163, 184))

		// Giant Countdown Box
		cdL, cdT, cdR, cdB := cx+24, cy+46, cx+stageW-24, cy+228
		drawRoundedBox(memDC, cdL, cdT, cdR, cdB, 22, rgb(17, 29, 56), rgb(34, 211, 238), 2)

		eyebrow := fmt.Sprintf("COUNTDOWN TO 100%% REFILL  •  %s (%s)", rt.snap.NextPoolName, rt.snap.NextWindow)
		if rt.snap.AllFull {
			eyebrow = "ALL SELECTED POOLS ARE 100% FULL!"
		}
		drawCenteredText(memDC, eyebrow, rect{cdL + 12, cdT + 10, cdR - 12, cdT + 34}, fEyebrow, rgb(34, 211, 238))
		drawCenteredText(memDC, countdownText, rect{cdL + 12, cdT + 36, cdR - 12, cdT + 122}, fGiant, rgb(52, 245, 181))

		subLine := fmt.Sprintf("%s currently at %d%%  •  Tracking %d active pool(s)", rt.snap.NextPoolName, rt.snap.NextPoolPct, len(rt.snap.TrackedPools))
		if rt.snap.AllFull {
			subLine = "Catnip Jar is completely full — ready to create!"
		}
		drawCenteredText(memDC, subLine, rect{cdL + 12, cdT + 122, cdR - 12, cdT + 150}, fSub, rgb(226, 232, 240))

		// Pool countdown chips inside countdown card
		maxChips := 3
		if len(rt.snap.TrackedPools) < maxChips {
			maxChips = len(rt.snap.TrackedPools)
		}
		if maxChips > 0 {
			chipGap := int32(10)
			totalW := (cdR - cdL - 32)
			chipW := (totalW - chipGap*int32(maxChips-1)) / int32(maxChips)
			for i := 0; i < maxChips; i++ {
				p := rt.snap.TrackedPools[i]
				px := cdL + 16 + int32(i)*(chipW+chipGap)
				py := cdT + 152
				drawRoundedBox(memDC, px, py, px+chipW, py+24, 12, rgb(10, 16, 30), rgb(71, 85, 105), 1)
				rem := "FULL"
				if p.Pct < 100 && p.ResetAtMs > nowMs {
					rem = FormatShortCountdown(p.ResetAtMs - nowMs)
				}
				label := fmt.Sprintf("%s: %d%% (%s)", p.ShortName, p.Pct, rem)
				drawCenteredText(memDC, label, rect{px + 4, py, px + chipW - 4, py + 24}, fChip, rgb(203, 213, 225))
			}
		}

		// Hero Catnip Jar + Overall %
		drawCatnipJarVector(memDC, cx+145, cy+342, 136, rt.snap.OverallRatio, tSec)
		drawCenteredText(memDC, fmt.Sprintf("%d%%", rt.snap.OverallPct), rect{cx + 240, cy + 258, cx + stageW - 30, cy + 332}, fPct, accent)
		drawCenteredText(memDC, rt.snap.MoodLabel, rect{cx + 240, cy + 336, cx + stageW - 30, cy + 368}, fSub, rgb(241, 245, 249))
		drawCenteredText(memDC, rt.snap.SyncLabel, rect{cx + 240, cy + 372, cx + stageW - 30, cy + 398}, fMeta, rgb(148, 163, 184))

		// Bottom hint
		hintRect := rect{primOffX, primOffY + rt.primaryH - 42, primOffX + rt.primaryW, primOffY + rt.primaryH - 12}
		drawCenteredText(memDC, "Catnip Quota Jar Windows Screen Saver • Move mouse or press any key to wake", hintRect, fHint, rgb(148, 163, 184))
	}

	procBitBlt.Call(hdc, 0, 0, uintptr(w), uintptr(h), memDC, 0, 0, uintptr(srccopy))
}

func wndProc(hwnd uintptr, msg uint32, wParam, lParam uintptr) uintptr {
	rt := gRuntime
	switch msg {
	case wmEraseBkgnd:
		return 1
	case wmTimer:
		if rt != nil && rt.isPreview && rt.parentHWND != 0 {
			alive, _, _ := procIsWindow.Call(rt.parentHWND)
			if alive == 0 {
				procDestroyWindow.Call(hwnd)
				return 0
			}
		}
		procInvalidateRect.Call(hwnd, 0, 0)
		return 0
	case wmPaint:
		var ps paintStruct
		hdc, _, _ := procBeginPaint.Call(hwnd, uintptr(unsafe.Pointer(&ps)))
		var rc rect
		procGetClientRect.Call(hwnd, uintptr(unsafe.Pointer(&rc)))
		renderFrame(hdc, rc.right-rc.left, rc.bottom-rc.top)
		procEndPaint.Call(hwnd, uintptr(unsafe.Pointer(&ps)))
		return 0
	case wmKeyDown, wmSysKeyDown, wmLButtonDown, wmRButtonDown, wmMButtonDown:
		if rt != nil && !rt.isPreview && time.Since(rt.startedAt) > 700*time.Millisecond {
			procDestroyWindow.Call(hwnd)
			return 0
		}
	case wmMouseMove:
		if rt != nil && !rt.isPreview && time.Since(rt.startedAt) > 700*time.Millisecond {
			var pt point
			procGetCursorPos.Call(uintptr(unsafe.Pointer(&pt)))
			if !rt.hasMouseInit {
				rt.startMouse = pt
				rt.hasMouseInit = true
			} else {
				dx := float64(pt.x - rt.startMouse.x)
				dy := float64(pt.y - rt.startMouse.y)
				if math.Hypot(dx, dy) > 14 {
					procDestroyWindow.Call(hwnd)
					return 0
				}
			}
		}
	case wmDestroy:
		procKillTimer.Call(hwnd, 1)
		if rt != nil && !rt.isPreview {
			procShowCursor.Call(1)
		}
		procPostQuitMessage.Call(0)
		return 0
	}
	ret, _, _ := procDefWindowProcW.Call(hwnd, uintptr(msg), wParam, lParam)
	return ret
}

func runNativeGdiWindow(isPreview bool, parentHWND uintptr) {
	runtime.LockOSThread()
	procSetProcessDPIAware.Call()

	hInst, _, _ := procGetModuleHandleW.Call(0)
	className := utf16Ptr("CatnipQuotaScreenSaverWnd")

	wc := wndClassExW{
		cbSize:        uint32(unsafe.Sizeof(wndClassExW{})),
		lpfnWndProc:   syscall.NewCallback(wndProc),
		hInstance:     hInst,
		lpszClassName: className,
	}
	procRegisterClassExW.Call(uintptr(unsafe.Pointer(&wc)))

	primW, _, _ := procGetSystemMetrics.Call(smCxScreen)
	primH, _, _ := procGetSystemMetrics.Call(smCyScreen)
	vx, _, _ := procGetSystemMetrics.Call(smXVirtualScreen)
	vy, _, _ := procGetSystemMetrics.Call(smYVirtualScreen)
	vw, _, _ := procGetSystemMetrics.Call(smCxVirtualScreen)
	vh, _, _ := procGetSystemMetrics.Call(smCyVirtualScreen)
	if vw == 0 || vh == 0 {
		vx, vy, vw, vh = 0, 0, primW, primH
	}

	nowMs := time.Now().UnixMilli()
	gRuntime = &scrRuntime{
		isPreview:    isPreview,
		parentHWND:   parentHWND,
		startedAt:    time.Now(),
		lastReloadAt: time.Now(),
		primaryW:     int32(primW),
		primaryH:     int32(primH),
		virtX:        int32(int64(int32(vx))),
		virtY:        int32(int64(int32(vy))),
		snap:         LoadQuotaSnapshot("", nowMs),
		stars:        makeStars(70),
	}

	var exStyle, style uintptr
	var x, y, w, h uintptr
	var parent uintptr
	var timerMs uintptr

	if isPreview && parentHWND != 0 {
		var pr rect
		procGetClientRect.Call(parentHWND, uintptr(unsafe.Pointer(&pr)))
		exStyle = 0
		style = wsChild | wsVisible | wsClipSib
		x, y = 0, 0
		w = uintptr(maxInt32(100, pr.right-pr.left))
		h = uintptr(maxInt32(80, pr.bottom-pr.top))
		parent = parentHWND
		timerMs = 250
	} else {
		exStyle = wsExTopmost | wsExToolWin
		style = wsPopup | wsVisible
		x, y, w, h = vx, vy, vw, vh
		parent = 0
		timerMs = 50
		procShowCursor.Call(0)
	}

	hwnd, _, _ := procCreateWindowExW.Call(
		exStyle,
		uintptr(unsafe.Pointer(className)),
		uintptr(unsafe.Pointer(utf16Ptr("Catnip Quota Jar Screen Saver"))),
		style,
		x, y, w, h,
		parent,
		0,
		hInst,
		0,
	)
	if hwnd == 0 {
		if !isPreview {
			procShowCursor.Call(1)
		}
		return
	}

	procShowWindow.Call(hwnd, swShow)
	procUpdateWindow.Call(hwnd)
	procSetTimer.Call(hwnd, 1, timerMs, 0)

	var m winMsg
	for {
		ret, _, _ := procGetMessageW.Call(uintptr(unsafe.Pointer(&m)), 0, 0, 0)
		if int32(ret) <= 0 {
			break
		}
		procTranslateMessage.Call(uintptr(unsafe.Pointer(&m)))
		procDispatchMessageW.Call(uintptr(unsafe.Pointer(&m)))
	}
}

func main() {
	parsed := ParseScrArgs(os.Args[1:])

	switch parsed.Mode {
	case ModeInstall:
		if err := installAsWindowsScreenSaver(parsed.TimeoutSec); err != nil {
			showMessageBox(0, "Catnip Quota Screen Saver", "ไม่สามารถลงทะเบียน Windows Screen Saver ได้:\n"+err.Error())
			os.Exit(1)
		}
		return

	case ModePreview:
		if parsed.ParentHWND != 0 {
			runNativeGdiWindow(true, parsed.ParentHWND)
		}
		return

	case ModeConfig:
		if appExe := findElectronAppExe(); appExe != "" {
			cmd := exec.Command(appExe, "--open-screensaver-settings")
			if err := cmd.Start(); err == nil {
				return
			}
		}
		snap := LoadQuotaSnapshot("", time.Now().UnixMilli())
		msg := fmt.Sprintf(
			"Catnip Quota Jar — Windows Screen Saver (.scr)\n\n"+
				"• โควต้ารวมปัจจุบัน: %d%% (%s)\n"+
				"• Pool ถัดไปที่รีเซ็ตเต็ม: %s (%s)\n"+
				"• ไฟล์ข้อมูลโควต้า: %s\n\n"+
				"ติดตั้งแอป Catnip Quota Jar เพื่อเลือกติ๊ก Pool ที่ใช้งานจริงและซิงค์โควต้า Google AI แบบเรียลไทม์ได้เลยครับ!",
			snap.OverallPct, snap.PlanBadge, snap.NextPoolName,
			FormatCountdownHMS(snap.NextResetAt-time.Now().UnixMilli()),
			DefaultStatePath(),
		)
		showMessageBox(parsed.ParentHWND, "Catnip Quota Jar Screen Saver Settings", msg)
		return

	case ModeFullscreen:
		if !parsed.ForceGDI {
			if appExe := findElectronAppExe(); appExe != "" {
				cmd := exec.Command(appExe, "--native-screensaver")
				if err := cmd.Run(); err == nil {
					return
				}
			}
		}
		runNativeGdiWindow(false, 0)
	}
}

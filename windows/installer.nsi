!include "MUI2.nsh"

Name "Catnip Quota Jar 2.1.0"
OutFile "dist/Catnip-Quota-Jar-Setup-2.1.0.exe"
Unicode True
InstallDir "$LOCALAPPDATA\Programs\Catnip Quota Jar"
InstallDirRegKey HKCU "Software\CatnipQuotaJar" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma

!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\Catnip Quota Jar.exe"
!define MUI_FINISHPAGE_RUN_TEXT "เปิด Catnip Quota Jar ทันทีหลังติดตั้งเสร็จ"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_COMPONENTS
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!insertmacro MUI_LANGUAGE "English"

Section "Catnip Quota Jar App (Required)" SecCore
  SectionIn RO
  SetOutPath "$INSTDIR"
  File /r "dist/win-unpacked/*.*"
  File "dist/CatnipQuota.scr"

  SetOutPath "$INSTDIR\chrome-extension"
  File /r "chrome-extension/*.*"
  SetOutPath "$INSTDIR\companion"
  File /r "companion/*.*"
  SetOutPath "$INSTDIR"

  WriteUninstaller "$INSTDIR\Uninstall Catnip Quota Jar.exe"

  ; Start Menu & Desktop Shortcuts
  CreateDirectory "$SMPROGRAMS\Catnip Quota Jar"
  CreateShortcut "$SMPROGRAMS\Catnip Quota Jar\Catnip Quota Jar.lnk" "$INSTDIR\Catnip Quota Jar.exe"
  CreateShortcut "$SMPROGRAMS\Catnip Quota Jar\Catnip Screen Saver Preview.lnk" "$INSTDIR\CatnipQuota.scr" "/s"
  CreateShortcut "$SMPROGRAMS\Catnip Quota Jar\Windows Screen Saver Settings.lnk" "control.exe" "desk.cpl,,@screensaver"
  CreateShortcut "$SMPROGRAMS\Catnip Quota Jar\Uninstall Catnip Quota Jar.lnk" "$INSTDIR\Uninstall Catnip Quota Jar.exe"
  CreateShortcut "$DESKTOP\Catnip Quota Jar.lnk" "$INSTDIR\Catnip Quota Jar.exe"

  ; Add/Remove Programs Registration
  WriteRegStr HKCU "Software\CatnipQuotaJar" "InstallDir" "$INSTDIR"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\CatnipQuotaJar" "DisplayName" "Catnip Quota Jar (Maewmao)"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\CatnipQuotaJar" "DisplayVersion" "2.1.0"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\CatnipQuotaJar" "Publisher" "Maewmao Lao Ruang"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\CatnipQuotaJar" "UninstallString" '"$INSTDIR\Uninstall Catnip Quota Jar.exe"'
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\CatnipQuotaJar" "NoModify" 1
  WriteRegDWORD HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\CatnipQuotaJar" "NoRepair" 1
SectionEnd

Section "Install & Activate Windows Screen Saver (CatnipQuota.scr)" SecScreenSaver
  SetOutPath "$LOCALAPPDATA\CatnipQuota"
  File "dist/CatnipQuota.scr"
  ExecWait '"$LOCALAPPDATA\CatnipQuota\CatnipQuota.scr" /install /timeout:180'
SectionEnd

!insertmacro MUI_FUNCTION_DESCRIPTION_BEGIN
  !insertmacro MUI_DESCRIPTION_TEXT ${SecCore} "Catnip Quota Jar desktop app, floating cat widget, System Tray, and CatnipQuota.scr binary."
  !insertmacro MUI_DESCRIPTION_TEXT ${SecScreenSaver} "Register CatnipQuota.scr as your active Windows Screen Saver (3 min idle, works with Windows Screen Saver Settings & Logon Screen)."
!insertmacro MUI_FUNCTION_DESCRIPTION_END

Section "Uninstall"
  Delete "$DESKTOP\Catnip Quota Jar.lnk"
  Delete "$SMPROGRAMS\Catnip Quota Jar\Catnip Quota Jar.lnk"
  Delete "$SMPROGRAMS\Catnip Quota Jar\Catnip Screen Saver Preview.lnk"
  Delete "$SMPROGRAMS\Catnip Quota Jar\Windows Screen Saver Settings.lnk"
  Delete "$SMPROGRAMS\Catnip Quota Jar\Uninstall Catnip Quota Jar.lnk"
  RMDir "$SMPROGRAMS\Catnip Quota Jar"
  Delete "$LOCALAPPDATA\CatnipQuota\CatnipQuota.scr"
  RMDir "$LOCALAPPDATA\CatnipQuota"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\CatnipQuotaJar"
  DeleteRegKey HKCU "Software\CatnipQuotaJar"
  DeleteRegValue HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "Catnip Quota Jar"
  RMDir /r "$INSTDIR"
SectionEnd

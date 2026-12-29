# Catnip Quota Jar (Windows v2.2.3 / Android v2.2.2) 🐱🌿🚀
**2-Step `✨ Gemini Usage` Open → Sync • Gemini Usage Thai/EN DOM Parser • NotebookLM `EylDcb` RPC (Hardened `location.origin`) • GitHub OTA**

> **⚠️ ข้อควรรู้ก่อนใช้:** ต้องติดตั้ง **`Antigravity CLI` (`agy`)** ในคอมด้วยนะครับ (`irm https://antigravity.google/cli/install.ps1 | iex`) — ถ้ามีแค่ IDE อย่างเดียวจะไม่ดึงและไม่เตือนโควต้า AGY อัตโนมัติ! **แนะนำที่สุดคือลงทั้ง PC Client + Android Client ให้ Sync กันภายใต้ Wi-Fi เดียวกัน**

<p align="center">
  <img src="docs/assets/catnip_poster_v200_th.jpg" alt="Catnip Quota Jar v2.0.0+ Thai Poster" width="460" />
</p>

## ดาวน์โหลดทันที (Windows v2.2.3 / Android v2.2.2! 🛡️⚡)
- 💻 **Windows Desktop Installer (`v2.2.3 .exe`, 81 MB — ใครลง `v1.9.x–v2.2.2` แล้วกดอัปเดต Fast OTA 531 KB ได้เลย!)**: [ดาวน์โหลดจาก Google Drive](https://drive.google.com/file/d/1XOjynTfyZUVpAQt99s0RynaXnrtTw6B1/view) • [GitHub Release](https://github.com/Drunkatz/drunkatz-gemini-quota/releases/tag/v2.2.3)
- 📱 **Android APK (`v2.2.2`, 12 MB — ใครลง `v1.9.x–v2.2.0` แล้วกดอัปเดตผ่าน GitHub OTA ได้เลย!)**: [ดาวน์โหลดตรงจาก GitHub](https://github.com/Drunkatz/drunkatz-gemini-quota/raw/main/releases/Catnip-Quota-Jar-v2.2.2.apk) • [สำรอง Google Drive](https://drive.google.com/file/d/11WAr1yE8NvxySMfLr7tWj7WVuTQEu1Bf/view)
- 🪟 **Windows Screen Saver แท้แบบไฟล์เดี่ยว (`CatnipQuota.scr`, 2.3 MB — คลิกขวา Install ได้เลย!)**: [ดาวน์โหลดตรงจาก GitHub](https://github.com/Drunkatz/drunkatz-gemini-quota/raw/main/releases/CatnipQuota.scr) • [สำรอง Google Drive](https://drive.google.com/file/d/1eAiRAgjsSCU1Mjpmf1As0yGkJPXE_d7Z/view)
- 📂 **โฟลเดอร์รวมไฟล์ทั้งหมดบน Google Drive**: [เปิดโฟลเดอร์ Google Drive](https://drive.google.com/drive/folders/1TOjA4AQX_z7jzSpfBoV4o_lt6NGsFZnm)
- 📖 **คู่มือการใช้งานภาษาไทยฉบับสมบูรณ์**: [อ่านบน GitHub (Markdown)](docs/Catnip_Quota_Manual_TH_v1.5.0.md) • [ไฟล์ PDF พร้อมภาพประกอบ](docs/Catnip_Quota_Manual_TH_v1.5.0.pdf) • [สำรอง Google Drive](https://drive.google.com/file/d/1yvxFZds4OG_OOke6vyl-CQuZmSJ8Z3yW/view)
- 🏷️ **หน้า Release Notes**: [v2.2.3 Latest Release](https://github.com/Drunkatz/drunkatz-gemini-quota/releases/tag/v2.2.3)

---

## มีอะไรใหม่ใน v2.2.3 (Windows — ปุ่ม `✨ Gemini Usage` 2 ขั้นตอน!)
- 🔗 **แก้ปุ่ม `✨ Gemini Usage` หน้าหลัก Windows ให้ผูก `onclick` ครบแล้ว**:
  - **กดครั้งที่ 1 (`✨ Gemini Usage`)**: เปิดหน้า `https://gemini.google.com/usage` ใน Chrome/Edge จริง + เปิดตัวดัก Clipboard อัตโนมัติ แล้วเปลี่ยนปุ่มเป็น **`🔄 ซิงค์ Gemini Usage`**
  - **กดครั้งที่ 2 (`🔄 ซิงค์ Gemini Usage`)**: ดึงโควต้าจาก Clipboard เข้าโถทันทีพร้อม `sourceUrl` hint เพื่อให้อ่านข้อความไทย/อังกฤษได้แม่นยำ 100%

## มีอะไรใหม่ใน v2.2.2 (Gemini Usage ไทย/อังกฤษ + Hardened NotebookLM `EylDcb` RPC — ถอด `v2.2.1` ออกแล้ว)
- 🌟 **อ่านโควต้า Gemini App จาก `https://gemini.google.com/usage` ได้ตรงเป๊ะ (ไม่ต้องมี RPC!)**:
  - รองรับข้อความภาษาไทย & อังกฤษทั้ง 2 รอบเวลา: **`การใช้งานปัจจุบัน ใช้ไปแล้ว 22%`** (แปลงเป็นคงเหลือ **`78%`**) + **`รีเซ็ตเวลา 17:28`** และ **`ขีดจำกัดรายสัปดาห์ ใช้ไปแล้ว 7%`** (คงเหลือ **`93%`**) + **`รีเซ็ตวันที่ 4 ม.ค. เวลา 7:28`**
  - ใช้งานได้ทั้ง **Chrome/Edge Extension (`v2.2.2`)**, **Android WebView** และ **1-Click Chrome Reader**
- 🛡️ **เพิ่มความปลอดภัย NotebookLM `EylDcb` RPC (`notebooklm-rpc.js`)**:
  - จำกัด `window.postMessage(..., location.origin)` (แทน `'*'`) กัน iframe ต่างโดเมนอ่านตัวเลขโควต้า %
  - ค่า `at` (`SNlM0e`), `f.sid` (`FdrFJe`), และ `bl` (`cfb2h`) ถูกใช้ภายในแท็บเบราว์เซอร์เท่านั้น ไม่เคยถูกบันทึกหรือส่งออกเข้าแอป
  - **ถอด `v2.2.1` ออกจาก Repo & GitHub Release แล้ว** (ผู้ใช้ Extension เดิมกด **↻ Reload Extension** ใน `chrome://extensions` หรือ `edge://extensions` ด้วยนะครับ)
- 📓 **ยิง `batchexecute?rpcids=EylDcb` อัตโนมัติทั้ง Chrome/Edge Extension และ Android WebView**:
  - ดึงโควต้า NotebookLM 2 หน้าต่าง (`type 1` = 5-hour rolling, `type 2` = 7-day weekly) พร้อมเวลารีเซ็ตจริง (`resetAtEpochSec`) — มี Fallback DOM / Playwright / Accessibility ตามเดิมหาก Google เปลี่ยนรูปแบบ RPC

## มีอะไรใหม่ใน v2.2.0 (1-Click Unified JSON + ดึง Antigravity Mobile ตรงบนมือถือ!)
- ⚡ **Windows 1-Click Unified JSON Reader (ไม่ต้องเปิดหลายเทอร์มินัล!)**:
  - เปลี่ยนมาใช้ **Google Chrome จริงในเครื่อง** (ไม่ต้องโหลด Playwright Chromium เพิ่ม!) + รองรับแท็บภาษาไทยของ NotebookLM (**“การใช้งานและขีดจำกัดของ AI”**)
  - กดปุ่ม **`🔑 ล็อกอิน Chrome 1 ครั้ง`** แล้วต่อไปกดแค่ **`⚡ อ่าน JSON ทีเดียวจบ (Gemini+NB)`** ในแอป ตัวอ่าน `quota-engine.js` จะซิงค์เข้าโถให้อัตโนมัติทันที!
- 📱 **Android Antigravity Mobile Reader (ไม่ต้อง Root / ไม่ต้องใช้ PC!)**:
  - เพิ่ม **`AntigravityUsageAccessibilityService`** แบบเลือกเปิดเอง (กดปุ่ม **`👁️ เปิดสิทธิ์อ่านหน้าจอ Usage (Accessibility)`** ในแท็บบัญชี/ซิงค์)
  - แค่เปิดหน้า `Settings > Usage` ในแอป **Antigravity Mobile**, **Gemini App**, หรือ **NotebookLM** (`การใช้งานและขีดจำกัดของ AI`) แอปจะดูด `%` และเวลารีเซ็ตเข้าโถ + Float + Widget บนเครื่องทันที (ไม่ส่งข้อมูลออกนอกเครื่อง!)

## มีอะไรใหม่ใน v2.1.0 (แก้ `AGY Google/Claude` + แถม Playwright + `ntfy.sh`!)
- ⚠️ **เพิ่มคำเตือนชัดเจนในแอปและ README**: ต้องติดตั้ง **`Antigravity CLI` (`agy`)** ในคอมด้วย (มีแค่ IDE จะไม่ดึง/ไม่เตือน) และ **แนะนำลง PC Client + Android Client ซิงค์บน Wi-Fi เดียวกัน**
- 🐛 **แก้บั๊ก `AGY Google` ถูก group ที่ 2 (`100%`) เขียนทับ**: แยก `AGY Google` vs `AGY Claude / Partner Models` ออกจากกันอย่างชัดเจนทั้งรอบ 5 ชม. และรายสัปดาห์
- 🎭 **แถมสคริปต์ `companion/google_ai_quota_dashboard.py` (Playwright Web Reader)**: อ่านหน้า `gemini.google.com/usage` และ `notebooklm.google.com` บน PC (persistent profile) แล้วยิงเข้า Catnip Windows Bridge (`127.0.0.1:47821`) ให้อัตโนมัติ (ไม่แนะนำรัน Playwright บน Termux Android)
- 📲 **แจ้งเตือนเข้ามือถือฟรีด้วย `ntfy.sh` ในตัว Windows App**: กรอกชื่อ Topic แล้วกดทดสอบ/ส่งแจ้งเตือนเข้ามือถือ Android/iOS ได้ทันที ไม่ต้องรัน Python!

## มีอะไรใหม่ใน v2.0.0 (ยกเครื่องโควต้าใหม่! เลิกมั่ว เลิกตีกัน! 🎯☁️📡)
- 🏷️ **Strict Source-to-Pool Ownership & ป้ายแยกแหล่งข้อมูลจริงทุก Pool**:
  - ติดป้ายกำกับชัดเจน: **`🟢 LIVE CLI`** (`agy usage --json`), **`🟢 LIVE GCP`** (Cloud Monitoring API v3), **`🧩 EXT SYNC`** (Chrome/Edge Extension), **`📋 UI-ONLY • N/A`** (Consumer/Web ที่ไม่มี Public API)
  - Pool ที่ยังไม่เคยซิงค์จริงจะขึ้น **`N/A`** (ไม่เดา `100%` ปลอมหลอกตา) และไม่นำค่าประมาณการมาเขียนทับค่าจริงข้าม Pool!
- ☁️ **Google Cloud Monitoring REST API v3 (ทั้ง Windows & Android!)**:
  - เพิ่ม Pool ใหม่ **`Vertex AI (GCP Cloud Monitoring)`** (`aiplatform.googleapis.com`) และเชื่อมต่อ **`Gemini API (GCP)`** (`generativelanguage.googleapis.com`)
  - ดึงค่า **Peak / Limit (RPM, TPM)** และ **Token Count จริง** จาก `monitoring.googleapis.com/v3/projects/{project}/timeSeries` (ฝั่ง Windows ดึง token จาก `gcloud` CLI อัตโนมัติได้ถ้าล็อกอินไว้แล้ว!)
- 📡 **PC → Android LAN Sync Bridge (แก้ข้อจำกัด Android รัน `agy` ไม่ได้!)**:
  - แอป Windows เปิดพอร์ต **Read-Only `47822`** (`http://<IP-เครื่อง>:47822/quota.json`, ตั้ง PIN/Token ได้) ให้แอป Android ดึงผล `agy usage --json` และ GCP Monitoring ผ่าน Wi-Fi บ้านเดียวกันได้ทันทีโดยไม่ต้องลง Termux/SSH
- 🧩 **ขยายตัวอ่าน `agy usage --json` ครบทุก Schema** (`modelGroups`, `model_groups`, `quotas`, `pools`, `models`, `aiCredits.available`, `remainingFraction`, `remainingPercent`, `usedPercent`, `used`/`limit`)
- 🔗 **เพิ่มปุ่มลัด UI-Only ทางการ**: `https://gemini.google.com/usage` และ `https://aistudio.google.com/projects`

## มีอะไรใหม่ใน v1.9.1 (แก้ Live Sync โควต้าจริง + `agy usage --json` + กัน False-Positive 100%! 🎯🔄)
- 🔗 **แก้ URL หน้าตรวจโควต้าจริงทุกจุด (ทั้ง Windows, Android และ Chrome/Edge Extension)**:
  - ยกเลิก `one.google.com/ai/credits` (หน้าขาย/เติมเครดิต) → เปลี่ยนเป็น **`https://one.google.com/ai/activity`** (หน้าดูยอด AI Credits & ประวัติจริง)
  - ยกเลิก `antigravity.google/docs/plans` (หน้าเอกสาร) → เปลี่ยนเป็น **`https://antigravity.google/`** (`Settings > Usage`)
  - อัปเดต **Google Flow** เป็น **`https://flow.google.com/`** และ **AI Studio** เป็น **`https://aistudio.google.com/rate-limit`**
- ⚡ **ดึงโควต้า Antigravity สดอัตโนมัติด้วยคำสั่งทางการ `agy usage --json` (Windows)**:
  - กดปุ่ม **`🔄 ซิงค์สด (agy CLI)`** (หรือปล่อยให้ Auto-Sync ทุก ~90 วิ) ระบบจะรัน `agy usage --json` อ่านทั้ง **5h limit**, **Weekly limit** ของทั้ง **Gemini Models** & **Claude Models**, เวลารีเซ็ตจริง และยอด **AI Credits** ตรงจากเครื่องอัตโนมัติ!
- 🛡️ **บล็อก False-Positive จากหน้าซื้อเครดิต/หน้าเอกสาร 100%**:
  - ทั้ง `quota-engine.js`, `QuotaRepository.kt` และ Chrome Extension จะไม่ดึงข้อความโฆษณาอย่าง `"Buy 1,000 AI credits"` มาหลอกขึ้นสถานะ `LIVE` อีกต่อไป

## มีอะไรใหม่ใน v1.9.0 (GitHub OTA Auto-Update ทั้ง Android & Windows! 🚀🔄)
- 🚀 **ระบบเช็กและอัปเดตอัตโนมัติผ่าน GitHub (`releases/ota-manifest.json` + Fallback GitHub API)**:
  - **📱 Android In-App OTA**: เช็กอัปเดตเงียบๆ อัตโนมัติตอนเปิดแอป (หรือกดปุ่ม `🔄 ตรวจอัปเดต` ในแท็บบัญชี/ซิงค์) — เมื่อมีเวอร์ชันใหม่จะขึ้นแบนเนอร์พร้อมแถบโหลด `%`, ตรวจความถูกต้องด้วย **SHA-256** และเปิดหน้าติดตั้ง APK ของระบบผ่าน `FileProvider` ให้กดอัปเดตได้ใน **1 แตะ** (ข้อมูลโควต้าและการตั้งค่าเดิมอยู่ครบ!)
  - **💻 Windows Fast Delta OTA (~476 KB, อัปเดตเสร็จใน 3 วินาที!)**: เช็กอัปเดตอัตโนมัติหลังเปิดแอป 10 วินาที (หรือคลิกขวา System Tray → `🚀 ตรวจอัปเดตอัตโนมัติ`) — โหลดเฉพาะแพ็กเกจ `app.asar` + `CatnipQuota.scr` พร้อมตรวจ **SHA-256**, สลับไฟล์แบบมี Backup กันพัง และรีสตาร์ทแอปให้เองอัตโนมัติ ไม่ต้องโหลดตัวติดตั้ง 81 MB ใหม่ทุกรอบและไม่เด้งถามสิทธิ์ Admin!

## มีอะไรใหม่ใน v1.8.3 (แก้บั๊ก 3 จุดสำคัญทั้ง Windows & Android!)
- 📍 **แก้แมวลอยกลับตำแหน่งเดิมเป๊ะ (ทั้ง Windows + Android)**:
  - จำพิกัด `(x, y)` ของตัวแมวลอยก่อนขยายหน้าต่างและบันทึกลงเครื่องไว้ตลอด — พอย่อโถหรือกดเปิดหน้าหลัก แมวลอยจะกลับมาอยู่ที่เดิมเป๊ะ ไม่เด้งไปมุมซ้ายบนของหน้าต่างอีกต่อไป!
- 🛡️ **แก้บั๊กหน้าต่าง Windows ขยายออกข้างเองเมื่อกดเมาส์ค้างตรงช่องว่าง**:
  - เปลี่ยนมาใช้ `applyLockedWindowBounds` (ล็อก `min/max` + ระบุ `width/height` ชัดเจนทุกครั้งที่ลาก + กัน `will-resize` + กรองการกดค้างไม่ให้ยิง `moveBy`) แก้บั๊ก High-DPI Scaling ของ Electron บน Windows ขาดสนิท
- 🎯 **แก้ตัวอ่านโควต้า Antigravity (`Gemini Models` / `Claude Models`) ให้ตรง 100% (ทั้ง Windows + Android)**:
  - รองรับรูปแบบหน้าจอจริงของ Antigravity (`Gemini Models` → `Weekly limit 20% left / Resets in 9h 40m` + `5h limit 50% left / Resets in 1h 52m`) แยกเวลารีเซ็ตทั้ง 2 รอบได้เป๊ะ และไม่ไปทับ Pool ของ `Gemini App` อีกต่อไป! (ก๊อปข้อความจากหน้าโควต้า Antigravity แล้วกด `📋 ซิงค์ Clipboard` หรือเปิดผ่าน Chrome/Edge Extension ได้ทันที)

## มีอะไรใหม่ใน v1.8.2 (แก้ปัญหา Google บล็อกล็อกอินบน Windows `"This browser or app may not be secure"`! 🌐✅)
- 🛡️ **เปลี่ยนจากหน้าต่างล็อกอินใน Electron เป็น Real-Browser Sync 100%** (ใช้ **Google Chrome / Microsoft Edge จริง** ที่คุณล็อกอิน Google ไว้อยู่แล้ว — ไม่ต้องกรอกรหัสผ่านในแอป และไม่โดน Google บล็อกอีกเลย!)
- 🧩 **แถม Chrome / Edge Companion Extension (`chrome-extension/`) ในตัวติดตั้ง**:
  - ซิงค์โควต้าจริงจากแท็บ Google One AI Credits, Flow, Antigravity, Gemini, NotebookLM, AI Studio เข้าแอปผ่าน Localhost Bridge (`127.0.0.1:47821` เฉพาะในเครื่องเท่านั้น) อัตโนมัติทุก 25 วินาที พร้อมปุ่ม **`🧩 เปิดโฟลเดอร์ Chrome/Edge Extension`** ในแท็บตั้งค่า
- 📋 **Smart Clipboard Auto-Sync (เร็วสุด 5 วิ ไม่ต้องลง Extension ก็ได้!)**:
  - กดปุ่ม **`🌐 ซิงค์จาก Chrome/Edge จริง`** → เปิดหน้า Google Credits/Flow ในเบราว์เซอร์จริง → กด `Ctrl+A` แล้ว `Ctrl+C` แอปจะดูดและอัปเดตตัวเลขโควต้าเข้าโถ + Screen Saver ให้อัตโนมัติทันที (หรือกดปุ่ม **`📋 ซิงค์ Clipboard`** ได้ทุกเมื่อ)

## มีอะไรใหม่ใน v1.8.1 (Windows Screen Saver แท้ `CatnipQuota.scr`! 🪟⏳)
- 🪟 **ไฟล์ Windows Screen Saver แท้ (`CatnipQuota.scr` 64-bit Native Win32 PE)**:
  - รองรับคำสั่งมาตรฐาน Windows Screen Saver ครบทุกโหมด:
    - `/s`: เปิดจอพักเต็มจอครบทุกมอนิเตอร์ (**Multi-Monitor Blackout**) พร้อม **นาฬิกานับถอยหลังขนาดใหญ่ `HH:MM:SS`** ของ Pool ที่ติ๊กเลือกไว้ (เชื่อมต่อหน้าจอ HTML5 แมวเมาดุ๊กดิ๊กเมื่อมีตัวแอป และมี **Native Win32 GDI Fallback** ในตัว ทำงานได้แม้ดาวน์โหลดไฟล์ `.scr` ไปใช้เดี่ยวๆ!)
    - `/p <HWND>`: แสดง **Live Mini Preview** สดในกรอบจอเล็กของหน้า **Windows Screen Saver Settings** (`desk.cpl`)
    - `/c`: กดปุ่ม **Settings...** ใน Windows Screen Saver Settings เพื่อเด้งมาหน้าเลือก Pool & ตั้งค่าในแอปทันที
    - **คลิกขวาที่ `CatnipQuota.scr` → `Install`** เพื่อตั้งเป็น Screen Saver ของ Windows ได้ทันที และติ๊ก **"On resume, display logon screen"** เพื่อใช้งานคู่หน้าจอล็อก Windows ได้จริง!
- ⚙️ **ปุ่มลงทะเบียน 1 คลิกในแอป & NSIS Installer**:
  - ตัวติดตั้ง **`Catnip-Quota-Jar-Setup-1.8.1.exe`** แถมตัวเลือกติดตั้งและลงทะเบียน `CatnipQuota.scr` ให้ทันที (ไม่ต้องใช้สิทธิ์ Admin)
  - เพิ่มปุ่ม **`🪟 ตั้งเป็น Windows Screen Saver จริง (.scr)`** และ **`⚙️ เปิดหน้าตั้งค่า Windows Screen Saver`** ทั้งในแท็บตั้งค่าและเมนูคลิกขวา System Tray

## มีอะไรใหม่ใน v1.8.0 (Lock Screen + Screen Saver Countdown + เลือก Pool ที่ใช้จริง!)
- ✅ **ติ๊กเลือก Pool ที่ใช้จริง (แสดงและคำนวณเฉพาะที่เลือก — ทั้ง Android & Windows!)**:
  - ติ๊กเลือกเฉพาะบริการที่คุณใช้ประจำได้อิสระ พร้อมปุ่มลัด **`🎯 ยอดนิยม (Gemini + AGY + Flow)`** และ **`☑️ เลือกทั้งหมด`**
  - ระบบที่ไม่ได้ติ๊กจะถูกซ่อนออกจากแท็บ และ **ไม่เอามาคำนวณรวม** ใน `%` แมวเมา, คลิป/ภาพ/A4, โควต้าที่ยังไม่ใช้, Widget, หน้าจอล็อก และ Screen Saver!
- 🔒 **Android Lock Screen Widget + Rich Lock-Screen Notification (`VISIBILITY_PUBLIC`)**:
  - เปิด `android:widgetCategory="home_screen|keyguard"` ครบทั้ง 3 ขนาด (`1×1 / 2×2 / 3×3`) ให้มือถือที่รองรับ (Samsung One UI / LockStar, Android 15+) ปัก Widget บนหน้าจอล็อกได้ทันที
  - เพิ่มการ์ดแจ้งเตือนค้างบนหน้าจอล็อก (`VISIBILITY_PUBLIC`) โชว์รูปแมวเมาถือโถ + `%` + คลิป 10 วิ / ภาพ / AGY / เวลารีเซ็ต + ปุ่ม **`🔄 ซิงค์สด`** & **`🎤 คุยไมค์`** ทำงานได้แม้ปิด Float! (เปิด/ปิดได้จากหน้าหลัก)
- 🖥️ **Windows โหมดพักหน้าจอแมวเมา (Fullscreen Idle Screen Saver + นาฬิกานับถอยหลังตัวใหญ่!)**:
  - เมื่อไม่ได้จับเมาส์/คีย์บอร์ดครบเวลาที่ตั้ง (`1 / 3 / 5 / 10 นาที`) หรือกด **`🖥️ เปิดพักหน้าจอเดี๋ยวนี้`** จะเปิดจอพักเต็มจอดริฟต์กันจอเบิร์น พร้อม **นาฬิกานับถอยหลังตัวใหญ่ (`HH:MM:SS` เดินสดทุกวินาที)** บอกชัดว่าอีกกี่ชั่วโมง/นาที โควต้าใน Pool ที่คุณเลือกจะกลับมาเต็ม `100%` อีกครั้ง!
- 🔔 **Windows Lock-Screen Toast Alerts**:
  - เด้งแจ้งเตือนขึ้นหน้าจอล็อก Windows อัตโนมัติเมื่อโควต้าลดต่ำกว่า `20%` (ของขาด เอื้อๆๆๆ) หรือเมื่อรีเซ็ตกลับมาเต็ม `≥ 85%` พร้อมปุ่มทดสอบแจ้งเตือนในแอปและ System Tray

## มีอะไรใหม่ใน v1.7.0 (แก้ปัญหา Quota ไม่ Realtime ทั้ง Android APK & Windows Desktop!)
- 🌐 **เชื่อมต่อบัญชี Google จริงแบบ Live Sync (`Google Session` ในตัว ทั้ง Android & Windows)**:
  - ล็อกอินบัญชี Google ของคุณครั้งเดียวในหน้าต่าง **Live Google Sync** (เก็บคุกกี้ถาวรในเครื่อง) แล้วแอปจะสแกนเครดิตจริง (`720 / 1,000 AI credits`), `%` โควต้า, ข้อความติดลิมิต (`429` / `You've reached your limit`) และเวลารีเซ็ตจริง (`Resets in 3h 24m`) จาก Google One Credits, Flow, Antigravity, Gemini, NotebookLM และ AI Studio มาอัปเดตทั้งแอป Float และ Widget ทันที
  - บน **Windows Desktop** มีระบบ **Silent Background Auto-Sync ทุก ~90 วินาที** + **Local Telemetry Watcher** (สแกน `idea.log` ของ Android Studio, `agy` CLI, แคช `~/.gemini/` และไฟล์ `live-telemetry.json` แบบเรียลไทม์)
- 🔑 **Live Gemini / AI Studio API Probe (ทั้ง Android & Windows)**:
  - เมื่อใส่ Gemini API Key ระบบจะยิงเช็กสถานะสดแบบไม่เสียโทเค็น (`GET /v1beta/models?pageSize=1`) รายงาน latency และตรวจจับ `429 RESOURCE_EXHAUSTED` ทันที
- 🐛 **แก้บั๊ก Android Home Screen Widget เด้งกลับไปเลขเดโม (`Cold-Start Race Bug`)**:
  - เพิ่ม Synchronous Mirror ใน `QuotaRepository` ให้ Widget อ่านค่าโควต้าจริงล่าสุดได้ทันทีตั้งแต่เฟรมแรกแม้ Android เพิ่งรีสตาร์ทโปรเซส พร้อมอัปเดต Widget อัตโนมัติทุกครั้งที่ปลดล็อกหน้าจอ (`ACTION_SCREEN_ON`) และทุกนาทีที่เปลี่ยน
- ⏱️ **15-Second Live Countdown Ticker + ป้ายสถานะสด (`🟢 LIVE • อัปเดต X วิที่แล้ว`)**:
  - ตัวนับเวลารีเซ็ต, Auto-Reset 2 รอบเวลา, System Tray Tooltip (Windows) และ Foreground Notification (Android) ขยับอัปเดตสดตลอดเวลาไม่ค้างอีกต่อไป + รองรับ **Android Share Sheet (`ACTION_SEND`)** แชร์ข้อความโควต้าเข้าแอปเพื่อซิงค์ใน 1 แตะ

## มีอะไรใหม่ใน v1.6.2 (Windows Desktop Parity + System Tray Mode)
- 📌 **อยู่เฉพาะ System Tray ไม่กินพื้นที่ Taskbar (ค่าเริ่มต้นเปิดให้เลย!)**:
  - ตั้งค่า `skipTaskbar: true` เป็นค่าเริ่มต้น ไม่โผล่เกะกะแถบ Taskbar พร้อมสลับเปิด/ปิดได้ทั้งในหน้าแอปและเมนูคลิกขวา System Tray
  - เพิ่มปุ่ม **`📌` (ซ่อนลง System Tray)** บนหัวหน้าต่าง และกด `Alt+F4` จะพับเก็บลง System Tray แทนการปิดแอป (คลิกซ้ายไอคอนแมว 8-bit มุมขวาล่างเพื่อซ่อน/แสดงได้ทันที)
- 🎨 **ธีมพื้นหลังตัวแมวลอย 3 แบบ (`🔲 ใส / ⬜ ขาว / ⬛ ดำ`)** เหมือน Android Widget เป๊ะ สลับได้จากหน้าหลักหรือเมนูคลิกขวา System Tray
- 🎛️ **หน้าต่างปรับโควต้า 2 สไลเดอร์ (`🎛️ ปรับ 2 รอบ`)** ปรับ `%` คงเหลือของรอบสั้น (5 ชม./รายวัน) และเพดานยาว (รายสัปดาห์/รายเดือน) แยกอิสระในแต่ละ Pool ได้ทันทีเหมือน Android
- ⏱️ **Auto-Reset 2 รอบเวลาอิสระ + ปุ่ม `♻️ รีเซ็ตโควต้าจริง 100%`**: เมื่อรอบ 5 ชม./รายวันครบกำหนด ระบบจะรีเซ็ตเฉพาะรอบนั้นให้อัตโนมัติโดยไม่ล้างเพดานรายสัปดาห์/รายเดือน
- 🎤 **กดค้างที่ตัวแมวลอย = คุยไมค์ทันที (`Long-press >= 0.55 วิ`)** + เพิ่มเมนู `🎤 กดคุยผ่านไมค์กับแมวเมาทันที` ใน System Tray + คำตอบ 2 รอบเวลาสำหรับ Flow, NotebookLM, Android Studio API และตารางรีเซ็ต

## มีอะไรใหม่ใน v1.6.1 (Android + Windows)
- 🔄 **แก้บั๊กโหมดจำลองโควต้า (`เต็ม 100% / ใกล้หมด`) + เพิ่มปุ่ม `↩️ แสดงสถานะปัจจุบัน` (Android & Windows)**:
  - เก็บ Backup โควต้าจริงแยกไว้ก่อนจำลอง (ไม่ทับข้อมูลจริง!) พร้อมแถบเตือนและปุ่ม **`↩️ แสดงสถานะปัจจุบัน`** ให้กดกลับมาแสดงโควต้าจริงได้ทันทีทั้งหน้าแรก หน้าตั้งค่า และ System Tray
- 🎤 **แก้บั๊กไมโครโฟนบน Windows Desktop (`v1.6.1`)**:
  - เปิดสิทธิ์ `media / audioCapture / microphone` ใน Electron + แทนที่ `webkitSpeechRecognition` ที่พังใน Electron ด้วยระบบรับเสียง **3 ชั้น**:
    1. **Gemini Audio Mic** (เมื่อใส่ API Key ฟรีในแท็บตั้งค่า): กด `🎤` อัดเสียงพูดภาษาไทยตรงจากตัวแมวลอยได้ทันที
    2. **Native Windows Speech (`System.Speech`)**: รับเสียงออฟไลน์จากไมค์ Windows โดยตรง
    3. **Windows 10/11 Built-in Thai Voice Typing (`Win + H`)**: เปิดแถบพิมพ์เสียงภาษาไทยของ Windows ลงในช่องแชตให้อัตโนมัติ (ใช้ได้ทุกเครื่องโดยไม่ต้องใส่ API Key!)
- 📊 **แสดงโควต้า 2 ชั้นควบคู่กันต่อ 1 Pool (`Dual-Window Quota`)**:
  - **Pool ที่มีรอบสั้น + เพดานยาว** จะแสดงครบ **ทั้ง 2 แถบพร้อมเวลารีเซ็ตแยกอิสระ** ในการ์ดเดียว เช่น:
    - **Gemini App / AGY Google / AGY Claude / NotebookLM**: `⏱️ รอบ 5 ชม.` คู่กับ `📆 เพดานรายสัปดาห์`
    - **Google Flow Credits**: `⏱️ เครดิตรายเดือน` คู่กับ `📆 ลิมิตเร่งด่วนรายวัน` *(Free: รายวัน คู่กับ รายเดือน)*
    - **Android Studio API / AI Studio API / Whisk / Jules**: `⏱️ รายวัน` คู่กับ `📆 เพดานรายเดือน / รายสัปดาห์`
  - **หักโควต้าคู่กัน + แจ้งเตือนคอขวด (`⚠️ ติดเพดานรอง`)**: หากเพดานสัปดาห์/เดือนเหลือน้อยกว่ารอบ 5 ชม. ระบบจะคำนวณโควต้าที่ใช้งานได้จริงจากตัวที่ต่ำกว่าทันที (`min`) พร้อมป้ายเตือน
  - **ปรับสไลเดอร์แยกได้ทั้ง 2 ชั้น** (แตะการ์ด Pool บน Android) และรองรับการซิงค์ข้อความทั้งรอบสั้นและรายสัปดาห์ เช่น `AGY 65%, AGY weekly 80%`
- 🎨 **เลือกพื้นหลัง Widget ได้ 3 แบบทันที (`ใส / ขาว / ดำ`)** จากหน้าแรกของแอป (ปรับสีข้อความ เงา และบับเบิ้ลคำพูดให้อ่านชัดอัตโนมัติทุกธีม)
- 📐 **อัปเกรดดีไซน์ Android Home Screen Widget ครบ 3 ขนาด (ยืดหดสลับโหมดอัตโนมัติ):**
  - **`3×3` (ขนาดเต็ม)**: **แถวบน** บับเบิ้ลคำพูดแมวเมาแบบเดียวกับตัว Float เป๊ะๆ (*"เมาล้นขวดแล้วเหมียว!! 🌿🤪✨"* / *"เคลิ้มกำลังดี~ ปั่นงานต่อ! 😸"* / *"ของเริ่มขาด!! มือสั่นแล้ว! 😿💦"* / *"ไม่ไหวแล้ว catnip หมด... เอื้อๆๆๆ 😵💀"*) + **แถวกลาง** แมวถือโถ & `%` โควต้า + **ตรงกลางล่าง** ปุ่มไมค์ (`🎤`) คุยได้ทันทีแม้ปิด Float!
  - **`2×2`**: แมวเมาถือโถ + `%` โควต้าตัวใหญ่ + **ปุ่มไมค์ (`🎤`) มุมขวาล่าง**
  - **`1×1`**: แมวเมาถือโถ + ตัวเลข **`%` อยู่ในตัวโถ** แบบมินิมอล
- 🎙️ **แตะ / กดค้าง ใช้งานคล่องมือ**: แตะ Widget 1 ครั้งเข้าแอป, แตะปุ่ม `🎤` บน Widget (`2×2` ขวาล่าง / `3×3` กลางล่าง) คุยไมค์ทันที, กดค้างที่ตัวแมว Float หรือกดค้างไอคอนแอป → `คุยไมค์ 🎤`
- 🧩 **เลือกใช้ Widget / Float / เปิดทั้งคู่ ได้อิสระ** (ไม่บังคับ Float + มีปุ่ม **ปิด Float (`✕`) / ซ่อน (`⌄`) / กลับหน้าหลัก (`🏠`)** ครบทั้ง 3 ปุ่ม)

## จุดเด่นของ Catnip Quota Jar
1. **แมวเมาแคทนิปถือโถ 4 สเตจสุดฮา**:
   - `85–100%`: **เมาแคทนิปล้นขวด!** ฟองแคทนิปและใบไม้ล้นปากโถ ตาหมุนติ้ว
   - `35–84%`: **เคลิ้มกำลังดี**
   - `10–34%`: **ของเริ่มขาด!** ตัวสั่นเหงื่อแตก
   - `< 10%`: **แมวไม่ไหวแล้ว catnip หมด รอ refill quota ก่อนนะครับ เอื้อๆๆๆ!** (ตากากบาท `X_X` + วิญญาณแมวลอยออกจากหัว)
2. **คำนวณแบบ Shared Pool จริง (ไม่นับซ้ำ!)**:
   - **Gemini App Shared Pool**: แชร์ Compute รอบ 5 ชม. ทั้ง Neon, Carbon, Helium, Deep Research, Deep Think, Nano Banana 3 เจนภาพ และ Veo 10 วิ
   - **Antigravity Shared Pools**: แยก **Pool AGY Google** (`Neon / Carbon / Helium / Hydrogen / Orchestrator` แชร์ก้อนเดียวกัน!) และ **Pool AGY Claude** (`Opus 5.5 + Sonnet 5.5`)
   - **Google Flow Shared Credits Wallet**: คำนวณจำนวนคลิป 10 วิ 720p (30 cr), ดราฟต์ 360p (10 cr), Veo 3.1 Lite
   - **NotebookLM Shared Pool**: Audio Overview, Video Overview และ Chat
   - **Pool แยกอิสระ**: **Android Studio Gemini API**, **Google AI Studio API**, **Whisk**, **Jules / Gemini CLI**, **Project Genie**
3. **แปลงโควต้าเป็นหน่วยงานจริง + แผนกระจายให้คุ้มแพ็กเกจ**:
   - แสดง **คลิป 10 วิ**, **ภาพปก**, **สรุปเอกสารกี่หน้า A4**, **ปริมาณ Token จริง**, และ **Pool แยกที่ยังไม่เคยแตะ (100%)**
   - แนะนำ **สลับไป AI ค่ายอื่น** (Kling, Runway, Midjourney, Flux, Claude.ai, DeepSeek, ElevenLabs, Perplexity) เมื่อโควต้าตึง
4. **ปุ่มไมค์ (`🎤`) ทั้งบน Widget 3×3 และบนตัวแมวลอย Float**:
   - กดไมค์คุยถามโควต้าด้วยเสียงภาษาไทยได้เลย ไม่ต้องขอสิทธิ์ `RECORD_AUDIO` (ปลอดภัยจาก Play Protect)

## ตัวอย่างหน้าจอจริง
<p align="center">
  <img src="docs/assets/screen_float_overflow.png" width="180" />
  <img src="docs/assets/screen_float_ko.png" width="180" />
  <img src="docs/assets/screen_agy_shared_pool.png" width="240" />
  <img src="docs/assets/screen_advisor_home.png" width="240" />
</p>

## โครงสร้างโปรเจกต์
- `android/` — แอป Android (Kotlin + Jetpack Compose + WindowManager Floating Overlay + BootReceiver)
- `windows/` — แอป Windows Desktop (Electron Transparent Always-on-Top + System Tray + NSIS Installer script)
- `docs/` — โปสเตอร์แนะนำฟีเจอร์ + คู่มือภาษาไทย (Markdown & PDF) + ภาพหน้าจอ

## 🐱 เครดิตผู้สร้าง
> ไม่ต้องการคำขอบคุณใดๆ ขอแค่ติดตามเพจ **“แมวเมาเล่าเรื่อง”** ก็เป็นพระคุณยิ่งแล้วครับ
> 👉 [ติดตามเพจ แมวเมาเล่าเรื่อง (Facebook)](https://www.facebook.com/maewmaolao)

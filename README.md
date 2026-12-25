# Catnip Quota Jar (v1.3.0) 🐱🌿🎄
**แมวเมาแคทนิปลอยหน้าจอ เช็กโควต้า Google AI Environment ครบทุก Pool — Android APK & Windows Desktop Installer**

<p align="center">
  <img src="docs/assets/catnip_christmas_cover_8bit.jpg" alt="Catnip Quota Jar 8-bit Christmas Cover" width="760" />
</p>

<p align="center">
  <img src="docs/assets/catnip_quota_poster_th.jpg" alt="Catnip Quota Jar Poster" width="420" />
</p>

## ดาวน์โหลดทันที (v1.3.0 — Christmas Edition 🎄)
- 📱 **Android APK (`v1.3.0`, 12 MB — Signed Release, ไม่ขอสิทธิ์ `RECORD_AUDIO`)**: [ดาวน์โหลดตรงจาก GitHub](https://github.com/Drunkatz/drunkatz-gemini-quota/raw/main/releases/Catnip-Quota-Jar-v1.3.0.apk) • [สำรอง Google Drive](https://drive.google.com/file/d/1WLC6jNSsoHjRhuozK8vF_ewW1tJLkFrO/view)
- 💻 **Windows Desktop Installer (`.exe`, 81 MB — NSIS พร้อม Shortcut & Uninstaller)**: [ดาวน์โหลดจาก Google Drive](https://drive.google.com/file/d/1nmvxWlDsL55OYo7KDw4dOc0ALwrHz2jh/view) • [โฟลเดอร์รวมทั้งหมด](https://drive.google.com/drive/folders/1TOjA4AQX_z7jzSpfBoV4o_lt6NGsFZnm)
- 📖 **คู่มือการใช้งานภาษาไทยฉบับสมบูรณ์**: [อ่านบน GitHub (Markdown)](docs/Catnip_Quota_Manual_TH_v1.3.0.md) • [ไฟล์ PDF พร้อมภาพหน้าจอ](docs/Catnip_Quota_Manual_TH_v1.3.0.pdf)
- 🏷️ **หน้า Release Notes**: [v1.3.0 Christmas Edition](https://github.com/Drunkatz/drunkatz-gemini-quota/releases/tag/v1.3.0)

---

## จุดเด่นของ Catnip Quota Jar (v1.3.0)
1. **แมวเมาแคทนิปถือโถลอยหน้าจอ 4 สเตจสุดฮา**:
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
4. **ปุ่มไมค์ (`🎤`) ติดที่ตัวแมวลอยโดยตรง + Auto-Start ตั้งแต่เปิดเครื่อง**:
   - กดไมค์บนตัวแมวคุยถามได้เลย **ไม่ต้องขยายหน้าต่าง**
   - หน้าต่างลอยไม่มีปุ่มปิดโปรแกรมให้เผลอกด (เหลือเฉพาะ **กลับหน้าหลัก** และ **ย่อลงเป็นแมวลอย**)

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

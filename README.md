# Catnip Quota Jar (v1.6.2) 🐱🌿🎄
**แมวเมาแคทนิปเฝ้าโควต้า Google AI Environment แบบ Shared Pool 2 ชั้น (5 ชม./รายวัน ควบคู่ รายสัปดาห์/รายเดือน) — Android APK (Widget 1×1 / 2×2 / 3×3 พื้นหลัง ใส/ขาว/ดำ + Float) & Windows Desktop Installer (ย่อเก็บ System Tray ไม่รก Taskbar)**

<p align="center">
  <img src="docs/assets/catnip_christmas_cover_8bit.jpg" alt="Catnip Quota Jar 8-bit Christmas Cover" width="760" />
</p>

<p align="center">
  <img src="docs/assets/catnip_poster_v16_th.jpg" alt="Catnip Quota Jar v1.6 Thai Poster" width="380" />
  <img src="docs/assets/catnip_poster_v16_en.jpg" alt="Catnip Quota Jar v1.6 English Poster" width="380" />
</p>

## ดาวน์โหลดทันที (v1.6.2 — Windows Tray-Only & Full Android Parity 🎄✨)
- 💻 **Windows Desktop Installer (`v1.6.2 .exe`, 81 MB — ย่อใส่ System Tray ไม่กินพื้นที่ Taskbar + ครบทุกฟีเจอร์เท่า Android)**: [ดาวน์โหลดจาก Google Drive](https://drive.google.com/file/d/1Qe0C_gqtxlnQG5XLHFfGWdQX19cyO2hc/view) • [โฟลเดอร์รวมทั้งหมด](https://drive.google.com/drive/folders/1TOjA4AQX_z7jzSpfBoV4o_lt6NGsFZnm)
- 📱 **Android APK (`v1.6.1`, 12 MB — Signed Release, ไม่ขอสิทธิ์ `RECORD_AUDIO`)**: [ดาวน์โหลดตรงจาก GitHub](https://github.com/Drunkatz/drunkatz-gemini-quota/raw/main/releases/Catnip-Quota-Jar-v1.6.1.apk) • [สำรอง Google Drive](https://drive.google.com/file/d/1OCb2cycz2An90e8Usy0po5Z2UbFRy41I/view)
- 📖 **คู่มือการใช้งานภาษาไทยฉบับสมบูรณ์ (`v1.5+`)**: [อ่านบน GitHub (Markdown)](docs/Catnip_Quota_Manual_TH_v1.5.0.md) • [ไฟล์ PDF พร้อมภาพประกอบ](docs/Catnip_Quota_Manual_TH_v1.5.0.pdf) • [สำรอง Google Drive](https://drive.google.com/file/d/1yvxFZds4OG_OOke6vyl-CQuZmSJ8Z3yW/view)
- 🎨 **โปสเตอร์ฟีเจอร์สายกาว `v1.6`**:
  - 🇹🇭 ภาษาไทย: [GitHub](docs/assets/catnip_poster_v16_th.jpg) • [Google Drive](https://drive.google.com/file/d/1gl_EMDCrH-8XSxz2xTs-pZOI6IMlcjxH/view)
  - 🇬🇧 English: [GitHub](docs/assets/catnip_poster_v16_en.jpg) • [Google Drive](https://drive.google.com/file/d/1ZbZiQP1gKFU0I_KgLA_scJVxz-Gjn6eP/view)
- 🏷️ **หน้า Release Notes**: [v1.6.2 Latest Release](https://github.com/Drunkatz/drunkatz-gemini-quota/releases/tag/v1.6.2)

---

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

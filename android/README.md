# Catnip Quota Jar (Android + Windows) 🐱🌿

แอปแมวเมาแคทนิปถือโถโควต้า Google AI Environment แบบลอยหน้าจอ (Floating Overlay) พร้อมผู้ช่วยวางแผนกระจายโควต้าให้คุ้มค่า Subscription และคุยถามผ่านไมโครโฟนได้

## ฟีเจอร์หลัก
1. **แมวเมาแคทนิปถือโถแบบฮาๆ 4 สเตจ (Animated Canvas)**:
   - `>= 85%`: **เมาแคทนิปล้นขวด!!** ฟองแคทนิป+ใบไม้ล้นทะลักปากโถ ตาหมุนติ้ว แลบลิ้นฟินจัด
   - `35% - 84%`: **เคลิ้มกำลังดี** น้ำยาแคทนิปกระเพื่อมเบาๆ พร้อมใบแคทนิปลอย
   - `10% - 34%`: **ของเริ่มขาด!!** แมวสั่นกิ๊กๆ เหงื่อแตกพลั่ก โถเกือบแห้ง
   - `< 10%`: **แมวไม่ไหวแล้ว catnip หมด รอ refill quota ก่อนนะครับ เอื้อๆๆๆ** ตากากบาท `X_X` วิญญาณแมวลอยออกจากหัว!
2. **ติดตามโควต้าครบทุกส่วนใน Google Environment**:
   - **Gemini**: แยก Task (Deep Research / Deep Think), เจนภาพ (Nano Banana / Imagen 4), เจนวิดีโอ 10 วิ (Veo 3.1 Lite / Omni Flash 1.2), ถามตอบแยก Model (Neon / Carbon / Helium)
   - **Antigravity**: แยก Google Models (Neon / Helium / Carbon / Hydrogen / Orchestrator) และ Claude Models (Opus 5.5 / Sonnet 5.5)
   - **Google Flow**: เครดิตคงเหลือ + เครื่องคิดเลขแปลงเป็นจำนวนคลิป 10 วิ 720p (30 cr), 360p ดราฟต์ (10 cr), Veo 3.1 Lite
   - **NotebookLM**: Audio Overview (พอดแคสต์), Video Overview / Cinematic, Chat & Sources
   - **อื่นๆ & Android Studio API**: Android Studio Gemini API & Agent, Google AI Studio API (RPD/TPM), Whisk, Jules / Gemini CLI, Project Genie
3. **ระบบวิเคราะห์ของที่ยังไม่ได้ใช้ + กระจายโควต้าให้คุ้มแพ็กเกจ**:
   - ไฮไลต์รายการที่ยังเหลือ 100% (ยังไม่เคยแตะ) พร้อมเวลานับถอยหลังรีเซ็ต
   - คำนวณเป็นหน่วยใช้งานจริง: **กี่คลิป Veo 10 วิ**, **กี่ภาพ**, **สรุปเอกสารกี่หน้า A4**, **เหลือกี่ Token**, **กี่คำสั่ง Android Studio API**
   - แนะนำแผนกระจายโควต้าข้ามเครื่องมือ + แนะนำ **สลับไป AI ค่ายอื่น** (Kling, Runway, Midjourney, Flux, Claude.ai, DeepSeek, Perplexity, ElevenLabs) เมื่อโควต้าใกล้หมด
4. **คุยถามผ่านไมค์ (Thai STT + TTS)**:
   - ถามด้วยเสียงได้ทั้งในแอปเต็มและในหน้าต่างแมวลอย (ทำงานได้ทันทีแบบออฟไลน์ หรือใส่ Gemini API Key เพิ่มเพื่อตอบผ่าน LLM จริง)

## วิธีติดตั้งบนมือถือ Android
1. นำไฟล์ APK ที่คอมไพล์แล้วไปติดตั้ง:
   `app/build/outputs/apk/debug/app-debug.apk`
   หรือสั่งผ่าน `adb install -r app/build/outputs/apk/debug/app-debug.apk`
2. เปิดแอป → เลือกบัญชี Google หลักและแพ็กเกจ Subscription ของคุณ
3. กด **"อนุญาตให้แมวเมาลอยทับแอปอื่น"** (`SYSTEM_ALERT_WINDOW`) และอนุญาตไมโครโฟน (`RECORD_AUDIO`)
4. กด **"ปล่อยแมวเมาถือโถลอยบนหน้าจอ!"** — ลากย้ายตำแหน่งได้ และแตะตัวแมวเพื่อเปิดโถโควต้าและคุยผ่านไมค์ทับทุกแอป!

## การคอมไพล์ใหม่เอง
```bash
gradle testDebugUnitTest assembleDebug
```

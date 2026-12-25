# คู่มือการใช้งาน Catnip Quota Jar (v1.3.0) 🐱🌿
**แมวเมาแคทนิปลอยหน้าจอ เช็กโควต้า Google AI Environment แบบ Shared Pool จริง — สำหรับ Android & Windows**

![Catnip Quota Jar Promo Poster](assets/catnip_quota_poster_th.jpg)

---

## บทที่ 1: ภาพรวมระบบ & อาการแมวเมา 4 สเตจสุดฮา

**Catnip Quota Jar** คือผู้ช่วยลอยหน้าจอ (Floating Overlay) ที่ช่วยติดตามโควต้า Google AI Environment ทั้งหมดของบัญชีหลักคุณ พร้อมคำนวณว่า **เหลือผลิตคอนเทนต์ได้อีกเท่าไหร่ (คลิป 10 วิ Veo, ภาพ, หน้า A4, Token, Android Studio API)** โดยใช้ **ระบบ Shared Pool จริงไม่นับซ้ำ** และคุยถามผ่านไมโครโฟนได้ทันที

### อาการแมวเมาตามระดับโควต้าคงเหลือในโถ
````carousel
![โหมดเมาแคทนิปล้นขวด (โควต้า 85–100%)](assets/screen_float_overflow.png)
<!-- slide -->
![โหมดของขาด แมวไม่ไหวแล้ว เอื้อๆๆๆ (โควต้าต่ำกว่า 10%)](assets/screen_float_ko.png)
````

| ระดับโถรวม | สถานะแมวเมา | ท่าทางและคำแนะนำ |
| :--- | :--- | :--- |
| **`85% – 100%`** | 🌿 **เมาแคทนิปล้นขวด!** | ฟองแคทนิปและใบไม้ล้นทะลักปากโถ ตาหมุนติ้ว แลบลิ้นฟินจัด พร้อมลุยปั่นคอนเทนต์เต็มกำลัง |
| **`35% – 84%`** | 😸 **เคลิ้มกำลังดี** | น้ำยาในโถกระเพื่อมเบาๆ แนะนำแผนกระจายงานข้าม Pool แยกเพื่อเซฟโควต้าหลัก |
| **`10% – 34%`** | 😿 **ของเริ่มขาด! มือสั่น!** | ตัวแมวสั่นกิ๊กๆ เหงื่อแตก โถเกือบแห้ง เตือนให้รีบโยกงานไป Pool แยกหรือเตรียมสลับ AI ค่ายอื่น |
| **`< 10%`** | 😵 **แมวไม่ไหวแล้ว เอื้อๆๆๆ** | ตากากบาท `X_X` หูตก วิญญาณแมวลอยออกจากหัว พร้อมข้อความ *"รอ refill quota ก่อนนะครับ เอื้อๆๆๆ"* และลิสต์ AI ค่ายอื่นแทนทันที |

> [!TIP]
> **ปุ่มไมโครโฟน (`🎤`) ติดที่ตัวแมวลอยโดยตรง!** กดปุ่ม `🎤` สีม่วงมุมล่างขวาของตัวแมวเพื่อพูดถามได้ทันที **โดยไม่ต้องขยายหน้าต่างขึ้นมาก่อน** แมวจะพูดตอบกลับเป็นภาษาไทยพร้อมขึ้นบอลลูนคำตอบเหนือหัวแมวทันที และเมื่อขยายหน้าต่างขึ้นมาจะ **ไม่มีปุ่มปิดโปรแกรม (`✕`)** ให้เผลอกดโดน มีเฉพาะปุ่ม **🏠 กลับหน้าหลักของแอป** และ **⬇️ ย่อลงเป็นแมวลอย** เท่านั้น!

---

## บทที่ 2: หลักการคำนวณแบบ Shared Pool จริง (ไม่นับซ้ำ!)

ตั้งแต่กลางปี 2026 Google เปลี่ยนระบบโควต้าของ Gemini, Antigravity และ NotebookLM จากเดิมที่นับเป็น "จำนวนข้อความต่อวันต่อโมเดล" มาเป็น **Shared Compute Pool (รีเซ็ตทุก 5 ชม. ภายใต้เพดานรายสัปดาห์)**

![หน้าจอ Shared Pool ของ Antigravity](assets/screen_agy_shared_pool.png)

### โครงสร้าง Pool ทั้ง 10 กลุ่มในแอป (v1.3.0)

| กลุ่ม Pool | ประเภท | บริการ/โมเดลที่แชร์ร่วมกัน | หมายเหตุสำคัญ |
| :--- | :--- | :--- | :--- |
| **1. Pool รวม Gemini App** | 🔗 Shared Pool (5 ชม.) | Gemini 4 Neon, Carbon, Helium, Deep Research, Deep Think, Nano Banana 3 (เจนภาพ), Veo 10 วิ | กินหน่วย Compute (CU) จาก Pool เดียวกัน — Helium ถูกสุด (`~2 CU`), Neon (`~8 CU`), ภาพ (`~10 CU`), Deep Research (`~45 CU`), Veo (`~80 CU`) |
| **2. Pool รวม AGY Google** | 🔗 Shared Pool (5 ชม./สัปดาห์) | Gemini Neon, Gemini Carbon, Gemini Helium, Gemini Hydrogen, Orchestrator | **ไม่นับ Carbon เป็น 100% แยก!** หากใช้ Neon จน Pool เหลือ 64% โมเดล Carbon/Helium/Hydrogen จะเหลือ 64% พร้อมกัน แต่แต่ละตัวมีอัตราเผาต่างกัน (Carbon `2.2x`, Neon `1x`, Helium `0.25x`) |
| **3. Pool รวม AGY Claude** | 🔗 Shared Pool (5 ชม.) | Claude Opus 5.5 + Claude Sonnet 5.5 | แชร์ Pool Claude ร่วมกัน (Opus เผาเร็วกว่า Sonnet `~2.5x`) |
| **4. กระเป๋าเครดิต Google Flow** | 🔗 Shared Wallet | Omni Flash 1.2 (10 วิ 720p = 30 cr, 360p = 10 cr), Veo 3.1 Lite (10 cr / Ultra 5 cr), 4K Upscale | Free ได้ 50 cr/วัน • Plus 200 • Pro 1,000 • Ultra 5x 5,000 • Ultra 20x 25,000 cr/เดือน |
| **5. Pool รวม NotebookLM** | 🔗 Shared Pool (5 ชม.) | Audio Overview (`25 CU`), Video Overview (`45 CU`), Chat (`2 CU`) | แชร์ compute ก้อนเดียวกันทั้ง Studio และแชต |
| **6. Android Studio Gemini API** | 🟢 Pool แยกอิสระ (รายวัน) | Gemini in Android Studio / Studio Agent | **แยกจาก Antigravity!** ใช้ช่วยเขียน UI/Refactor ได้โดยไม่กิน Pool AGY |
| **7. Google AI Studio API** | 🟢 Pool แยกอิสระ (รายวัน) | Gemini Developer API (RPD / ~1M TPM) | **แยกจากแอป Gemini & AGY 100%!** |
| **8. Whisk Image Remix** | 🟢 Pool แยกอิสระ (รายวัน) | Google Labs Whisk | **แยกจากแอป Gemini!** โยกงานทำปกมาทำที่นี่จะไม่กินรอบ 5 ชม. ของ Gemini |
| **9. Jules & Gemini CLI** | 🟢 Pool แยกอิสระ (รายวัน) | งาน Agent โค้ดใน GitHub / CLI | แยกจาก Antigravity |
| **10. Project Genie** | 🟢 Pool แยกอิสระ (Ultra) | Interactive World Model | เฉพาะแพ็กเกจ Google AI Ultra |

> [!IMPORTANT]
> **ช่อง "Pool แยกอิสระที่ยังไม่เคยแตะ (100%)"** จะแสดงเฉพาะ Pool ที่แยกเป็นเอกเทศจริงๆ (เช่น Whisk, AI Studio API, Android Studio API, Jules) เท่านั้น จะ **ไม่หลอกว่า AGY Carbon เหลือ 100%** เมื่อคุณใช้ AGY Neon ไปแล้ว!

---

## บทที่ 3: หน้าจอหลัก แผนกระจายโควต้า & การถามผ่านไมค์

![หน้าจอหลักและแผนกระจายโควต้าให้คุ้มแพ็กเกจ](assets/screen_advisor_home.png)

### ความสามารถในหน้าหลัก (`หน้าหลัก/คุ้มสุด`)
1. **KPI แปลงโควต้าเป็นหน่วยงานจริงแบบไม่นับซ้ำ Pool**:
   - **🎬 คลิปสั้น 10 วิ**: รวม Flow Wallet (720p / ดราฟต์ 360p / Veo Lite) + สัดส่วนแบ่งจาก Gemini Pool
   - **🎨 เจนภาพ**: รวม Whisk (Pool แยก) + สัดส่วนแบ่ง 35% จาก Gemini Pool
   - **📄 สรุปงาน (หน้า A4)**: แปลงจาก Token คงเหลือจริง (~1,300 tokens/หน้า A4 ไทย-อังกฤษ)
   - **🧮 ปริมาณ Token รวม**: คำนวณจากแต่ละ Pool จริง ไม่เบิ้ลโมเดลพี่น้อง
   - **🤖 Android Studio API & AGY**: แสดง Pool รวม AGY Google / Claude คู่กับโควต้าแยกของ Android Studio
2. **แผนกระจายโควต้าให้คุ้มค่า Subscription**: แนะนำวิธีสลับงานไป Pool แยก เช่น โยกภาพไป Whisk, ดราฟต์คลิปใน Flow 360p ก่อน 720p, สั่งงานย่อย AGY ด้วย Helium, โยนงาน IDE ไป Android Studio API
3. **แนะนำย้ายไป AI ค่ายอื่นอัตโนมัติ** เมื่อ Pool ใดใกล้หมด (เช่น วิดีโอ → Kling 2.1 / Runway Gen-4, ภาพ → Midjourney / Flux / Ideogram, โค้ด → Claude.ai / DeepSeek / Cursor)
4. **คุยถามผ่านไมโครโฟนได้ทั้งภาษาไทยและอังกฤษ**: เช่น
   - *"มี Pool ไหนที่ยังไม่ได้ใช้บ้าง?"*
   - *"ทำคลิป Veo 10 วิได้อีกกี่คลิป?"*
   - *"สรุปงานได้อีกประมาณกี่หน้า A4 และเหลือกี่ token?"*
   - *"เช็ก Antigravity Carbon กับ Claude เหลือเท่าไหร่?"*
   - *"เช็ก Android Studio API"*
   - *"ควรสลับไปใช้ AI ค่ายอื่นไหม?"*

---

## บทที่ 4: วิธีติดตั้งและเริ่มต้นใช้งาน

### 4.1 สำหรับมือถือ Android (`app-release.apk` v1.3.0)
1. นำไฟล์ **`app-release.apk`** (Signed Release APK, v2+v3, ไม่ขอสิทธิ์ `RECORD_AUDIO`) ลงมือถือแล้วแตะติดตั้ง
2. หาก Google Play Protect แจ้งเตือน *"ไม่รู้จักนักพัฒนา"* ให้กด **รายละเอียดเพิ่มเติม (More details) → ติดตั้งต่อไป (Install anyway)** *(สำหรับ Samsung One UI หากเปิด Auto Blocker อยู่ให้ปิดชั่วคราวก่อนติดตั้ง)*
3. เปิดแอป → แท็บ **บัญชี/ซิงค์** เพื่อเลือกบัญชี Google หลักบนเครื่อง และเลือกแพ็กเกจ Subscription ของคุณ (Free / Plus / Pro / Ultra 5x / Ultra 20x / Workspace Team)
4. กลับมาหน้า **โถโควต้า** → กด **อนุญาตให้แมวเมาลอยทับแอปอื่น** *(หากปุ่มเป็นสีเทาบน Android 13–15 ให้เข้า Settings → Apps → Catnip Quota → จุด 3 จุดมุมขวาบน `⋮` → อนุญาตการตั้งค่าที่จำกัด / Allow restricted settings ก่อน)*
5. เปิดสวิตช์ **"เปิดแมวเมาลอยอัตโนมัติตั้งแต่เปิดเครื่อง"** (Default เปิดไว้ให้แล้ว — สามารถเปิด/ปิดได้ตลอดเวลา)

### 4.2 สำหรับคอมพิวเตอร์ Windows (`Catnip-Quota-Jar-Setup-1.3.0.exe`)
1. ดับเบิลคลิกไฟล์ตัวติดตั้ง **`Catnip-Quota-Jar-Setup-1.3.0.exe`** แล้วกด **Next → Install** *(หาก Windows SmartScreen เตือนไฟล์ใหม่ ให้กด More info → Run anyway)*
2. โปรแกรมจะสร้างชอร์ตคัตบน **Desktop** และ **Start Menu** พร้อมตัวถอนการติดตั้งใน Add/Remove Programs
3. เมื่อเปิดขึ้นมา ตัวแมวเมาแคทนิปจะลอยโปร่งใสอยู่เหนือหน้าต่างทุกโปรแกรม (Android Studio, Antigravity, Chrome, VS Code):
   - **ลากตัวแมว** เพื่อย้ายไปวางมุมไหนของจอก็ได้
   - **คลิกปุ่ม `🎤` บนตัวแมว** เพื่อพูดถามทันทีโดยไม่ต้องขยายหน้าต่าง
   - **คลิกที่ตัวแมว** เพื่อขยายดู Shared Pool ทั้งหมด (มีเฉพาะปุ่ม 🏠 กลับหน้าหลัก และ ⬇️ ย่อลงเป็นแมวลอย ไม่มีปุ่มปิดให้เผลอกด)
   - **คลิกขวาที่ไอคอน System Tray** มุมขวาล่างของ Windows เพื่อตั้งเปิด/ปิด Auto-start หรือออกจากโปรแกรม

### 4.3 วิธีซิงค์ตัวเลขโควต้าจริงเข้าโถ (Sync ภายใน 3 วินาที)
ไปที่แท็บ **บัญชี/ซิงค์** → วางตัวเลขจาก `agy /usage` หรือหน้า *Gemini Settings → Usage Limits* ในรูปแบบสั้นๆ เช่น:
```text
Gemini 70%, AGY 65%, Claude 40%, Flow 720, Android Studio 180
```
กด **นำเข้าและอัปเดตทุก Pool** — ทุกโมเดลที่แชร์ Pool เดียวกันจะปรับตัวเลขตามทันที!

---

## บทที่ 5: เครดิตผู้สร้าง

![หน้าต่างเครดิต แมวเมาเล่าเรื่อง](assets/screen_credit_modal.png)

> **ไม่ต้องการคำขอบคุณใดๆ ขอแค่ติดตามเพจ “แมวเมาเล่าเรื่อง” ก็เป็นพระคุณยิ่งแล้วครับ**
> 👉 [ติดตามเพจ แมวเมาเล่าเรื่อง (Facebook)](https://www.facebook.com/maewmaolao)

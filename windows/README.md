# Catnip Quota Jar — Windows Floating Desktop Edition 🐱🌿

เวอร์ชั่น **Windows Desktop** แบบหน้าต่างโปร่งใสลอยอยู่เหนือทุกโปรแกรม (`alwaysOnTop` + `transparent` + `frameless`) ลากแมวเมาแคทนิปไปวางมุมจอเหนือ Android Studio, Antigravity, Chrome หรือ VS Code ได้เลย!

## วิธีรันบน Windows
1. ติดตั้ง [Node.js 20+](https://nodejs.org) บน Windows
2. ดับเบิลคลิกไฟล์ **`run-windows.bat`** (หรือรันคำสั่งด้านล่าง)
```bat
npm install
npm start
```

## วิธีสร้างไฟล์ `.exe` (Portable & Installer)
```bat
npm run build:win
```
ไฟล์ `.exe` จะถูกสร้างไว้ในโฟลเดอร์ `dist/`

## ฟีเจอร์พิเศษฝั่ง Windows
- หน้าต่างโปร่งใสไร้กรอบ ลอยทับทุกแอป + ไอคอน System Tray มุมขวาล่าง
- ปุ่มทดสอบอารมณ์แมวทั้ง 4 สเตจ (**เมาล้นขวด 100%** → **เคลิ้ม** → **ของเริ่มขาด** → **เอื้อๆๆๆ 4%**)
- ปุ่มตรวจจับ `agy` / `android` CLI ในเครื่อง + ช่อง Paste ซิงค์ตัวเลขโควต้าจริง (รองรับ `Neon`, `Opus`, `Flow`, `Veo`, `Android Studio`, `AI Studio`)
- รองรับไมโครโฟนภาษาไทย/อังกฤษ (Web Speech API) + อ่านออกเสียงตอบกลับ
- รัน Unit Test ของ Engine ได้ด้วย `npm test`

# المحقق | AL MOHAQQIQ
لعبة تحقيق نصية تفاعلية باللغة العربية، بواجهة مناسبة للهاتف، مع إعداد بناء Android APK عبر GitHub Actions.

## بناء APK عبر GitHub
1. ارفع جميع محتويات هذا المشروع إلى مستودع GitHub، وليس ملف ZIP نفسه فقط.
2. تأكد أن اسم الفرع `main`.
3. افتح تبويب Actions في المستودع.
4. اختر `Build Android APK` ثم `Run workflow`، أو ادفع commit جديداً إلى main.
5. انتظر نجاح المهمة. افتح نتيجة التشغيل ثم قسم Artifacts.
6. نزّل `AL-MOHAQQIQ-Android-APK.zip` وافتحه لاستخراج `app-debug.apk`.

## إعدادات النسخة
- اتجاه الشاشة: أفقي (Landscape).
- حفظ التقدم محلياً على الجهاز عبر localStorage.
- القصة والشخصيات خيالية.
- APK الناتج من هذه المهمة نسخة Debug للتجربة، وليس نسخة متجر موقعة للنشر التجاري.

## تجربة الويب محلياً
```bash
npm install
npm run start
```

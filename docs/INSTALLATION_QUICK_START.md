# دليل التثبيت والاستخدام السريع

يوضح هذا الدليل إعداد بيئة التطوير، وبناء نسخة Android للتصحيح، وتثبيتها على جهاز أو محاكي. يستخدم المشروع JDK 17 وAndroid SDK Platform 35 وGradle Wrapper 8.11.1.

## المتطلبات

- Android Studio بإصدار يدعم Android Gradle Plugin 8.9.0، أو أدوات Android SDK سطرية متوافقة.
- JDK 17.
- Android SDK Platform 35 وBuild Tools 35.0.0.
- جهاز Android أو محاكي يعمل بإصدار Android 8.0 (API 26) أو أحدث لتشغيل التطبيق.
- Git لاستنساخ المستودع.

لا يحتاج بناء `debug` إلى مفاتيح توقيع إصدار إنتاجي. تتطلب الخرائط وبعض خدمات التكامل اتصالاً بالإنترنت.

## استنساخ المشروع

```bash
git clone https://github.com/gbrhomidi/station_tgarb.git
cd station_tgarb
```

في Android Studio، افتح مجلد المستودع وانتظر اكتمال مزامنة Gradle. إذا طلب البرنامج مسار Android SDK، حدده من إعدادات Android Studio وثبّت Platform 35 وBuild Tools 35.0.0 من SDK Manager.

## بناء APK للتصحيح

يُشغّل Linux وmacOS ملف Gradle Wrapper عبر `bash` لأن الملف `gradlew` في المستودع غير محفوظ بصلاحية التنفيذ:

```bash
bash ./gradlew :app:assembleDebug
```

في Windows استخدم ملف Wrapper المرفق:

```powershell
.\gradlew.bat :app:assembleDebug
```

يظهر ملف APK بعد نجاح البناء في:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## تثبيت التطبيق وتشغيله

للتثبيت عبر Android Debug Bridge، صِل جهازاً مع تفعيل USB debugging أو شغّل محاكي Android، ثم نفّذ:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

يمكنك أيضاً فتح APK الناتج على المحاكي أو الجهاز، أو تشغيل إعداد التطبيق من Android Studio باستخدام وحدة `app`.

عند أول تشغيل، أنشئ بيانات الدخول والإعدادات من واجهة التطبيق. امنح أذونات الجهاز عند تفعيل وظائف تحتاجها، مثل الموقع أو الرسائل. اختر مجلد النسخ الاحتياطي من داخل التطبيق إذا كنت ستستخدم ميزة النسخ الاحتياطي.

قاعدة بيانات التطبيق محلية على الجهاز. لا تُدخل بيانات تشغيل حقيقية في محاكي أو نسخة اختبار قبل ضبط المستخدمين والصلاحيات والنسخ الاحتياطي بما يناسب بيئة العمل.

## تشغيل الاختبارات

اختبارات Kotlin المحلية:

```bash
bash ./gradlew :app:testDebugUnitTest
```

اختبار لوحة التذكيرات JavaScript من جذر المستودع:

```bash
npm install
npm run test:dashboard-reminders
```

اختبارات خدمة Cloud Run:

```bash
cd cloud-run/station-routes
npm install
npm test
```

اختبارات Cloudflare Worker:

```bash
cd ../../cloudflare-worker/station-routes
npm ci
npm test
```

## ملاحظات الشبكة والخدمات

تتطلب بلاطات الخرائط ومزودات المسارات الخارجية اتصالاً بالإنترنت، وقد تحتاج بعض نقاط الخدمة إلى إعداد App Check وأسرار نشر غير موجودة في المستودع. تعمل وظائف SQLite الأساسية محلياً، لكن الرسائل تعتمد على صلاحيات الجهاز وشبكته الخلوية.

تحتوي لقطة لوحة المعلومات في [README](../README.md#screenshots) على قيم اصطناعية لأغراض العرض فقط. لا تعكس بيانات المحطة الفعلية أو نتائج تشغيلية.

## تفاصيل إضافية

للمعمارية والتقنيات وشرح الخدمات والأمان وبنية الملفات، ارجع إلى [README الرئيسي](../README.md). إعداد GitHub Actions الحالي يقيّد تشغيل CI بفرع `feature/ai-health-sqlite`؛ راجع قسم CI في README لمعرفة نطاقه.

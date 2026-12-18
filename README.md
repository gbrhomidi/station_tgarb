<div align="center">
  <img src="app/src/main/res/drawable/ic_launcher_foreground_img.png" alt="أيقونة تطبيق محطة أبو أحمد" width="112" />
  <h1>محطة أبو أحمد لمشتقات الديزل والبنزين</h1>
  <p><strong>تطبيق Android لإدارة عمليات محطة الوقود، بواجهة عربية وقاعدة بيانات SQLite محلية.</strong></p>

  <a href="https://developer.android.com/" title="Android"><img alt="Android API 26+" src="https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white"></a>
  <a href="https://kotlinlang.org/" title="Kotlin"><img alt="Kotlin 2.1.0" src="https://img.shields.io/badge/Kotlin-2.1.0-7F52FF?logo=kotlin&logoColor=white"></a>
  <a href="https://www.sqlite.org/" title="SQLite"><img alt="SQLite" src="https://img.shields.io/badge/SQLite-local%20database-003B57?logo=sqlite&logoColor=white"></a>
  <a href="https://developer.android.com/jetpack/compose" title="Jetpack Compose"><img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack-Compose-4285F4?logo=jetpackcompose&logoColor=white"></a>
  <a href="https://gradle.org/" title="Gradle 8.11.1"><img alt="Gradle 8.11.1" src="https://img.shields.io/badge/Gradle-8.11.1-02303A?logo=gradle&logoColor=white"></a>
  <a href="https://github.com/gbrhomidi/station_tgarb/blob/main/.github/workflows/android.yml" title="نطاق تشغيل CI الحالي"><img alt="CI مقيّد بفرع الميزات" src="https://img.shields.io/badge/CI-feature%20branch%20only-8A6D3B?logo=githubactions&logoColor=white"></a>
  <img alt="واجهة عربية RTL" src="https://img.shields.io/badge/UI-Arabic%20%7C%20RTL-00838F">
</div>

<p align="center">مشروع Android هجين يجمع بين واجهات HTML/CSS/JavaScript محلية وطبقة Android مكتوبة بـ Kotlin. تُخزّن بيانات العمل الأساسية محلياً في SQLite، بينما تتطلب خدمات الخرائط والتوجيه وبعض عمليات التكامل اتصالاً بالإنترنت.</p>

---

## المحتويات

- [نظرة عامة](#project-overview)
- [الوظائف](#features)
- [المعمارية](#architecture)
- [التقنيات والمتطلبات](#technology)
- [البدء السريع](#quick-start)
- [دليل التثبيت والاستخدام السريع](docs/INSTALLATION_QUICK_START.md)
- [البناء والتشغيل](#build-and-run)
- [صور الواجهات](#screenshots)
- [الاختبارات](#testing)
- [الخدمات الخارجية](#services)
- [الأمان والبيانات](#security-and-data)
- [هيكل المستودع](#repository-map)
- [CI وملاحظات الفرع](#ci)
- [حدود الاستخدام](#limitations)

<a id="project-overview"></a>
## نظرة عامة

هذا المستودع يحتوي على تطبيق Android باسم **محطة أبو أحمد لمشتقات الديزل**. معرّف التطبيق هو `com.aistudio.dieselstationsms.kxmpzq`، وإعدادات البناء الحالية تعرّف الإصدار `5.0 Pro`، والحد الأدنى لـ Android هو API 26، بينما يستهدف البناء API 35.

تُعرض معظم الشاشات من ملفات HTML وCSS وJavaScript المضمّنة داخل التطبيق. يستضيفها `WebView` ضمن حاوية Android، وتتواصل الواجهة مع Kotlin عبر جسور JavaScript. تحفظ العمليات الأساسية بياناتها في قاعدة SQLite محلية؛ لذلك لا يعني وجود خدمات شبكية اختيارية أن قاعدة البيانات أو المعاملات تعتمد على خادم سحابي.

<a id="features"></a>
## الوظائف

تتضمن ملفات التطبيق شاشات وواجهات للمجالات التالية:

- **لوحة التشغيل والوقود:** ملخصات المبيعات اليومية، الأرصدة والمخزون، الخزانات والورديات، ومتابعة قراءات العدادات والتوريدات.
- **نقطة البيع:** إنشاء المبيعات، البحث، الفواتير، المرتجعات، والمدفوعات وتقارير المبيعات.
- **المخزون والمنتجات:** إدارة المنتجات والحركات والتنبيهات والتقارير، مع شاشات للوقود والتالف والصلاحية.
- **العملاء والمورّدون:** إدارة الأطراف، البحث والتصفية، متابعة الأرصدة والديون والعقود.
- **الحسابات والتقارير:** شاشات للحسابات والقيود والتسويات النقدية والتقارير المالية والتشغيلية وسجل النشاط.
- **الموظفون والأسطول:** ملفات الموظفين والرواتب والحضور، السائقون والمركبات والرحلات والصيانة والتسليم.
- **الإعدادات والإدارة:** المستخدمون والأدوار والصلاحيات، الشاشات، النسخ الاحتياطي، الرسائل، وإعدادات المحطة.
- **الرسائل والمساعد الذكي:** تكامل رسائل SMS المعتمد على قدرات الجهاز، وواجهات لإعداد مزودي الذكاء الاصطناعي من إعدادات التطبيق.
- **تحديد المواقع:** أداة خريطة تفاعلية لاختيار الإحداثيات، وخدمة اختيارية لحساب مسارات الطرق.

تعكس هذه القائمة الشاشات ومكونات المصدر. توافر شاشة بعينها لا يغني عن التحقق التشغيلي من إعدادها وصلاحياتها والوظائف المرتبطة بها في الجهاز المستهدف.

<a id="architecture"></a>
## المعمارية

```mermaid
flowchart TD
    U[المستخدم] --> UI[واجهة عربية HTML CSS JavaScript]
    UI --> WV[Android WebView داخل حاوية Compose]
    WV <--> BR[جسر JavaScript إلى Kotlin]
    BR --> APP[طبقة Android: نشاطات وخدمات ومستودعات]
    APP --> DB[(SQLite محلية)]
    APP --> SEC[Android Keystore وWorkManager]
    APP -. خدمة اختيارية .-> ROUTE[Cloudflare Worker للتوجيه]
    ROUTE --> APPCHK[Firebase App Check]
    ROUTE --> OSRM[OSRM / بيانات الطرق]
    MAP[Leaflet وموفرو الخرائط] -. إنترنت .-> WV
```

يدخل التطبيق من `MainActivity`، ويحمّل الواجهة المحلية عبر `WebView`. تتولى طبقة Kotlin وظائف Android وتوفر عمليات محددة للواجهة من خلال الجسور. يحتوي المشروع أيضاً على `MapPickerActivity` لخريطة اختيار الموقع.

تتجمع مخططات SQLite وترقيات قاعدة البيانات في `DatabaseHelper`. تستخدم مكونات الأمان والتخزين `Android Keystore`، وتستخدم جدولة النسخ الاحتياطي `WorkManager` عند إعداد مجلد النسخ ومنح الإذن اللازم.

<a id="technology"></a>
## التقنيات والمتطلبات

| المجال | التقنية أو الإعداد |
| --- | --- |
| منصة التطبيق | Android، الحد الأدنى API 26، الهدف API 35 |
| اللغة | Kotlin، وهدف JVM 17 |
| البناء | Gradle Wrapper 8.11.1، وAndroid Gradle Plugin 8.9.0 |
| الواجهة | Jetpack Compose لحاوية Android، وWebView لشاشات HTML/CSS/JavaScript |
| التخزين المحلي | SQLite؛ إصدار مخطط قاعدة البيانات في المصدر هو 91 |
| المهام الخلفية | WorkManager وKotlin Coroutines |
| الشبكة الاختيارية | Retrofit وOkHttp؛ Firebase App Check لخدمة المسارات |
| واجهة الخريطة | Leaflet مع مصادر بلاطات خرائط خارجية |

للبناء محلياً، ثبّت Android Studio أو Android SDK المناسب، وJDK 17، وAndroid SDK Platform 35 وBuild Tools 35.0.0. يستخدم CI هذه الإصدارات. تتطلب الخرائط ومزودات المسارات الخارجية اتصالاً بالشبكة.

<a id="quick-start"></a>
## البدء السريع

```bash
git clone https://github.com/gbrhomidi/station_tgarb.git
cd station_tgarb
```

افتح مجلد المستودع في Android Studio، وانتظر مزامنة Gradle، ثم اختر جهاز Android أو محاكيّاً متوافقاً. لا يحتاج بناء نسخة `debug` إلى مفاتيح توقيع الإصدار الإنتاجي.

لخطوات إعداد SDK، وبناء APK وتثبيته واختبار المشروع، راجع [دليل التثبيت والاستخدام السريع](docs/INSTALLATION_QUICK_START.md).

<a id="screenshots"></a>
## صور الواجهات

### لوحة المعلومات

![معاينة لوحة معلومات محطة أبو أحمد؛ الأرقام المعروضة تجريبية وغير مرتبطة ببيانات تشغيل حقيقية](docs/assets/screenshots/dashboard-preview.png)

تُظهر هذه المعاينة واجهة لوحة المعلومات، وتحتوي على بيانات توضيحية اصطناعية. لا تمثل الأرقام سجلات محطة فعلية.

<a id="build-and-run"></a>
## البناء والتشغيل

يحتوي المستودع على Gradle Wrapper، لكن الملف `gradlew` محفوظ دون صلاحية التنفيذ. على Linux أو macOS استخدم `bash` لتشغيله:

```bash
bash ./gradlew :app:assembleDebug
```

ينتج APK التصحيح عادةً في:

```text
app/build/outputs/apk/debug/app-debug.apk
```

لتشغيل اختبارات Kotlin المحلية:

```bash
bash ./gradlew :app:testDebugUnitTest
```

لإنشاء نسخة `release` موقعة، وفّر ملف keystore صالحاً والقيم الأربع التالية عبر متغيرات البيئة أو خصائص Gradle. لا تحفظ كلمات المرور أو ملف التوقيع في المستودع.

```text
RELEASE_KEYSTORE_PATH
RELEASE_KEYSTORE_PASSWORD
RELEASE_KEY_ALIAS
RELEASE_KEY_PASSWORD
```

ثم نفّذ:

```bash
bash ./gradlew :app:assembleRelease
```

يتوقف إعداد مهمة `release` إذا كانت قيمة توقيع مطلوبة ناقصة أو كان ملف keystore مفقوداً أو فارغاً أو غير قابل للقراءة. لا يحتوي ملف `.env.example` على أسماء خصائص التوقيع التي يقرأها Gradle؛ لا تعتمد عليه لإعداد توقيع Android.

<a id="testing"></a>
## الاختبارات

يضم المستودع اختبارات Kotlin/JUnit وRobolectric، واختبارات JavaScript وPython موزعة على ملفات الجذر والوحدات. تشمل موضوعاتها جسور WebView، جلسات الدخول والصلاحيات، قاعدة البيانات، المخزون والمبيعات، التقارير، الشؤون المالية، الخرائط، وسيناريوهات واجهة المستخدم.

الأوامر التالية مثبتة في إعداد المشروع:

```bash
# اختبارات Kotlin المحلية
bash ./gradlew :app:testDebugUnitTest

# اختبار JavaScript المتاح من جذر المشروع
npm install
npm run test:dashboard-reminders

# اختبارات خدمة Cloud Run
cd cloud-run/station-routes
npm install
npm test

# اختبارات Cloudflare Worker
cd ../../cloudflare-worker/station-routes
npm ci
npm test
```

لا يوجد أمر عام `npm test` في جذر المستودع؛ الاختبار الجذري المعرّف هو `test:dashboard-reminders`. كما أن وجود ملفات اختبار إضافية لا يعني أن جميعها تُشغّل بواسطة أمر واحد.

<a id="services"></a>
## الخدمات الخارجية

### خدمة المسارات على Cloudflare Workers

يستدعي عميل Android الحالي نقطة خدمة Cloudflare Worker لتحديد مسار قيادة. تتطلب `POST /v1/routes` رمز Firebase App Check صالحاً في ترويسة `X-Firebase-AppCheck`. توجد إعدادات النشر والاختبارات في `cloudflare-worker/station-routes`، ويستخدم عامل الخدمة OSRM ومخبأً محلياً لكل نسخة تشغيل.

يمكن أن يرجع العميل إلى تقدير مسافة جغرافي تقريبي عند تعذر حساب المسار. هذا التقدير ليس مساراً على الطرق. كما تعتمد خريطة اختيار الموقع على مزودي بلاطات خارجيين، لذلك قد لا تظهر الخريطة دون اتصال.

### خدمة المسارات على Cloud Run

يحتفظ المستودع بخدمة Express منفصلة في `cloud-run/station-routes`. تدعم OSRM افتراضياً وGoogle Routes اختيارياً، وتتطلب طلبات المسار ترويسة App Check. تعليمات إعدادها ونشرها ومتغيراتها موجودة في ملف README الخاص بالخدمة.

تستخدم إعدادات OSRM الافتراضية نقطة الخدمة العامة التجريبية. يشير توثيق المشروع إلى أنها لا توفر ضمان مستوى خدمة للإنتاج؛ استخدم مزوداً مناسباً أو استضف خدمة توجيه تديرها عند الحاجة التشغيلية.

### الرسائل والذكاء الاصطناعي

إرسال واستقبال SMS مرتبطان بصلاحيات Android وقدرات الجهاز والشبكة الخلوية. إعداد مزودات الذكاء الاصطناعي ومفاتيحها يتم من داخل التطبيق، وتخزين الإعدادات الحساسة يستخدم Android Keystore. لا تفترض أن قيم `GEMINI_API_KEY` المذكورة في `.env.example` تُحمّلها عملية بناء Android.

<a id="security-and-data"></a>
## الأمان والبيانات

- يخزن التطبيق قاعدة بياناته التشغيلية محلياً في ملف SQLite باسم `diesel_station.db`، ويطبق ترقية للمخطط عند تحديث إصدار القاعدة.
- يوفر المصدر تسجيل دخول محلياً وجلسات وصلاحيات أدوار ومستخدمين، مع فحوصات نطاق المحطة وسجل تدقيق في طبقة البيانات.
- يستخدم `SecurePreferences` وAndroid Keystore لتشفير بعض الإعدادات والنسخ الاحتياطية. إعداد النسخ الكامل يتطلب اختيار مجلد ومنح صلاحية الوصول إليه.
- يعلن التطبيق تعطيل Android Auto Backup، ويمنع حركة HTTP غير المشفرة في إعدادات Android.
- يستخدم Worker للتحقق من رمز App Check قبل تمرير طلبات المسار.
- لا يثبت وجود حقول أو جداول باسم المزامنة خدمة مزامنة عامة بين أجهزة متعددة؛ عالج قاعدة البيانات باعتبارها محلية ما لم تُجهز آلية مزامنة مستقلة.

قبل توزيع التطبيق، راجع أذونات SMS والموقع والاتصالات حسب الوظائف التي ستفعّلها وسياسات التوزيع المستهدفة. اختبر الاستعادة والنسخ الاحتياطي والتوقيع على أجهزة فعلية قبل استخدام بيانات تشغيلية.

<a id="repository-map"></a>
## هيكل المستودع

```text
.
├── app/
│   └── src/main/
│       ├── assets/                   # الواجهة المحلية وشاشات HTML وموارد الويب
│       ├── java/.../                 # Kotlin: النشاطات والبيانات والخدمات والجسور
│       └── res/                      # موارد Android والأيقونات والإعدادات
├── cloud-run/station-routes/         # خدمة مسارات Express قابلة للنشر على Cloud Run
├── cloudflare-worker/station-routes/ # عامل المسارات واختباراته وإعداد Wrangler
├── docs/                             # وثائق وتقارير المشروع
├── .github/workflows/                # مسارات البناء والاختبار والنشر
├── gradle/                           # Gradle Wrapper وإعداداته
├── package.json                      # اختبار JavaScript جذري محدد
└── README.md
```

<a id="ci"></a>
## CI وملاحظات الفرع

توجد مسارات GitHub Actions للبناء والتحقق من Android، وللاختبارات والنشر الخاص بـ Cloudflare Worker. في إعدادات المستودع الحالية، مشغلات الدفع وشروط تنفيذ المهام مقيدة بالفرع `feature/ai-health-sqlite`. لذلك لا تعني إضافة تغيير إلى `main` أن مسارات CI هذه ستعمل عليه تلقائياً. عدّل مشغلات الفروع وشروط الوظائف إذا كان المطلوب التحقق من `main`.

مهمة إصدار Android تتطلب أسرار التوقيع في إعداد GitHub. كما تتطلب عملية نشر Cloudflare إعداد أسرار الحساب والرمز المطلوبة في مسار العمل.

<a id="limitations"></a>
## حدود الاستخدام ومعلومات المستودع

- قاعدة البيانات المحلية هي مصدر بيانات التطبيق الأساسي في الاستخدام الحالي. خدمات التوجيه والخرائط والرسائل وبعض مزودات الذكاء الاصطناعي لها اعتماديات شبكة أو جهاز مستقلة.
- لا تضمن إعدادات وجود Service Worker أن جميع الشاشات تعمل دون اتصال؛ تعتمد بعض الموارد والتكاملات على خدمات خارجية.
- لا يوجد ملف `LICENSE` في جذر المستودع. تواصل مع مالك المشروع بشأن شروط إعادة الاستخدام والتوزيع.
- يحتوي `docs/` على تقارير واختبارات وصفية ذات تواريخ ونطاقات مختلفة. افصل بين نتائج تاريخية وبين الاختبارات التي شغّلتها على الفرع وإصدار الأدوات الحاليين.

---

<p align="center"><sub>المصدر المرجعي للإعدادات هو الشيفرة وملفات البناء ومسارات العمل في هذا المستودع.</sub></p>

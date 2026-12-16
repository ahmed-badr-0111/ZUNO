# ZUNO — Full Project Checklist

> ترتيب الأولويات من الأخطر والأهم للأقل أولوية. هذه القائمة محفوظة كما وردت، لاستخدامها في GitHub Issues أو Project Board والعمل عليها بندًا بندًا.

## 🔴 الأولوية القصوى (P0): Bugs، أمان، وانهيارات محتملة

حاجات ممكن تسبب كراش، ثغرة، أو خلل مباشر عند المستخدم:

- [ ] **توحيد حالة الحروف في اسم الموديل:** التأكد من تصحيح `Gemini-3.5-transcribe-live` (حرف `G` الكابيتال) لو موجود كده في الـ Catalog جوه الكود لتجنب `HTTP 404`، والتأكد إن موديل الـ Live Transcription الـ `Integrated` ظاهر صح في الجدول.
- [ ] **التحقق من الـ `Zip Bomb` بالبايتات الفعلية:** في `ChatBackupArchive.kt`، عدّ البايتات المقروءة فعلياً أثناء الـ Streaming من `ZipInputStream` بدل الاعتماد على `ZipEntry.size` (اللي ممكن يتزوّر أو يرجع `-1`).
- [ ] **مزامنة حذف الصور مع فشل الـ Import:** لو الـ Room Transaction فشل أثناء الـ Restore، امسح الصور اللي اتفكت على الـ Disk جوه `catch` (أو فكّها في فولدر مؤقت Staging الأول).
- [ ] **إضافة `android:dataExtractionRules` في الـ Manifest:** لقفل الـ Device-to-Device (D2D) transfer على Android 12+ (API 31+) جنب `allowBackup="false"`.
- [ ] **مراجعة تفاصيل `ApiKeyVault` على API 23–25:** التأكد من توليد **IV عشوائي جديد** مع كل تشفير AES-256-GCM، ومعالجة `AEADBadTagException` / `KeyStoreException` بشكل آمن (يطلب المفتاح تاني بدل Crash Loop).
- [ ] **تأمين مفتاح الـ API في الـ Network:** إرسال المفتاح في هيدر `x-goog-api-key` بدل `?key=` في الـ URL، والتأكد من قفل أي `HttpLoggingInterceptor` (أو عمل Redact للهيدرز) في الـ Release build.
- [ ] **تثبيت الحساب في العمليات متعددة الخطوات (Account Pinning):** ضمان إن رفع ملف الصوت للـ Files API -> التحليل/التفريغ -> طلب الحذف بيتموا بـ **نفس الـ API Account** من الـ `SmartApiPool`.
- [ ] **رفع ملفات الـ 2 GB بـ Streaming حقيقي:** التأكد من القراءة المباشرة من `ContentResolver.openInputStream` بدون تحميل الملف في `ByteArray` في الـ RAM لمنع `OutOfMemoryError`.
- [ ] **إصلاح `HTTP 400` للمفاتيح البايظة في `SmartApiPool`:** فحص كود الخطأ `API_KEY_INVALID` مع `HTTP 400` (مش `401` بس) عشان المفتاح الغلط ياخد Block فوراً.

## 🟠 أولوية عالية (P1): هندسة الكود والـ Edge Cases التقنية

حاجات بتضمن ثبات التطبيق تحت الضغط وتمنع مشاكل خفية:

- [ ] **تأمين حذف ملفات Google Files API عند الإلغاء:** تنفيذ طلب الحذف داخل `finally` مع `withContext(NonCancellable)` عشان الـ Cancellation ميوقفش المسح.
- [ ] **حذف الصور اليتيمة عند تعديل رسالة (Edit):** التأكد إن مسح الرسائل اللاحقة عند عمل Edit لرسالة قديمة بيمسح ملفات صورها من `files/chat-images` زي ما بيحصل عند حذف المحادثة كلها.
- [ ] **منع الصدى (Echo Cancellation) في الـ Live Voice:** استخدام `AudioSource.VOICE_COMMUNICATION` وتفعيل `AcousticEchoCanceler` لمنع المايك من التقاط صوت Gemini وإيقافه.
- [ ] **أداء الـ Streaming مع Room و Compose:** تجنب الكتابة في Room مع كل Token (التخزين في `StateFlow` والكتابة عند الانتهاء/الإلغاء/دورياً)، ومنع إعادة رسم الـ Markdown بالكامل مع كل حرف.
- [ ] **حماية `SmartApiPool` من الـ Race Conditions:** تأمين اختيار الحساب وتحديث الـ Health بـ `Mutex`، وحفظ الـ Cooldowns الطويلة محلياً عشان متضيعش مع ريستارت التطبيق، وإضافة **Exponential Backoff** للـ `429` المتكررة.
- [ ] **إدارة الصوت والـ Cache في الـ TTS:** طلب `AudioFocus`، إيقاف الصوت عند فصل السماعة (`ACTION_AUDIO_BECOMING_NOISY`)، ومسح أي ملفات WAV متبقية في فولدر الـ TTS cache عند فتح التطبيق (تحسباً للكراش).
- [ ] **دعم HEIC/HEIF على API 23–27:** توفير Fallback preview لأن فك تشفير HEIC الأصلي في أندرويد بدأ من API 28.
- [ ] **ضبط توقيت Pacific مع التوقيت الصيفي (DST):** التأكد من استخدام `ZoneId.of("America/Los_Angeles")` مع Core Library Desugaring لـ API 23.

## 🟡 أولوية متوسطة (P2): المعمارية والاختبارات (هتفرق جداً في الإنترفيو)

حاجات تنقل الكود لمستوى Senior واضح لأي Tech Lead:

- [ ] **تفكيك `MyAiApp.kt` وإضافة طبقة `ViewModel`:** استخراج الـ State والـ Coroutines لـ ViewModels واضحة (`ChatViewModel`، `LiveSessionViewModel`، `SettingsViewModel`) بـ `StateFlow` و UDF عشان الـ Configuration Changes والـ Testability.
- [ ] **تنظيم الـ Packages:** نقل ملفات الـ UI المتبعترة في الـ Root (`ModelSettingsPanel`، `ModelUsagePanel`، `SelectionPickers`، `ChatMarkdownRenderer`) لجوه `ui/` مقسمة حسب الـ Feature، ونقل `ChatMarkdownParser` و `TtsAudioPlayer` لباكدجات مناسبة.
- [ ] **فصل الـ Manual DI في `AppContainer`:** تجميع بناء الـ Repositories والـ Clients بعيد عن `MainActivity` و `MyAiApp`.
- [ ] **إضافة JVM Unit Tests لـ `SmartApiPool` و `ModelUsageTracker`:** اختبار الـ Round-robin، الـ Cooldowns، الـ `Retry-After`، وتصفير اليوم بتوقيت باسيفيك باستخدام Fake Clock.
- [ ] **التأكد من `exportSchema = true` و `MigrationTestHelper`:** ضمان اختبار المسارات `1 → 2` و `2 → 3` أوتوماتيكياً.

## 🟢 أولوية تحسينية (P3): تجربة الاستخدام (UX) وتوفير الكوتا

إصلاحات سريعة بتحسّن استخدام التطبيق اليومي بشكل ملحوظ:

- [ ] **إصلاح النص القديم في دايالوج تحليل الصوت:** قراءة اسم الموديل والكوتا ديناميكياً من `ModelCapabilityRegistry` بدل كتابة نصوص ثابتة بتقدم.
- [ ] **تفعيل زر حذف حساب الـ API في الـ UI:** ربط ميثود الحذف الموجودة بالفعل في `SecureApiAccountRepository` بزرار + Confirmation في شاشة الإعدادات.
- [ ] **تقليل استهلاك كوتا استخراج الذاكرة (Memory Extraction):** استخدام موديل خفيف (زي Flash-Lite) بدل نفس الموديل التقيل بتاع الشات، وإدخال الـ `usageMetadata` بتاعته في إجمالي التوكنز، وتمرير عناوين الذكريات الموجودة لمنع الاقتراحات المكررة.
- [ ] **رفع سقف الـ Output Tokens الافتراضي:** رفع الحد عن `2,048` (مثلاً `4,096` أو `8,192`) أو إتاحة Presets في الإعدادات عشان الردود العربية والكود متتقطعش.
- [ ] **تنظيف الـ Markdown قبل الـ TTS:** إزالة الرموز واختصار الـ Code blocks قبل إرسال النص للـ TTS عشان الصوت يطلع طبيعي وتوفر كوتا.
- [ ] **تقليل إزعاج رسائل التأكيد:** إضافة خيار "Don't ask again" لرسائل التأكيد (الصور / TTS)، وإضافة Confirmation قبل مسح الرسائل اللاحقة عند عمل Edit.
- [ ] **حسم وضع الذاكرة في الـ Backup:** إما إدخال `memories` في ملف الـ ZIP أو النص صراحة في الـ UI/README إنها مستبعدة، وتوضيح إن الـ Import بيعمل "Merge as new copies".

## 🔵 تلميع الريبو والـ CI/CD والـ README (P4): الواجهة للبورتفوليو والـ CV

مجهود قليل بس تأثيره ضخم على أول انطباع لأي حد يفتح الريبو:

- [ ] **إضافة Gradle Wrapper (`gradlew`):** تشغيل `gradle wrapper --gradle-version 8.13` ورفعه عشان أي مطور يشغّل المشروع بأمر واحد.
- [ ] **إضافة ملف `LICENSE`:** اختيار رخصة واضحة (مثل MIT أو Apache 2.0) وذكرها في آخر الـ README.
- [ ] **فصل CI للـ PRs عن الـ Release Signing:** خلي الـ Unit tests و `assembleDebug` يشتغلوا في Job مستقل عن الـ Signing Secrets عشان الـ Forks والـ PRs متفشلش.
- [ ] **إضافة Screenshots / GIF و Badges في أعلى الـ README:** 3–4 لقطات للشات بـ Markdown وجداول، الـ Live Voice، الـ Smart Pool، وإعدادات الموديل + شارات CI/Kotlin/Compose/API 23+.
- [ ] **تخفيف التكرار وتنسيق الـ README:**
  - إبراز القيمة المضافة في أول سطر (BYOK + خصوصية محلية + تحكم لكل موديل).
  - إزالة تكرار نقاط الخصوصية والموداليتي (تجميعها في قسم Security بس).
  - وضع الموديلات الـ `Catalog only` جوه `<details>` مقفولة وتخفيف نبرة جملة *"Do not confuse..."*.
  - توضيح سبب قصر الـ Creativity Presets على Gemma، واستبدال رقم النسخة الثابت بـ Release Badge.
  - نقل قواعد `Project maintenance` إلى ملف `CONTRIBUTING.md`.

## 💡 أفكار للإصدارات الجاية (Backlog / v0.5+)

مش عيوب دلوقتي، لكنها إضافات ترفع التطبيق ليفل أعلى مستقبلاً:

- [ ] ضغط وتصغير تلقائي للصور الكبيرة قبل الإرسال (مثلاً max 2048px).
- [ ] تمرير ملخص أو آخر كام رسالة كـ Context مبدئي للـ Live Voice + خيار `ForegroundService` لو الشاشة قفلت.
- [ ] اختيار صوت الـ TTS من الإعدادات بدل تثبيت `Kore`، وإمكانية اختيار/تبديل الموديلات المخصصة للصوت لتفادي الـ Deprecation.
- [ ] البحث في نص الرسائل بالكامل باستخدام **Room FTS4/FTS5**، ونسخ إعدادات/Personas بين الموديلات.

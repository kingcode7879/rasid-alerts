# تطور تطبيق «راصد الإعلانات» عبر النسخ (1.1.1 ← 1.7.7، محدّث بالنسخ 1.6.0–1.7.5)

تحليل فقط، بأدوات: `aapt2 dump badging/permissions/xmltree`، و`apksigner verify --print-certs -v`، وjadx 1.5.2 (`--no-res`) مفككة في `versions/<version>/sources/com/ali/rasidalerts/`. لم تُلمس ملفات APK الأصلية.
عدد الكلاسات = ملفات Java تطبيقية عليا في حزمة `com.ali.rasidalerts` باستثناء `R.java` المولّد (الكلاسات الداخلية/المجهولة داخل الملفات لا تُعدّ منفصلة). أسطر الكود = أسطر المخرجات المفككة باستثناء `R.java`، تقريبية للمقارنة فقط.
الحزمة ثابتة طوال الخط: `com.ali.rasidalerts`، والاسم «راصد الإعلانات»، و`minSdk=26` و`targetSdk=34` و`compileSdk=34` في **كل** النسخ. لا مكتبات خارجية في أي نسخة: كل الاستيرادات `android.*`/`java.*`/`org.json`/`com.ali.rasidalerts` فقط، و`classes.dex` واحد دائمًا.

## 1) جدول النسخ

| النسخة | versionCode | حجم APK (بايت) | حجم classes.dex | كلاسات تطبيقية | أسطر مفككة ≈ | أذونات |
|---|---|---|---|---|---|---|
| 1.1.1 | 3 | 41,630 | 60,216 | 8 | 2,017 | 7 الأساسية |
| 1.2.0 | 4 | 45,726 | 70,040 | 8 | 2,402 | 7 الأساسية |
| 1.4.0 | 6 | 49,822 | 78,684 | 10 | 2,626 | 7 الأساسية |
| 1.4.1 | 7 | 49,822 | 78,920 | 10 | 2,636 | 7 الأساسية |
| 1.4.2 | 8 | 53,918 | 81,540 | 10 | 2,713 | 7 الأساسية |
| 1.4.3 | 9 | 53,918 | 82,112 | 10 | 2,754 | 7 الأساسية |
| 1.5.0 | 10 | 164,839 | 91,472 | 10 | 3,240 | 7 الأساسية |
| 1.5.1 | 11 | 164,839 | 92,988 | 10 | 3,305 | 7 الأساسية |
| 1.5.2 | 12 | 164,839 | 94,596 | 11 | 3,388 | 7 الأساسية |
| 1.6.0 | 17 | 82,391 | 142,492 | 14 | — | 8 (مع USE_EXACT_ALARM) |
| 1.6.1 | 18 | 86,641 | 144,492 | 14 | — | 8 |
| 1.6.2 | 19 | 152,259 | 146,928 | 15 | — | 8 |
| 1.6.3 | 20 | 86,641 | 146,024 | 15 | — | 8 |
| 1.6.4 | 21 | 389,895 | 148,416 | 15 | — | 8 |
| 1.6.5 | 22 | 86,641 | 146,024 | 15 | — | 8 |
| 1.6.6 | 23 | 98,929 | 168,748 | 17 | — | 8 |
| 1.6.7 | 24 | 103,025 | 178,476 | 18 | — | 8 |
| 1.6.8 | 25 | 103,025 | 180,588 | 18 | — | 8 |
| 1.6.9 | 26 | 107,121 | 189,236 | 19 | — | 8 |
| 1.7.1 | 28 | 119,409 | 221,232 | 22 | — | 8 |
| 1.7.2 | 29 | 119,409 | 220,948 | 22 | — | 8 |
| 1.7.3 | 30 | 119,409 | 232,820 | 22 | — | 8 |
| 1.7.4 | 31 | 127,601 | 247,104 | 23 | — | 8 |
| 1.7.5 | 32 | 127,601 | 248,408 | 23 | — | 8 |
| 1.7.6 | 33 | 127,601 | 248,796 | 23 | 9,473 | 7 + `USE_EXACT_ALARM` |
| 1.7.7 | 34 | 127,601 | 251,964 | 24 | 9,562 | 7 + `USE_EXACT_ALARM` |

الأذونات السبع الأساسية (ثابتة من 1.1.1 إلى 1.5.2): `INTERNET`، `POST_NOTIFICATIONS`، `FOREGROUND_SERVICE`، `FOREGROUND_SERVICE_SPECIAL_USE`، `RECEIVE_BOOT_COMPLETED`، `WAKE_LOCK`، `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. أُضيف `USE_EXACT_ALARM` بحلول 1.6.0 (مع `AlarmReceiver`)، أي داخل الفجوة الصغيرة بين 1.5.2 (code 12) و1.6.0 (code 17). أسطر النسخ 1.6.0–1.7.5 لم تُدرج لأن مخرجات jadx لها تتضمن تفريغ تعليمات للدوال الفاشلة يجعل العد غير قابل للمقارنة المباشرة؛ حجم dex هو المؤشر الموثوق هنا.
ملاحظات على الملفات: ملف «1.4» المرفوع هو فعليًا 1.4.0 بـversionCode=6 (الرقم في اسم الملف لا يطابق دائمًا)؛ ونسختا 1.5.2 المرفوعتان متطابقتان بالهاش فعلًا. تساوي حجم APK في أزواج/ثلاثيات (1.4.0=1.4.1، 1.4.2=1.4.3، 1.5.0=1.5.1=1.5.2، 1.7.6=1.7.7) رغم اختلاف dex سببه حشو محاذاة zip، لا تطابق المحتوى. فجوات مفقودة من السلسلة بعد الدفعتين الجديدتين: versionCode 5 (≈1.3.x)، و13–16 (بين 1.5.2 و1.6.0)، و27 (≈1.7.0 بين 1.6.9 و1.7.1). النسخ المكررة بالهاش: 1.5.2 أربع نسخ مرفوعة متطابقة، و1.6.7 نسختان، و1.7.3 نسختان، و1.7.6 المرفوعة مطابقة لنسخة حزمة التسليم.

أسماء الكلاسات لكل مرحلة:
- **1.1.1 و1.2.0 (8):** AppVersion, BootReceiver, Listing, ListingFilter, ListingParser, MainActivity, MonitorEngine, MonitorService.
- **1.4.0–1.5.1 (10):** الثمانية + EditionImageClassifier, RecentListings.
- **1.5.2 (11):** العشرة + CheckScheduler.
- **1.6.0–1.6.1 (14):** كلاسات 1.5.2 ناقص EditionImageClassifier زائد AlarmReceiver, CheckHealth, UiTheme, UrlPolicy.
- **1.6.2–1.6.5 (15):** +CodeGate.
- **1.6.6 (17):** +PrivateVaultActivity, VaultLogic. **1.6.7–1.6.8 (18):** +VaultStore. **1.6.9 (19):** +SellerMessage.
- **1.7.1–1.7.3 (22):** +AiKeyStore, AiSellerMessage, GeminiClient. **1.7.4–1.7.5 (23):** +ListingActions.
- **1.7.6 (23):** AiKeyStore, AiSellerMessage, AlarmReceiver, AppVersion, BootReceiver, CheckHealth, CheckScheduler, CodeGate, GeminiClient, Listing, ListingActions, ListingFilter, ListingParser, MainActivity, MonitorEngine, MonitorService, PrivateVaultActivity, RecentListings, SellerMessage, UiTheme, UrlPolicy, VaultLogic, VaultStore (خرج EditionImageClassifier).
- **1.7.7 (24):** كلاسات 1.7.6 + EmptyListingsState.

مكونات manifest: حتى 1.5.2 نشاط واحد + خدمة أمامية (نوع specialUse) + مستقبِل إقلاع، و`allowBackup=true`، و`usesCleartextTraffic=false`. في 1.6.0: أُضيف مستقبِل WATCHDOG وصار `allowBackup=false`؛ في 1.6.1 أُضيف `networkSecurityConfig` مع `res/raw/amazon_root_ca1.pem`؛ في 1.6.6 أُضيف نشاط الخزنة الثاني. من 1.6.6 حتى 1.7.7 المكونات ثابتة.

## 2) ما دخل/خرج في كل مرحلة

- **1.1.1 → 1.2.0** (نفس الكلاسات، +~385 سطرًا): وصف الإعلان وتفاصيله — `ListingParser.parseAdDescription` (JSON/og:description)، و`MonitorEngine.fetchDescription/findListing/saveDescription` مع تخزين الأوصاف، وشاشة تفاصيل في MainActivity (`openDetails/closeDetails/loadDescription`، `onNewIntent/handleListingIntent`)، و`Listing.descriptionText/notificationBody/notificationLine`. خرج `MonitorEngine.fetchBitmap` (صورة الإشعار)؛ بقي تنزيل الصور داخل MainActivity مدمجًا في موضع الاستدعاء.
- **1.2.0 → 1.4.0** (+EditionImageClassifier, RecentListings): تصنيف الإصدارات (فات/سليم/برو) — `ListingFilter` قفز 98→221 سطرًا (`classifyEdition/classifyModelNumber/classifyTitle/resolveEdition/editionMatches/isAgeAllowed/isStillAgeAllowed`)، و`MonitorEngine.editionMask/setEditionMask/classifyImage/loadClassifications/trimStoredListings/pruneDescriptions`، وخانات اختيار الإصدارات في الواجهة. `EditionImageClassifier` مجرد هيكل (stub) يعيد 0 دائمًا حتى حذفه. توسّع نمط العمر في ListingParser (ثوانٍ/الآن/إنجليزي «x ago/yesterday»).
- **1.4.0 → 1.4.1** (تغيير صغير جدًا، ~34 سطر فرق): إضافة «أمس/امس/قبل لحظات» لنمط العمر فقط عمليًا.
- **1.4.1 → 1.4.2**: قفل تخزين `STORAGE_LOCK` ومزامنة التصنيفات المخزنة (`syncStoredClassifications`)، و`RecentListings.visible/addUnique`، و`displayEdition` بدل `effectiveEdition`.
- **1.4.2 → 1.4.3**: فصل `checkNow()` إلى غلاف يقفل بـ`CHECK_LOCK` الجديد + `checkNowLocked()` (انظر §4)، وترتيب الأحدث/الأطزج في RecentListings (`sortNewestFirst/addFreshest/isFresher`).
- **1.4.3 → 1.5.0 — قفزة الحجم ليست مكتبة**: لا كلاس جديد ولا حزمة خارجية؛ الفرق الكودي في MainActivity فقط (1100→1586 سطرًا: إعادة تصميم واجهة، ألوان جديدة، صفحة رئيسية وبطاقات إصدارات). سبب قفزة APK من 53,918 إلى 164,839 هو أربع صور PNG مخزنة دون ضغط مجموعها 106,263 بايت: `hero_phone.png` (60,573) و`device_pro.png` (17,804) و`device_slim.png` (15,074) و`device_fat.png` (12,812) في `res/drawable-nodpi-v4/`، تُستخدم في الواجهة وبطاقات الإصدارات. dex نفسه نما باعتدال (82,112→91,472).
- **1.5.0 → 1.5.1**: MainActivity فقط (1586→1651 سطرًا، قصّ زوايا/تعديلات واجهة).
- **1.5.1 → 1.5.2** (+CheckScheduler): جدولة الفحص انتقلت من MonitorService إلى `CheckScheduler` (75 سطرًا: `startPeriodic/execute/isRunning/shutdownNow` على ScheduledExecutorService)، وتعديلات مصاحبة في MonitorEngine/MonitorService.
- **1.5.2 → 1.6.0** (فجوة code 13–16، قفزة كبيرة): خرج EditionImageClassifier وصور PNG الأربع، ودخل AlarmReceiver (مع USE_EXACT_ALARM) وCheckHealth وUiTheme (الوضع الليلي) وUrlPolicy (سياسة روابط حراج/الصور). توسع MonitorEngine كثيرًا (حظر/تهدئة، فائض الإعلانات overflow، محاولات الوصف، إشعارات عامة، interruptIfStuck) وListingFilter (مطابقة المدينة وتصنيف أدق) وListingParser، وظهرت `downloadImageBytes` كدالة مستقلة في MainActivity، وصار `allowBackup=false`. وانتقل التوقيع هنا أو في الفجوة قبلها إلى مفتاح الإصدار (انظر §3).
- **1.6.0 → 1.6.1**: دخل `amazon_root_ca1.pem` + `network_security_config.xml`، ودوال أخطاء الشهادة/الجلب الودودة في CheckHealth.
- **1.6.1 → 1.6.2 — قفزة الحجم صورة لا مكتبة**: دخل CodeGate وبطاقة إدخال كود في MainActivity، وصورة `code_image.jpg` بحجم 64,806 بايت تظهر عند إدخال الكود الصحيح؛ لذلك قفز APK إلى 152,259 بينما dex نما قليلًا فقط.
- **1.6.2 → 1.6.3**: حُذفت صورة الكود ومسار عرضها وبقي CodeGate وبطاقة الإدخال؛ عاد الحجم إلى 86,641 وdex إلى 146,024 (نفس حجم dex في 1.6.5).
- **1.6.3 → 1.6.4 — أكبر نسخة**: عادت صورة الكود أكبر (195,392 بايت) مع صوت `code_sound.mp3` (105,188 بايت) يُشغَّل عند فتحها؛ APK ‏389,895 بايت وdex ‏148,416 فقط، فالقفزة وسائط لا كود ولا مكتبات.
- **1.6.4 → 1.6.5**: حُذفت الصورة والصوت ومسار عرضهما مرة أخرى؛ بقي CodeGate في الكود حتى 1.7.7.
- **1.6.5 → 1.6.6**: دخلت الخزنة الخاصة: PrivateVaultActivity + VaultLogic، ونشاط ثانٍ في manifest.
- **1.6.6 → 1.6.7**: دخل VaultStore وتوسعت الخزنة (تصدير للمعرض وتنزيل الكل وانتهاء الصلاحية).
- **1.6.7 → 1.6.8**: توسع ListingFilter بصيغ بحث PS5 (`ps5SearchQueries/allPs5SearchQueries/isGenericConsoleCandidate`)؛ لا كلاس جديد.
- **1.6.8 → 1.6.9**: دخل SellerMessage (رسالة البائع الجاهزة دون ذكاء اصطناعي بعد).
- **1.6.9 → 1.7.1** (فجوة code 27 ≈1.7.0): دخل الذكاء الاصطناعي لرسالة البائع: AiKeyStore + AiSellerMessage + GeminiClient وبطاقة إعدادات في MainActivity.
- **1.7.1 → 1.7.2**: تعديلات AiSellerMessage وSellerMessage فقط. **1.7.2 → 1.7.3**: تحليل صورة الإعلان في رسالة الذكاء الاصطناعي (`prepareListingImageBase64` وحقائق الصورة) وتعديلات GeminiClient/SellerMessage.
- **1.7.3 → 1.7.4**: دخل ListingActions وسجل المشتريات والإخفاء في MonitorEngine (`markPurchased/hideListing/hiddenKeys/deletePurchase`) وبطاقة المشتريات في الواجهة.
- **1.7.4 → 1.7.5**: صفحة إعدادات ذكاء اصطناعي مستقلة (`openAiSettings/closeAiSettings/buildAiEntryCard`) وتعديلات AiKeyStore.
- **1.7.5 → 1.7.6**: إصلاح صفحة إعدادات الذكاء الاصطناعي (قياس التخطيط) وتعديلات صغيرة متفرقة؛ لا كلاس جديد.
- **1.7.6 → 1.7.7**: +EmptyListingsState (73 سطرًا) وتعديل MainActivity فقط (2602→2618 سطرًا)؛ بقية الكلاسات متطابقة في المخرجات المفككة.

## 3) التوقيع

ليست كلها بنفس المفتاح — مفتاحان عبر الخط، وكل نسخة بموقّع واحد، وتوقيع v2+v3 (لا v1 فعليًا رغم وجود META-INF في القديمة):

- **1.1.1 حتى 1.5.2** (كل النسخ القديمة التسع): `CN=Android Debug, O=Rasid Alerts, C=SA`، بصمة شهادة SHA-256:
  `6bc67676ba9e2afa89b7ca8294263ccf616fb5436dfb76e9c934b009ea987ce1`
- **1.6.0 حتى 1.7.7** (كل النسخ الخمس عشرة الجديدة والأحدثتين): `CN=Rasid Alerts, O=Ali, C=SA`، بصمة SHA-256:
  `c8876330a575ef574023612aba3e9ce80208086e2f7fdbdc84844aa27998e779`

أي إن الانتقال من مفتاح debug إلى مفتاح الإصدار حدث بين 1.5.2 (code 12) و1.6.0 (code 17)؛ النسخ الوسيطة code 13–16 مفقودة فلا يمكن تضييق النقطة أكثر من ذلك من الملفات المتاحة. وبالتالي لا يمكن الترقية فوق تثبيت 1.5.2 أو أقدم بأي نسخة 1.6.0 فأحدث دون إلغاء التثبيت (اختلاف توقيع)، بينما كل الترقيات من 1.6.0 إلى 1.7.7 نظيفة بنفس المفتاح.

## 4) الدوال الصعبة على jadx

### checkNow / checkNowLocked في MonitorEngine
- **1.1.1 و1.2.0**: لا توجد `checkNowLocked`؛ الدالة `public synchronized Result checkNow()` وفكّها jadx **بنجاح كامل** (~95 سطرًا مفككًا: 1.1.1 الأسطر 85–179، 1.2.0 الأسطر 93–187). لا أي دالة فاشلة في النسختين.
- **1.4.0**: بقيت `checkNow()` لكنها صارت **تفشل** في التفكيك (995 تعليمة dex) — أول فشل في الخط، تزامن مع دخول تصنيف الإصدارات.
- **1.4.1**: فاشلة (1,024 تعليمة). **1.4.2**: فاشلة (1,262 تعليمة، مع STORAGE_LOCK).
- **1.4.3**: انفصلت إلى `checkNow()` (غلاف قفل صغير مفكك بنجاح) + `checkNowLocked()` الفاشلة (1,257 تعليمة).
- **1.5.0 و1.5.1**: `checkNowLocked` فاشلة بنفس الحجم تمامًا (1,257 تعليمة) — لم يتغير منطق الفحص في إعادة تصميم 1.5.
- **1.5.2**: فاشلة (1,418 تعليمة).
- **1.6.0 حتى 1.7.7**: فاشلة في كل النسخ الخمس عشرة، ونمت مع توسع الفحص (في 1.7.7 نحو 2,283 تعليمة منفذة في dex الأصلي). الغلاف `checkNow()` نفسه مفكك ويستخدم ReentrantLock و`interruptIfStuck`.

### downloadImageBytes في MainActivity
- **غير موجودة بهذا الاسم قبل 1.6.0**: في النسخ القديمة كان تنزيل الصورة مدمجًا في موضع الاستدعاء (`HttpURLConnection` + `BitmapFactory.decodeStream` في 1.1.1–1.4.3، ثم قراءة بايتات + `decodeByteArray` مع خيارات تصغير مدمجة في 1.5.2)، وفُكّ بنجاح.
- **1.6.0 حتى 1.7.7**: ظهرت كدالة مستقلة `downloadImageBytes(String)` و**تفشل** في التفكيك في كل هذه النسخ، رغم صغرها نسبيًا — الفشل نمط تحكم/استثناءات لا حجم. مستدعياتها مفككة وتوضح العقد: تعيد `byte[]` أو null عند الفشل، مع فحص UrlPolicy عند كل توجيه.

### بقية الدوال الفاشلة (لاكتمال الصورة)
- 1.5.2: `CheckScheduler.isRunning()` فقط إضافة إلى checkNowLocked.
- من 1.6.0 حتى 1.7.7: نفس خمس دوال فاشلة دائمًا: checkNowLocked، downloadImageBytes، وثلاث في CheckScheduler (`isRunning/isPeriodicActive/isBusy` بعد توسع الجدولة في 1.6.0). لا دوال فاشلة أخرى في أي نسخة مدروسة.

## 5) ملاحظات تساعد إعادة بناء 1.7.7 بأمانة

1. **لا مكتبات إطلاقًا في أي مرحلة** — إعادة البناء Java صرف على إطار أندرويد (min 26/target 34/compile 34) هي الأصل التاريخي، لا تبسيطًا.
2. **الموارد قليلة ومحددة**: أيقونة + أيقونة إشعار + `amazon_root_ca1.pem` + `network_security_config.xml` + strings/theme. صور 1.5.x (hero/device) **حُذفت** بحلول 1.6.0 فلا تُعاد؛ وغيابها يفسر لماذا 1.7.7 (127,601) أصغر من 1.5.2 (164,839) رغم dex أكبر. وصورة/صوت CodeGate في 1.6.2/1.6.4 حُذفا في 1.6.5 فلا يُعادان أيضًا.
3. **التوقيع**: مفتاح إصدار 1.6.0–1.7.7 (`c88763…e779`) مختلف عن مفتاح debug حتى 1.5.2؛ أي إعادة بناء موقعة بمفتاح آخر لن تُرقّي فوق 1.7.7 المثبتة — يلزم مفتاح الإصدار الأصلي للترقية، أو إلغاء تثبيت.
4. **أصعب دالتين لهما أسلاف مفككة**: منطق `checkNow` الأصلي مقروء كاملًا في 1.1.1/1.2.0 (~95 سطرًا) قبل أن يتضخم ويفشل من 1.4.0؛ يصلح مرجعًا لفهم الهيكل (قنوات، تنبيهات، حفظ) لا لنسخ سلوك 1.7.7 الذي نما إلى 4,167 تعليمة. و`downloadImageBytes` (279 تعليمة) عقدها واضح من مستدعياتها المفككة ومن أسلافها المدمجة في 1.5.2.
5. **الدوال الفاشلة الخمس في 1.7.7 هي كل ما يحتاج إصلاحًا يدويًا**؛ ثلاث منها (CheckScheduler) أجسامها ظاهرة في تعليقات jadx. بقية الكلاسات الـ24 مفككة، مع الانتباه لتحذيرات WARN في MainActivity/MonitorEngine/PrivateVaultActivity عند النقل الحرفي.
6. **ثوابت عبر الخط كله** يمكن الوثوق بها في إعادة البناء: الحزمة، الأذونات السبع (+USE_EXACT_ALARM في 1.7)، خدمة أمامية specialUse بنفس وصف subtype، `usesCleartextTraffic=false`. المتغير الوحيد في manifest بين القديم و1.7: `allowBackup` صار false وأُضيف networkSecurityConfig ونشاط الخزنة ومستقبِل WATCHDOG.
7. **EditionImageClassifier كان هيكلًا فارغًا** (يعيد 0) من 1.4.0 حتى حذفه بحلول 1.6.0 — لا منطق تصنيف صور مفقودًا يجب استرجاعه؛ تصنيف الإصدارات نصي في ListingFilter منذ 1.4.0.
8. بعد وصول نسخ 1.6.0–1.7.5 صار ترتيب ظهور الميزات معروفًا بدقة (المنبه الدقيق وUrlPolicy بحلول 1.6.0، الشهادة في 1.6.1، CodeGate في 1.6.2، الخزنة في 1.6.6–1.6.7، SellerMessage في 1.6.9، الذكاء الاصطناعي بحلول 1.7.1، ListingActions في 1.7.4). المجهول المتبقي: code 5 و13–16 و27 فقط.

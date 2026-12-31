# تغییرات (CHANGELOG)

قالب بر پایه‌ی [Keep a Changelog](https://keepachangelog.com/fa/) و نسخه‌گذاری semver.

---

## v1.2.6 — بستن باقی‌ماندهٔ دیزاین + بدهی فنی + تست منطق تازه

### دیزاین (چهار مورد باقی‌مانده)
- **چیپ‌های ژانر** در ویرایش تگ (`FlowRowSuggestionChips`، دو ردیف بدون وابستگی
  به API تازهٔ FlowRow) — لمس = نوشتن در فیلد ژانر.
- **دکمهٔ «بازگردانی»** در هدر ویرایش تگ → `TagEditorViewModel.resetFields()`
  که تگ‌ها و کاور را دوباره از فایل می‌خواند و ویرایش‌های ذخیره‌نشده را دور می‌ریزد.
- **کارت انتخاب سرویس ترجمه**: MyMemory و Google (ذخیره در DataStore،
  `translate_provider`)؛ `parseGoogleResponse` آرایهٔ تودرتو را به هم می‌چسباند.
- **پیش‌نمایش خط‌به‌خط** (اصلی | ترجمه) در صفحهٔ ترجمه با دو ستون اسکرول‌شدنی.

### بدهی فنی
- `Id3TagRepository.writeTags` حذف شد: هیچ فراخوانی در تولید نداشت و مسیر
  خطرناک File API (حذف/rename فایل اصلی) بود. مسیر درست `Mp3TagWriter` است.
- فیلدهای موازی `progress` / `currentPositionMs` / `totalDurationMs` از
  `PlayerState` حذف شدند؛ تنها منبع حقیقت `PlayerProgress` + فلو `vm.progress` است
  (پس `skipPrevious` هم به `_progress.value.positionMs` نگاه می‌کند).
- منطق فیلتر کتابخانه به `internal object LibraryFilters` منتقل شد تا در JVM
  تست شود (کلاس ViewModel در واحد تست قابل ساختن نیست).

### تست‌ها (۵۴ → ۸۰، بدون خطا)
- `TranslationStorageTest`: مسیر فایل `.tr.lrc`، `buildTranslationContent`،
  `mergeTranslations` (زمان دقیق / نزدیک‌ترین تا ۵۰۰ms / تطبیق ترتیبی وقتی
  تعداد برابر است / حفظ ترجمهٔ ازقبل‌موجود / sidecar خالی یا نامعتبر)،
  ارتقای آدرس کاور و ردّ عبارت خالی بدون تماس با شبکه.
- `LibraryFiltersTest`: هر شش چیپ فیلتر + ژانر case-insensitive + جست‌وجو در
  عنوان/خواننده/آلبوم + شمارش‌های `LibraryState`.
- `Id3TagRepositoryTest`: به‌جای تست `writeTags`، سه تست با MP3 ساخته‌شده در تست
  (۱۲ فریم MPEG-1 Layer III): کاور بعد از بازنویسی تگ‌ها **واقعاً در فایل می‌نشیند**
  و با `readCover` برمی‌گردد، `clearCover` آن را پاک می‌کند، و بازنویسی تگ بدون
  دست‌زدن به کاور، تصویر قبلی را حفظ می‌کند.

## v1.2.5 — پنج فیچر باقی‌مانده‌ی دیزاین

### ۱) نمایش تمام‌صفحهٔ ترانه (`FullLyricsScreen`) — قبلاً وجود نداشت
- سه حالت: **کارائوکه** (خط فعال بزرگ‌تر/روشن‌تر با هاله و اسکرول خودکار)،
  **اسکرول** (فهرست پیوسته با highlight)، **صفحه‌ای** (یک خط در هر صفحه با کشیدن افقی)
- لمس هر خط = پخش از همان زمان (`PlayerViewModel.seekToMs`)
- هدر با نام/خواننده، دکمهٔ ترجمه و ویرایش ترانه، و **مینی‌پلیر چسبان** پایین
  (نوار پیشرفت ۳px گرادیانی با لمس + قبلی/پخش/بعدی)
- مسیر ناوبری جدید `full_lyrics`؛ تب پلیر در این صفحه روشن می‌ماند

### ۲) ویرایش کاور آلبوم
- `Id3TagRepository.readCover` + پارامترهای `coverBytes` / `clearCover` در
  `buildTaggedFile` → فریم **APIC** واقعی روی MP3 نوشته می‌شود
  (`setAlbumImage` / `clearAlbumImage` در mp3agic 0.9.1)
- `Mp3TagWriter.write(..., coverBytes, coverMimeType, clearCover)`
- `CoverSearchRepository`: جست‌وجوی iTunes Search بدون کلید + دریافت نسخهٔ ۶۰۰×۶۰۰
- `TagEditorViewModel`: انتخاب از گالری، جست‌وجوی آنلاین، حذف کاور، و
  کوچک‌کردن تصویر به حداکثر ضلع ۸۰۰px (JPEG q88) قبل از نوشتن در تگ
- `TagEditorScreen`: پیش‌نمایش کاور + سه دکمه + انتخاب از نتایج جست‌وجو

### ۳) منبع ورودی متن ترانه
تب‌های **تایپ / چسباندن / فایل**: چسباندن از کلیپ‌بورد با تشخیص خودکار فرمت LRC،
و خواندن فایل `.lrc`/`.txt` از مدیر فایل (`OpenDocument`).

### ۴) کلید API ترجمه
فیلد کلید (با نمایش/مخفی) در صفحهٔ ترجمه، ذخیره در DataStore
(`translate_api_key`) و ارسال به MyMemory با پارامتر `key` — سهمیهٔ بیشتر.
بدون کلید هم کار می‌کند.

### ۵) پنل تنظیم دقیق در همگام‌سازی
- جابه‌جایی خط انتخاب‌شده: ‎-۵۰۰/-۵۰/-۱۰/+۱۰/+۵۰/+۵۰۰‎ میلی‌ثانیه
- جابه‌جایی **همهٔ خطوط**: ‎-۱s/-۰.۲s/-۵۰/+۵۰/+۰.۲s/+۱s‎ (وقتی کل ترانه با یک فاصله جابه‌جا شده)
- حالت «انتخاب خط» (لمس ردیف = انتخاب به‌جای ثبت زمان)، برگشت آخرین ثبت، و
  چیپ‌های سرعت پخش ۰.۵x تا ۱.۵x

## v1.2.4 — پلیر و کتابخانه طبق دیزاین (HTML ماکاپ)

ماکاپ‌های ارسالی (`پارت یک.html`) مبنای قرار داده شد. پالت رنگ از قبل دقیقاً
یکی بود (`#0D0D12 / #13131A / #1A1A24 / #7C6FE0 / #9D92E8 / #1DB954 / #E05555`)؛
فاصله در کامپوننت‌ها بود که همین نسخه پر کرد:

### پلیر (`PlayerScreen`)
- هدر «در حال پخش» با دکمهٔ دایره‌ای جمع‌شونده + منوی سه‌نقطه (صف / ترجمه / خروجی)
  و میله‌های متحرک هنگام پخش.
- کاور ۲۶۰dp با گوشهٔ ۲۴ و هالهٔ بنفش؛ placeholder گرادیانی `#2A2040 → #1A1030`.
- نام آهنگ + دکمهٔ **علاقه‌مندی** (❤️) که در DataStore ذخیره می‌شود.
- **نوار پیشرفت گرادیانی ۴px با دستگیرهٔ سفید** (لمس = پرش، کشیدن = جابه‌جایی)
  جای `Slider` material که ارتفاع و گوشه‌اش قابل کنترل نبود.
- **بلندی صدا** با `MediaPlayer.setVolume` + ذخیره در تنظیمات (قبلاً اصلاً وجود نداشت).
- چیپ‌های سرعت پخش.
- **کارت پیش‌نمایش ترانه**: خط فعال + دو خط قبل/بعد با ترجمهٔ هر خط؛ نبودِ ترانه
  پیام روشن می‌دهد و با لمس، ویرایشگر ترانه باز می‌شود.

### کتابخانه (`LibraryScreen`)
- عنوان «کتابخانه» + دکمهٔ دایره‌ای «+» (بازخوانی کتابخانه).
- جست‌وجوی pill، چیپ‌های فیلتر: همه / لایریک دارد / ترجمه دارد / بدون لایریک /
  تگ کثیف / علاقه‌مندی‌ها + چیپ ژانرها.
- سه کارت آمار (آهنگ / لایریک / ترجمه) از دادهٔ واقعی همان پوشه.
- ردیف‌های آهنگ با highlight آهنگ در حال پخش + موج متحرک روی بندانگشتی، بج‌ها
  (لایریک / ترجمه / کثیف) و نشان علاقه‌مندی.

### ترجمه‌ها بالاخره ذخیره می‌شوند
`LyricLine.translation` در کد قبلی **هیچ‌وقت پر نمی‌شد** (نه ذخیره، نه خواندن)؛
به همین دلیل هیچ‌جا ترجمه نشان داده نمی‌شد. افزوده شد:
- فایل کمکی `name.tr.lrc` کنار آهنگ (فرمت LRC اصلی خراب نمی‌شود)
- `LyricsRepository.buildTranslationContent` و `mergeTranslations` (تطبیق با زمان
  دقیق، سپس نزدیک‌ترین زمان تا ۵۰۰ms، و در آخر ترتیب خط)
- دکمهٔ «ذخیرهٔ ترجمه روی آهنگ» در صفحهٔ ترجمه
- پلیر و کتابخانه همین فایل را می‌خوانند (فیلتر «ترجمه دارد» و بج ترجمه از همین‌جا)

### بلندی صدا و علاقه‌مندی در DataStore
`AppSettings.volume` و `AppSettings.favorites` + `saveVolume` / `setFavorite`.

## v1.2.3 — پنج ایراد گزارش‌شده‌ی کاربر

گزارش کاربر از روی APK نصب‌شده. چهار مورد رفع شد؛ مورد اول نیاز به تأیید دارد.

### الف) نوار پایین در ترجمه/خروجی/همگام‌سازی ناپدید می‌شد (پرشِ مینی‌پلیر)
نمایش `BottomNav` مشروط به لیست ۵ روت بود؛ روت‌های `translate` / `export` / `sync`
بیرون لیست بودند → نوار پایین حذف و `Scaffold` padding کم می‌شد → مینی‌پلیر و محتوا
جا‌به‌جا می‌شد. ضمناً ترنزیشن `slideIntoContainer(Start/End)` در رابط RTL به‌سمت
راست/پایین می‌لنگید.
رفع: نوار پایین همیشه نمایش داده می‌شود (`currentRoute != null`)، نگاشت تب‌ها طوری
شد که ترجمه/خروجی/همگام زیرمجموعه‌ی تب **پلیر** حساب شوند (قبلاًاشتباه به تنظیمات
نسبت داده شده بود)، و ترنزیشن به کراس‌فید ساده (۱۸۰/۱۴۰ms) تغییر کرد.

### ب) ویرایش تگ: «Done» کیبورد و کیبورد عددی
فیلدها به یک لیفت `TagFieldSpec(key, label, keyboardType)` تبدیل شدند و هر فیلد
`FocusRequester` خودش را دارد:
- `imeAction = Next` برای همه و `Done` برای فیلد آخر
- `onNext` → فوکوس فیلد بعدی، `onDone` → `clearFocus()` و `hide()` کیبورد
- `keyboardType = Number` برای «سال» و «شماره آهنگ» + فیلتر ورودی (فقط رقم، حداکثر ۴ رقم)

### ج) ذخیره‌ی ترانه/LRC روی حافظه‌ی مشترک
`.lrc` و `.txt` در MediaStore ایندکس نمی‌شوند، پس `File.writeText` کنار فایل MP3
روی Android 10+ شکست می‌خورد و هیچ پیامی هم دیده نمی‌شد.
- `MediaWriteGateway.writeTextFile(path, content)` با چهار مرحله: File API (مالکیت/
  all-files) ← بازنویسی آی‌تم MediaStore + دیالوگ اجازه ← **ساخت آی‌تم جدید** با
  `MediaStore.Files.insert(RELATIVE_PATH, DISPLAY_NAME, MIME=text/plain, IS_PENDING)`
  ← درخواست دسترسی «مدیریت همه فایل‌ها»
- `MediaWriteGateway.readTextFile(path)` برای خواندن (File یا ContentResolver)
- `LyricsViewModel` و `SyncViewModel` الان از gateway استفاده می‌کنند و وضعیت
  `pendingConsent` / `pendingSettings` دارند؛ بعد از تایید کاربر ذخیره خودکار تکرار می‌شود
- `ui/components/MediaConsentEffect.kt` — کامپوزبل مشترک برای اجرای
  `StartIntentSenderForResult` و صفحه‌ی تنظیمات دسترسی (در LyricsEditorScreen و SyncScreen)
- `SyncScreen` هیچ‌وقت `syncState.error` را نمایش نمی‌داد → کارت خطا اضافه شد
- `LyricsViewModel.loadTrack` اگر فایل LRC نبود، حالت `isLrcFormat` را از روی متن
  موجود تشخیص می‌دهد (قبلاً همیشه false بود و ذخیره به .txt می‌رفت)
- راهنمای «هنوز آهنگی پخش نمی‌شود» در صفحه‌ی لایریک (`lyrics_no_track_hint`)

### د) تب کتابخانه و پلیر «یکی» بودند
در `onNav` ابتدا `popUpTo(startDestinationId)` و سپس `navigate(screen.route)` اجرا
می‌شد؛ وقتی تب فعلی همان مقصد باشد یک ورودی تکراری روی stack می‌نشست و تجربه
«هر دو تب یک صفحه» را می‌ساخت. رفع: اگر `currentRoute == screen.route` باشد
navigate نمی‌کنیم. همچنین تب «ادیت» حالا اگر آهنگی پخش نباشد اولین ترکی کتابخانه را
به‌عنوان مقصد برمی‌دارد (قبلاً صفحه خالی «اول یک آهنگ انتخاب کن» می‌داد) و آیکون
تب‌ها به `LibraryMusic` (کتابخانه) و `PlayCircleOutline` (پلیر) عوض شد تا قابل
تشخیص باشند + دو deprecated icon حذف شد.

### ه) دکمهٔ «لایریک»
رفتار درست است ولی وقتی آهنگی پخش نشود صفحه خالی می‌ماند (بدون راهنما) و اگر فایل
LRC ساخته‌ی برنامهٔ دیگر باشد خوانده نمی‌شد. با (ج) + راهنمای جدید مشکل Visibility
حل شد. اگر هنوز کلیک تب کار نمی‌کند بگو تا مسیر ناوبری را لاگ کنم.

## v1.2.2 — رفع دو ایراد گزارش‌شده‌ی کاربر

گزارش کاربر بعد از نصب APK: (۱) نوار انتخاب متن (کپی/چسباندن/بریدن/انتخاب همه)
روی فیلدهای ویرایش تگ، هنگام پخش آهنگ **چشمک می‌زند**؛ (۲) تغییرات تگ **روی فایل
اصلی نمی‌نشیند**.

### ۱) چشمک‌زدن نوار انتخاب — علت و رفع
`PlayerViewModel.startProgressTracking()` هر **۲۰۰ms** یک `PlayerState` جدید می‌ساخت
و `TarAnikAppContent` در `MainActivity` کل همان state را `collectAsState()` می‌کرد →
کل `Scaffold` + `NavHost` + صفحه‌ی باز (شامل `OutlinedTextField`ها) ۵ بار در ثانیه
recompose می‌شد و نوار انتخاب متن هر بار re-anchor می‌شد.

رفع: جدا کردن stateهای پرفرکانس از state اصلی
- `PlayerProgress(positionMs, durationMs, percent)` → `PlayerViewModel.progress`
- `KaraokeState(lines, activeIndex)` → `PlayerViewModel.karaoke`
- تیکر پیشرفت فقط `_progress` را آپدیت می‌کند؛ `activeKaraokeIndex` فقط وقتی خط
  ترانه واقعاً عوض می‌شود تغییر می‌کند (نه هر ۲۰۰ms)
- `PlayerState` و stateهای جدید `@Immutable` شدند تا Compose بتواند skip کند
- `PlayerScreen` و `SyncScreen` now `vm.progress` را جدا collect می‌کنند؛
  `MainActivity` دیگر با هر تیک recompose نمی‌شود

### ۲) ذخیره نشدن روی فایل اصلی — علت و رفع
`writeTags()` این کار را می‌کرد: ساخت `file.mp3.tmp` **در همان پوشه‌ی Music**،
`source.delete()` و `renameTo()`. با scoped storage (Android 10+ و targetSdk 34)
این کار روی فایلی که برنامه‌ی دیگری ساخته مجاز نیست، پس نوشتن بی‌صدا شکست می‌خورد.
همچنین `WRITE_EXTERNAL_STORAGE` اصلاً در manifest نبود (برای Android 8/9 لازم است).

رفع:
- `Id3TagRepository.buildTaggedFile(path, tags, outFile)` — ساخت فایل آماده در هر
  مسیر نوشتنی (بدون وابستگی به حافظه‌ی مشترک)؛ منطق اعمال تگ در `applyTags()` مشترک شد
- `data/util/MediaWriteGateway.kt` — نوشتن از راه `ContentResolver.openOutputStream(uri,"w")`
  روی آی‌تم MediaStore؛ در صورت نبود مالکیت:
  • Android 11+: `MediaStore.createWriteRequest` → دیالوگ اجازه‌ی ویرایش سیستمی
  • Android 10: `RecoverableSecurityException.userAction`
  • فایلِ ایندکس‌نشده/اندروید ≤9: File API (و در صورت نیاز `MANAGE_EXTERNAL_STORAGE`)
  و در پایان `MediaScannerConnection.scanFile` تا MediaStore بیات نماند
- `data/repository/Mp3TagWriter.kt` — ساخت فایل موقت در **cacheDir** (همیشه نوشتنی) و
  تحویل به gateway؛ نتیجه به شکل `Saved | NeedEditConsent | NeedAllFilesAccess | Error`
- `TagEditorViewModel` + `TagEditorScreen`: اجرای دیالوگ با
  `StartIntentSenderForResult` و تلاش خودکار بعد از تایید کاربر، و `StartActivityForResult`
  برای صفحه‌ی تنظیمات دسترسی
- `AndroidManifest.xml`: `WRITE_EXTERNAL_STORAGE (maxSdkVersion 28)` +
  `MANAGE_EXTERNAL_STORAGE` + `xmlns:tools`

### ۳) پلیر چپ‌به‌راست شد
خواسته‌ی کاربر: جهت پلیر LTR باشد (با زبان فارسی، کل رابط RTL است و نوار پیشرفت
از راست پر می‌شد).
- `PlayerScreen` حالا محتوا را داخل
  `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr)`
  قرار می‌دهد (با بدنه‌ی `PlayerScreenContent`) → اسلایدر از چپ پر می‌شود و
  چیدمان کنترل‌ها مثل پلیرهای استاندارد است
- `MiniPlayer` در `MainActivity` هم همین پیچ LTR را گرفت (کاور چپ، متن وسط، پخش راست)
- متن ترانه (KaraokeSection) عمداً داخل `LayoutDirection.Rtl` نگه داشته شد تا
  فارسی‌نویسی و علائم سجاوندی به‌هم نریزد

### شناخته‌شده‌ی باقی‌مانده
ذخیره‌ی فایل `.lrc` (ویرایش ترانه/همگام‌سازی) همان مشکل دسترسی را دارد و هنوز با
File API می‌نویسد — در مرحله‌ی بعد به همین gateway منتقل می‌شود.

## v1.2.1 — رفع شکست `minifyReleaseWithR8`

**خطای CI (run #37، گام `Build Release APK`):**
```
ERROR: app/proguard-rules.pro:22:16: R8: Expected field or method name
> Task :app:minifyReleaseWithR8 FAILED
```
علت: **اشتباه خودم در rules** — `-keepclassmembers class kotlinx.coroutines.** { volatile **; }`
نشان‌گذاری ProGuard برای فیلد `**` نیست؛ باید `<fields>` باشد. این یک خطای گرامری است و
فقط در بیلد ریلیز (جایی که R8 اجرا می‌شود) بروز می‌کند؛ به همین دلیل debug APK ساخته شد
و ریلیز نه.

- رفع: `volatile <fields>;` در خط ۲۲
- افزودن `-dontwarn` برای تایپ‌هایی که فقط در rules نام برده شده‌اند و در کلاسه‌پث نیستند:
  `com.google.protobuf.**`، `android.support.v4.media.**`، `androidx.media.**`،
  `dagger.hilt.android.internal.managers.ComponentSupplier`، `javax.annotation.**`،
  `org.jetbrains.annotations.**`، `org.slf4j.**`
- workflow: گام ریلیز تا وقتی `RELEASE_KEYSTORE_BASE64` تنظیم نشده `continue-on-error` است
  (APK unsigned روی گوشی نصب نمی‌شود، پس قرمز شدن pipeline بی‌معناست). با تنظیم secret
  همان گام دوباره سخت‌گیر می‌شود. `Report release status` و `Upload Release APK` با
  `if: always()`.
- وضعیت run #37: `taranik-debug` = 16.9MB ✅ · `test-results` ✅ · `lint-report` ✅ · ریلیز ❌


## v1.2.0 — رفع شکست CI (lint + منابع ریلیز)

### Fixed
- `mergeReleaseResources` روی CI با `AAPT: error: file failed to compile` می‌مرد.
  علت: همه‌ی ۱۰ فایل آیکون لانچر خراب بودند — ۸ فایل یک PNG ناقص (بدون IEND،
  خطای PIL: «broken data stream») و ۲ فایل `mipmap-xxxhdpi` صفر بایت.
  با تولید دوباره‌ی آیکون‌ها در سایزهای درست (۴۸/۷۲/۹۶/۱۴۴/۱۹۲، مربع + دایره) رفع شد
  و `./gradlew mergeReleaseResources` محلی سبز شد.
- `lintAnalyzeDebug` روی runner با `InvocationTargetException` بدون پیام کرش می‌کرد:
  مقادیر حافظه‌ی `gradle.properties` برای ماشین ۲ گیگابایتی توسعه تنظیم شده بود
  (`-Xmx1024m -XX:MaxMetaspaceSize=320m`). به مقادیر مناسب CI (`2600m / 1024m`) تغییر کرد.
- workflow: ساخت APK دیباگ قبل از تست/لینت اجرا می‌شود تا کرش لینت دیگر artifact را از بین نبرد.
- `.gitattributes` برای باینری‌کردن تصویر/فونت/jar/keystore (پیشگیری از خراب‌شدن دوباره‌ی PNG).

## v1.2.0 — مرحله‌ی اصلاح ۳ (localization، تست، امضا، پاک‌سازی)

### Added
- منابع رشته‌ای کامل (`res/values/strings.xml`) + ترجمه‌ی انگلیسی (`res/values-en/strings.xml`).
- `LanguageStore` (SharedPreferences) و `LocaleHelper` تا تنظیم «زبان» واقعاً اعمال شود؛
  تغییر زبان با `recreate()` روی Activity نشانه‌دهی می‌شود.
- ۱۶ تست جدید برای `LyricsRepository` (پارس/ذخیره/round-trip LRC) و ۱۰ تست برای `TextQuality`.
- `keystore.properties` اختیاری برای امضای `assembleRelease` (در نبودش بیلد نمی‌شکند).
- مستندات راست‌نام در `README.md` (چه چیزی کار می‌کند و چه چیزی نه).

### Changed
- `SettingsRepository` زبان را از `LanguageStore` می‌خواند (کلید DataStore حذف شد).
- `SettingsScreen` و `MainActivity` از `stringResource` استفاده می‌کنند.
- `proguard-rules.pro`: حذف `keep` سراسری روی Compose (اندازه‌ی APK) و قواعد Retrofit/OkHttp
  بدون dependency مربوطه؛ افزودن قواعد Parcelize، Hilt و Media.
- `gradle.properties`: حذف `android.enableJetifier` (نیازی نیست)، تنظیم حافظه برای بیلد CI.
- `lint { abortOnError = true }` تا خطاهای لینت نادیده نمانند.

### Fixed
- تست `fieldLabel` که فقط `assertNotNull(repo)` بود و چیزی را بررسی نمی‌کرد.
- `LyricsRepositoryTest` که در آخرین کامیت حذف شده بود، برگشت.

---

## v1.2.0 — مرحله‌ی اصلاح ۲ (P1)

### Fixed
- همه‌ی دسترسی‌های دیسک از نخ اصلی به `Dispatchers.IO` منتقل شد (ID3 read/write،
  خ/و فایل LRC و TXT، فهرست بکاپ) — علت ANR و فریز UI.
- `SyncViewModel.loadLyrics` دیگر زمان‌های LRC را پاک نمی‌کند.
- `SyncScreen` خطوط را با زمان‌های موجود به صفحه‌ی همگام‌سازی می‌دهد.
- ترجمه: پارس JSON با `org.json`، تکه‌تکه‌کردن متن بلند (سقف ۴۵۰ کاراکتر MyMemory)،
  ترجمه‌ی خط‌به‌خط LRC با حفظ برچسب زمانی، نمایش پیشرفت، مدیریت خطای شبکه.
- `ExportViewModel`: زمان پایان در ASS/VTT از لیست فیلترشده گرفته می‌شود (قبلاً اشتباه بود).
- `shareFile` فایل واقعی را به‌اشتراک می‌گذارد (قبلاً فقط ۸۰۰ کاراکتر پیش‌نمایش).
- `QueueBottomSheet` پارامتر بی‌استفاده‌ی `repeatMode` را واقعاً نمایش می‌دهد.
- `TrackRepository.invalidateCache()` کش منبع (MediaStore) را هم باطل می‌کند.

### Added
- `MediaSessionCompat` در `PlayerService`: کنترل از صفحه‌قفل، هدفون و بلوتوث
  (`onPlay/onPause/onSkipToNext/onSkipToPrevious/onStop`) + همگام‌سازی متادیتا و وضعیت.
- انتخاب «پوشه‌های اسکن» در تنظیمات و اعمال آن روی کتابخانه.
- بخش پشتیبان‌گیری در تنظیمات (ساخت/فهرست/بازیابی/حذف) — `BackupManager` قبلاً هیچ‌جا صدا زده نمی‌شد.

### Removed
- dependency های بی‌استفاده‌ی `androidx.media3:media3-session` و `media3-exoplayer`
  (پروژه از `MediaPlayer` استفاده می‌کند).

---

## v1.2.0 — مرحله‌ی اصلاح ۱ (P0)

### Fixed
- **نوتیفیکیشن:** دکمه‌های قبلی/پخش-توقف/بعدی به `PlayerViewModel` وصل شدند
  (`PlayerService.callback` + اکشن‌های سرویس). قبلاً فقط آیکون عوض می‌شد.
- **تم:** `MainActivity` داخل `TarAnikTheme` قرار گرفت؛ تم روشن پیاده و رنگ‌های
  معنایی (`Bg/Surface/TextPrimary/…`) به‌جای ۳۰+ رنگ hardcode در ۸ صفحه نشست.
- **فونت:** تایپوگرافی وزیرمتن سراسری شد (قبلاً UI با Roboto رندر می‌شد).
- **بکاپ:** `createBackup()` روی `Flow` بی‌پایان collect می‌کرد و هرگز برنمی‌گشت → `first()`.
- **ID3v1:** شاخه‌ی `hasId3v1Tag()` کد مرده داشت و هیچ چیز ذخیره نمی‌شد؛ حالا فایل
  به ID3v2.4 مهاجرت می‌کند و ذخیره می‌شود. `lyrics` هم نوشته می‌شود.
- **ویرایش آهنگ اشتباه:** صفحه‌ی تگ از `currentTrack` پلیر می‌خواند، نه آهنگ انتخابی
  کتابخانه؛ حالا ترک انتخابی به `TagEditorViewModel.loadTrack()` داده می‌شود.
- **صفحات دسترس‌ناپذیر:** `Translate` و `Export` روت ناوبری گرفتند (از پلیر و لیریک).
- **کریش کتابخانه:** ستون `genre` در `MediaStore.Audio.Media` برای API 26–29 وجود ندارد؛
  projection مشروط و خواندن ایمن ستون‌ها شد (قبلاً `IllegalArgumentException`).
- `hasLyric` و `tagClean` هرگز مقدار نمی‌گرفتند (بجها همیشه نادرست) → محاسبه در ریپازیتوری.
- درخواست زمان‌اجرای `POST_NOTIFICATIONS` اضافه شد (اجازه نوتیفیکیشن در اندروید ۱۳+).
- `calculateCacheSize()` هرگز صدا زده نمی‌شد؛ حالا هنگام ورود به تنظیمات محاسبه می‌شود.
- پخش دو‌بار skip نمی‌شود (منطق only در ViewModel) و `prepare()` همگام نبود (async).
- `saveLyrics` در حالت LRC تایم‌استمپ‌ها را از بین می‌برد → پارسر LRC اضافه شد.
- چیدمان MiniPlayer و `BottomNav` از هم جدا شد (overlap داشت) و عنوان کتابخانه
  با `Color.Transparent` نامرئی بود.
- نسخه‌ی اپ از ۶ جای مختلف به یک منبع (`BuildConfig.VERSION_NAME`) رسید.

### Changed
- `MediaStoreDataSource` کش کوتاه‌مدت دارد؛ `getAllFolders()` و `getTracksByFolder()`
  دیگر هر کدام یک اسکن کامل MediaStore انجام نمی‌دهند (۳ اسکن → ۱).
- فیلتر طول آهنگ از ۳۰ ثانیه به ۱۰ ثانیه کاهش یافت (آهنگ‌های کوتاه حذف نشوند).
- الگوی «تگ کثیف» از `[.*]` و `.com|.net|.org` (که نقطه را wildcard می‌فهمید) به الگوهای
  دقیق و مشترک در `TextQuality` تبدیل شد.
- ژانر: خواندن و نوشتن هر دو بر پایه‌ی `genreDescription` (قبلاً `toInt()` و ناسازگار).

---

## نسخه‌ی پایه (قبل از این اصلاحات)

وضعیت اعلام‌شده در `README` قدیمی با کد هم‌خوان نبود: نوتیفیکیشن فقط ظاهری کار می‌کرد،
تم و فونت ساخته‌شده ولی متصل‌نشده بودند، بکاپ بی‌حرکت می‌ماند، و دو صفحه در ناوبری نداشت.

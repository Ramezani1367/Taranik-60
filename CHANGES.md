# تغییرات (CHANGELOG)

قالب بر پایه‌ی [Keep a Changelog](https://keepachangelog.com/fa/) و نسخه‌گذاری semver.

---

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

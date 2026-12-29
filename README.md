# ترانیک (TarAnik)

پلیر موسیقی فارسی برای اندروید — Kotlin و Jetpack Compose.

- **بسته:** `com.tranik.app`
- **حداقل اندروید:** ۸٫۰ (API 26) — **هدف:** API 34
- **نسخه فعلی:** ۱٫۲٫۰ (versionCode 2)

---

## قابلیت‌های واقعاً کارکرده

| قابلیت | وضعیت | توضیح |
|---|---|---|
| پخش موسیقی | ✅ | `MediaPlayer` در سرویس پس‌زمینه، آماده‌سازی غیرهمگام |
| نوتیفیکیشن کنترل‌ها | ✅ | دکمه‌های قبلی/پخش/بعدی به منطق پخش وصل‌اند |
| کنترل از صفحه‌قفل و هدفون | ✅ | `MediaSessionCompat` + فیلتر `MEDIA_BUTTON` |
| نمایش متن آهنگ در نوتیفیکیشن | ✅ | خط فعال LRC + ترجمه (در صورت وجود) |
| کاور آلبوم | ✅ | خوانده از MediaStore و بهینه‌سازی سایز (۲۵۶px) |
| ویرایش تگ ID3 | ✅ | خواندن/نوشتن ID3v2.4؛ فایل‌های فقط-ID3v1 به ID3v2 مهاجرت می‌کنند |
| شناسایی تگ نامرتب | ✅ | الگوهای دقیق (برچست، لینک، «added by»، …) با پیشنهاد پاک‌سازی |
| ویرایش LRC | ✅ | ذخیره با حفظ برچسب‌های زمانی `[mm:ss.xx]` |
| همگام‌سازی دستی | ✅ | ثبت زمان خط‌ها + Undo تا ۵۰ مرحله + تنظیم زمان ± |
| ترجمه | ✅ | سرویس MyMemory (غیرAI)؛ خط‌به‌خط برای LRC با حفظ زمان‌بندی |
| خروجی زیرنویس | ✅ | SRT / LRC / ASS / VTT / TXT در پوشه‌ی Downloads |
| اشتراک‌گذاری فایل | ✅ | فایل واقعی خروجی با `FileProvider` |
| تم تاریک/روشن/سیستم | ✅ | `LightColorScheme` و رنگ‌های معنایی؛ بدون رنگ hardcode در UI |
| فونت وزیرمتن | ✅ | تایپوگرافی سراسری Compose |
| زبان فارسی/انگلیسی | 🟡 | همه‌ی صفحات UI از `values`/`values-en` خوانده و Locale همگام اعمال می‌شود؛ پیام‌های ViewModel هنوز فارسی hardcode‌اند |
| پوشه‌های اسکن | ✅ | انتخاب پوشه در تنظیمات و اعمال روی کتابخانه |
| پشتیبان‌گیری | ✅ | ساخت/فهرست/بازیابی/حذف فایل JSON تنظیمات |
| تست واحد | ✅ | ۵۴ تست سبز (`testDebugUnitTest`) |
| CI | ✅ | lint + test + assembleDebug + assembleRelease |

### هنوز انجام‌نشده / محدودیت‌های آگاهانه

- ترجمه **هوش مصنوعی نیست**؛ از `api.mymemory.translated.net` استفاده می‌کند (بدون کلید، سقف درخواست دارد).
- کاوری از اینترنت **دانلود نمی‌شود**؛ فقط کاور MediaStore. گزینه‌ی «دانلود خودکار کاور» در تنظیمات صرفاً ذخیره می‌شود.
- کنترل **جلوی صفحه‌قفل** به شکل MediaSession است؛ قفل‌شکستن و رفتار کامل سیستم‌مدیا تست دستگاه واقعی می‌خواهد.
- جهت چیدمان (RTL) به‌صورت سراسری آینه نشده است؛ ترجمه‌ی انگلیسی با همان چیدمان فعلی نمایش داده می‌شود.
- پیام‌های خطا/وضعیت در `ui/viewmodel/*.kt` هنوز رشته‌ی فارسی درون‌کد هستند (برای محلی‌سازی‌شان
  باید `Context` یا یک `StringProvider` به ViewModel تزریق شود).
- `res/values/strings.xml` رشته‌های UI را پوشش می‌دهد؛ رشته‌های بلااستفاده با `./gradlew lintDebug`
  گزارش می‌شوند.
- ویرایش تگ نیاز به دسترسی نوشتن روی فایل دارد؛ در اندروید ۱۰+ ممکن است برای فایل‌های خارج از پوشه‌ی اپ رد شود (پیام خطا نمایش داده می‌شود).

---

## ساخت پروژه

پیش‌نیاز: **JDK 17** و **Android SDK 34** (build-tools 34.0.0).

```bash
# ۱) ساخت دیباگ
./gradlew assembleDebug
# خروجی: app/build/outputs/apk/debug/app-debug.apk

# ۲) تست‌ها
./gradlew testDebugUnitTest --rerun-tasks
# گزارش: app/build/reports/tests/testDebugUnitTest/index.html

# ۳) لینت
./gradlew lintDebug
# گزارش: app/build/reports/lint-results-debug.html
```

### امضای نسخه‌ی ریلیز

APK ریلیز باید امضا شود تا نصب شود. یک `keystore` بسازید:

```bash
keytool -genkeypair -v -keystore taranik-release.keystore \
  -alias taranik -keyalg RSA -keysize 2048 -validity 10000
```

سپس `keystore.properties` را در ریشه‌ی پروژه بسازید (این فایل **نباید** به گیت‌هاب برود):

```properties
storeFile=taranik-release.keystore
storePassword=…
keyAlias=taranik
keyPassword=…
```

اگر فایل موجود نباشد، `assembleRelease` بی‌خطا اجرا می‌شود اما APK **امضانشده** تولید می‌کند.

---

## ساختار کد

```
app/src/main/java/com/tranik/app/
├── MainActivity.kt          ناوبری، تم، مجوزها، MiniPlayer
├── data/
│   ├── model/Models.kt      Track / Folder / LyricLine / DirtyTag
│   ├── source/              MediaStoreDataSource (کوئری امن + کش)، LanguageStore
│   ├── repository/          Track / Id3Tag / Lyrics / Settings
│   ├── backup/BackupManager.kt
│   └── util/TextQuality.kt  تشخیص مشترک تگ نامرتب
├── di/AppModule.kt
├── service/PlayerService.kt نوتیفیکیشن سفارشی + MediaSession
└── ui/
    ├── theme/               Theme.kt (رنگ/تم) و Type.kt (تایپوگرافی وزیرمتن)
    ├── viewmodel/           یک VM برای هر صفحه (BaseViewModel → خطای سراسری)
    ├── screens/             Library / Player / TagEditor / LyricsEditor /
    │                        Sync / Translate / Export / Settings
    └── components/          QueueBottomSheet
```

### نکات فنی مهم

- **ستون `genre`:** در API ۳۰ به جدول audio اضافه شد؛ چون `minSdk = 26` است، فقط در نسخه‌های پشتیبان‌شده درخواست و به‌صورت ایمن خوانده می‌شود (وگرنه `IllegalArgumentException` می‌داد).
- **فونت‌ها:** فایل‌های `app/src/main/res/font/vazirmatn_*.ttf`؛ در نبود آن‌ها اسکریپت `./download_font.sh` دانلود می‌کند.
- **خطای سراسری:** `BaseViewModel.errorHandler` / `reportError` و `globalError` که در `MainActivity` به `Snackbar` وصل است.
- **نخ‌ها:** تمام کار دیسک (ID3، LRC، بکاپ، MediaStore) روی `Dispatchers.IO` انجام می‌شود.

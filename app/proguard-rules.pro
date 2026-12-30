# ══════════════════════════════════════════════════════════════
#  TarAnik ProGuard / R8 rules
#  نکته: Compose و AndroidX خودشون consumer rules دارند؛ keep سراسری
#  روی آن‌ها فقط اندازه‌ی APK را زیاد می‌کند و اینجا حذف شده است.
# ══════════════════════════════════════════════════════════════

# ========== Mp3agic (ID3 Tag Library) ==========
# کلاس‌های این کتابخانه با reflection/parse باینری کار می‌کنند
-keep class com.mpatric.mp3agic.** { *; }
-dontwarn com.mpatric.mp3agic.**

# ========== Hilt ==========
-dontwarn dagger.hilt.**
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ComponentSupplier { *; }

# ========== Coroutines ==========
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    # نشانه‌گذاری صحیح فیلد در ProGuard: <fields> (نه **)
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# ========== DataStore (protobuf-based preferences) ==========
# protobuf در این پروژه روی کلاس‌ها نیست؛ فقط از کرش R8 هنگام resolve این تایپ جلوگیری می‌کند
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn com.google.protobuf.**

# ========== AndroidX entry points ==========
-keep class androidx.startup.** { *; }

# ========== Parcelize ==========
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ========== Media session / notifications ==========
# android.support.v4.* ممکن است در کلاسه‌پث نباشد (کتابخانه‌ی قدیم). keep بی‌ضرر است
# و dontwarn نگه می‌دارد R8 آن را خطای ریلیز نکند.
-keep class android.support.v4.media.session.** { *; }
-dontwarn android.support.v4.media.**
-dontwarn androidx.media.**

# ========== Models (JSON backup round-trip) ==========
-keepclassmembers class com.tranik.app.data.model.** {
    <init>(...);
    *** getX();
    void setX(...);
}

# ========== General ==========
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable
-keep public class * extends java.lang.Exception

# خطاهای R8 مربوط به کتابخانه‌های حذف‌شده نباید بیلد را بشکند
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
# تایپ‌هایی که فقط در rules بالا نام برده شده‌اند و در برنامه موجود نیستند
-dontwarn dagger.hilt.android.internal.managers.ComponentSupplier
-dontwarn javax.annotation.**
-dontwarn org.jetbrains.annotations.**
-dontwarn org.slf4j.**

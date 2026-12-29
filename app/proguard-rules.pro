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
    volatile **;
}
-dontwarn kotlinx.coroutines.**

# ========== DataStore (protobuf-based preferences) ==========
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}

# ========== AndroidX entry points ==========
-keep class androidx.startup.** { *; }

# ========== Parcelize ==========
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ========== Media session / notifications ==========
-keep class android.support.v4.media.session.** { *; }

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

# خطاهای R8 related به کتابخانه‌های حذف‌شده نباید بیلد را بشکند
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

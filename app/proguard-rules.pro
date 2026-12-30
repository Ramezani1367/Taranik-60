# ========== Mp3agic (ID3 Tag Library) ==========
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
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# ========== DataStore ==========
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

-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn dagger.hilt.android.internal.managers.ComponentSupplier
-dontwarn javax.annotation.**
-dontwarn org.jetbrains.annotations.**
-dontwarn org.slf4j.**

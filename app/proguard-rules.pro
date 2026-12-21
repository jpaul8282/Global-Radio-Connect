# =====================================================================
# World Radio Translator — R8 / ProGuard Security & Deserialization Rules
# =====================================================================

# Preserve source file names & line numbers for obfuscated crash traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# --- Security Hardening: Strip verbose/debug logs in release builds ---
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# --- Firestore Models & Firebase Serialization ---
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.data.model.** {
    public <init>(...);
    *;
}
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}

# --- Firebase AI Logic & App Check ---
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }

# --- Jetpack Credential Manager & Google Identity ---
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# --- Retrofit & Moshi JSON Codegen ---
-keepattributes AnnotationDefault
-dontwarn retrofit2.**
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keep interface com.example.data.remote.RadioBrowserApi { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
    @com.squareup.moshi.Json <methods>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(...);
}

# --- Security & App Check Helpers ---
-keep class com.example.security.** { *; }

# --- OkHttp & Kotlin Coroutines ---
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# --- Jetpack Media3 ExoPlayer & MediaSession ---
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.session.** { *; }
-dontwarn androidx.media3.**


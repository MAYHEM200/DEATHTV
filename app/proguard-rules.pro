# DEATH TV R8 / ProGuard Rules
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep Media3 / ExoPlayer & OkHttpDataSource
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep app data models & providers
-keep class com.xupertv.androidtv.data.model.** { *; }
-keep class com.xupertv.androidtv.data.profile.** { *; }
-keep class com.xupertv.androidtv.data.jam.** { *; }
-keep class com.xupertv.androidtv.data.download.** { *; }
-keep class com.xupertv.androidtv.data.provider.InstalledAddon { *; }

# Keep Android TV integration & Broadcast/Service components
-keep class com.xupertv.androidtv.tv.** { *; }
-keep class com.xupertv.androidtv.MainActivity { *; }

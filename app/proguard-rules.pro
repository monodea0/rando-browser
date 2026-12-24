# GeckoView
-keep class org.mozilla.** { *; }
-dontwarn org.mozilla.**

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp & Jsoup
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class org.jsoup.** { *; }

# Sniffer & App
-keep class com.example.universalplayer.sniffer.** { *; }

# Desktop JVM / compile-only annotations referenced by transitive libraries
-dontwarn java.beans.**
-dontwarn org.yaml.snakeyaml.**
-dontwarn org.jspecify.annotations.**

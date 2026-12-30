# Keep domain models for reflection / serialization safety
-keep class com.rezkamodern.domain.model.** { *; }

# Keep Room database implementations & entities
-keep class com.rezkamodern.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep WorkManager worker and download foreground service
-keep class com.rezkamodern.data.download.DownloadWorker { *; }
-keep class com.rezkamodern.data.download.DownloadForegroundService { *; }

# Keep PlayerLaunchArgs
-keep class com.rezkamodern.player.PlayerLaunchArgs { *; }

# Keep AppUpdater
-keep class com.rezkamodern.data.update.** { *; }

# Keep OkHttp / Okio / Jsoup / annotations warnings quiet
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.jsoup.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Keep Media3 classes used dynamically
-keep class androidx.media3.** { *; }

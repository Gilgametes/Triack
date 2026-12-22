# Keep Retrofit & kotlinx.serialization models
-keepattributes Signature
-keepattributes *Annotation*

-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Apollo Kotlin
-keep class com.triack.app.data.remote.anilist.graphql.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

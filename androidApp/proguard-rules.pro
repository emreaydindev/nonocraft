# R8 keep rules for the release build. Most libraries ship consumer rules (Ktor, Koin, RevenueCat,
# Play services, Firebase); these cover what reflection or serialization still needs.

# Keep line numbers for readable crash stack traces; hide the source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization: keep generated serializers and the companion lookups of @Serializable classes.
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    static ** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.neilb.nonocraft.**$$serializer { *; }

# Ktor: engine discovery and debug helpers referenced but not present on Android.
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn io.ktor.util.debug.**

# Koin resolves by KClass; ViewModels and modules are referenced directly, nothing reflective to keep.

# WorkManager 2.7 (pulled in by play-services-ads) builds its Room database by reflection
# (`WorkDatabase_Impl`); R8 full mode removed the constructor and the release build crashed at start.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

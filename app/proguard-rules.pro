# kotlinx.serialization: serializers are looked up through generated companions.
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.miz.alitheiasread.**$$serializer { *; }
-keepclassmembers class com.miz.alitheiasread.** {
    *** Companion;
}
-keepclasseswithmembers class com.miz.alitheiasread.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Retrofit service interfaces are instantiated through dynamic proxies.
-keep,allowobfuscation interface com.miz.alitheiasread.network.OpenLibraryService
-keep,allowobfuscation,allowshrinking class kotlinx.serialization.json.** { *; }

# OkHttp warns about optional platform integrations that are absent.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

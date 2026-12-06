# ProGuard / R8 rules for Familia Segura GPS (Production Release)

# Preserve line numbers for Crashlytics / Play Console stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep WebView JavascriptInterface bridge for fallback OpenStreetMap
-keepclassmembers class com.example.ui.components.MapWebInterface {
    @android.webkit.JavascriptInterface <methods>;
    public *;
}

# Keep Domain & Firestore DTO models for reflection/serialization
-keep class com.example.data.model.** { *; }
-keep class com.example.data.subscription.** { *; }

# Keep Room entities & converters
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }

# Moshi & Retrofit
-dontwarn javax.annotation.**
-keepclasseswithmembers class * {
    @com.squareup.moshi.* <methods>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }

# RevenueCat Purchases SDK
-keep class com.revenuecat.purchases.** { *; }
-dontwarn com.revenuecat.purchases.**

# Google Maps & Play Services
-keep class com.google.android.gms.maps.** { *; }
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement

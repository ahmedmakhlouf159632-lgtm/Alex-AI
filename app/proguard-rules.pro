# Preserve source file and line number info for Play Console crash symbolication
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations

# Keep classes/members annotated with @Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve Firestore POJO/document models & field names for automatic serialization
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** { *; }
-keepattributes *Annotation*

# Preserve Google Play Billing Client AIDL & listener callbacks
-keep class com.android.billingclient.api.** { *; }

# Preserve Jetpack Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Preserve Firebase Firestore & Firebase AI serialization/reflection helpers
-keepclassmembers class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.ai.** { *; }


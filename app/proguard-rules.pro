# Kinoteka ProGuard / R8 Rules

# Keep Room entities & DAOs
-keep class ua.kinoteka.app.data.local.** { *; }

# Keep Firebase Firestore & Auth models
-keepattributes Signature, InnerClasses, EnclosingMethod
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-dontwarn io.grpc.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil
-dontwarn coil.**

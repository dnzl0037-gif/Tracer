# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,*Annotation*

# Keep Tracer Firestore & remote models
-keep class com.example.data.remote.** { *; }
-keepclassmembers class com.example.data.remote.** { *; }

# Keep AndroidX Credential Manager & Google Identity Services classes
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }


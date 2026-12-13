# Aggressive R8 Obfuscation & Anti-Reverse-Engineering Rules
-repackageclasses 'o'
-allowaccessmodification
-overloadaggressively
-optimizationpasses 3
-mergeinterfacesaggressively

# Strip all android.util.Log calls in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int i(...);
    public static int w(...);
    public static int d(...);
    public static int e(...);
    public static int wtf(...);
}

# Keep front-facing license/auth/security/update modules cleanly addressable
-keep class com.example.license.** { *; }
-keep class com.example.auth.** { *; }
-keep class com.example.update.** { *; }
-keep class com.example.security.** { *; }

# Keep TDLib JNI and API model classes
-keep class org.drinkless.tdlib.** { *; }
-keepclassmembers class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

# Aggressive R8 Obfuscation & Anti-Reverse-Engineering Rules
-repackageclasses 'o'
-allowaccessmodification
-overloadaggressively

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

# Keep realistic decoy packages visible in DEX as misdirection
-keep class com.example.license.** { *; }
-keep class com.example.auth.** { *; }
-keep class com.example.update.** { *; }

# Keep TDLib JNI and API model classes
-keep class org.drinkless.tdlib.** { *; }
-keepclassmembers class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

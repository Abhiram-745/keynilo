# The C++ bridge finds these methods by name.
-keep class app.safetykeyboard.detect.NativeLlama { *; }

# Readable stack traces in Play Console. The mapping file is uploaded with the bundle.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# No message text in logs, and no debug logging at all in a release build.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# What Clerk's server answers with. Retrofit reads these types from the methods. R8 throws away the ones that no code looks into,
# such as the answer to deleting an account, and then that call stops the app.
-keep,allowobfuscation class com.clerk.api.network.model.** { *; }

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

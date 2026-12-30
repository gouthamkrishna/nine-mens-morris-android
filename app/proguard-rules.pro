# Preserve ViewModel zero-arg constructor instantiated via reflection by ViewModelProvider
-keepclassmembers class com.ninemensmorris.app.ui.GameViewModel {
    public <init>();
}

# Preserve ThemeMode enum names used for SharedPreferences serialization
-keepclassmembers enum com.ninemensmorris.app.ui.theme.ThemeMode {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Strip debug log calls in release builds if any are introduced later
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

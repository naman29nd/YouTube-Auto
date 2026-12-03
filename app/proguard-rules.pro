# Keep Android WebView JavaScript bridge methods
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Shizuku UserService AIDL & reflection-invoked constructors/methods
-keep class com.example.youtubeauto.ShizukuShellService { *; }
-keep class com.example.youtubeauto.IUserService { *; }
-keep class com.example.youtubeauto.IUserService$* { *; }
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# Keep Navigation3 @Serializable route keys
-keep class com.example.youtubeauto.Main { *; }
-keep class com.example.youtubeauto.*Route { *; }

# Preserve annotations and generic signatures used by Compose / Serialization / CarApp
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

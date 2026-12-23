# Keep Media3 session/player classes used reflectively by the service
-keep class androidx.media3.session.** { *; }
-dontwarn androidx.media3.**

# Keep JNI entry points exported by rust-core (librust_core.so)
-keep class com.kosic.app.backend.scanner.RustMetadata { *; }
-keep class com.kosic.app.backend.dsp.RustAudioBridge { *; }

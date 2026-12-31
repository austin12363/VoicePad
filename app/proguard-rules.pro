# sherpa-onnx JNI classes, methods, fields, and native entry points
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# kotlinx.serialization generated serializers and runtime metadata
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.voicepad.app.**$$serializer { *; }
-keepclassmembers class com.voicepad.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.voicepad.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room entities, DAOs, and database classes
-keep class com.voicepad.app.data.db.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Application and foreground recording service
-keep class com.voicepad.app.VoicePadApplication { *; }
-keep class com.voicepad.app.audio.AudioRecorderService { *; }

# jump3r pure-Java MP3 encoder (we use de.sciss.jump3r.mp3.* directly; lowlevel uses desktop javax.sound)
-dontwarn javax.sound.sampled.**
-dontwarn de.sciss.jump3r.lowlevel.**
-dontwarn de.sciss.jump3r.Main

# llama.cpp Android JNI bridge (optional Gemma 3 270M title generator)
-keep class dev.ffmpegkit.llama.LlamaJNI { *; }
-keep public class dev.ffmpegkit.llama.** { public *; }

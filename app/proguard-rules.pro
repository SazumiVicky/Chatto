-keep class org.signal.libsignal.** { *; }
-dontwarn org.signal.libsignal.**
-keep,includedescriptorclasses class net.zetetic.database.** { *; }
-dontwarn net.zetetic.database.**
-keepattributes *Annotation*,InnerClasses,Signature
-keepclassmembers @kotlinx.serialization.Serializable class com.sazumi.chatto.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sazumi.chatto.**$$serializer { *; }
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**

# Preserve reflective SDK entry points, payloads and JNI bindings.
-keepattributes *Annotation*,Signature,Exceptions,InnerClasses,EnclosingMethod
-keep class com.thingclips.** { *; }
-keep class com.alibaba.fastjson.** { *; }
-keep class javax.jmdns.** { *; }
-keep class chip.** { *; }
-keep class matter.** { *; }
-keepclassmembers class * { public void onEvent*(...); }
-keepclasseswithmembernames class * { native <methods>; }

# Optional Smart Life 7.11.0 AI audio and sweeper integrations absent from the base SDK.
# Recheck these exact references before adopting any extension or upgrading Tuya.
-dontwarn com.thingclips.smart.audioengine.ThingAIModelProviderManager
-dontwarn com.thingclips.smart.audioengine.ThingAudioEngineManager$Builder
-dontwarn com.thingclips.smart.audioengine.ThingAudioEngineManager
-dontwarn com.thingclips.smart.audioengine.ThingVoiceDetectorManager
-dontwarn com.thingclips.smart.audioengine.api.ThingAIModelProviderInterface
-dontwarn com.thingclips.smart.audioengine.api.ThingAudioEngineInterface
-dontwarn com.thingclips.smart.audioengine.api.ThingVoiceDetectorInterface
-dontwarn com.thingclips.smart.audioengine.callback.ThingAudioEngineListener
-dontwarn com.thingclips.smart.audioengine.callback.ThingPlayerListener
-dontwarn com.thingclips.smart.audioengine.callback.ThingVoiceDetectorListener
-dontwarn com.thingclips.smart.avlogger.ThingAvLoggerManager
-dontwarn com.thingclips.smart.avlogger.api.ThingAvLoggerInterface
-dontwarn com.thingclips.smart.cloudstorage.ThingCloudStorageSignatureTools
-dontwarn com.thingclips.smart.mp3codec.ThingMP3CodecManager
-dontwarn com.thingclips.smart.mp3codec.api.ThingMP3DecoderInterface
-dontwarn com.thingclips.smart.mp3codec.entity.AudioParameter
-dontwarn com.thingclips.smart.opus.utils.OpusUtils$Companion
-dontwarn com.thingclips.smart.opus.utils.OpusUtils

# Optional BizBundle analytics and local group execution. Abode schedules cloud
# rules and publishes to individual devices. It does not call either extension.
-dontwarn com.thingclips.smart.api.MicroContext
-dontwarn com.thingclips.smart.api.service.MicroService
-dontwarn com.thingclips.smart.base.utils.ThingNetworkUtils
-dontwarn com.thingclips.smart.statapi.StatService
-dontwarn com.thingclips.smart.utils.NumberUtils

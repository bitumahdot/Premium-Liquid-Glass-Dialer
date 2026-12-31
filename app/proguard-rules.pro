# Compose, Kotlin, and Haze release rules
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,Exceptions,*Annotation*

# Preserve Android Telecom & BroadcastReceiver entry points referenced in manifest
-keep class com.my.dialer.DialerApplication { *; }
-keep class com.my.dialer.DialerAppActivity { *; }
-keep class com.my.dialer.IncomingCallActivity { *; }
-keep class com.my.dialer.telecom.DialerInCallService { *; }
-keep class com.my.dialer.telecom.CallActionReceiver { *; }

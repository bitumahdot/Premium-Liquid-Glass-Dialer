-repackageclasses
-ignorewarnings
-dontwarn
-dontnote
-allowaccessmodification

-keepattributes Signature,InnerClasses,EnclosingMethod,Exceptions,*Annotation*

-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

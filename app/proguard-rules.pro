-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-keep class ru.familybudget.core.** { *; }
-keep class ru.familybudget.app.data.** { *; }

-keep class com.tom_roush.** { *; }
-dontwarn com.tom_roush.**
-dontwarn javax.xml.**
-dontwarn org.apache.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# Hilt LazyClassKeyMap requires distinct class names in optimized releases.
-keep class ru.familybudget.app.** extends androidx.lifecycle.ViewModel { *; }

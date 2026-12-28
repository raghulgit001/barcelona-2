# Keep data models and widget providers safe if minifyEnabled is turned on later
-keep class com.barcelonafc.v2.data.** { *; }
-keep class com.barcelonafc.v2.widget.** { *; }
-keepattributes *Annotation*

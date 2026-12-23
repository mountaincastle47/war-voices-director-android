# Preserve kotlinx.serialization metadata & Compose classes
-keepattributes *Annotation*, Signature
-keepclassmembers class kotlinx.serialization.json.** { *; }

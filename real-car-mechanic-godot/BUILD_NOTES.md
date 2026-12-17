Godot 4.3 Android build pipeline: parser issue corrected; Android CI paths configured for the Godot export templates, Java SDK, Android SDK and debug signing key. APK generation is pending the next CI run.
Android export preset now explicitly targets SDK 33 and includes the CI debug signing configuration.

Removed Gradle-only SDK overrides from the standard Android export preset.

Enabled ETC2/ASTC texture import required by Godot Android export validation.

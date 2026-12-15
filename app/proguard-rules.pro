# Room, Compose and WorkManager ship their own keep rules. Nothing app-specific is reflected on.

# Google sign-in finds its Play services provider by name.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }

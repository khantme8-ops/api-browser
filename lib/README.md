# Vendored libraries

Shizuku API 13.1.5 (dev.rikka.shizuku:api / aidl / shared / provider),
downloaded from Maven Central, classes.jar extracted from each AAR.
Shizuku is open source under the Apache License 2.0:
https://github.com/RikkaApps/Shizuku-API

Used only to list installed apps and read their APK files for analysis
when the user grants Shizuku permission.
The jars are stored as `*.jar.b64` (base64 text) so they can be pushed
through the GitHub connector; `build.sh` decodes them before compiling.

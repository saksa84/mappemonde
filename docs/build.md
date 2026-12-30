# Compilation et installation

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest assembleDebug
.\gradlew.bat installDebug
```

APK debug : `app/build/outputs/apk/debug/app-debug.apk`.

## Régénérer les données (Python 3.10, numpy, shapely 2.1, Microsoft Edge)

```powershell
python -X utf8 tools/download_sources.py
python -X utf8 tools/build_world.py
python -X utf8 tools/build_flags.py
python -X utf8 tools/build_icons.py
```

`tools/raw/flags` doit contenir exactement les drapeaux des pays du jeu : c'est cette liste qui définit les 197 pays.

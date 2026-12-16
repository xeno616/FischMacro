# Fisch Macro
Unofficial Android fishing macro for Fisch (Roblox). Kotlin, no external UI libraries.

## Build without a PC
1. Create a GitHub repo and upload this project (see Termux steps below).
2. Open the Actions tab > "Build APK" > Run workflow. The APK appears under Artifacts.
3. To publish: tag a version (`git tag v1.0.0 && git push --tags`). The APK is attached to a GitHub Release.

Termux upload: `pkg install git unzip`, unzip the project, `cd FischMacro`, `git init && git add . && git commit -m init`, `git branch -M main`, `git remote add origin <repo url>`, `git push -u origin main` (use a GitHub personal access token as the password).

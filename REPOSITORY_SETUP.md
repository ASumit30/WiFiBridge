# Create the repository and build in GitHub Actions — no Android Studio

1. While signed in to GitHub, open https://github.com/new?name=WiFiBridge&description=Open-source%20Android%20Wi-Fi%20sharing%20research%20app
2. Choose owner `ASumit30`, repository name `WiFiBridge`, and **Public** (or Private if you prefer). Do **not** initialize with a README, .gitignore, or license; these are already included here.
3. On any machine with Git installed, from the folder containing `README.md` and `settings.gradle.kts`, run:

```bash
git init -b main
git add .
git commit -m "feat: bootstrap WiFiBridge networking foundation"
git remote add origin https://github.com/ASumit30/WiFiBridge.git
git push -u origin main
```

4. Open the repository's **Actions** tab, click **Android build and tests**, select the newest run, and inspect the logs. If it passes, download `wifibridge-phase1-debug-apk` from Artifacts.
5. Install and inspect the debug APK on an Android device. It reports capabilities; it does not yet share internet.

Do not upload secret keys, phone identifiers, Wi-Fi passwords, or private diagnostic reports. GitHub Actions credentials are GitHub-managed; no personal tokens are required for the workflow shown here.

If you prefer not to install Git, create the empty repo through GitHub's UI and upload the extracted source files preserving folders, including the hidden `.github` directory. CLI push is less error-prone.

# Build ManaStream APK online (no Android Studio required)

This project includes a GitHub Actions workflow at `.github/workflows/android-build.yml`.
GitHub's hosted runner installs JDK/Android SDK/Gradle, builds the debug APK, and attaches it as a downloadable workflow artifact.

## One-time setup
1. Sign in to https://github.com/ (create a free account if needed).
2. Create a new repository named `ManaStream`. A private repository is fine.
3. Choose **Add file → Upload files**.
4. Extract this ZIP on Windows first. Upload the *contents* of the `manastream` folder, including the hidden `.github` folder and its workflow file. If the browser doesn't show `.github`, create `.github/workflows` in GitHub and upload `android-build.yml` there separately.
5. Commit the files to the `main` branch.

## Download the APK
1. Open the repository's **Actions** tab.
2. Select **Build ManaStream APK**.
3. Wait for the workflow to finish with a green check.
4. Open the completed run and download the `ManaStream-debug-apk` artifact.
5. Extract the downloaded artifact ZIP. It contains `app-debug.apk`.

## Install in BlueStacks
1. Start BlueStacks.
2. Drag `app-debug.apk` onto the BlueStacks window, or use **Install APK** in the BlueStacks sidebar.
3. Open ManaStream from the BlueStacks home screen.

## Notes
- This produces a debug APK for testing, not a Play Store release build.
- The app is an early UI/source foundation. CloudStream plugins are not automatically compatible; individual sources still require code/licence/rights review and native porting.
- If the GitHub build fails, open the run, expand the failed step, and share the error log so the project can be corrected.

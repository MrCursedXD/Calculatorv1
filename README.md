# Calculator Vault

A lightweight Android calculator with an optional offline private storage area.

## Build the APK
1. Open the repository's **Actions** tab.
2. Select the latest **Build Android APK** run on the `main` branch.
3. Wait for the run to finish successfully.
4. In **Artifacts**, download `CalculatorVault-debug`.
5. Extract the ZIP and install `app-debug.apk` on your Android phone. Android may ask you to allow installation from the browser or file manager you used.

Every push to `main` starts a build. You can also run the workflow manually using **Run workflow**.

## Current features
- Calculator interface.
- PIN-gated vault screen (demo PIN: `0000`).
- Create encrypted text notes.
- Import files into app-private storage, encrypted with AES-GCM using a key held by Android Keystore.
- No server, account, or cloud upload.

## Current limitations
- Imported files are stored encrypted, but preview and export are not implemented yet.
- The PIN is currently hard-coded as `0000`; it is a demo gate, not a complete account-security system.
- This starter has not undergone a security audit.

## Privacy
Vault content is stored locally in the app's private directory. The app itself remains visible in Android Settings, and its storage usage may be visible. Clearing app data or uninstalling the app can permanently erase vault contents. Do not use this starter to store highly sensitive material.

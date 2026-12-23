# Zero-Backend Google Drive Sync Setup Guide (`SYNC_SETUP.md`)

Triack stores your library, progress history, profile customization, and preferences inside your **own private Google Drive `appDataFolder`**, using pure client-side OAuth 2.0 + PKCE (`S256`). There is zero paid backend server, zero proxy, and zero third-party cloud database.

---

## Step 1: Create a Free Google Cloud Project

1. Open [Google Cloud Console](https://console.cloud.google.com/).
2. Click the project dropdown in the top bar and choose **New Project**.
3. Name it `Triack Personal Sync` (no billing account or payment card required).

---

## Step 2: Enable the Google Drive API (Free Tier)

1. In the left navigation menu, go to **APIs & Services → Library**.
2. Search for **Google Drive API**.
3. Open it and click **Enable**.

---

## Step 3: Configure the OAuth Consent Screen

1. Go to **APIs & Services → Google Auth platform → Branding / Audience** (or **OAuth consent screen**).
2. Choose **External** as the User Type and click **Create**.
3. Fill in:
   - **App name:** `Triack`
   - **User support email:** your Gmail address
   - **Developer contact email:** your Gmail address
4. Under **Scopes**, add:
   - `openid`
   - `profile`
   - `email`
   - `https://www.googleapis.com/auth/drive.appdata` (*See, create, and delete its own configuration data in your Google Drive*)
5. Under **Test users** (while publishing status is *Testing*), add your personal Gmail account(s). *(Optional: you may click **Publish App** later if you do not want test-user token limits, noting unverified Drive `appdata` testing works immediately for listed Test Users.)*

---

## Step 4: Create Your Free OAuth 2.0 Client ID

1. Go to **APIs & Services → Credentials → Create Credentials → OAuth client ID**.
2. Select Application type:
   - Choose **iOS** *or* **Android / Custom URI Scheme** depending on your Cloud Console view so PKCE custom scheme redirects (`com.googleusercontent.apps.<CLIENT_ID>:/oauth2redirect`) work without a client secret:
     - **Recommended:** Choose **iOS** / custom-scheme public client or **Android** public client; if creating an Android client, ensure custom URI schemes or reverse client ID redirect `com.googleusercontent.apps.<YOUR_PREFIX>:/oauth2redirect` is enabled in your Google Auth Client settings (Google automatically matches `<reversed-client-id>:/oauth2redirect` for mobile public clients).
     - Copy the generated **Client ID**, which looks like:
       ```
       123456789012-abcdef1234567890abcdef1234567890.apps.googleusercontent.com
       ```

---

## Step 5: Configure `GOOGLE_CLIENT_ID` in Triack

You have **three** flexible ways to supply your Client ID:

### Option A: `local.properties` (Recommended for Local Builds)
Add one line to `/local.properties` at the repository root (gitignored by default):
```properties
GOOGLE_CLIENT_ID=123456789012-abcdef1234567890abcdef1234567890.apps.googleusercontent.com
```

### Option B: Environment Variable / CI Secret
Export `GOOGLE_CLIENT_ID` before building with Gradle:
```bash
export GOOGLE_CLIENT_ID="123456789012-abcdef1234567890abcdef1234567890.apps.googleusercontent.com"
./gradlew assembleDebug
```

### Option C: In-App Override (For Prebuilt APKs)
1. Open **Profile → Settings (⚙) → Account & Sync**.
2. Expand **Google OAuth Client ID Override** (encrypted on-device in AES-256-GCM Vault) and paste your Client ID.
*(Note: When compiling from source via Option A/B, Gradle also registers your `com.googleusercontent.apps.<prefix>` redirect scheme in `AndroidManifest.xml` automatically.)*

---

## How Local-First Sync Works

- **Offline-First Forever:** Triack works 100% locally without signing in (`Local Only` status).
- **Single Compact File (`media-tracker-sync.json`):** Saved exclusively in your Drive's hidden `appDataFolder` — invisible to regular Drive folders and inaccessible to other apps.
- **Newest Timestamp Wins Merge:** On sign-in or `Sync Now`, Triack merges local and cloud records title-by-title using `lastInteractedAtEpochMillis`, merges notes if one side is empty, and deduplicates episode/chapter/page activity logs so progress on another device is never silently overwritten.
- **API Keys Stay Local By Default:** BYOK API keys (`TMDB`, `Metron`, `AniList`, `Google Books`) are stored inside Android Keystore AES-256-GCM and **never uploaded** unless you explicitly opt in via **Settings → Account & Sync → Include my API keys in encrypted Google Drive backup**.
- **Universal Offline Fallback:** Use **Export JSON** / **Import JSON** anytime under **Settings → Account & Sync** for manual backups with zero Google account required.

# 🚀 Fund Circle — Google Play Store Listing & Compliance Guide

> **Target Platform:** Google Play Store (Target SDK 36, Min SDK 26 — 95.5%+ Global Device Reach)  
> **Account Type:** Personal Developer Account ($25 one-time registration)  
> **Budget Tier:** $0 Operating Budget (Firebase Spark Free Tier)  

---

## 1. App Store Listing Metadata

### App Title (Max 30 Characters)
```text
Fund Circle: Collective Ledger
```
*(Alternative: `Fund Circle — Group Fund Tracker`)*

### Short Description (Max 80 Characters)
```text
Transparent group fund, pooled capital & shared financial ledger management.
```

### Full Description (Max 4,000 Characters)
```text
Fund Circle is a modern, transparent collective fund management and shared ledger application designed for angel syndicates, property partnerships, investment clubs, family pooled funds, and project groups.

Keep every stakeholder aligned with an immutable, auditable, and real-time financial tracking workspace.

KEY FEATURES:

• MULTI-TENANT FUND WORKSPACES
Create and administer independent Fund Circles or participate as an invited member across multiple circles. Switch between active circles effortlessly.

• INSTANT ONE-TAP GOOGLE SIGN-IN
Zero passwords or PINs to forget. Authenticate instantly and securely using Android Credential Manager and your Google account.

• REAL-TIME SHARED LEDGER & TOTALS
Every circle member views identical, synchronized numbers. Track total capital deposits, operational expenditures, and the live recorded balance without calculating spreadsheets manually.

• 5-FIELD FINANCIAL RECORDING
Streamlined, human-error-free recording for deposits and operational expenses. Future dates are strictly blocked to prevent erroneous records.

• IMMUTABLE AUDIT TRAIL & TRANSACTION REVERSALS
Financial records are never deleted. Accidental entries can be transparently reversed with mandatory explanatory reasons, preserving a complete, tamper-proof audit trail for all partners.

• CSV LEDGER EXPORT
Generate and export RFC 4180-compliant CSV financial ledgers directly on your device. Share via WhatsApp, Email, or Google Drive for local record-keeping and external audits.

• OFFLINE RESILIENCE
View your fund balances and recent transactions even without an active internet connection through intelligent local caching.

---
MANDATORY POLICY DISCLOSURE & DISCLAIMER:
Fund Circle is strictly a record-keeping, ledger tracking, and bookkeeping utility. Fund Circle DOES NOT process bank transfers, execute fiat currency transactions, offer credit or personal loans, solicit investments, or act as a financial institution or banking entity. All monetary contributions recorded within the app are processed offline or externally by the respective group members.
```

---

## 2. Google Play Policy & Data Safety Declarations

To ensure automated approval by Google Play Review without policy flags:

### A. Financial Services Declaration
- **Category:** Finance / Business Tools
- **Loan App Declaration:** Select **"NO"** (This app does not provide or facilitate personal loans).
- **Banking / Payment Gateway:** Select **"NO"** (This app is an informational record-keeping ledger).

### B. Data Safety Form (Play Console)

| Data Type | Collected? | Shared with 3rd Parties? | Purpose | Ephemeral? |
| :--- | :---: | :---: | :--- | :---: |
| **Name** | Yes | **No** | App functionality (member roster display) | No |
| **Email Address** | Yes | **No** | Account management, authentication, and invitations | No |
| **Phone Number** | Yes | **No** | App functionality (member contact details) | No |
| **Other personal info** (National ID number; nominee name, relationship and phone) | Yes, optional | **No** | App functionality (member details, visible only to the member and the circle's admin) | No |
| **Financial Info: Other** (ledger records: deposits, expenses, balances) | Yes | **No** | App functionality (bookkeeping & balances) | No |
| **User ID** | Yes | **No** | Account identification & session management | No |
| **App info and performance: Crash logs, Diagnostics** | Yes | **No** | App functionality (crash reporting via Crashlytics) | No |
| **Device or other IDs** (Crashlytics installation ID) | Yes | **No** | App functionality (crash reporting via Crashlytics) | No |

- **Encryption in Transit:** Yes (All network traffic uses TLS 1.3 / HTTPS).
- **Data Deletion Mechanism:** Yes. Users can delete their account in the app (Your circles → their initials → Delete account) or request it at `https://fund-circle-app.web.app/delete-account`.
- **Data kept after deletion (declare it):** entries in circles shared with others, with the name and email they were recorded under (and the person's email as who recorded or reversed an entry), and their member record there marked Left with email, account ID, join date and contribution totals. Kept for as long as the circle exists, as the other members' shared financial record (Invariant 4). Crashlytics crash reports are kept for up to 90 days.
- **Before release, check the build matches this table:** the app includes `firebase-analytics-ktx`, which collects app interactions and the device's Advertising ID (the merged manifest carries `com.google.android.gms.permission.AD_ID`) though the app never logs an event. Either remove it, or declare App activity → App interactions and Device or other IDs for analytics, and answer Yes to the Advertising ID question in Play Console.

---

## 3. Account & Data Deletion Compliance (Google Play Requirement)

Google Play requires an in-app deletion path and a web link for apps that create accounts. Full design: `docs/superpowers/specs/2026-12-04-account-deletion-design.md`.

1. **In-App Deletion Path:** Your circles → your initials → **Delete account**.
   - Shows what happens to each circle, asks for a new admin for shared circles you manage, confirms, and signs in again with Google.
   - Deletes the sign-in account, the `/users/{uid}` profile, the person's circle count, their name, phone, National ID and nominee in every circle (including ones left earlier), and circles that only ever had them.
   - Keeps entries in shared circles and a Left member record with the email only, as disclosed.
2. **Web-Based Deletion URL (Firebase Hosting):** `https://fund-circle-app.web.app/delete-account` (source `hosting/public/delete-account.html`, text in `docs/playstore/Account_Deletion.md`).
   - Explains the in-app path, and requests by email to `kawsarahmed130m+fundcircle@gmail.com`, completed within 30 days.
   - The owner follows `docs/playstore/Account_Deletion_Runbook.md` for email requests.
3. **Privacy Policy URL:** `https://fund-circle-app.web.app/privacy` (source `hosting/public/privacy.html`, text in `docs/playstore/Privacy_Policy.md`). Google Play's User Data policy also requires a link to it **inside the app**; the app has none yet, so add one before release.
   - The policy names the developer as "Fund Circle Open Source Project": it must match the developer name on the Play listing.
4. **Deploy:** `firebase deploy --only hosting` after any change to `hosting/public/`.

---

## 3b. App Access (Play Console → App content → App access)

Every feature is behind Google sign-in, so reviewers need an account:
- Select **All or some functionality is restricted**.
- Provide a dedicated test Google account (username and password, entered by the owner in Play Console), already a member of a circle with a few deposits and expenses, and ideally the admin of another circle.
- Instructions for reviewers: "Tap Continue with Google and choose the provided account. Your circles opens; tap a circle to see its balance, Activity, Members and Settings. Delete account is under your initials on Your circles."

---

## 4. The 20-Tester / 14-Day Closed Testing Playbook ($0 Cost)

Google requires new personal developer accounts to complete closed testing before opening to production:

```
Step 1: Build Signed Release App Bundle (.aab)
  └── Command: ./gradlew bundleRelease

Step 2: Upload to Play Console 'Closed Testing' Track
  └── Create Closed Testing track: 'Alpha Testers'

Step 3: Recruit 20 Testers ($0 Cost Options)
  ├── 1. Friends, family, and syndicate partners (10-15 people)
  ├── 2. Reddit r/AndroidClosedTesting (active community exchanging tester slots)
  └── 3. Tech/developer Discord groups and Telegram channels

Step 4: Testers Opt-In via Google Play Web Link
  └── Keep at least 20 testers opted-in continuously for 14 calendar days

Step 5: Apply for Production Access
  └── Submit questionnaire in Play Console explaining feedback received and stability metrics
```

---

## 5. Android App Links & Digital Asset Links Verification (`assetlinks.json`)

To enable seamless opening of circle invitation links (`https://fundcircle.app/invite/...`) on Android 12+ without showing the Chrome disambiguation dialog:

1. **Host Path:** `https://fundcircle.app/.well-known/assetlinks.json`
2. **Content-Type:** `application/json`
3. **Payload:**
```json
[
  {
    "relation": ["delegate_permission/common.handle_all_urls"],
    "target": {
      "namespace": "android_app",
      "package_name": "com.fundcircle.app",
      "sha256_cert_fingerprints": [
        "YOUR_RELEASE_KEYSTORE_SHA256_FINGERPRINT_HERE"
      ]
    }
  }
]
```

> [!TIP]
> Retrieve the release fingerprint from Google Play Console under **Release** &rarr; **Setup** &rarr; **App Integrity** (App Signing key certificate SHA-256).

# 🚀 Fund Circle — Google Play Store Listing & Compliance Guide

> **Target Platform:** Google Play Store (Target SDK 37, Min SDK 26 — 95.5%+ Global Device Reach)  
> **Account Type:** Personal Developer Account ($25 one-time registration)  
> **Budget Tier:** $0 Operating Budget (Firebase Spark Free Tier)  

---

## 1. App Store Listing Metadata

The listing uses the app's own words (redesign spec 7): circles, entries and members. It describes a record-keeping app only, with no investment wording, so it doesn't read as a financial service. `firestore-tests/hosting.test.mjs` checks the limits and the wording.

### App Title (Max 30 Characters)
```text
Fund Circle: Group Fund Record
```

### Short Description (Max 80 Characters)
```text
One shared record of your group's deposits, expenses and balance.
```

### Full Description (Max 4,000 Characters)
```text
Fund Circle keeps your group's money in one clear record. Families, friends, clubs and small teams who collect money together can see the same balance, the same deposits and the same expenses, without a shared spreadsheet.

Fund Circle is a record only. No money moves through the app: you pay each other the way you already do, and write it down here.

What you can do

• Sign in with Google. There is no password to remember.

• Start a circle for each group, and be in up to five circles. Choose the circle's currency (BDT, USD or EUR) when you create it; it can't be changed later.

• Add members by their Gmail address. They see the circle when they sign in with that Google account.

• See the balance, total deposits and total expenses on the circle's Home. Every member sees the same numbers.

• Record a deposit with who paid, or an expense with what it was for, along with the amount, the date and how it was paid. Amounts are whole numbers, and dates can't be in the future.

• Find any entry in Activity, by month or by searching.

• Correct a mistake by reversing the entry with a reason. Nothing is deleted: a reversed entry stays in the record, struck through, with the word Reversed and its reason, so everyone can see what changed.

• Export a CSV file of the monthly summary, totals by member, deposits or expenses, and share it with any app on your phone.

• Keep working offline. Fund Circle shows your saved data, and entries you add offline say Waiting to sync until they reach the server.

• As the circle's admin, transfer the admin role to another member, or lock the circle when it's finished.

• Keep member details private. A member's phone, National ID and nominee are seen only by that member and the circle's admin.

• Delete your account in the app at any time.

Fund Circle has no ads and no analytics.

Fund Circle is a record-keeping app. It does not hold, send or receive money, process payments or bank transfers, or offer loans or credit.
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
| **Email Address** | Yes | **No** | Account management, sign-in, and adding members to a circle | No |
| **Phone Number** | Yes | **No** | App functionality (member contact details) | No |
| **Other personal info** (National ID number; nominee name, relationship and phone) | Yes, optional | **No** | App functionality (member details, visible only to the member and the circle's admin) | No |
| **Financial Info: Other** (ledger records: deposits, expenses, balances) | Yes | **No** | App functionality (bookkeeping & balances) | No |
| **User ID** | Yes | **No** | Account identification & session management | No |
| **App info and performance: Crash logs, Diagnostics** | Yes | **No** | App functionality (crash reporting via Crashlytics) | No |
| **Device or other IDs** (Crashlytics installation ID) | Yes | **No** | App functionality (crash reporting via Crashlytics) | No |

- **Encryption in Transit:** Yes (all network traffic uses HTTPS).
- **Data Deletion Mechanism:** Yes. Users can delete their account in the app (Your circles → their initials → Delete account) or request it at `https://fund-circle-app.web.app/delete-account`.
- **Data kept after deletion (declare it):** entries in circles shared with others, with the name and email they were recorded under (and the person's email as who recorded or reversed an entry), and their member record there marked Left with email, account ID, join date and contribution totals. Kept for as long as the circle exists, as the other members' shared financial record (Invariant 4). Crashlytics crash reports are kept for up to 90 days.
- **No analytics, no push messaging, no Advertising ID:** the build has no Firebase Analytics or Cloud Messaging and requests no `AD_ID` permission (`PlayDataSafetyTest` checks all three). In Play Console, answer **No** to "Does your app use advertising ID?".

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
3. **Privacy Policy URL:** `https://fund-circle-app.web.app/privacy` (source `hosting/public/privacy.html`, text in `docs/playstore/Privacy_Policy.md`). Google Play's User Data policy also requires a link to it **inside the app**: Your circles → your initials → **Privacy policy**.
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

## 5. Android App Links

The app claims no web links (`PlayDataSafetyTest.opensNoWebLinks` checks it). Members are added by their Gmail address; the circle appears in Your circles when they sign in with that Google account. The app sends no email and opens no web links. So no `assetlinks.json` is needed. If invite links are added later, host `assetlinks.json` on a domain the project owns with the Play app signing key's SHA-256 (Play Console → Release → Setup → App Integrity) before adding the intent filter.

# Privacy Policy for Fund Circle

**Effective Date:** November 17, 2026  
**Last Updated:** December 6, 2026  

Welcome to **Fund Circle** ("we", "our", or "us"). We are committed to protecting your privacy and ensuring transparency regarding how your data is handled. This Privacy Policy explains our practices regarding the collection, use, and disclosure of personal data when you use the Fund Circle mobile application (the "App") and the services provided through it.

---

## 1. Information We Collect

### A. Information You Provide to Us
- **Authentication Data:** When you sign in using Google Sign-In (via Android Credential Manager), we receive your Google display name, email address, the link to your Google profile photo, and the unique user identifier (UID) provided by Firebase Authentication. We do not receive or store your Google password.
- **Contact Details:** The name and phone number a circle's admin enters when adding you, which you can change in My details.
- **Circle entries:** The deposits and expenses recorded in a circle, with their amounts, dates, payment methods, categories, notes, and the names of the members they belong to.
- **Optional member details:** If you choose to fill out your member profile within a circle, you may enter a National ID number (NID) and your nominee's name, relationship and phone number. This data is strictly scoped to that specific circle, visible only to you and that circle's admin, and never shared across circles or made public.

### B. Information Automatically Collected
- **App Health & Diagnostics:** We collect crash logs and ANR (Application Not Responding) reports through Firebase Crashlytics to maintain app stability. Crash reports are linked to a random installation ID, not to your account, and Crashlytics keeps them for up to 90 days.
- **Device & Usage Telemetry:** Basic device information (OS version, device model) sent with crash reports.

---

## 2. How We Use Your Information

We use the collected information solely to provide, operate, and maintain the App:
- To authenticate your identity and show the circles you belong to.
- To show every member of a circle the same balance, totals and entries.
- To keep every entry in the circle's record, with the reason when an entry is reversed.
- To generate on-device CSV exports upon your explicit request.
- To diagnose technical crashes and improve app responsiveness.

**We DO NOT sell, rent, monetize, or trade your personal or financial data to any third parties or advertisers.**

---

## 3. Financial Services Disclaimer

**Fund Circle is strictly a record-keeping and bookkeeping software application.**
- The App does **NOT** process bank transfers, wire funds, or handle fiat money.
- The App does **NOT** offer, facilitate, or broker personal loans, credit lines, or investment securities.
- All monetary records within the App represent entries the members type in about money the group handles outside the App.

---

## 4. Data Storage and Security

- **Encryption in Transit:** All communication between the App and our backend database (Cloud Firestore) is encrypted using TLS.
- **Encrypted Local Storage:** Your sign-in session details, such as the circle you last opened, are stored on your device encrypted with a key held in the Android Keystore.
- **Offline Copy:** The App keeps a copy of your circles on your device so they open without internet. Signing out or deleting your account removes it, along with any CSV files you exported.
- **Access Control:** Each circle's data is kept separate. Only people whose email address a circle's admin has added can read that circle.

---

## 5. Third-Party Service Providers

We utilize Google Firebase services for authentication and database infrastructure:
- **Firebase Authentication:** Handles secure Google One-Tap sign-in.
- **Cloud Firestore:** Database that keeps each circle's entries in sync across its members' phones.
- **Firebase Crashlytics:** Crash reporting, linked to an installation ID rather than your account.

These services process data in accordance with Google's Privacy Policy: [https://policies.google.com/privacy](https://policies.google.com/privacy).

---

## 6. Your Data Rights & Deleting Your Account

You retain full ownership and control over your personal data:
- **Access & Correction:** You can see every entry and profile details directly within the App at any time, and change your name, phone, National ID and nominee in My details.
- **Deleting your account in the App:** Open *Your circles*, tap your initials, then **Delete account**. Before anything is deleted the App shows what will happen to each of your circles, asks you to choose a new admin for any shared circle you manage, asks you to confirm, and asks Google to sign you in again.
- **Deleting your account by email:** If you can't use the App, email `kawsarahmed130m+fundcircle@gmail.com` from the Google account you use with Fund Circle, with the subject *"Delete my account"*. We confirm the request by replying to that address, and complete it within **30 days**. See [the account deletion page](https://fund-circle-app.web.app/delete-account).

**What deleting your account removes:**
- Your Fund Circle sign-in (Firebase Authentication account) and your profile.
- Your name, phone number, National ID and nominee details on your member record in **every** circle you have been in, including circles you left earlier.
- Any circle that only ever had you in it, together with all of its entries.
- Your circle count, and, when you delete in the app, the copy of your circles saved on your phone.

**What is kept, and why:**
- **Entries in circles you shared with others** (deposits and expenses) stay, with the name and email they were recorded under. Entries you recorded or reversed keep your email as who recorded or reversed them, and the reason given for a reversal. They are the other members' shared financial record, and Fund Circle never deletes or edits a shared entry (it can only be reversed).
- **Your member record in those circles** stays, marked *Left*, with your email, account ID, join date and contribution totals, but without your name, phone, National ID or nominee.
- **A shared circle you managed:** it passes to the member you choose. If no active member is left, or you don't choose one within 14 days of an email request, it is locked and kept, without an admin, as the record of its members.
- **How long:** what stays is kept for as long as the circle exists, as its members' record.
- **Crash reports** sent before you deleted your account are kept by Firebase Crashlytics for up to 90 days, linked to an installation ID, not to your account.

---

## 7. Children's Privacy

The App is designed for adults keeping a shared record of a group's money. We do not knowingly collect personal information from individuals under the age of 18.

---

## 8. Updates to this Policy

We may update our Privacy Policy periodically. Any revisions will be reflected on this page with an updated "Last Updated" date.

---

## 9. Contact Us

If you have questions or concerns regarding this Privacy Policy or your data, please contact us:
- **Email:** `kawsarahmed130m+fundcircle@gmail.com`  
- **Developer:** Fund Circle Open Source Project  

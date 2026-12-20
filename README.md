# Payment Notifier (Android Studio Project)

Native Kotlin Android app that pins your upcoming **Insurance**, **Loan**, and **Metered Energy** payments directly inside the Android notification panel using an expandable `InboxStyle` ongoing notification.

## Pre-loaded Schedule
1. **Insurance Premium** (`$2,382.10` total, `$198.67` GST included)
   - `02/12/2026`: `$198.49` (GST `$16.51`) — Pending
   - `02/01/2027` to `02/11/2027`: 11 monthly payments of `$198.51` (GST `$16.56`)
2. **Loan Repayment**: `$111.80` weekly on Tuesdays starting `22/12/2026` (52 weeks seeded)
3. **Metered Energy**: `$113.00` fortnightly on Thursdays starting `24/12/2026` (26 fortnights seeded)

## How to Build & Install on Your Phone
1. Unzip this folder and open `PaymentNotifier` in **Android Studio** (**File > Open**).
2. Let Android Studio sync Gradle automatically (if prompted to upgrade the Android Gradle Plugin to match your Android Studio version, click **Upgrade**).
3. On your Android phone, enable **Developer Options > USB Debugging**, connect via USB (or build via **Build > Generate App Bundles or APKs > Build APK(s)** to transfer the APK file manually).
4. Click **Run** in Android Studio to install on your phone.
5. Open **Payment Notifier** and tap **Allow** when prompted for notification permission. Pull down the notification shade and expand the **Next: ...** card to view the next 7 payments, totals, GST, and tap **Mark Next Paid** or **Refresh**.

## Notes
- On **Android 14+**, users can swipe away ongoing notifications manually; open the app and tap **Pin to Panel** to restore it, or wait for the daily 8:00 AM auto-refresh / phone reboot.
- All data stays 100% offline on your phone (`SharedPreferences`).

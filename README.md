# Outlet Billing – Android app

This folder is a complete Android project for the Outlet Billing app. It runs fully
offline on the phone. GitHub builds the installable APK for you for free; you don't
need Android Studio.

## Get the APK (about 10 minutes, first time only)

1. Make a free account at https://github.com and sign in.
2. Tap **+** (top right) → **New repository**. Name it `outlet-billing`, choose
   **Private**, and tap **Create repository**.
3. On the new page, tap **uploading an existing file**.
4. Unzip `OutletBilling-android.zip` on your computer and drag **everything inside the
   `OutletBilling-android` folder** into the page, including the hidden `.github` folder.
   (On a Mac press Cmd+Shift+. to show hidden folders; on Windows turn on
   View → Hidden items.) Tap **Commit changes**.
5. Open the **Actions** tab. A run called **Build APK** starts by itself and takes about
   5 minutes. If it doesn't start, choose **Build APK** → **Run workflow**.
6. When it shows a green tick, open the run and download **OutletBilling-APK** at the
   bottom. Unzip it to get **app-debug.apk**.

## Install on the phone

1. Send `app-debug.apk` to the phone (WhatsApp to yourself, Google Drive or USB).
2. Tap the file. If Android asks, allow **Install unknown apps** for that app, then
   tap **Install**.
3. Open **Outlet Billing** from the home screen.

## Move your existing data in

1. In the online version: **Reports → Export to Excel**.
2. In the phone app: **Reports → Restore from file**, choose that Excel file.

## Good to know

- All data is stored on the phone only. Export to Excel from Reports regularly and keep
  the file safe; it restores everything after a reinstall or on a new phone.
- PDF bills and Excel files are saved in **Downloads/OutletBilling**. A PDF opens right
  away, so you can print it or share it to your thermal printer app (for example RawBT).
- Reading purchase invoices automatically needs the online version; in the app you type
  the items in on the same screen.
- Uninstalling the app deletes its data, so export to Excel first.

# Chirp

A private, two-person photo app for Android. Snap a photo, add a short note, and it lands on your partner's Home screen widget.

- **Camera first:** a square viewfinder with front/back flip, or pick from the gallery.
- **Pairing:** each account has a 6-character code. One of you types the other's code once.
- **Home screen widget:** shows the newest photo from your partner, with their note and when it was sent.
- **Moments:** everything you've both sent, grouped by day. You can delete your own photos.
- **Private:** photos sit in a private Supabase bucket, and row level security lets only the two of you open them.

## Stack

Kotlin, Jetpack Compose, CameraX, Glance (widget), WorkManager, Coil, and supabase-kt (Auth, Postgrest, Storage).

## Get the APK

**Download page (easiest to share):** https://isavictor899.github.io/app2/

**Direct download (always the newest build):** https://github.com/isavictor899/app2/releases/download/apk/chirp.apk

Every push to `main` rebuilds the app in GitHub Actions and replaces the file at that link. Send the APK to both phones and install it. You'll need to allow "Install unknown apps".

All builds are signed with the same key (`app/love-locket.keystore`, kept from the app's first name), so a newer APK installs over an older one.

## Build it yourself

Open the folder in Android Studio (Ladybug or newer) and press Run, or:

```bash
./gradlew assembleDebug
```

## Backend

Supabase project `swwedleeoymzubsdjjdl` holds:

- `profiles`: name, pair code and partner, created automatically at sign-up.
- `photos`: who sent what to whom, with an optional caption of up to 80 characters.
- `link_partner(code)`: pairs two unpaired accounts.
- Storage bucket `photos`: private, JPEG only, 5 MB max per file.

To let people sign in right after creating an account, turn off **Confirm email** in Supabase under **Authentication → Sign In / Providers → Email**.

## How fresh is the widget?

The widget refreshes when you open the app, and in the background about every 15 minutes, which is the shortest interval Android allows. Instant delivery would need push notifications (Firebase Cloud Messaging plus a Supabase Edge Function).

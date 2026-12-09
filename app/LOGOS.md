# Wallet logos

The app shows each wallet's own logo wherever a payment appears (Overview, Activity, Inbox).
Put the official files in `app/src/main/res/drawable/`, with exactly these names:

- `logo_bkash.png`
- `logo_nagad.png`
- `logo_rocket.png`

PNG, WebP or vector XML all work, square, at least 192x192 px. No code change is needed.
Until a file exists, a plain brand-coloured tile with the initial letter is shown.
`res/raw/keep.xml` stops the resource shrinker from removing them in release builds.

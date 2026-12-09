# NogorPay Android

Native Kotlin + Jetpack Compose। কাজ একটাই: bKash / Nagad / Rocket এর টাকা পাওয়ার SMS সার্ভারে পাঠানো। Android 8+।

## APK বিল্ড (GitHub Actions)
**Private** repo বানিয়ে Termux থেকে:
```bash
pkg install git unzip gh
cd ~ && unzip ~/storage/downloads/nogorpay-android.zip && cd nogorpay-android
gh auth login
git init -b main && git add . && git commit -m "NogorPay app"
gh repo create nogorpay-android --private --source=. --push
```
Actions ট্যাব → Build APK → শেষ হলে `nogorpay-apk` artifact ডাউনলোড করুন।

## Release signing (আসল ব্যবহারের জন্য দরকার)
Secret না দিলে debug APK হয়: শুধু পরীক্ষার জন্য, এবং আপডেট দিতে আগেরটা আনইনস্টল করতে হতে পারে।
```bash
pkg install openjdk-17
keytool -genkeypair -v -keystore ~/nogorpay.jks -alias nogorpay -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 ~/nogorpay.jks > ~/keystore.txt
```
Repo → Settings → Secrets and variables → Actions:

| নাম | মান |
|---|---|
| `KEYSTORE_BASE64` | `keystore.txt` এর লেখা |
| `KEYSTORE_PASSWORD` | keytool এ দেওয়া password |
| `KEY_ALIAS` | `nogorpay` |

`nogorpay.jks` ও password নিরাপদে রাখুন, repo তে তুলবেন না।

## ফোনে সেটআপ
1. APK ইনস্টল → console থেকে pairing code পেস্ট → Connect।
2. SMS access → Allow। Android আটকালে: App info → ⋮ → **Allow restricted settings**।
3. Background use → NogorPay কে unrestricted / "Don't optimize" করুন।
4. ফোনের অটো date & time চালু রাখুন।

অ্যাপ SMS inbox পড়ে না, শুধু নতুন আসা SMS দেখে। OTP বা অন্য SMS বাইরে যায় না।
নিরাপত্তার জন্য অ্যাপের স্ক্রিনশট বন্ধ রাখা হয়েছে।
Play Store এ SMS permission এর কড়া নীতি আছে, তাই APK সরাসরি ইনস্টল করার জন্য বানানো।

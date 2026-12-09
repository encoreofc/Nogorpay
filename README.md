# NogorPay Android

Native Kotlin + Jetpack Compose। কাজ একটাই: bKash / Nagad / Rocket-এর টাকা-পাওয়ার SMS আপনার নিজের সার্ভারে যাচাইয়ের জন্য পাঠানো। Android 8+। ইংরেজি ও বাংলা UI (ফোনের ভাষা অনুযায়ী)।

## APK বিল্ড (GitHub Actions)
কোড `main` ব্র্যাঞ্চে পুশ করলেই বিল্ড শুরু হয়। Actions ট্যাব → **Build APK** → শেষে `nogorpay-apk` ডাউনলোড করুন।

নিচের secret না দিলে **debug** APK হয়। সেটা শুধু পরীক্ষার জন্য: অ্যাপের ভেতরের নিরাপত্তা পরীক্ষায় "Release build" লাল দেখাবে।

## Release signing
```bash
pkg install openjdk-17
keytool -genkeypair -v -keystore ~/nogorpay.jks -alias nogorpay -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 ~/nogorpay.jks > ~/keystore.txt
```
Repo → Settings → Secrets and variables → Actions:

| নাম | মান |
|---|---|
| `KEYSTORE_BASE64` | `keystore.txt`-এর লেখা |
| `KEYSTORE_PASSWORD` | keytool-এ দেওয়া password |
| `KEY_ALIAS` | `nogorpay` |

`nogorpay.jks` ও password আলাদা নিরাপদ জায়গায় রাখুন। হারালে একই অ্যাপের আপডেট দেওয়া যাবে না।

## ফোনে প্রথম সেটআপ
1. APK ইনস্টল → কনসোল থেকে pairing code পেস্ট → দেখানো সার্ভারের ঠিকানা মিলিয়ে **Connect**।
2. **Prepare this phone** পাতায় চারটা জিনিস চালু করুন: SMS access, Background use, স্বয়ংক্রিয় তারিখ-সময়, (ঐচ্ছিক) নোটিফিকেশন।
3. SMS অনুমতি আটকালে: App info → ⋮ → **Allow restricted settings**।
4. Xiaomi, Oppo, Realme, Vivo, Samsung ইত্যাদিতে সেটিংসে NogorPay-এর **Auto-start** ও ব্যাকগ্রাউন্ড অ্যাক্টিভিটিও চালু করুন।
5. Settings → **App lock** চালু করুন (ফিঙ্গারপ্রিন্ট, ফেস বা ফোনের পিন)।

## যা আছে
- **Overview:** সার্ভার সংযোগ, প্রতিটি পারমিশনের অবস্থা, অপেক্ষমাণ বার্তা, সর্বশেষ যাচাই হওয়া পেমেন্ট।
- **Activity:** সব পেমেন্টের তালিকা, ফিল্টারসহ। চাপলে ট্রানজেকশন আইডি ও মাস্ক করা প্রেরক নম্বর।
- **Settings:** অ্যাপ লক ও সময়সীমা, অঙ্ক লুকানো, স্ক্রিনশট অনুমতি, নোটিফিকেশন, ডিভাইস তথ্য, ইতিহাস মোছা, ডিসকানেক্ট।
- **Security check and log:** স্ক্রিন লক, হার্ডওয়্যার কী, root, debug বিল্ড, এমুলেটর, ঘড়ি। সাথে স্থানীয় ঘটনার লগ।

## ডেটা কীভাবে সামলানো হয়
- শুধু পরিচিত wallet sender ID (`bKash`, `Nagad`, `16216`) থেকে আসা, টাকা-পাওয়ার ধরনের SMS নেওয়া হয়। OTP ও বাকি সব SMS কখনো সংরক্ষণ বা পাঠানো হয় না।
- অপেক্ষমাণ SMS Android Keystore-এর AES-256-GCM কী দিয়ে এনক্রিপ্ট থাকে। সার্ভার উত্তর দিলে লেখা মুছে যায়, থাকে শুধু অঙ্ক, ট্রানজেকশন আইডি ও মাস্ক করা নম্বর।
- Pairing secret Keystore দিয়ে এনক্রিপ্ট করা। প্রতিটি অনুরোধ HMAC-SHA256 দিয়ে সাইন করা, secret নিজে কখনো পাঠানো হয় না।
- শুধু HTTPS। cleartext বন্ধ, redirect অগ্রাহ্য, ব্যাকআপ বন্ধ।
- সার্ভার ডিভাইস বাতিল করলে অ্যাপ নতুন বার্তা রাখা ও চেষ্টা বন্ধ করে, আর Overview-তে জানায়।
- নিরাপত্তা লগে SMS-এর লেখা, অঙ্ক, নম্বর বা secret থাকে না।

অ্যাপ SMS inbox পড়ে না, শুধু নতুন আসা SMS দেখে। Google Play-তে SMS পারমিশনের কড়া নীতি আছে, তাই এটি সরাসরি APK ইনস্টলের জন্য।

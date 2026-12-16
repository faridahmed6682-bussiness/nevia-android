# Nevia — Ad Rewards Android App

Professional native Kotlin Android app: AdMob rewarded + interstitial + banner,
coin wallet, withdraw request (bKash/Nagad), ledger history, anti-fraud rules.
Professional UI: top app bar with hamburger drawer + coin chip, 5-tab bottom
navigation (Home/Earn/Game/Shop/Wallet, History in drawer), one page per tab.
Mini game: Dice Match vs bot (points/streak, no coins); an interstitial is
attempted after every finished match, still under the caps below.

## Limits (owner-set)
- **Safe daily limit: 20 rewarded ads/day per user**, 30s cooldown, 50 coins/ad.
- Min withdraw 5000 coins. Coin only on AdMob `onUserEarnedReward`,
  one nonce per ad session (no duplicate credit), clock-rollback check,
  hash-chained local ledger. No bot, no auto-click, no auto-play loop:
  every ad needs a human tap.

## ⚠ AdMob policy risk — read before using real IDs
Google policy: ads may not be placed in apps that promise payment/incentives
for viewing ads, and rewarded-ad rewards must be in-app-only, non-transferable
and not convertible to cash/gift cards/crypto. **"Watch ads → coins → cash
withdraw" with real AdMob IDs risks invalid-traffic limits, earnings
deduction, or AdMob account disablement.** Very high daily ad counts by one user also
look like invalid traffic to Google even when tapped by hand.
Safe routes: (1) coins only for in-app rewards (features/skins/ad-free time),
no cash-out; or (2) cash payouts funded by an offerwall/survey partner whose
terms expressly allow incentivized rewards, with no Google ads in that app.
Owner ordered the real Nevia AdMob units in on 2026-12-17 (app
ca-app-pub-9495063386887262~2992108650; rewarded/banner/interstitial/app-open
units in app/build.gradle.kts defaults). GitHub repo variables of the same
names can override, e.g. back to Google test IDs for development. Never
click your own real ads.
Firebase: project freetv-8af4a (renamed Nevia), app/google-services.json
(package com.farid.nevia), Google sign-in, Firestore database
remixed-firestore-database-id; balance/game/withdraw sync to
users/{uid} + withdrawRequests when signed in. Local balance stays
authoritative until server-side verification exists.
Local-only balance is tamper-resistant, not tamper-proof: real payouts need
server-side verification (AdMob SSV) + a backend ledger before launch.

## Build
CI (`.github/workflows/android-release.yml`): unit tests + `assembleRelease`
+ GitHub Release APK on every push to `main` (15-minute job cap).

## Ad plan (Carrom-Pool style, policy-safe)
- Interstitial: attempted after every finished match/task, 3-min gap, max 12/day
  (caps may block it; the game continues without an ad).
- Rewarded item shop: 5-6 ads unlock in-app items (frame/theme/badge/avatar), max 18/day.
- Rewarded coins: max 20/day, 30s cooldown. High mode removed (unsafe).
- App-open: on return only, 4h gap, max 3/day. Banner: bottom, away from buttons.
- Any two full-screen ads: 60s gap. Volume = many users + many natural breaks,
  not one user bingeing. No auto-play, no forced/incentivised clicks, no own clicks.
- POLICY RISK: AdMob bans cash-for-ad rewards. Coins->bKash withdraw risks
  invalid-traffic limits / account disablement. Safe route: in-app rewards only,
  or offerwall partner for cash with no Google ads.

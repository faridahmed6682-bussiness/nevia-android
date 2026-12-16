# Nevia — Ad Rewards Android App

Professional native Kotlin Android app: AdMob rewarded + interstitial + banner,
coin wallet, withdraw request (bKash/Nagad), ledger history, anti-fraud rules.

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
This repo ships with Google **test ad IDs**; real IDs are injected via
GitHub repo variables (`ADMOB_APP_ID`, `ADMOB_BANNER_ID`,
`ADMOB_INTERSTITIAL_ID`, `ADMOB_REWARDED_ID`) only after the owner accepts
the risk above in plain words. A separate AdMob app + ad units named
"Nevia" must be created first; do not reuse Website Builder units.
Local-only balance is tamper-resistant, not tamper-proof: real payouts need
server-side verification (AdMob SSV) + a backend ledger before launch.

## Build
CI (`.github/workflows/android-release.yml`): unit tests + `assembleRelease`
+ GitHub Release APK on every push to `main` (15-minute job cap).

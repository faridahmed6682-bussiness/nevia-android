package com.farid.nevia

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("nevia", Context.MODE_PRIVATE) }
    private var state = EarnEngine.State()
    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null
    private var sessionNonce: String? = null
    private var actionsSinceInterstitial = 0

    private lateinit var balanceView: TextView
    private lateinit var statusView: TextView
    private lateinit var historyView: TextView
    private lateinit var watchBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadState()
        MobileAds.initialize(this) {}
        setContentView(buildUi())
        loadRewarded(); loadInterstitial(); refresh()
    }

    // ---------- UI ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(s: String, size: Float, bold: Boolean = false, color: Int = Color.WHITE) =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(20).toFloat(); setColor(Color.parseColor("#1E293B"))
        }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { setMargins(0, dp(8), 0, dp(8)) }
    }
    private fun bigButton(label: String, bg: String): Button = Button(this).apply {
        text = label; textSize = 17f; setTextColor(Color.WHITE)
        setTypeface(typeface, Typeface.BOLD)
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(16).toFloat(); setColor(Color.parseColor(bg))
        }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
            .apply { setMargins(0, dp(8), 0, dp(8)) }
    }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F172A"))
        }
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(16))
        }
        col.addView(text("Nevia", 34f, true))
        col.addView(text("Ad দেখুন · Coin জমান · Wallet", 15f, color = Color.parseColor("#94A3B8")))
        if (BuildConfig.USING_TEST_ADS)
            col.addView(text("⚠ Test ads চলছে — আসল AdMob ID বসালে real ad আসবে", 13f, color = Color.parseColor("#FBBF24")))

        val wallet = card()
        wallet.addView(text("🪙 Wallet Balance", 15f, color = Color.parseColor("#94A3B8")))
        balanceView = text("0 coins", 36f, true)
        wallet.addView(balanceView)
        statusView = text("", 14f, color = Color.parseColor("#CBD5E1"))
        wallet.addView(statusView)
        col.addView(wallet)

        watchBtn = bigButton("▶  Ad দেখুন — ${EarnEngine.COINS_PER_REWARDED_AD} coins পান", "#7C3AED")
        watchBtn.setOnClickListener { showRewarded() }
        col.addView(watchBtn)
        col.addView(text(
            "প্রতিদিন সর্বোচ্চ ${EarnEngine.DAILY_REWARDED_CAP}টি rewarded ad · দুই ad-এর মাঝে ৩০ সেকেন্ড বিরতি। " +
            "নিজের ad-এ নিজে click করবেন না — account বন্ধ হতে পারে।",
            13f, color = Color.parseColor("#94A3B8")))

        // Withdraw
        val wd = card()
        wd.addView(text("💸 Withdraw Request", 19f, true))
        wd.addView(text("সর্বনিম্ন ${EarnEngine.MIN_WITHDRAW_COINS} coins (≈ ৳${EarnEngine.takaEstimate(EarnEngine.MIN_WITHDRAW_COINS).toInt()}) · bKash / Nagad", 14f, color = Color.parseColor("#94A3B8")))
        val method = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("bKash", "Nagad"))
        }
        wd.addView(method)
        val number = EditText(this).apply {
            hint = "01XXXXXXXXX"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_PHONE
        }
        wd.addView(number)
        val amount = EditText(this).apply {
            hint = "Coins (যেমন 5000)"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        wd.addView(amount)
        val wdBtn = bigButton("Withdraw Request পাঠান", "#059669")
        wdBtn.setOnClickListener {
            val coins = amount.text.toString().toIntOrNull() ?: 0
            when (val r = EarnEngine.withdraw(state, coins, number.text.toString())) {
                is EarnEngine.Result.Ok -> {
                    state = r.state; saveState()
                    addHistory("Withdraw request: $coins coins → ${method.selectedItem} ${number.text} (Pending)")
                    toast("Request জমা হয়েছে — Pending"); refresh(); maybeInterstitial()
                }
                is EarnEngine.Result.No -> toast(when (r.reason) {
                    EarnEngine.Reject.INVALID_AMOUNT -> "সর্বনিম্ন ${EarnEngine.MIN_WITHDRAW_COINS} coins লাগবে"
                    EarnEngine.Reject.INSUFFICIENT -> "Balance যথেষ্ট নয়"
                    EarnEngine.Reject.BAD_NUMBER -> "সঠিক 01XXXXXXXXX নম্বর দিন"
                    else -> "হলো না"
                })
            }
        }
        wd.addView(wdBtn)
        col.addView(wd)

        val hist = card()
        hist.addView(text("🧾 History", 19f, true))
        historyView = text("", 14f, color = Color.parseColor("#CBD5E1"))
        hist.addView(historyView)
        col.addView(hist)

        col.addView(text(
            "নিয়ম: Coin শুধু সম্পূর্ণ ad দেখলেই যোগ হয়। ভুয়া click, bot, একাধিক account বা সময় বদলে coin নিলে balance বাতিল হতে পারে। " +
            "Withdraw যাচাইয়ের পর পাঠানো হয়; আয়ের কোনো guarantee নেই।",
            12f, color = Color.parseColor("#64748B")))

        scroll.addView(col)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        // Banner
        val banner = AdView(this).apply {
            setAdSize(AdSize.BANNER); adUnitId = BuildConfig.ADMOB_BANNER_ID
            loadAd(AdRequest.Builder().build())
        }
        root.addView(banner, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { gravity = Gravity.CENTER_HORIZONTAL })
        return root
    }

    private fun refresh() {
        balanceView.text = "${state.balance} coins"
        val today = if (state.dayKey == dayKey()) state.rewardedToday else 0
        statusView.text = "≈ ৳${"%.0f".format(EarnEngine.takaEstimate(state.balance))} · আজ ad: $today/${EarnEngine.DAILY_REWARDED_CAP}"
        historyView.text = prefs.getString("history", "")?.takeIf { it.isNotBlank() } ?: "এখনো কিছু নেই"
        watchBtn.isEnabled = rewardedAd != null
        watchBtn.text = if (rewardedAd != null)
            "▶  Ad দেখুন — ${EarnEngine.COINS_PER_REWARDED_AD} coins পান" else "⏳ Ad load হচ্ছে…"
    }

    // ---------- Ads ----------
    private fun loadRewarded() {
        RewardedAd.load(this, BuildConfig.ADMOB_REWARDED_ID, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewardedAd = ad; refresh() }
                override fun onAdFailedToLoad(e: LoadAdError) { rewardedAd = null; refresh() }
            })
    }
    private fun showRewarded() {
        val ad = rewardedAd ?: run { toast("Ad ready নয়, আবার চেষ্টা করুন"); loadRewarded(); return }
        sessionNonce = UUID.randomUUID().toString()
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { rewardedAd = null; loadRewarded(); refresh() }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { rewardedAd = null; loadRewarded(); refresh() }
        }
        ad.show(this) { _ ->
            // Coin ONLY here: AdMob confirmed the reward was earned.
            val nonce = sessionNonce ?: return@show
            when (val r = EarnEngine.grantReward(state, nonce, System.currentTimeMillis(), dayKey())) {
                is EarnEngine.Result.Ok -> {
                    state = r.state; saveState()
                    addHistory("+${r.coins} coins (rewarded ad)")
                    toast("🎉 +${r.coins} coins যোগ হয়েছে")
                }
                is EarnEngine.Result.No -> toast(when (r.reason) {
                    EarnEngine.Reject.DAILY_CAP -> "আজকের limit শেষ"
                    EarnEngine.Reject.COOLDOWN -> "৩০ সেকেন্ড অপেক্ষা করুন"
                    else -> "Coin যোগ হয়নি (যাচাই ব্যর্থ)"
                })
            }
            sessionNonce = null; refresh()
        }
    }
    private fun loadInterstitial() {
        InterstitialAd.load(this, BuildConfig.ADMOB_INTERSTITIAL_ID, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitialAd = ad }
                override fun onAdFailedToLoad(e: LoadAdError) { interstitialAd = null }
            })
    }
    private fun maybeInterstitial() {
        if (++actionsSinceInterstitial < 3) return
        actionsSinceInterstitial = 0
        interstitialAd?.let { ad ->
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() { interstitialAd = null; loadInterstitial() }
            }
            ad.show(this)
        }
    }

    // ---------- Storage (hash-chained ledger) ----------
    private fun dayKey() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun loadState() {
        state = EarnEngine.State(
            balance = prefs.getInt("balance", 0),
            dayKey = prefs.getString("dayKey", "") ?: "",
            rewardedToday = prefs.getInt("rewardedToday", 0),
            lastRewardAtMs = prefs.getLong("lastRewardAt", 0),
            lastSeenMs = prefs.getLong("lastSeen", 0),
            usedNonces = (prefs.getString("nonces", "") ?: "").split(",").filter { it.isNotBlank() }.toSet(),
        )
    }
    private fun saveState() {
        prefs.edit()
            .putInt("balance", state.balance).putString("dayKey", state.dayKey)
            .putInt("rewardedToday", state.rewardedToday)
            .putLong("lastRewardAt", state.lastRewardAtMs).putLong("lastSeen", state.lastSeenMs)
            .putString("nonces", state.usedNonces.joinToString(","))
            .apply()
    }
    private fun addHistory(line: String) {
        val stamp = SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date())
        val prevHash = prefs.getString("chain", "genesis") ?: "genesis"
        val hash = EarnEngine.chainHash(prevHash, "$stamp $line ${state.balance}")
        val old = prefs.getString("history", "") ?: ""
        val entry = "$stamp · $line · #$hash"
        prefs.edit()
            .putString("history", (entry + "\n" + old).lines().take(50).joinToString("\n"))
            .putString("chain", hash).apply()
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}

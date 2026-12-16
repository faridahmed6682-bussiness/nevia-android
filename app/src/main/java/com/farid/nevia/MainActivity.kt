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
import com.google.android.gms.ads.appopen.AppOpenAd
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("nevia", Context.MODE_PRIVATE) }
    private var state = EarnEngine.State()
    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null
    private var sessionNonce: String? = null
    private var caps = AdPlan.Caps()
    private var appOpenAd: AppOpenAd? = null
    private var pendingItem: AdPlan.ShopItem? = null
    private var shopProgress: Map<String, Int> = emptyMap()
    private lateinit var shopView: TextView

    private val balanceViews = mutableListOf<TextView>()
    private val statusViews = mutableListOf<TextView>()
    private val coinChips = mutableListOf<Button>()
    private var topChip: Button? = null
    private var interstitialLoading = false
    private val watchBtns = mutableListOf<Button>()
    private val progressBars = mutableListOf<ProgressBar>()
    private val shopBtns = mutableListOf<Pair<AdPlan.ShopItem, Button>>()
    private lateinit var historyView: TextView
    private val pages = mutableListOf<View>()
    private val navBtns = mutableListOf<Button>()
    private lateinit var drawer: FrameLayout
    private lateinit var pageTitle: TextView
    private var currentPage = 0
    private var gameScore = MiniGame.Score()
    private lateinit var gameScoreView: TextView
    private lateinit var gameResultView: TextView
    private var highMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadState(); loadGameScore(); highMode = false // high mode removed: unsafe for AdMob account
        MobileAds.initialize(this) {}
        setContentView(buildUi())
        loadCaps(); loadShop(); loadRewarded(); loadInterstitial(); loadAppOpen(); refresh()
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
        text = label; textSize = 17f; setTextColor(Color.WHITE); isAllCaps = false
        setTypeface(typeface, Typeface.BOLD)
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(16).toFloat(); setColor(Color.parseColor(bg))
        }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
            .apply { setMargins(0, dp(8), 0, dp(8)) }
    }

    private fun rounded(bg: String, radius: Int = 16) =
        android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(radius).toFloat(); setColor(Color.parseColor(bg))
        }
    private fun smallButton(label: String, bg: String, height: Int = 52): Button = Button(this).apply {
        text = label; textSize = 14f; setTextColor(Color.WHITE); isAllCaps = false
        setTypeface(typeface, Typeface.BOLD); background = rounded(bg, 14)
        layoutParams = LinearLayout.LayoutParams(0, dp(height), 1f)
            .apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
    }
    private fun pageScroll(): Pair<ScrollView, LinearLayout> {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(col) }
        return scroll to col
    }
    private fun walletCard(title: String): LinearLayout {
        val wallet = card()
        wallet.addView(text(title, 14f, color = Color.parseColor("#94A3B8")))
        val bal = text("0 coins", 36f, true); balanceViews += bal; wallet.addView(bal)
        val st = text("", 14f, color = Color.parseColor("#CBD5E1")); statusViews += st; wallet.addView(st)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = EarnEngine.DAILY_REWARDED_CAP
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10))
                .apply { setMargins(0, dp(8), 0, dp(4)) }
        }
        progressBars += bar; wallet.addView(bar)
        wallet.addView(text("আজকের rewarded ad progress", 12f, color = Color.parseColor("#94A3B8")))
        return wallet
    }
    private fun watchButton(): Button {
        val b = bigButton("▶  Ad দেখুন — ${EarnEngine.COINS_PER_REWARDED_AD} coins পান", "#7C3AED")
        b.isAllCaps = false; b.setOnClickListener { showRewarded() }; watchBtns += b; return b
    }
    private fun showPage(index: Int) {
        currentPage = index
        pages.forEachIndexed { i, v -> v.visibility = if (i == index) View.VISIBLE else View.GONE }
        navBtns.forEachIndexed { i, b ->
            b.background = rounded(if (i == index) "#7C3AED" else "#111C30", 14)
            b.setTextColor(if (i == index) Color.WHITE else Color.parseColor("#94A3B8")); b.isSelected = i == index
        }
        pageTitle.text = listOf("Nevia", "Earn · আয়", "Game · খেলা", "Shop · দোকান", "Wallet · ওয়ালেট", "History")[index]
        if (::drawer.isInitialized) drawer.visibility = View.GONE
    }
    override fun onBackPressed() {
        when {
            ::drawer.isInitialized && drawer.visibility == View.VISIBLE -> drawer.visibility = View.GONE
            currentPage != 0 -> showPage(0)
            else -> super.onBackPressed()
        }
    }

    private fun buildUi(): View {
        val frame = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#0F172A")) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        // ---- Top app bar: hamburger + title + coin chip + help ----
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(10), dp(8), dp(6))
            setBackgroundColor(Color.parseColor("#0B1220"))
        }
        val burger = Button(this).apply {
            text = "☰"; textSize = 22f; setTextColor(Color.WHITE); isAllCaps = false
            background = rounded("#1E293B", 14); contentDescription = "Menu খুলুন"
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            setOnClickListener { drawer.visibility = View.VISIBLE }
        }
        topBar.addView(burger)
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, dp(6), 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        pageTitle = text("Nevia", 21f, true); titleCol.addView(pageTitle)
        titleCol.addView(text("Ad দেখুন · Coin জমান · Wallet", 12f, color = Color.parseColor("#94A3B8")))
        topBar.addView(titleCol)
        val chip = Button(this).apply {
            text = "🪙 0"; textSize = 14f; setTextColor(Color.WHITE); isAllCaps = false
            setTypeface(typeface, Typeface.BOLD); background = rounded("#334155", 20)
            contentDescription = "Wallet খুলুন"
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48))
            setOnClickListener { showPage(4) }
        }
        topChip = chip; topBar.addView(chip)
        val help = Button(this).apply {
            text = "ⓘ"; textSize = 19f; setTextColor(Color.WHITE); isAllCaps = false
            background = rounded("#1E293B", 14); contentDescription = "নিয়ম দেখুন"
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
                .apply { setMargins(dp(6), 0, 0, 0) }
            setOnClickListener { showPage(5) }
        }
        topBar.addView(help)
        root.addView(topBar)
        if (BuildConfig.USING_TEST_ADS) {
            val warn = text("⚠ Test ads চলছে — আসল AdMob ID বসালে real ad আসবে", 12f,
                color = Color.parseColor("#FBBF24"))
            warn.setPadding(dp(16), dp(4), dp(16), dp(4)); root.addView(warn)
        }

        // ---- Pages ----
        val content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Home
        val (homeScroll, home) = pageScroll()
        home.addView(walletCard("🪙 Wallet Balance"))
        home.addView(watchButton())
        home.addView(text("প্রয়োজনীয় বাটন", 16f, true))
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(smallButton("▶ Earn\nAd দেখুন", "#7C3AED", 64).apply { setOnClickListener { showPage(1) } })
        row1.addView(smallButton("🎲 Game\nMatch খেলুন", "#DB2777", 64).apply { setOnClickListener { showPage(2) } })
        home.addView(row1)
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(smallButton("🛍 Shop\nItem unlock", "#0284C7", 64).apply { setOnClickListener { showPage(3) } })
        row2.addView(smallButton("💸 Wallet\nWithdraw", "#059669", 64).apply { setOnClickListener { showPage(4) } })
        home.addView(row2)
        val histRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        histRow.addView(smallButton("🧾 History · লেনদেন দেখুন", "#334155", 52).apply { setOnClickListener { showPage(5) } })
        home.addView(histRow)
        val safe = card()
        safe.addView(text("🛡 Safe mode", 16f, true))
        safe.addView(text(
            "প্রতিদিন সর্বোচ্চ ${EarnEngine.DAILY_REWARDED_CAP}টি rewarded ad · দুই ad-এর মাঝে ৩০ সেকেন্ড বিরতি। " +
            "নিজের ad-এ নিজে click করবেন না — account বন্ধ হতে পারে।",
            13f, color = Color.parseColor("#94A3B8")))
        home.addView(safe)
        content.addView(homeScroll); pages += homeScroll

        // Earn
        val (earnScroll, earn) = pageScroll()
        earn.addView(walletCard("🪙 Coin Balance"))
        earn.addView(watchButton())
        earn.addView(text(
            "Ad সম্পূর্ণ দেখলেই ${EarnEngine.COINS_PER_REWARDED_AD} coins যোগ হবে। মাঝপথে বন্ধ করলে coin পাবেন না।",
            13f, color = Color.parseColor("#94A3B8")))
        val play = card()
        play.addView(text("🎯 Task / Match", 19f, true))
        play.addView(text("Task শেষ হলে মাঝে মাঝে ad আসবে (প্রতি ${AdPlan.INTERSTITIAL_TASKS_BETWEEN} task-এ সর্বোচ্চ ১টি, দিনে ${AdPlan.INTERSTITIAL_DAILY_CAP}টি)।", 13f, color = Color.parseColor("#94A3B8")))
        val taskBtn = bigButton("✅ Task শেষ করলাম", "#0284C7"); taskBtn.isAllCaps = false
        taskBtn.setOnClickListener { onTaskFinished() }
        play.addView(taskBtn)
        earn.addView(play)
        content.addView(earnScroll); pages += earnScroll

        // Game: dice match vs bot; match end = natural break for ad attempt
        val (gameScroll, game) = pageScroll()
        val gameCard = card()
        gameCard.addView(text("🎲 Dice Match", 20f, true))
        gameCard.addView(text("Bot-এর চেয়ে বড় ছক্কা ফেললেই জয়। জয়ে ${MiniGame.WIN_POINTS} points, draw-তে ${MiniGame.DRAW_POINTS} points। Points দিয়ে coin/withdraw হয় না।",
            13f, color = Color.parseColor("#94A3B8")))
        gameScoreView = text("", 15f, color = Color.parseColor("#CBD5E1"))
        gameCard.addView(gameScoreView)
        gameResultView = text("🎲  বনাম  🎲", 30f, true)
        gameResultView.gravity = Gravity.CENTER
        gameResultView.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        gameCard.addView(gameResultView)
        val playBtn = bigButton("🎮 Match খেলুন", "#DB2777"); playBtn.isAllCaps = false
        playBtn.setOnClickListener { playMatch() }
        gameCard.addView(playBtn)
        gameCard.addView(text("প্রতি match শেষে ad দেখানোর চেষ্টা হবে (account-safe cap: দিনে সর্বোচ্চ ${AdPlan.INTERSTITIAL_DAILY_CAP}টি, দুই ad-এর মাঝে বিরতি)।",
            12f, color = Color.parseColor("#94A3B8")))
        game.addView(gameCard)
        val gameShop = card()
        gameShop.addView(text("🛍 Item unlock করতে Shop-এ যান", 15f, true))
        val toShop = bigButton("Shop খুলুন", "#0284C7"); toShop.isAllCaps = false
        toShop.setOnClickListener { showPage(3) }
        gameShop.addView(toShop)
        game.addView(gameShop)
        content.addView(gameScroll); pages += gameScroll

        // Shop
        val (shopScroll, shop) = pageScroll()
        val shopCard = card()
        shopCard.addView(text("🛍 Shop — ad দেখে item unlock", 18f, true))
        shopCard.addView(text("App-এর ভিতরের item, cash নয়। প্রতিটি item-এর জন্য নির্দিষ্ট সংখ্যক rewarded ad দেখতে হবে।",
            13f, color = Color.parseColor("#94A3B8")))
        shopView = text("", 15f, color = Color.parseColor("#CBD5E1"))
        shopCard.addView(shopView)
        for (item in AdPlan.SHOP) {
            val b = bigButton("${item.nameBn} — ${item.adsNeeded}টি ad", "#334155"); b.isAllCaps = false
            b.setOnClickListener { showRewardedForItem(item) }
            shopBtns += item to b; shopCard.addView(b)
        }
        shop.addView(shopCard)
        content.addView(shopScroll); pages += shopScroll

        // Wallet / Withdraw
        val (walletScroll, walletPage) = pageScroll()
        walletPage.addView(walletCard("💰 Wallet Balance"))
        val wd = card()
        wd.addView(text("💸 Withdraw Request", 19f, true))
        wd.addView(text("সর্বনিম্ন ${EarnEngine.MIN_WITHDRAW_COINS} coins (≈ ৳${EarnEngine.takaEstimate(EarnEngine.MIN_WITHDRAW_COINS).toInt()}) · bKash / Nagad", 14f, color = Color.parseColor("#94A3B8")))
        val method = Spinner(this).apply {
            adapter = object : ArrayAdapter<String>(this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item, listOf("bKash", "Nagad")) {
                override fun getView(pos: Int, convert: View?, parent: ViewGroup): View =
                    (super.getView(pos, convert, parent) as TextView).apply { setTextColor(Color.WHITE) }
            }
            background = rounded("#0F172A", 12); setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
                .apply { setMargins(0, dp(6), 0, dp(6)) }
        }
        wd.addView(method)
        fun input(hintText: String, type: Int) = EditText(this).apply {
            hint = hintText; setTextColor(Color.WHITE); setHintTextColor(Color.parseColor("#94A3B8"))
            inputType = type; background = rounded("#0F172A", 12)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54))
                .apply { setMargins(0, dp(6), 0, dp(6)) }
        }
        val number = input("bKash/Nagad নম্বর · 01XXXXXXXXX", android.text.InputType.TYPE_CLASS_PHONE)
        wd.addView(number)
        val amount = input("Coins (যেমন 5000)", android.text.InputType.TYPE_CLASS_NUMBER)
        wd.addView(amount)
        val wdBtn = bigButton("Withdraw Request পাঠান", "#059669"); wdBtn.isAllCaps = false
        wdBtn.setOnClickListener {
            val coins = amount.text.toString().toIntOrNull() ?: 0
            when (val r = EarnEngine.withdraw(state, coins, number.text.toString())) {
                is EarnEngine.Result.Ok -> {
                    state = r.state; saveState()
                    addHistory("Withdraw request: $coins coins → ${method.selectedItem} ${number.text} (Pending)")
                    toast("Request জমা হয়েছে — Pending"); refresh()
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
        walletPage.addView(wd)
        content.addView(walletScroll); pages += walletScroll

        // History + rules
        val (histScroll, histPage) = pageScroll()
        val hist = card()
        hist.addView(text("🧾 History", 19f, true))
        historyView = text("", 14f, color = Color.parseColor("#CBD5E1"))
        hist.addView(historyView)
        histPage.addView(hist)
        val rules = card()
        rules.addView(text("📜 নিয়ম", 17f, true))
        rules.addView(text(
            "Coin শুধু সম্পূর্ণ ad দেখলেই যোগ হয়। ভুয়া click, bot, একাধিক account বা সময় বদলে coin নিলে balance বাতিল হতে পারে। " +
            "Withdraw যাচাইয়ের পর পাঠানো হয়; আয়ের কোনো guarantee নেই। নিজের ad-এ নিজে click করবেন না।",
            13f, color = Color.parseColor("#94A3B8")))
        histPage.addView(rules)
        content.addView(histScroll); pages += histScroll

        // Banner (above bottom navigation, away from buttons)
        val banner = AdView(this).apply {
            setAdSize(AdSize.BANNER); adUnitId = BuildConfig.ADMOB_BANNER_ID
            loadAd(AdRequest.Builder().build())
        }
        root.addView(banner, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, dp(4), 0, dp(6)) })

        // ---- Bottom navigation ----
        val bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(10))
            setBackgroundColor(Color.parseColor("#0B1220"))
        }
        val navItems = listOf("⌂\nHome", "▶\nEarn", "🎲\nGame", "🛍\nShop", "💰\nWallet")
        navItems.forEachIndexed { i, label ->
            val b = Button(this).apply {
                text = label; textSize = 12f; isAllCaps = false
                setTypeface(typeface, Typeface.BOLD); background = rounded("#111C30", 14)
                contentDescription = label.replace("\n", " ")
                layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f)
                    .apply { setMargins(dp(3), 0, dp(3), 0) }
                setOnClickListener { showPage(i) }
            }
            navBtns += b; bottomNav.addView(b)
        }
        root.addView(bottomNav)
        frame.addView(root, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // ---- Hamburger drawer (overlay) ----
        drawer = FrameLayout(this).apply { visibility = View.GONE }
        val scrim = View(this).apply {
            setBackgroundColor(Color.parseColor("#B3000000"))
            setOnClickListener { drawer.visibility = View.GONE }
        }
        drawer.addView(scrim, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(18))
            setBackgroundColor(Color.parseColor("#111C30"))
            isClickable = true
        }
        panel.addView(text("Nevia", 28f, true))
        panel.addView(text("Ad দেখুন · Coin জমান · Wallet", 13f, color = Color.parseColor("#94A3B8")))
        val drawerChip = Button(this).apply {
            text = "🪙 0 coins"; textSize = 15f; setTextColor(Color.WHITE); isAllCaps = false
            setTypeface(typeface, Typeface.BOLD); background = rounded("#1E293B", 14)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50))
                .apply { setMargins(0, dp(14), 0, dp(10)) }
            setOnClickListener { showPage(4) }
        }
        coinChips += drawerChip; panel.addView(drawerChip)
        val menu = listOf(
            "⌂  Home — মূল পেজ" to 0, "▶  Earn — Ad দেখে coin" to 1,
            "🎲  Game — Dice Match" to 2, "🛍  Shop — Item unlock" to 3,
            "💰  Wallet — Balance" to 4, "💸  Withdraw — Coin তুলুন" to 4,
            "🧾  History — লেনদেন" to 5, "📜  নিয়ম" to 5)
        for ((label, page) in menu) {
            val item = Button(this).apply {
                text = label; textSize = 15f; setTextColor(Color.WHITE); isAllCaps = false
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setPadding(dp(14), 0, dp(10), 0); background = rounded("#1E293B", 12)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
                    .apply { setMargins(0, dp(4), 0, dp(4)) }
                setOnClickListener { showPage(page) }
            }
            panel.addView(item)
        }
        val close = bigButton("✕  Menu বন্ধ করুন", "#334155"); close.isAllCaps = false
        close.setOnClickListener { drawer.visibility = View.GONE }
        panel.addView(close)
        panel.addView(text("Safe mode · দিনে সর্বোচ্চ ${EarnEngine.DAILY_REWARDED_CAP}টি rewarded ad",
            12f, color = Color.parseColor("#94A3B8")))
        val panelScroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#111C30")); isFillViewport = true; addView(panel)
        }
        drawer.addView(panelScroll, FrameLayout.LayoutParams(dp(300), ViewGroup.LayoutParams.MATCH_PARENT)
            .apply { gravity = Gravity.START })
        frame.addView(drawer, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        showPage(0)
        return frame
    }

    private fun refresh() {
        val today = if (state.dayKey == dayKey()) state.rewardedToday else 0
        val cap = if (highMode) EarnEngine.HIGH_DAILY_REWARDED_CAP else EarnEngine.DAILY_REWARDED_CAP
        val hour = state.rewardTimestampsMs.count { System.currentTimeMillis() - it in 0 until 3_600_000L }
        val status = "≈ ৳${"%.0f".format(EarnEngine.takaEstimate(state.balance))} · আজ ad: $today/$cap" +
            if (highMode) " · এই ঘণ্টায়: $hour/${EarnEngine.HOURLY_REWARDED_CAP}" else ""
        balanceViews.forEach { it.text = "${state.balance} coins" }
        statusViews.forEach { it.text = status }
        coinChips.forEach { it.text = "🪙 ${state.balance} coins" }
        topChip?.text = "🪙 ${state.balance}"
        progressBars.forEach { it.max = cap; it.progress = today.coerceAtMost(cap) }
        shopView.text = AdPlan.SHOP.joinToString("\n") { item ->
            val pr = AdPlan.itemProgress(shopProgress, item)
            "${item.nameBn}: $pr/${item.adsNeeded}" + if (AdPlan.isUnlocked(shopProgress, item)) " ✅ Unlock" else ""
        }
        shopBtns.forEach { (item, b) ->
            val unlocked = AdPlan.isUnlocked(shopProgress, item)
            b.text = if (unlocked) "${item.nameBn} ✅ Unlock"
                else "${item.nameBn} — ${AdPlan.itemProgress(shopProgress, item)}/${item.adsNeeded} ad"
            b.isEnabled = !unlocked
            b.alpha = if (unlocked) 0.55f else 1f
        }
        if (::gameScoreView.isInitialized) gameScoreView.text =
            "⭐ ${gameScore.points} points · জয় ${gameScore.wins} · হার ${gameScore.losses} · Draw ${gameScore.draws}" +
            "\n🔥 Streak ${gameScore.streak} (সেরা ${gameScore.bestStreak}) · মোট match ${gameScore.matches}"
        historyView.text = prefs.getString("history", "")?.takeIf { it.isNotBlank() } ?: "এখনো কিছু নেই"
        watchBtns.forEach { b ->
            b.isEnabled = rewardedAd != null
            b.alpha = if (rewardedAd != null) 1f else 0.6f
            b.text = if (rewardedAd != null)
                "▶  Ad দেখুন — ${EarnEngine.COINS_PER_REWARDED_AD} coins পান" else "⏳ Ad load হচ্ছে…"
        }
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
            pendingItem?.let { item ->
                pendingItem = null; sessionNonce = null
                caps = AdPlan.onShown(caps, AdPlan.Placement.REWARDED_ITEM, System.currentTimeMillis(), dayKey()); saveCaps()
                shopProgress = AdPlan.grantItemAd(shopProgress, item); saveShop()
                addHistory("Item ad: ${item.nameBn} ${AdPlan.itemProgress(shopProgress, item)}/${item.adsNeeded}")
                toast(if (AdPlan.isUnlocked(shopProgress, item)) "🎉 ${item.nameBn} unlock!" else "অগ্রগতি: ${AdPlan.itemProgress(shopProgress, item)}/${item.adsNeeded}")
                refresh(); return@show
            }
            when (val r = EarnEngine.grantReward(state, nonce, System.currentTimeMillis(), dayKey(), highMode)) {
                is EarnEngine.Result.Ok -> {
                    state = r.state; saveState()
                    addHistory("+${r.coins} coins (rewarded ad)")
                    toast("🎉 +${r.coins} coins যোগ হয়েছে")
                }
                is EarnEngine.Result.No -> toast(when (r.reason) {
                    EarnEngine.Reject.DAILY_CAP -> "আজকের limit শেষ"
                    EarnEngine.Reject.HOURLY_CAP -> "এই ঘণ্টায় ৩০টি শেষ — পরের ঘণ্টায় আবার"
                    EarnEngine.Reject.COOLDOWN -> "একটু অপেক্ষা করুন"
                    else -> "Coin যোগ হয়নি (যাচাই ব্যর্থ)"
                })
            }
            sessionNonce = null; refresh()
        }
    }
    private fun playMatch() {
        val m = MiniGame.play(gameScore)
        gameScore = m.score; saveGameScore()
        gameResultView.text = "${MiniGame.diceFace(m.playerDice)} ${m.playerDice}  বনাম  ${m.botDice} ${MiniGame.diceFace(m.botDice)}"
        val msg = when (m.outcome) {
            MiniGame.Outcome.WIN -> "🎉 জিতেছেন! +${m.pointsEarned} points"
            MiniGame.Outcome.DRAW -> "🤝 Draw! +${m.pointsEarned} points"
            MiniGame.Outcome.LOSE -> "😔 হারলেন — আবার চেষ্টা করুন"
        }
        toast(msg); refresh()
        // Let the player SEE the result first, then attempt the ad.
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ attemptMatchAd() }, 1200)
    }
    private fun attemptMatchAd() {
        // Match finished = natural break: attempt an ad after EVERY match.
        // AdPlan caps (daily limit + gaps) still protect the AdMob account;
        // when a cap blocks it, no ad shows and the game continues.
        caps = AdPlan.onTaskFinished(caps, dayKey()); saveCaps()
        if (AdPlan.canShow(caps, AdPlan.Placement.INTERSTITIAL_TASK_END, System.currentTimeMillis(), dayKey()))
            showInterstitial()
    }
    private fun showInterstitial() {
        val ad = interstitialAd ?: run { loadInterstitial(); return }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                caps = AdPlan.onShown(caps, AdPlan.Placement.INTERSTITIAL_TASK_END, System.currentTimeMillis(), dayKey()); saveCaps()
            }
            override fun onAdDismissedFullScreenContent() { interstitialAd = null; loadInterstitial() }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { interstitialAd = null; loadInterstitial() }
        }
        ad.show(this)
    }
    private fun loadGameScore() {
        gameScore = MiniGame.Score(
            points = prefs.getInt("gamePoints", 0), wins = prefs.getInt("gameWins", 0),
            losses = prefs.getInt("gameLosses", 0), draws = prefs.getInt("gameDraws", 0),
            streak = prefs.getInt("gameStreak", 0), bestStreak = prefs.getInt("gameBest", 0),
            matches = prefs.getInt("gameMatches", 0))
    }
    private fun saveGameScore() {
        prefs.edit().putInt("gamePoints", gameScore.points).putInt("gameWins", gameScore.wins)
            .putInt("gameLosses", gameScore.losses).putInt("gameDraws", gameScore.draws)
            .putInt("gameStreak", gameScore.streak).putInt("gameBest", gameScore.bestStreak)
            .putInt("gameMatches", gameScore.matches).apply()
    }
    private fun loadInterstitial() {
        if (interstitialLoading || interstitialAd != null) return
        interstitialLoading = true
        InterstitialAd.load(this, BuildConfig.ADMOB_INTERSTITIAL_ID, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitialLoading = false; interstitialAd = ad }
                override fun onAdFailedToLoad(e: LoadAdError) { interstitialLoading = false; interstitialAd = null }
            })
    }
    private fun onTaskFinished() {
        caps = AdPlan.onTaskFinished(caps, dayKey()); saveCaps()
        toast("🎉 Task শেষ!")
        if (AdPlan.canShow(caps, AdPlan.Placement.INTERSTITIAL_TASK_END, System.currentTimeMillis(), dayKey()))
            showInterstitial()
        refresh()
    }
    private fun showRewardedForItem(item: AdPlan.ShopItem) {
        if (AdPlan.isUnlocked(shopProgress, item)) { toast("ইতিমধ্যে unlock ✅"); return }
        if (!AdPlan.canShow(caps, AdPlan.Placement.REWARDED_ITEM, System.currentTimeMillis(), dayKey())) {
            toast("আজকের item-ad limit শেষ"); return
        }
        pendingItem = item; showRewarded()
    }
    private fun loadAppOpen() {
        AppOpenAd.load(this, BuildConfig.ADMOB_APP_OPEN_ID, AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) { appOpenAd = ad }
                override fun onAdFailedToLoad(e: LoadAdError) { appOpenAd = null }
            })
    }
    override fun onResume() {
        super.onResume()
        // App-open only on return, max 3/day, 4h apart (AdPlan caps).
        if (AdPlan.canShow(caps, AdPlan.Placement.APP_OPEN, System.currentTimeMillis(), dayKey())) {
            appOpenAd?.let { ad ->
                caps = AdPlan.onShown(caps, AdPlan.Placement.APP_OPEN, System.currentTimeMillis(), dayKey()); saveCaps()
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() { appOpenAd = null; loadAppOpen() }
                }
                ad.show(this)
            }
        }
    }
    private fun loadCaps() {
        caps = AdPlan.Caps(
            dayKey = prefs.getString("capDay", "") ?: "",
            interstitialToday = prefs.getInt("capInter", 0),
            appOpenToday = prefs.getInt("capOpen", 0),
            itemRewardedToday = prefs.getInt("capItem", 0),
            lastInterstitialAtMs = prefs.getLong("capLastInter", 0),
            lastAppOpenAtMs = prefs.getLong("capLastOpen", 0),
            lastFullscreenAtMs = prefs.getLong("capLastFull", 0),
            tasksSinceInterstitial = prefs.getInt("capTasks", 0))
    }
    private fun saveCaps() {
        prefs.edit().putString("capDay", caps.dayKey)
            .putInt("capInter", caps.interstitialToday).putInt("capOpen", caps.appOpenToday)
            .putInt("capItem", caps.itemRewardedToday)
            .putLong("capLastInter", caps.lastInterstitialAtMs)
            .putLong("capLastOpen", caps.lastAppOpenAtMs)
            .putLong("capLastFull", caps.lastFullscreenAtMs)
            .putInt("capTasks", caps.tasksSinceInterstitial).apply()
    }
    private fun loadShop() {
        shopProgress = AdPlan.SHOP.associate { it.id to prefs.getInt("shop_" + it.id, 0) }
    }
    private fun saveShop() {
        val e = prefs.edit()
        for ((k, v) in shopProgress) e.putInt("shop_" + k, v)
        e.apply()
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
            rewardTimestampsMs = (prefs.getString("rewardTimes", "") ?: "").split(",").mapNotNull { it.toLongOrNull() },
        )
    }
    private fun saveState() {
        prefs.edit()
            .putInt("balance", state.balance).putString("dayKey", state.dayKey)
            .putInt("rewardedToday", state.rewardedToday)
            .putLong("lastRewardAt", state.lastRewardAtMs).putLong("lastSeen", state.lastSeenMs)
            .putString("nonces", state.usedNonces.joinToString(","))
            .putString("rewardTimes", state.rewardTimestampsMs.joinToString(","))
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

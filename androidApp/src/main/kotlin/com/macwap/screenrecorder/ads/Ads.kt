package com.macwap.screenrecorder.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

/** What the website's admin panel says about ads, from /api/config. */
data class AdConfig(
  val enabled: Boolean = false,
  val test: Boolean = false,
  val banner: String = "",
  val interstitial: String = "",
  val appOpen: String = "",
  val interstitialEvery: Int = 3,
) {
  // Google's sample ad units: always fill, never pay, safe to tap.
  val bannerId get() = if (test) "ca-app-pub-3940256099942544/9214589741" else banner
  val interstitialId get() = if (test) "ca-app-pub-3940256099942544/1033173712" else interstitial
  val appOpenId get() = if (test) "ca-app-pub-3940256099942544/9257395921" else appOpen
}

/**
 * AdMob for the Android app. The admin panel turns ads on or off, picks test ads and sets the ad unit IDs;
 * the last answer is kept so ads work offline too. Ads only load after the consent form where the law needs one.
 */
object Ads {
  private const val TAG = "Ads"
  private const val CONFIG_URL = "https://recorder.macwap.com/api/config"
  private const val PREFS = "ads"

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private val _config = MutableStateFlow(AdConfig())
  val config: StateFlow<AdConfig> = _config.asStateFlow()

  /** True once consent allows ads and the SDK is started. */
  private val _ready = MutableStateFlow(false)
  val ready: StateFlow<Boolean> = _ready.asStateFlow()

  private val sdkStarted = AtomicBoolean(false)
  private var interstitial: InterstitialAd? = null
  private var interstitialLoading = false
  private var lastSavedCount = -1
  private var interstitialDue = false
  private var appOpenShown = false

  /** Called from the main screen. [coldStart] is false when Android rebuilt the screen. */
  fun start(activity: Activity, coldStart: Boolean, showAppOpen: Boolean) {
    val app = activity.applicationContext
    val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    _config.value = parse(prefs.getString("config", null))
    // Async work only keeps a weak hold on the screen, so a closed screen is not kept in memory.
    val ref = WeakReference(activity)
    afterConfig(ref, coldStart && showAppOpen)
    scope.launch {
      fetch(app)?.let { json ->
        prefs.edit().putString("config", json).apply()
        val before = _config.value
        _config.value = parse(json)
        if (before.test != _config.value.test || before.interstitialId != _config.value.interstitialId) {
          interstitial = null
        }
        afterConfig(ref, coldStart && showAppOpen)
      }
    }
  }

  private fun alive(ref: WeakReference<Activity>): Activity? =
    ref.get()?.takeIf { !it.isFinishing && !it.isDestroyed }

  private fun afterConfig(ref: WeakReference<Activity>, appOpen: Boolean) {
    if (!_config.value.enabled) return
    val activity = alive(ref) ?: return
    requestConsent(activity) {
      val a = alive(ref) ?: return@requestConsent
      startSdk(a)
      preloadInterstitial(a.applicationContext)
      if (appOpen) showAppOpen(ref)
    }
  }

  private var consentAsked = false

  private fun requestConsent(activity: Activity, onReady: () -> Unit) {
    val info = UserMessagingPlatform.getConsentInformation(activity)
    // Ask once per app run; later calls only go on when ads are already allowed.
    if (consentAsked) {
      if (info.canRequestAds()) onReady()
      return
    }
    consentAsked = true
    info.requestConsentInfoUpdate(
      activity,
      ConsentRequestParameters.Builder().build(),
      {
        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { err ->
          if (err != null) Log.w(TAG, "Consent form: ${err.message}")
          if (info.canRequestAds()) onReady()
        }
      },
      { err ->
        Log.w(TAG, "Consent info: ${err.message}")
        if (info.canRequestAds()) onReady()
      },
    )
    // A choice from an earlier visit is good straight away.
    if (info.canRequestAds()) onReady()
  }

  private fun startSdk(context: Context) {
    if (!sdkStarted.compareAndSet(false, true)) return
    MobileAds.initialize(context.applicationContext) { _ready.value = true }
  }

  // region interstitial

  private fun preloadInterstitial(context: Context) {
    val c = _config.value
    if (!c.enabled || c.interstitialEvery <= 0 || c.interstitialId.isBlank()) return
    if (interstitial != null || interstitialLoading) return
    interstitialLoading = true
    InterstitialAd.load(
      context.applicationContext,
      c.interstitialId,
      AdRequest.Builder().build(),
      object : InterstitialAdLoadCallback() {
        override fun onAdLoaded(ad: InterstitialAd) {
          interstitialLoading = false
          interstitial = ad
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
          interstitialLoading = false
          Log.w(TAG, "Interstitial: ${error.message}")
        }
      },
    )
  }

  /** Counts saved videos; every Nth one earns an interstitial the next time the app is on screen. */
  fun onSavedCount(count: Int) {
    if (lastSavedCount < 0) {
      lastSavedCount = count
      return
    }
    if (count <= lastSavedCount) return
    lastSavedCount = count
    val every = _config.value.interstitialEvery
    if (_config.value.enabled && every > 0 && count % every == 0) interstitialDue = true
  }

  /** Shows a waiting interstitial while nothing is being recorded. */
  fun maybeShowInterstitial(activity: Activity, recording: Boolean) {
    val app = activity.applicationContext
    if (!interstitialDue || recording || !_ready.value) {
      if (_ready.value) preloadInterstitial(app)
      return
    }
    val ad = interstitial ?: return preloadInterstitial(app)
    interstitialDue = false
    interstitial = null
    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
      override fun onAdDismissedFullScreenContent() = preloadInterstitial(app)
      override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) = preloadInterstitial(app)
    }
    ad.show(activity)
  }

  // endregion

  private fun showAppOpen(ref: WeakReference<Activity>) {
    val c = _config.value
    if (appOpenShown || c.appOpenId.isBlank()) return
    val context = alive(ref)?.applicationContext ?: return
    appOpenShown = true
    val asked = System.currentTimeMillis()
    AppOpenAd.load(
      context,
      c.appOpenId,
      AdRequest.Builder().build(),
      object : AppOpenAd.AppOpenAdLoadCallback() {
        override fun onAdLoaded(ad: AppOpenAd) {
          // Too late feels like a surprise rather than part of opening the app.
          val activity = alive(ref) ?: return
          if (System.currentTimeMillis() - asked > 5000) return
          ad.show(activity)
        }

        override fun onAdFailedToLoad(error: LoadAdError) { Log.w(TAG, "App open: ${error.message}") }
      },
    )
  }

  private suspend fun fetch(context: Context): String? = withContext(Dispatchers.IO) {
    runCatching {
      val conn = URL(CONFIG_URL).openConnection() as HttpURLConnection
      conn.connectTimeout = 8000
      conn.readTimeout = 8000
      conn.setRequestProperty("Accept", "application/json")
      try {
        if (conn.responseCode != 200) null else conn.inputStream.bufferedReader().readText()
      } finally {
        conn.disconnect()
      }
    }.onFailure { Log.w(TAG, "Config: ${it.message}") }.getOrNull()
  }

  private fun parse(json: String?): AdConfig {
    if (json.isNullOrBlank()) return AdConfig()
    return runCatching {
      val a = JSONObject(json).getJSONObject("ads")
      AdConfig(
        enabled = a.optBoolean("enabled", false),
        test = a.optBoolean("test", false),
        banner = a.optString("banner", ""),
        interstitial = a.optString("interstitial", ""),
        appOpen = a.optString("appOpen", ""),
        interstitialEvery = a.optInt("interstitialEvery", 3),
      )
    }.getOrDefault(AdConfig())
  }
}

/** An adaptive banner across the bottom of the screen, above the navigation bar. */
@Composable
fun AdBanner() {
  val config by Ads.config.collectAsState()
  val ready by Ads.ready.collectAsState()
  if (!config.enabled || !ready || config.bannerId.isBlank()) return
  val width = LocalConfiguration.current.screenWidthDp
  key(config.bannerId, width) {
    AndroidView(
      modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
      factory = { ctx ->
        AdView(ctx).apply {
          setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, width))
          adUnitId = config.bannerId
          adListener = object : AdListener() {
            override fun onAdFailedToLoad(error: LoadAdError) { Log.w("Ads", "Banner: ${error.message}") }
          }
          loadAd(AdRequest.Builder().build())
        }
      },
      onRelease = { it.destroy() },
    )
  }
}

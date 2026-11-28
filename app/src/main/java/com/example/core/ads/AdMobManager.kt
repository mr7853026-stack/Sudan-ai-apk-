package com.example.core.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.config.Constants
import com.example.ui.theme.BrandEmeraldGreen
import com.example.ui.theme.BrandMatteBlack
import com.example.ui.theme.TextSecondaryDark
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AdMobManager"

object AdMobManager {
    private val initialized = AtomicBoolean(false)
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun initialize(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        initScope.launch {
            try {
                MobileAds.initialize(appContext) {
                    Log.d(TAG, "Google Mobile Ads SDK initialized.")
                }
            } catch (t: Throwable) {
                initialized.set(false)
                Log.w(TAG, "AdMob initialization skipped or unavailable: ${t.message}")
            }
        }
    }
}

class RewardedAdController(context: Context) {
    private val appContext = context.applicationContext
    private var rewardedAd: RewardedAd? = null

    private val _isAdReady = MutableStateFlow(false)
    val isAdReady: StateFlow<Boolean> = _isAdReady.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun preload() {
        if (rewardedAd != null || _isLoading.value) return
        _isLoading.value = true
        try {
            val request = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                Constants.ADMOB_REWARDED_AD_UNIT_ID,
                request,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        _isLoading.value = false
                        _isAdReady.value = true
                        Log.d(TAG, "Rewarded ad loaded successfully.")
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        _isLoading.value = false
                        _isAdReady.value = false
                        Log.w(TAG, "Rewarded ad failed to load: ${error.message}")
                    }
                }
            )
        } catch (t: Throwable) {
            _isLoading.value = false
            _isAdReady.value = false
            Log.w(TAG, "Rewarded ad load unavailable: ${t.message}")
        }
    }

    fun showRewardedAd(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (activity == null) {
            onError("Unable to open ad without an active screen.")
            return
        }

        val currentAd = rewardedAd
        if (currentAd != null) {
            presentAd(activity, currentAd, onRewardEarned, onError)
            return
        }

        // Load on demand and show once ready
        _isLoading.value = true
        try {
            val request = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                Constants.ADMOB_REWARDED_AD_UNIT_ID,
                request,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        _isLoading.value = false
                        _isAdReady.value = true
                        presentAd(activity, ad, onRewardEarned, onError)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        _isLoading.value = false
                        _isAdReady.value = false
                        onError(error.message)
                    }
                }
            )
        } catch (t: Throwable) {
            _isLoading.value = false
            _isAdReady.value = false
            onError(t.localizedMessage ?: "Ad service unavailable.")
        }
    }

    private fun presentAd(
        activity: Activity,
        ad: RewardedAd,
        onRewardEarned: () -> Unit,
        onError: (String) -> Unit
    ) {
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                _isAdReady.value = false
                preload()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                _isAdReady.value = false
                onError(adError.message)
                preload()
            }
        }
        ad.show(activity) {
            onRewardEarned()
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AdMobBannerBar(
    isVip: Boolean,
    modifier: Modifier = Modifier
) {
    if (isVip) return

    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(BrandMatteBlack)
            .border(width = 0.5.dp, color = BrandEmeraldGreen.copy(alpha = 0.35f))
            .padding(vertical = 4.dp)
            .heightIn(min = 52.dp)
            .testTag("admob_banner_bar"),
        contentAlignment = Alignment.Center
    ) {
        if (isInspection) {
            Text(
                text = "AdMob Banner (${Constants.ADMOB_BANNER_AD_UNIT_ID})",
                fontSize = 11.sp,
                color = TextSecondaryDark
            )
        } else {
            val adView = remember(context) {
                runCatching {
                    AdView(context).apply {
                        setAdSize(AdSize.BANNER)
                        adUnitId = Constants.ADMOB_BANNER_AD_UNIT_ID
                        adListener = object : AdListener() {
                            override fun onAdFailedToLoad(error: LoadAdError) {
                                Log.w(TAG, "Banner failed to load: ${error.message}")
                            }
                        }
                        loadAd(AdRequest.Builder().build())
                    }
                }.getOrNull()
            }

            if (adView != null) {
                DisposableEffect(adView) {
                    onDispose {
                        runCatching { adView.destroy() }
                    }
                }
                AndroidView(
                    factory = { adView },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = "Sudan AI • AdMob",
                    fontSize = 11.sp,
                    color = TextSecondaryDark
                )
            }
        }
    }
}

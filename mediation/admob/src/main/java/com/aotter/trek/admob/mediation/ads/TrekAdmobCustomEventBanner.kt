package com.aotter.trek.admob.mediation.ads

import android.os.Handler
import android.os.Looper
import com.aotter.net.trek.TrekAds
import com.aotter.net.trek.TrekLogLevel
import com.aotter.net.trek.ads.TrekAdRequest
import com.aotter.net.trek.ads.TrekBannerAdView
import com.aotter.trek.admob.mediation.BuildConfig
import com.aotter.trek.admob.mediation.TrekAdmobDataKey
import com.aotter.trek.admob.mediation.extension.logAt
import com.google.android.gms.ads.mediation.MediationAdLoadCallback
import com.google.android.gms.ads.mediation.MediationAdapter
import com.google.android.gms.ads.mediation.MediationBannerAd
import com.google.android.gms.ads.mediation.MediationBannerAdCallback
import com.google.android.gms.ads.mediation.MediationBannerAdConfiguration
import org.json.JSONObject
import java.lang.ref.WeakReference

// MediationAdapter is deprecated, but it is how classic GMA tells an adapter its ad was dropped (see onDestroy).
@Suppress("DEPRECATION")
class TrekAdmobCustomEventBanner : TrekAdmobCustomEventBase(), MediationAdapter {

    private var TAG: String = TrekAdmobCustomEventBanner::class.java.simpleName

    // Weak: Next-Gen never calls onDestroy and may keep this adapter, which must not keep the banner.
    private var trekBannerAdView: WeakReference<TrekBannerAdView>? = null

    private var destroyed = false

    override fun loadBannerAd(
        mediationNativeAdConfiguration: MediationBannerAdConfiguration,
        mediationAdLoadCallback: MediationAdLoadCallback<MediationBannerAd, MediationBannerAdCallback>
    ) {


        try {

            val serverParameter = JSONObject(
                mediationNativeAdConfiguration.serverParameters.getString(
                    SERVER_PARAMETER
                ) ?: ""
            )

            val clientId = serverParameter.getString(CLIENT_ID)

            val placeUid = serverParameter.getString(PLACE_UID)

            val context = mediationNativeAdConfiguration.context

            if (clientId.isNullOrEmpty()) {
                throw IllegalArgumentException(NEED_CLIENT_ID_TAG)
            }

            if (placeUid.isNullOrEmpty()) {
                throw IllegalArgumentException(NEED_PLACE_UUID_TAG)
            }

            val category =
                mediationNativeAdConfiguration.mediationExtras.getString(TrekAdmobDataKey.CATEGORY)
                    ?: ""

            val contentUrl =
                mediationNativeAdConfiguration.mediationExtras.getString(TrekAdmobDataKey.CONTENT_URL)
                    ?: ""

            val contentTitle =
                mediationNativeAdConfiguration.mediationExtras.getString(TrekAdmobDataKey.CONTENT_TITLE)
                    ?: ""

            logAt(TrekLogLevel.DETAIL, TAG, "clientId : $clientId")

            logAt(TrekLogLevel.DETAIL, TAG, "placeUid : $placeUid")

            logAt(TrekLogLevel.DETAIL, TAG, "category : $category")

            logAt(TrekLogLevel.DETAIL, TAG, "contentUrl : $contentUrl")

            logAt(TrekLogLevel.DETAIL, TAG, "contentTitle : $contentTitle")

            TrekAds.initialize(
                context,
                clientId,
                object : TrekAds.OnInitializationCompleteListener {
                    override fun onInitializationComplete() {

                        if (destroyed) return

                        trekBannerAdView = WeakReference(TrekBannerAdView(context, null).apply {

                            val trekAdmobCustomBannerEventLoader =
                                TrekAdmobCustomBannerEventLoader(this, mediationAdLoadCallback)

                            this.setAdListener(
                                trekAdmobCustomBannerEventLoader
                            )

                            val trekAdRequest = TrekAdRequest
                                .Builder()
                                .setCategory(category)
                                .setContentUrl(contentUrl)
                                .setContentTitle(contentTitle)
                                .setMediationVersion(BuildConfig.MEDIATION_VERSION)
                                .setMediationVersionCode(BuildConfig.MEDIATION_VERSION_CODE.toInt())
                                .build()

                            this.preload = false

                            this.autoRefresh = false

                            this.setPlaceUid(placeUid)

                            this.loadAd(trekAdRequest)

                        })

                    }

                }
            )

        } catch (e: Exception) {

            throw Exception(e.toString())

        }

    }

    /**
     * Classic GMA calls this when it drops the ad: its AdView was destroyed, or a refresh replaced it. It is the only
     * signal a mediation banner gets, so destroy the banner here instead of leaving it to the Activity's end. Next-Gen
     * never calls it; the core lets those banners be collected.
     */
    override fun onDestroy() {

        logAt(TrekLogLevel.DETAIL, TAG, "Banner dropped by GMA, destroy.")

        destroyed = true

        val banner = trekBannerAdView?.get() ?: return

        trekBannerAdView = null

        // The banner's WebView must be destroyed on the main thread.
        if (Looper.myLooper() == Looper.getMainLooper()) banner.destroy() else Handler(Looper.getMainLooper()).post { banner.destroy() }

    }

    // The banner follows the Activity's lifecycle itself.
    override fun onPause() {}

    override fun onResume() {}


}
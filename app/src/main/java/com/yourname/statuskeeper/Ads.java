package com.yourname.statuskeeper;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

/** One full-screen ad after every 3 saved files. */
final class Ads {
    private static final int SAVES_PER_AD = 3;
    private static InterstitialAd ad;
    private static boolean started;
    private static boolean loading;

    /** Asks for ad consent where the law requires it, then starts AdMob. */
    static void init(Activity activity) {
        ConsentInformation consent = UserMessagingPlatform.getConsentInformation(activity);
        consent.requestConsentInfoUpdate(activity, new ConsentRequestParameters.Builder().build(),
                () -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity,
                        error -> startIfAllowed(activity, consent)),
                error -> startIfAllowed(activity, consent));
        startIfAllowed(activity, consent);
    }

    private static void startIfAllowed(Activity activity, ConsentInformation consent) {
        if (!consent.canRequestAds()) return;
        if (!started) {
            started = true;
            MobileAds.initialize(activity.getApplicationContext(), status -> { });
        }
        load(activity.getApplicationContext());
    }

    private static void load(Context context) {
        if (!started || loading || ad != null) return;
        loading = true;
        InterstitialAd.load(context, context.getString(R.string.admob_interstitial_id),
                new AdRequest.Builder().build(), new InterstitialAdLoadCallback() {
                    @Override public void onAdLoaded(InterstitialAd loaded) {
                        ad = loaded;
                        loading = false;
                    }
                    @Override public void onAdFailedToLoad(LoadAdError error) {
                        loading = false;
                    }
                });
    }

    /** Call only after a file has been saved successfully. */
    static void onSaved(Activity activity) {
        SharedPreferences prefs = activity.getSharedPreferences("ads", Context.MODE_PRIVATE);
        int count = prefs.getInt("saves", 0) + 1;
        if (count >= SAVES_PER_AD && ad != null && !activity.isFinishing()) {
            count = 0;
            ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override public void onAdDismissedFullScreenContent() {
                    load(activity.getApplicationContext());
                }
                @Override public void onAdFailedToShowFullScreenContent(AdError error) {
                    load(activity.getApplicationContext());
                }
            });
            ad.show(activity);
            ad = null;
        } else {
            load(activity.getApplicationContext());
        }
        prefs.edit().putInt("saves", count).apply();
    }
}

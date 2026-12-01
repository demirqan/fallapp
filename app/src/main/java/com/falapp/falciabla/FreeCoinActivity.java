package com.falapp.falciabla;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.falapp.falciabla.models.User;
import com.falapp.falciabla.utils.DatabaseHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

public class FreeCoinActivity extends AppCompatActivity {

    private static final long DAILY_BONUS_INTERVAL = 24L * 60L * 60L * 1000L;
    private static final int AD_REWARD_COINS = 5;
    private static final int DAILY_BONUS_COINS = 5;

    private RewardedAd rewardedAd;
    private boolean isAdLoading = false;

    private DatabaseHelper dbHelper;
    private User currentUser;

    private MaterialToolbar toolbar;
    private TextView tvCoins;
    private CardView cardWatchAd;
    private CardView cardDailyBonus;
    private Button btnWatchAd;
    private Button btnDailyBonus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_free_coin);

        dbHelper = new DatabaseHelper(this);
        currentUser = dbHelper.getUser();

        if (currentUser == null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        initViews();
        setupToolbar();
        updateCoinsDisplay();
        setupFreeCoinActions();
        refreshDailyBonusState();

        MobileAds.initialize(this, initializationStatus -> runOnUiThread(this::loadRewardedAd));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (dbHelper != null) {
            currentUser = dbHelper.getUser();
            if (currentUser != null && tvCoins != null) {
                updateCoinsDisplay();
                refreshDailyBonusState();
            }
        }
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        tvCoins = findViewById(R.id.tv_coins);
        cardWatchAd = findViewById(R.id.card_watch_ad);
        cardDailyBonus = findViewById(R.id.card_daily_bonus);
        btnWatchAd = findViewById(R.id.btn_watch_ad);
        btnDailyBonus = findViewById(R.id.btn_daily_bonus);
    }

    private void setupToolbar() {
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Ücretsiz Altın Kazan");
        }
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
    }

    private void updateCoinsDisplay() {
        if (currentUser != null) {
            tvCoins.setText(String.valueOf(currentUser.getCoins()));
        }
    }

    private void setupFreeCoinActions() {
        cardWatchAd.setOnClickListener(v -> watchAdForCoins());
        btnWatchAd.setOnClickListener(v -> watchAdForCoins());

        cardDailyBonus.setOnClickListener(v -> claimDailyBonus());
        btnDailyBonus.setOnClickListener(v -> claimDailyBonus());
    }

    private void watchAdForCoins() {
        if (rewardedAd != null) {
            showRewardedAd();
            return;
        }

        if (!isAdLoading) {
            loadRewardedAd();
        }

        Toast.makeText(this, "Reklam hazırlanıyor. Lütfen biraz sonra tekrar deneyin.",
                Toast.LENGTH_SHORT).show();
    }

    private void loadRewardedAd() {
        if (isFinishing() || isAdLoading || rewardedAd != null) {
            return;
        }

        isAdLoading = true;
        btnWatchAd.setEnabled(false);

        AdRequest adRequest = new AdRequest.Builder().build();
        RewardedAd.load(
                this,
                "ca-app-pub-5042635078560836/8569397728",
                adRequest,
                new RewardedAdLoadCallback() {
                    @Override
                    public void onAdLoaded(@NonNull RewardedAd ad) {
                        rewardedAd = ad;
                        isAdLoading = false;
                        btnWatchAd.setEnabled(true);
                        Log.d("FreeCoinActivity", "Ödüllü reklam yüklendi.");
                    }

                    @Override
                    public void onAdFailedToLoad(@NonNull com.google.android.gms.ads.LoadAdError adError) {
                        rewardedAd = null;
                        isAdLoading = false;
                        btnWatchAd.setEnabled(false);
                        Log.e("FreeCoinActivity", "Ödüllü reklam yüklenemedi: " + adError.getMessage());
                    }
                }
        );
    }

    private void showRewardedAd() {
        if (rewardedAd == null) {
            watchAdForCoins();
            return;
        }

        RewardedAd adToShow = rewardedAd;
        rewardedAd = null;
        btnWatchAd.setEnabled(false);

        adToShow.show(this, rewardItem -> {
            addCoinsToUser(AD_REWARD_COINS);
            Toast.makeText(this,
                    "Reklam izlediğin için " + AD_REWARD_COINS + " altın kazandın!",
                    Toast.LENGTH_SHORT).show();
        });

        // Bir sonraki reklamı yükle.
        loadRewardedAd();
    }

    private void claimDailyBonus() {
        SharedPreferences prefs = getSharedPreferences("FalAppPrefs", MODE_PRIVATE);
        long lastClaimTime = prefs.getLong("last_daily_bonus_time", 0L);
        long now = System.currentTimeMillis();

        if (now - lastClaimTime < DAILY_BONUS_INTERVAL) {
            refreshDailyBonusState();
            Toast.makeText(this, "Günlük bonusunu daha önce aldın. Sonraki bonus için beklemelisin.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        addCoinsToUser(DAILY_BONUS_COINS);
        prefs.edit().putLong("last_daily_bonus_time", now).apply();

        Toast.makeText(this, "Günlük bonusun: " + DAILY_BONUS_COINS + " altın!",
                Toast.LENGTH_SHORT).show();
        refreshDailyBonusState();
    }

    private void refreshDailyBonusState() {
        SharedPreferences prefs = getSharedPreferences("FalAppPrefs", MODE_PRIVATE);
        long lastClaimTime = prefs.getLong("last_daily_bonus_time", 0L);
        long elapsed = System.currentTimeMillis() - lastClaimTime;

        if (lastClaimTime > 0L && elapsed < DAILY_BONUS_INTERVAL) {
            long remainingMillis = DAILY_BONUS_INTERVAL - elapsed;
            long remainingHours = (remainingMillis + 3_599_999L) / 3_600_000L;
            btnDailyBonus.setEnabled(false);
            btnDailyBonus.setText("Tekrar almak için " + remainingHours + " saat bekle");
        } else {
            btnDailyBonus.setEnabled(true);
            btnDailyBonus.setText("Günlük 5 Altın Al");
        }
    }

    private void addCoinsToUser(int amount) {
        if (currentUser == null) {
            return;
        }

        currentUser.addCoins(amount);
        dbHelper.updateUserCoins(currentUser.getId(), currentUser.getCoins());
        updateCoinsDisplay();
    }
}

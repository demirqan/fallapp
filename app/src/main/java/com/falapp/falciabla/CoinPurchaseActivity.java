package com.falapp.falciabla;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.falapp.falciabla.models.User;
import com.falapp.falciabla.utils.BillingManager;
import com.falapp.falciabla.utils.DatabaseHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class CoinPurchaseActivity extends AppCompatActivity implements BillingManager.BillingCallback {

    private DatabaseHelper dbHelper;
    private User currentUser;
    private BillingManager billingManager;

    private MaterialToolbar toolbar;
    private TextView tvCoins;
    private CardView cardSmallPack;
    private CardView cardMediumPack;
    private CardView cardLargePack;
    private BottomNavigationView bottomNavigationView;
    private TextView tvSmallPackPrice;
    private TextView tvMediumPackPrice;
    private TextView tvLargePackPrice;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_coin_purchase);

        dbHelper = new DatabaseHelper(this);
        currentUser = dbHelper.getUser();

        if (currentUser == null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        initViews();
        setupToolbar();

        billingManager = new BillingManager(this, this, dbHelper, currentUser, this);

        updateCoinsDisplay();
        setupCoinPacks();
        setupBottomNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (dbHelper != null) {
            currentUser = dbHelper.getUser();
            if (currentUser != null && tvCoins != null) {
                updateCoinsDisplay();
            }
        }
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        tvCoins = findViewById(R.id.tv_coins);
        cardSmallPack = findViewById(R.id.card_small_pack);
        cardMediumPack = findViewById(R.id.card_medium_pack);
        cardLargePack = findViewById(R.id.card_large_pack);
        bottomNavigationView = findViewById(R.id.bottom_navigation);
        tvSmallPackPrice = findViewById(R.id.tv_small_pack_price);
        tvMediumPackPrice = findViewById(R.id.tv_medium_pack_price);
        tvLargePackPrice = findViewById(R.id.tv_large_pack_price);
    }

    private void setupToolbar() {
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Altın Satın Al");
        }
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
    }

    private void updateCoinsDisplay() {
        if (currentUser != null) {
            tvCoins.setText(String.valueOf(currentUser.getCoins()));
        }
    }

    private void setupCoinPacks() {
        // Fiyatlar mağaza ürünleriyle aynı tutulmuştur.
        tvSmallPackPrice.setText("₺11,99");
        tvMediumPackPrice.setText("₺22,99");
        tvLargePackPrice.setText("₺47,99");

        cardSmallPack.setOnClickListener(v ->
                billingManager.startPurchaseFlow(BillingManager.PRODUCT_COINS_50));

        cardMediumPack.setOnClickListener(v ->
                billingManager.startPurchaseFlow(BillingManager.PRODUCT_COINS_120));

        cardLargePack.setOnClickListener(v ->
                billingManager.startPurchaseFlow(BillingManager.PRODUCT_COINS_300));
    }

    private void setupBottomNavigation() {
        bottomNavigationView.setSelectedItemId(R.id.nav_home);

        bottomNavigationView.setOnNavigationItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.nav_home) {
                finish();
                return true;
            } else if (itemId == R.id.nav_readings) {
                startActivity(new Intent(this, MyReadingsActivity.class));
                return true;
            } else if (itemId == R.id.nav_horoscope) {
                startActivity(new Intent(this, HoroscopeActivity.class));
                return true;
            } else if (itemId == R.id.nav_premium) {
                startActivity(new Intent(this, PremiumActivity.class));
                return true;
            }

            return false;
        });
    }

    @Override
    protected void onDestroy() {
        if (billingManager != null) {
            billingManager.endConnection();
        }
        super.onDestroy();
    }

    @Override
    public void onBillingSetupFinished(boolean isSuccess) {
        if (!isSuccess) {
            Toast.makeText(this, "Ödeme sistemi başlatılamadı.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onPurchaseSuccess(String productId, int coins, boolean isPremium) {
        if (productId.equals(BillingManager.PRODUCT_PREMIUM_LIFETIME)
                || productId.equals(BillingManager.SUBSCRIPTION_PREMIUM_MONTHLY)
                || productId.equals(BillingManager.SUBSCRIPTION_PREMIUM_YEARLY)) {

            Toast.makeText(this, "Premium üyeliğiniz aktifleştirildi!", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, PremiumActivity.class));
            finish();
        } else {
            currentUser = dbHelper.getUser();
            updateCoinsDisplay();
            Toast.makeText(this, coins + " altın başarıyla satın alındı!", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onPurchaseFailed(int errorCode, String errorMessage) {
        Toast.makeText(this, "Satın alma işlemi başarısız: " + errorMessage,
                Toast.LENGTH_SHORT).show();
    }
}

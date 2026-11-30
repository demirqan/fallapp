package com.falapp.falciabla;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.falapp.falciabla.api.ChatGPTService;
import com.falapp.falciabla.models.User;
import com.falapp.falciabla.utils.DatabaseHelper;
import com.falapp.falciabla.utils.FalLimitManager;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.tabs.TabLayout;

public class HoroscopeActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private User currentUser;
    private ChatGPTService chatGPTService;

    private MaterialToolbar toolbar;
    private TabLayout tabLayout;
    private ImageView ivZodiacSign;
    private TextView tvZodiacSign;
    private TextView tvHoroscope;
    private CardView cardZodiacSign;
    private View progressBar;
    private BottomNavigationView bottomNavigationView;

    private final String[] zodiacSigns = {
            "Koç", "Boğa", "İkizler", "Yengeç", "Aslan", "Başak",
            "Terazi", "Akrep", "Yay", "Oğlak", "Kova", "Balık"
    };

    private final String[] periods = {"Günlük", "Haftalık", "Aylık"};

    private String currentZodiacSign = null;
    private String currentPeriod = "Günlük";

    private static final int HOROSCOPE_COST = 10;

    // Eski bir istek geç dönerse daha yeni seçimin sonucunu ezmesini önler.
    private int horoscopeRequestNumber = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_horoscope);

        dbHelper = new DatabaseHelper(this);
        chatGPTService = new ChatGPTService();

        currentUser = dbHelper.getUser();
        if (currentUser == null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        initViews();
        setupToolbar();
        setupTabLayout();
        setupZodiacSignSelection();
        setupBottomNavigation();


        tvHoroscope.setText("Burç yorumunu görmek için burcunuzu seçin.");
        tvHoroscope.setVisibility(View.VISIBLE);
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        tabLayout = findViewById(R.id.tab_layout);
        ivZodiacSign = findViewById(R.id.iv_zodiac_sign);
        tvZodiacSign = findViewById(R.id.tv_zodiac_sign);
        tvHoroscope = findViewById(R.id.tv_horoscope);
        cardZodiacSign = findViewById(R.id.card_zodiac_sign);
        progressBar = findViewById(R.id.progress_bar);
        bottomNavigationView = findViewById(R.id.bottom_navigation);
    }

    private void setupToolbar() {
        // Uygulama temasındaki varsayılan ActionBar'ı gizle.
        // Ekranda yalnızca XML içindeki kozmik MaterialToolbar görünür.
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }

        toolbar.setTitle("Burçlar ve Astroloji");
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupTabLayout() {
        tabLayout.removeAllTabs();

        for (String period : periods) {
            tabLayout.addTab(tabLayout.newTab().setText(period));
        }

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentPeriod = periods[tab.getPosition()];
                if (currentZodiacSign != null) {
                    getHoroscope();
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
                // İşlem gerekmiyor.
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                // Aynı sekmeye tekrar dokunulduğunda yeni istek gönderme.
            }
        });
    }

    private void setupZodiacSignSelection() {
        tvZodiacSign.setText(
                currentZodiacSign == null
                        ? "Burcunu seçmek için dokun"
                        : currentZodiacSign
        );

        setZodiacImage(currentZodiacSign);

        cardZodiacSign.setOnClickListener(v -> showZodiacSignSelectionDialog());
    }

    private void setupBottomNavigation() {
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.nav_home) {
                startActivity(new Intent(this, MainActivity.class));
                return true;
            } else if (itemId == R.id.nav_readings) {
                startActivity(new Intent(this, MyReadingsActivity.class));
                return true;
            } else if (itemId == R.id.nav_horoscope) {
                return true;
            } else if (itemId == R.id.nav_premium) {
                startActivity(new Intent(this, PremiumActivity.class));
                return true;
            }

            return false;
        });

        bottomNavigationView.setSelectedItemId(R.id.nav_horoscope);
    }

    private void showZodiacSignSelectionDialog() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Burç Seçin")
                .setItems(zodiacSigns, (dialog, which) -> {
                    currentZodiacSign = zodiacSigns[which];
                    tvZodiacSign.setText(currentZodiacSign);
                    setZodiacImage(currentZodiacSign);
                    getHoroscope();
                })
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private void setZodiacImage(String zodiacSign) {
        // Projede burç çarkı için mevcut ortak görsel kullanılıyor.
        ivZodiacSign.setImageResource(R.drawable.zodiac);
        ivZodiacSign.setContentDescription(
                zodiacSign == null ? "Burç seçilmedi" : zodiacSign
        );
    }

    private void getHoroscope() {
        if (currentZodiacSign == null) {
            Toast.makeText(this, "Önce burcunuzu seçin.", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean isPremium = getSharedPreferences("app_prefs", MODE_PRIVATE)
                .getBoolean("is_premium", false);

        // Premium kullanıcıların günlük fal hakkı kontrolü.
        if (isPremium) {
            if (!FalLimitManager.canUsePremiumFal(this)) {
                Toast.makeText(
                        this,
                        "Bugünlük tüm fal hakkınızı kullandınız. Yarın tekrar deneyin.",
                        Toast.LENGTH_LONG
                ).show();
                return;
            } else {
                FalLimitManager.increasePremiumFalCount(this);
            }
        }

        // Premium olmayan kullanıcılar için altın kontrolü.
        if (!isPremium && currentUser.getCoins() < HOROSCOPE_COST) {
            Toast.makeText(
                    this,
                    "Yeterli altınınız yok. Lütfen altın satın alın.",
                    Toast.LENGTH_SHORT
            ).show();
            startActivity(new Intent(this, CoinPurchaseActivity.class));
            return;
        }

        if (!isPremium) {
            currentUser.removeCoins(HOROSCOPE_COST);
            dbHelper.updateUserCoins(currentUser.getId(), currentUser.getCoins());
        }

        final int requestNumber = ++horoscopeRequestNumber;
        final String requestedSign = currentZodiacSign;
        final String requestedPeriod = currentPeriod;

        progressBar.setVisibility(View.VISIBLE);
        tvHoroscope.setVisibility(View.INVISIBLE);

        new Thread(() -> {
            String horoscope;
            try {
                horoscope = chatGPTService.getHoroscopeReading(
                        requestedSign,
                        requestedPeriod
                );
            } catch (Exception e) {
                horoscope = null;
            }

            final String result = horoscope;

            runOnUiThread(() -> {
                // Daha yeni bir seçim yapıldıysa eski yanıtı ekrana basma.
                if (requestNumber != horoscopeRequestNumber || isFinishing() || isDestroyed()) {
                    return;
                }

                progressBar.setVisibility(View.GONE);
                tvHoroscope.setVisibility(View.VISIBLE);

                if (result == null || result.trim().isEmpty()) {
                    tvHoroscope.setText(
                            "Burç yorumu şu anda alınamadı. Lütfen biraz sonra tekrar deneyin."
                    );
                    return;
                }

                // Aynı API yanıtının tamamını bu ekranda göster.
                tvHoroscope.setText(result.trim());
            });
        }).start();
    }





    @Override
    protected void onDestroy() {
        // Ekran kapanırken devam eden eski yanıtların geçersiz kalmasını sağlar.
        horoscopeRequestNumber++;
        super.onDestroy();
    }
}

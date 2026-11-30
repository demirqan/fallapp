package com.falapp.falciabla;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.falapp.falciabla.adapters.FortuneTellerAdapter;
import com.falapp.falciabla.models.FortuneTeller;
import com.falapp.falciabla.models.User;
import com.falapp.falciabla.utils.DatabaseHelper;
import com.falapp.falciabla.utils.FalLimitManager;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.List;

public class FortuneTellerListActivity extends AppCompatActivity
        implements FortuneTellerAdapter.FortuneTellerClickListener {

    private String readingType;
    private RecyclerView recyclerView;
    private FortuneTellerAdapter adapter;
    private DatabaseHelper dbHelper;
    private User currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fortune_teller_list);

        dbHelper = new DatabaseHelper(this);
        currentUser = dbHelper.getUser();
        readingType = getIntent().getStringExtra("reading_type");

        if (currentUser == null) {
            Toast.makeText(this, "Kullanıcı bilgisi bulunamadı.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (readingType == null) {
            Toast.makeText(this, "Fal türü belirlenmedi!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(getReadingTypeTitle(readingType));
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerView = findViewById(R.id.recycler_fortune_tellers);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        loadFortuneTellers();
    }

    private void loadFortuneTellers() {
        List<FortuneTeller> fortuneTellers = dbHelper.getAllFortuneTellers();
        adapter = new FortuneTellerAdapter(this, fortuneTellers, this);
        recyclerView.setAdapter(adapter);
    }

    private String getReadingTypeTitle(String type) {
        switch (type) {
            case "coffee": return "Kahve Falı";
            case "tarot": return "Tarot Falı";
            case "palm": return "El Falı";
            case "face": return "Yüz Falı";
            default: return "Fal";
        }
    }

    @Override
    public void onFortuneTellerClicked(FortuneTeller fortuneTeller) {
        boolean isPremium = getSharedPreferences("app_prefs", MODE_PRIVATE)
                .getBoolean("is_premium", currentUser.isPremium());

        // This is only a pre-check. The authoritative local transaction is made
        // when the user actually submits the reading in ReadingDetailActivity.
        if (isPremium && !FalLimitManager.canUsePremiumFal(this)) {
            Toast.makeText(this,
                    "Bugünlük 10 Premium fal hakkınızı kullandınız. Yarın tekrar deneyin.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (!isPremium && currentUser.getCoins() < fortuneTeller.getPrice()) {
            Toast.makeText(this, "Yeterli altınınız yok. Lütfen altın satın alın.",
                    Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, CoinPurchaseActivity.class));
            return;
        }

        Intent intent = new Intent(this, ReadingDetailActivity.class);
        intent.putExtra("reading_type", readingType);
        intent.putExtra("fortune_teller_id", fortuneTeller.getId());
        startActivity(intent);
    }
}

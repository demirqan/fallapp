package com.falapp.falciabla;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.falapp.falciabla.adapters.ReadingsAdapter;
import com.falapp.falciabla.models.FortuneReading;
import com.falapp.falciabla.models.User;
import com.falapp.falciabla.utils.DatabaseHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.List;
import java.util.Locale;

public class MyReadingsActivity extends AppCompatActivity implements ReadingsAdapter.ReadingClickListener {

    private static final long REFRESH_INTERVAL_MS = 10000L;

    private DatabaseHelper dbHelper;
    private User currentUser;
    private RecyclerView recyclerView;
    private ReadingsAdapter adapter;
    private View tvNoReadings;
    private SwipeRefreshLayout swipeRefreshLayout;
    private BottomNavigationView bottomNavigationView;
    private Handler handler;
    private Runnable refreshRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_readings);

        dbHelper = new DatabaseHelper(this);
        currentUser = dbHelper.getUser();
        if (currentUser == null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        recyclerView = findViewById(R.id.recycler_readings);
        tvNoReadings = findViewById(R.id.tv_no_readings);
        swipeRefreshLayout = findViewById(R.id.swipe_refresh);
      //  bottomNavigationView = findViewById(R.id.bottom_navigation);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Fallarım");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

// Geri butonu
        toolbar.setNavigationOnClickListener(v ->
                getOnBackPressedDispatcher().onBackPressed()
        );

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        swipeRefreshLayout.setOnRefreshListener(this::refreshReadings);
      //  setupBottomNavigation();

        handler = new Handler(Looper.getMainLooper());
        refreshRunnable = new Runnable() {
            @Override
            public void run() {
                if (isFinishing() || isDestroyed()) return;
                refreshReadings();
                handler.postDelayed(this, REFRESH_INTERVAL_MS);
            }
        };

        loadReadings();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (currentUser != null) {
            refreshReadings();
            startAutoRefresh();
        }
    }

    @Override
    protected void onPause() {
        stopAutoRefresh();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopAutoRefresh();
        if (adapter != null) adapter.cancelAllTimers();
        super.onDestroy();
    }

    private void setupBottomNavigation() {
        bottomNavigationView.setOnNavigationItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                startActivity(new Intent(this, MainActivity.class));
                return true;
            } else if (itemId == R.id.nav_readings) {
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
        bottomNavigationView.setSelectedItemId(R.id.nav_readings);
    }

    private void loadReadings() {
        List<FortuneReading> readings = dbHelper.getAllReadingsForUser(currentUser.getId());
        if (readings.isEmpty()) {
            tvNoReadings.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            tvNoReadings.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            adapter = new ReadingsAdapter(this, readings, dbHelper, this);
            recyclerView.setAdapter(adapter);
        }
    }

    private void refreshReadings() {
        if (currentUser == null || isFinishing()) return;
        List<FortuneReading> readings = dbHelper.getAllReadingsForUser(currentUser.getId());
        if (readings.isEmpty()) {
            tvNoReadings.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            tvNoReadings.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            if (adapter == null) {
                adapter = new ReadingsAdapter(this, readings, dbHelper, this);
                recyclerView.setAdapter(adapter);
            } else {
                adapter.updateReadings(readings);
            }
        }
        if (swipeRefreshLayout.isRefreshing()) swipeRefreshLayout.setRefreshing(false);
    }

    private void startAutoRefresh() {
        if (handler == null || refreshRunnable == null) return;
        handler.removeCallbacks(refreshRunnable);
        handler.postDelayed(refreshRunnable, REFRESH_INTERVAL_MS);
    }

    private void stopAutoRefresh() {
        if (handler != null && refreshRunnable != null) handler.removeCallbacks(refreshRunnable);
    }

    @Override

    public void onReadingClicked(FortuneReading reading) {

        if (reading.isReadyToView()) {
            Intent intent = new Intent(this, ReadingResultActivity.class);
            intent.putExtra("reading_id", reading.getId());
            startActivity(intent);
            return;
        }

        if (FortuneReading.STATUS_FAILED.equals(reading.getStatus())) {
            String message = reading.getErrorMessage();

            Toast.makeText(this,
                    message == null || message.trim().isEmpty()
                            ? "Fal oluşturulamadı. Daha sonra tekrar deneyebilirsiniz."
                            : message,
                    Toast.LENGTH_LONG).show();
            return;
        }

        long remaining = reading.getRemainingTime();

        if (remaining > 0L) {

            long seconds = remaining / 1000L;
            long minutes = seconds / 60L;
            seconds %= 60L;

            String message = String.format(Locale.getDefault(),
                    "Falınız hazırlanıyor. Tahmini kalan süre: %d:%02d",
                    minutes, seconds);

            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();

        } else {

            Intent serviceIntent = new Intent(
                    this, ReadingProcessService.class);

            serviceIntent.putExtra("reading_id", reading.getId());

            try {
                startService(serviceIntent);

                Toast.makeText(this,
                        "Fal işlemi yeniden başlatıldı.",
                        Toast.LENGTH_SHORT).show();

            } catch (RuntimeException e) {

                Toast.makeText(this,
                        "Fal işlemi başlatılamadı.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }


}

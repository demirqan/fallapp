
package com.falapp.falciabla;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.falapp.falciabla.models.FortuneReading;
import com.falapp.falciabla.models.FortuneTeller;
import com.falapp.falciabla.models.User;
import com.falapp.falciabla.utils.DatabaseHelper;
import com.google.android.material.appbar.MaterialToolbar;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class ReadingResultActivity extends AppCompatActivity {

    private static final long RESULT_POLL_INTERVAL_MS = 5000L;

    private DatabaseHelper dbHelper;
    private FortuneReading reading;
    private FortuneTeller fortuneTeller;

    private TextToSpeech tts;
    private boolean ttsReady = false;

    private MaterialToolbar toolbar;
    private ImageView ivReadingIcon;
    private TextView tvFortuneTellerName;
    private TextView tvUserName;
    private TextView tvResult;

    private Button btnSpeak;
    private Button btnShare;
    private Button btnSave;

    private Handler handler;
    private Runnable resultPollRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        supportRequestWindowFeature(Window.FEATURE_NO_TITLE);

        setContentView(R.layout.activity_reading_result);

        int readingId = getIntent().getIntExtra("reading_id", -1);

        if (readingId == -1) {
            finish();
            return;
        }

        dbHelper = new DatabaseHelper(this);

        reading = dbHelper.getReading(readingId);

        if (reading == null) {
            Toast.makeText(this,
                    "Fal kaydı bulunamadı.",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        fortuneTeller =
                dbHelper.getFortuneTeller(reading.getFortuneTellerId());

        if (fortuneTeller == null) {
            Toast.makeText(this,
                    "Falcı bilgisi bulunamadı.",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupToolbar();
        setReadingData();
        setupButtonListeners();

        handler = new Handler(Looper.getMainLooper());

        resultPollRunnable = new Runnable() {
            @Override
            public void run() {

                if (isFinishing() || isDestroyed()) return;

                refreshReadingResult();

                if (!reading.isReadyToView()
                        && !FortuneReading.STATUS_FAILED.equals(
                        reading.getStatus())) {

                    handler.postDelayed(
                            this,
                            RESULT_POLL_INTERVAL_MS
                    );
                }
            }
        };

        initializeTextToSpeech();
    }

    private void initViews() {

        toolbar = findViewById(R.id.toolbar);

        ivReadingIcon = findViewById(R.id.iv_reading_icon);

        tvFortuneTellerName =
                findViewById(R.id.tv_fortune_teller_name);

        tvUserName = findViewById(R.id.tv_user_name);

        tvResult = findViewById(R.id.tv_result);

        btnSpeak = findViewById(R.id.btn_speak);

        btnShare = findViewById(R.id.btn_share);

        btnSave = findViewById(R.id.btn_save);

        Button btnNewReading =
                findViewById(R.id.btn_new_reading);

        btnNewReading.setOnClickListener(v -> {

            Intent intent =
                    new Intent(this, MainActivity.class);

            intent.setFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_NEW_TASK
            );

            startActivity(intent);
            finish();
        });
    }

    private void setupToolbar() {

        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {

            getSupportActionBar().setDisplayHomeAsUpEnabled(true);

            getSupportActionBar().setTitle(
                    reading.getReadableType() + " Sonucu"
            );
        }

        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setReadingData() {

        int iconId = 0;

        String type = reading.getType();

        if ("coffee".equals(type)) {
            iconId = R.drawable.ic_coffee;
        } else if ("tarot".equals(type)) {
            iconId = R.drawable.ic_tarot;
        } else if ("palm".equals(type)) {
            iconId = R.drawable.ic_palm;
        } else if ("face".equals(type)) {
            iconId = R.drawable.ic_face;
        }

        if (iconId != 0) {
            ivReadingIcon.setImageResource(iconId);
        }

        tvFortuneTellerName.setText(fortuneTeller.getName());

        tvUserName.setText(
                reading.getUserName() == null
                        ? "Kullanıcı"
                        : reading.getUserName()
        );

        renderResultState();
    }

    // PREMIUM ÜYELİK KONTROLÜ
    private boolean isPremiumUser() {

        User user = dbHelper.getUser();

        boolean databasePremium =
                user != null && user.isPremium();

        boolean preferencePremium =
                getSharedPreferences(
                        "app_prefs",
                        MODE_PRIVATE
                ).getBoolean("is_premium", false);

        return databasePremium || preferencePremium;
    }

    // FAL SONUCUNU GÖSTER
    private void renderResultState() {

        boolean completed =
                reading != null && reading.isReadyToView();

        boolean failed =
                reading != null
                        && FortuneReading.STATUS_FAILED.equals(
                        reading.getStatus()
                );

        if (completed) {

            tvResult.setText(reading.getResult());

            btnSpeak.setVisibility(View.VISIBLE);
            btnSpeak.setEnabled(true);
            btnSpeak.setClickable(true);
            btnSpeak.setAlpha(1.0f);

            btnShare.setEnabled(true);
            btnSave.setEnabled(true);

        } else if (failed) {

            String error = reading.getErrorMessage();

            tvResult.setText(
                    error == null || error.trim().isEmpty()
                            ? "Fal hazırlanırken bir hata oluştu."
                            : error
            );

            btnSpeak.setVisibility(View.GONE);

            btnShare.setEnabled(false);
            btnSave.setEnabled(false);

        } else {

            tvResult.setText(
                    "Fal sonucu hazırlanıyor. Lütfen bekleyin..."
            );

            btnSpeak.setVisibility(View.GONE);

            btnShare.setEnabled(false);
            btnSave.setEnabled(false);
        }
    }

    // TÜRKÇE SES MOTORUNU BAŞLAT
    private void initializeTextToSpeech() {

        tts = new TextToSpeech(this, status -> {

            if (status == TextToSpeech.SUCCESS) {

                int languageResult =
                        tts.setLanguage(new Locale("tr", "TR"));

                ttsReady =
                        languageResult != TextToSpeech.LANG_MISSING_DATA
                                && languageResult != TextToSpeech.LANG_NOT_SUPPORTED;

                if (!ttsReady) {

                    Toast.makeText(
                            this,
                            "Türkçe ses paketi desteklenmiyor. Telefonunuzun TTS ayarlarını kontrol edin.",
                            Toast.LENGTH_LONG
                    ).show();
                }

            } else {

                ttsReady = false;

                Toast.makeText(
                        this,
                        "Ses motoru başlatılamadı.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    // FAL SONUCUNU YENİLE
    private void refreshReadingResult() {

        if (reading == null) return;

        FortuneReading updated =
                dbHelper.getReading(reading.getId());

        if (updated == null) return;

        reading = updated;

        renderResultState();
    }

    // BUTON İŞLEMLERİ
    private void setupButtonListeners() {

        // SESLİ OKUMA
        btnSpeak.setOnClickListener(v -> {

            if (!isPremiumUser()) {
                Toast.makeText(this,
                        "Sesli okuma sadece Premium üyeler içindir.",
                        Toast.LENGTH_LONG).show();
                return;
            }

            if (tts == null || !ttsReady) {
                Toast.makeText(this,
                        "Ses motoru henüz hazır değil.",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            if (reading == null || !reading.isReadyToView()) return;

            String result = reading.getResult();

            if (result == null || result.trim().isEmpty()) return;

            tts.speak(
                    result,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "fal_result"
            );
        });

        // PAYLAŞ
        btnShare.setOnClickListener(v -> {

            if (!reading.isReadyToView()) return;

            Intent shareIntent =
                    new Intent(Intent.ACTION_SEND);

            shareIntent.setType("text/plain");

            shareIntent.putExtra(
                    Intent.EXTRA_TEXT,
                    reading.getResult()
            );

            startActivity(
                    Intent.createChooser(
                            shareIntent,
                            "Falını paylaş"
                    )
            );
        });

        // KAYDET
        btnSave.setOnClickListener(v -> {

            if (!reading.isReadyToView()) return;

            try {

                File directory = getExternalFilesDir(null);

                if (directory == null) {
                    throw new IOException(
                            "Kayıt klasörü bulunamadı."
                    );
                }

                File file = new File(
                        directory,
                        "fal_" + System.currentTimeMillis() + ".txt"
                );

                try (FileOutputStream output =
                             new FileOutputStream(file)) {

                    output.write(
                            reading.getResult().getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

                    output.flush();
                }

                Toast.makeText(
                        this,
                        "Fal kaydedildi: " + file.getName(),
                        Toast.LENGTH_LONG
                ).show();

            } catch (IOException e) {

                Toast.makeText(
                        this,
                        "Kaydetme sırasında hata oluştu.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    @Override
    protected void onResume() {

        super.onResume();

        if (handler != null
                && resultPollRunnable != null
                && reading != null
                && !reading.isReadyToView()
                && !FortuneReading.STATUS_FAILED.equals(
                reading.getStatus())) {

            handler.removeCallbacks(resultPollRunnable);

            handler.postDelayed(
                    resultPollRunnable,
                    1500L
            );
        }
    }

    @Override
    protected void onPause() {

        if (handler != null && resultPollRunnable != null) {
            handler.removeCallbacks(resultPollRunnable);
        }

        if (tts != null) {
            tts.stop();
        }

        super.onPause();
    }

    @Override
    protected void onDestroy() {

        if (handler != null && resultPollRunnable != null) {
            handler.removeCallbacks(resultPollRunnable);
        }

        if (tts != null) {

            tts.stop();
            tts.shutdown();
        }

        super.onDestroy();
    }
}

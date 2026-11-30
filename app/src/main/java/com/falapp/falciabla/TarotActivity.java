package com.falapp.falciabla;

import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.falapp.falciabla.api.ChatGPTService;
import com.falapp.falciabla.models.User;
import com.falapp.falciabla.utils.DatabaseHelper;
import com.falapp.falciabla.utils.FalLimitManager;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class TarotActivity extends AppCompatActivity {

    private static final String TAG = "TarotActivity";
    private static final int TAROT_COST = 10;
    private static final int CARD_COUNT = 6;
    private static final int REQUIRED_SELECTIONS = 3;

    private final Random random = new Random();
    private final List<String> selectedCardNames = new ArrayList<>();
    private final List<Integer> selectedCardIndices = new ArrayList<>();
    private final List<String> availableCardNames = new ArrayList<>();

    private final String[] cardNames = {
            "gunes", "yargi_kilici", "aptallik", "yikilan_kule", "kral",
            "asilmis_adam", "bas_rahip", "yildiz", "heybetli_kale", "adalet",
            "kader_carki", "imparator", "deli", "aziz", "olum",
            "golgelerin_fisiltisi", "denge", "savas_arabasi", "buyucu",
            "imparatorice", "guc", "ermis", "ay", "dunya", "azize", "mahkeme"
    };

    private final Map<String, String> readableCardNames = new HashMap<String, String>() {{
        put("gunes", "Güneş");
        put("yargi_kilici", "Yargı Kılıcı");
        put("aptallik", "Aptallık");
        put("yikilan_kule", "Yıkılan Kule");
        put("kral", "Kral");
        put("asilmis_adam", "Asılmış Adam");
        put("bas_rahip", "Başrahip");
        put("yildiz", "Yıldız");
        put("heybetli_kale", "Heybetli Kale");
        put("adalet", "Adalet");
        put("kader_carki", "Kader Çarkı");
        put("imparator", "İmparator");
        put("deli", "Deli");
        put("aziz", "Aziz");
        put("olum", "Ölüm");
        put("golgelerin_fisiltisi", "Gölgelerin Fısıltısı");
        put("denge", "Denge");
        put("savas_arabasi", "Savaş Arabası");
        put("buyucu", "Büyücü");
        put("imparatorice", "İmparatoriçe");
        put("guc", "Güç");
        put("ermis", "Ermiş");
        put("ay", "Ay");
        put("dunya", "Dünya");
        put("azize", "Azize");
        put("mahkeme", "Mahkeme");
    }};

    private DatabaseHelper dbHelper;
    private User currentUser;
    private ChatGPTService chatGPTService;
    private MaterialToolbar toolbar;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean isReadingInProgress = false;
    private boolean hasPaidForCurrentSpread = false;

    private ImageView[] tarotCards;
    private TextView tvSelectionCount;
    private TextView tvSelectionHint;
    private TextView tvSelectedCards;
    private TextView tvInterpretation;
    private View cardInterpretation;
    private ProgressBar progressBar;
    private Button btnSpeak;
    private Button btnReset;
    private Button btnFullReading;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tarot);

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
        initializeDeck();
        setupTarotCards();
        setupButtons();
        updateSelectionUi();
        initializeTextToSpeech();
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        tvSelectionCount = findViewById(R.id.tv_selection_count);
        tvSelectionHint = findViewById(R.id.tv_selection_hint);
        tvSelectedCards = findViewById(R.id.tv_selected_cards);
        tvInterpretation = findViewById(R.id.tv_interpretation);
        cardInterpretation = findViewById(R.id.card_interpretation);
        progressBar = findViewById(R.id.progress_bar);
        btnSpeak = findViewById(R.id.btn_speak);
        btnReset = findViewById(R.id.btn_reset);
        btnFullReading = findViewById(R.id.btn_full_reading);

        tarotCards = new ImageView[CARD_COUNT];
        for (int i = 0; i < CARD_COUNT; i++) {
            int id = getResources().getIdentifier(
                    "iv_tarot_card_" + (i + 1), "id", getPackageName());
            if (id == 0) {
                throw new IllegalStateException("Tarot kart görünümü bulunamadı: " + (i + 1));
            }
            tarotCards[i] = findViewById(id);
            if (tarotCards[i] == null) {
                throw new IllegalStateException("Tarot kart görünümü bağlanamadı: " + (i + 1));
            }
        }
    }

    private void setupToolbar() {
        // Dekor ActionBar'ıyla çakışmaması için Toolbar'ı ActionBar olarak kaydetmiyoruz.
        toolbar.setTitle("Tarot Falı");
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void initializeDeck() {
        availableCardNames.clear();
        availableCardNames.addAll(Arrays.asList(cardNames));
    }

    private void setupTarotCards() {
        for (int i = 0; i < CARD_COUNT; i++) {
            final int cardIndex = i;
            ImageView card = tarotCards[i];
            card.setImageResource(R.drawable.cardback);
            card.setTag(null);
            card.setEnabled(true);
            card.setAlpha(1f);
            card.setOnClickListener(v -> onCardClicked(cardIndex));
        }
    }

    private void setupButtons() {
        btnFullReading.setOnClickListener(v -> startInterpretation());
        btnReset.setOnClickListener(v -> resetCards());

        btnSpeak.setOnClickListener(v -> {
            boolean isPremium = getSharedPreferences("app_prefs", MODE_PRIVATE)
                    .getBoolean("is_premium", false);

            if (!isPremium) {
                Toast.makeText(this,
                        "Sesli okuma sadece Premium üyeler içindir.",
                        Toast.LENGTH_LONG).show();
                return;
            }

            if (!ttsReady || tts == null) {
                Toast.makeText(this,
                        "Sesli okuma henüz hazır değil. Türkçe ses paketini kontrol edin.",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            String text = tvInterpretation.getText().toString().trim();
            if (!text.isEmpty()) {
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tarot_reading");
            }
        });
    }

    private void initializeTextToSpeech() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS && tts != null) {
                int languageResult = tts.setLanguage(new Locale("tr", "TR"));
                ttsReady = languageResult != TextToSpeech.LANG_MISSING_DATA
                        && languageResult != TextToSpeech.LANG_NOT_SUPPORTED;
                if (!ttsReady) {
                    Toast.makeText(this,
                            "Türkçe ses paketi cihazda yüklü değil.",
                            Toast.LENGTH_LONG).show();
                }
            } else {
                ttsReady = false;
            }
        });
    }

    private void onCardClicked(int cardIndex) {
        if (isReadingInProgress) return;
        if (selectedCardIndices.contains(cardIndex)) return;

        if (selectedCardNames.size() >= REQUIRED_SELECTIONS) {
            Toast.makeText(this, "Üç kart zaten seçildi. Yorumlamak için butona dokunun.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (availableCardNames.isEmpty()) {
            Toast.makeText(this, "Kart destesi tükendi.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Kart seçimi yalnızca yerel seçimdir. Burada API çağrısı ve ücret kesintisi yapılmaz.
        selectedCardIndices.add(cardIndex);

        int randomIndex = random.nextInt(availableCardNames.size());
        String cardName = availableCardNames.remove(randomIndex);
        selectedCardNames.add(cardName);

        Log.d(TAG, "Seçilen kart: " + cardName);

        ImageView selectedView = tarotCards[cardIndex];
        selectedView.setEnabled(false);
        selectedView.setAlpha(1f);

        int imageResource = getResources().getIdentifier(
                "tarot_" + cardName.toLowerCase(Locale.ROOT).replace(" ", "_"),
                "drawable",
                getPackageName());

        final int finalImageResource = imageResource != 0
                ? imageResource : R.drawable.tarot_default;

        selectedView.animate()
                .rotationY(90f)
                .setDuration(140)
                .withEndAction(() -> {
                    selectedView.setImageResource(finalImageResource);
                    selectedView.setRotationY(-90f);
                    selectedView.animate().rotationY(0f).setDuration(140).start();
                })
                .start();

        updateSelectionUi();
    }

    private void updateSelectionUi() {
        int count = selectedCardNames.size();
        tvSelectionCount.setText("Kart seçimi: " + count + " / " + REQUIRED_SELECTIONS);

        StringBuilder selectedText = new StringBuilder();
        String[] positions = {"Geçmiş", "Şimdi", "Gelecek"};

        if (count == 0) {
            selectedText.append("Henüz kart seçmedin.");
            tvSelectionHint.setText(
                    "İlk seçtiğin kart Geçmiş, ikinci kart Şimdi, üçüncü kart Gelecek konumuna yerleşir.");
        } else {
            for (int i = 0; i < count; i++) {
                if (i > 0) selectedText.append("\n");
                selectedText.append(i + 1)
                        .append(". ")
                        .append(positions[i])
                        .append(" — ")
                        .append(getReadableCardName(selectedCardNames.get(i)));
            }

            if (count < REQUIRED_SELECTIONS) {
                tvSelectionHint.setText("Devam etmek için " + (REQUIRED_SELECTIONS - count)
                        + " kart daha seç.");
            } else {
                tvSelectionHint.setText("Üç kartın hazır. Şimdi tek seferde yorum alabilirsin.");
            }
        }

        tvSelectedCards.setText(selectedText.toString());

        boolean selectionComplete = count == REQUIRED_SELECTIONS;
        btnFullReading.setVisibility(selectionComplete ? View.VISIBLE : View.GONE);
        if (selectionComplete) {
            btnFullReading.setText("ÜÇ KARTI YORUMLA");
            btnFullReading.setTextColor(0xFFFFF2A6);
            btnFullReading.setEnabled(!isReadingInProgress);
        }
        btnFullReading.setEnabled(selectionComplete && !isReadingInProgress);
        btnReset.setVisibility(count > 0 || cardInterpretation.getVisibility() == View.VISIBLE
                ? View.VISIBLE : View.GONE);

        for (int i = 0; i < CARD_COUNT; i++) {
            boolean alreadySelected = selectedCardIndices.contains(i);
            tarotCards[i].setEnabled(!alreadySelected && count < REQUIRED_SELECTIONS
                    && !isReadingInProgress);
            if (!alreadySelected && count >= REQUIRED_SELECTIONS) {
                tarotCards[i].setAlpha(0.55f);
            } else {
                tarotCards[i].setAlpha(1f);
            }
        }
    }

    private String getReadableCardName(String cardName) {
        String readable = readableCardNames.get(cardName);
        if (readable != null) return readable;
        return cardName.replace('_', ' ');
    }

    private void startInterpretation() {
        if (isReadingInProgress) return;

        if (selectedCardNames.size() != REQUIRED_SELECTIONS) {
            Toast.makeText(this, "Yorum için önce üç kart seçmelisin.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        // Ücret veya günlük Premium hakkı, yalnızca yorum başlatılırken bir kez alınır.
        if (!hasPaidForCurrentSpread) {
            boolean isPremium = getSharedPreferences("app_prefs", MODE_PRIVATE)
                    .getBoolean("is_premium", false);

            if (isPremium) {
                if (!FalLimitManager.canUsePremiumFal(this)) {
                    Toast.makeText(this,
                            "Bugünkü 10 Premium fal hakkını kullandın. Yarın tekrar deneyebilirsin.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                FalLimitManager.increasePremiumFalCount(this);
            } else {
                if (currentUser.getCoins() < TAROT_COST) {
                    Toast.makeText(this,
                            "Yeterli altının yok. Lütfen altın satın al.",
                            Toast.LENGTH_LONG).show();
                    startActivity(new Intent(this, CoinPurchaseActivity.class));
                    return;
                }

                currentUser.removeCoins(TAROT_COST);
                dbHelper.updateUserCoins(currentUser.getId(), currentUser.getCoins());
            }

            hasPaidForCurrentSpread = true;
        }

        isReadingInProgress = true;
        progressBar.setVisibility(View.VISIBLE);
        cardInterpretation.setVisibility(View.GONE);
        btnSpeak.setVisibility(View.GONE);
        btnFullReading.setEnabled(false);
        btnFullReading.setText("Yorum hazırlanıyor...");
        btnReset.setEnabled(false);
        setCardsEnabled(false);

        // Kartların sırası prompt'a açıkça aktarılır: Geçmiş, Şimdi, Gelecek.
        String[] cardsForPrompt = new String[] {
                "Geçmiş: " + getReadableCardName(selectedCardNames.get(0)),
                "Şimdi: " + getReadableCardName(selectedCardNames.get(1)),
                "Gelecek: " + getReadableCardName(selectedCardNames.get(2))
        };

        new Thread(() -> {
            String result;
            try {
                result = chatGPTService.getTarotReading(cardsForPrompt);
            } catch (Exception e) {
                Log.e(TAG, "Tarot yorumu alınamadı", e);
                result = null;
            }

            final String finalResult = result;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;

                progressBar.setVisibility(View.GONE);
                isReadingInProgress = false;
                btnReset.setEnabled(true);
                btnFullReading.setText("Yorumu Yeniden Dene");
                btnFullReading.setVisibility(View.VISIBLE);
                btnFullReading.setEnabled(true);
                setCardsEnabled(false);

                if (finalResult == null || finalResult.trim().isEmpty()) {
                    tvInterpretation.setText(
                            "Tarot yorumu şu anda alınamadı. Aynı üç kartla yeniden deneyebilirsin.");
                    cardInterpretation.setVisibility(View.VISIBLE);
                    btnSpeak.setVisibility(View.GONE);
                } else {
                    tvInterpretation.setText(finalResult.trim());
                    cardInterpretation.setVisibility(View.VISIBLE);
                    btnSpeak.setVisibility(View.VISIBLE);
                }

                updateSelectionUi();
            });
        }).start();
    }

    private void setCardsEnabled(boolean enabled) {
        for (int i = 0; i < CARD_COUNT; i++) {
            boolean alreadySelected = selectedCardIndices.contains(i);
            tarotCards[i].setEnabled(enabled && !alreadySelected
                    && selectedCardNames.size() < REQUIRED_SELECTIONS);
        }
    }

    private void resetCards() {
        if (isReadingInProgress) {
            Toast.makeText(this, "Yorum hazırlanırken kartları sıfırlayamazsın.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        selectedCardIndices.clear();
        selectedCardNames.clear();
        initializeDeck();

        for (int i = 0; i < CARD_COUNT; i++) {
            ImageView card = tarotCards[i];
            card.animate().cancel();
            card.setRotationY(0f);
            card.setImageResource(R.drawable.cardback);
            card.setTag(null);
            card.setEnabled(true);
            card.setAlpha(1f);
        }

        hasPaidForCurrentSpread = false;
        tvInterpretation.setText("");
        cardInterpretation.setVisibility(View.GONE);
        btnSpeak.setVisibility(View.GONE);
        btnFullReading.setText("Üç Kartı Yorumla");
        btnFullReading.setVisibility(View.GONE);
        btnReset.setEnabled(true);
        updateSelectionUi();
    }

    @Override
    protected void onPause() {
        if (tts != null) tts.stop();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}

package com.falapp.falciabla;

import android.Manifest;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.provider.MediaStore;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.falapp.falciabla.models.FortuneReading;
import com.falapp.falciabla.models.FortuneTeller;
import com.falapp.falciabla.models.User;
import com.falapp.falciabla.utils.DatabaseHelper;
import com.falapp.falciabla.utils.FalLimitManager;
import com.falapp.falciabla.utils.ImageHelper;
import com.falapp.falciabla.utils.NotificationHelper;
import com.google.android.material.appbar.MaterialToolbar;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;

import org.json.JSONArray;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReadingDetailActivity extends AppCompatActivity {

    private static final int CAMERA_PERMISSION_REQUEST_CODE = 100;
    private static final int REQUEST_IMAGE_CAPTURE = 101;
    private static final int REQUEST_IMAGE_PICK = 102;
    private static final int PREMIUM_DAILY_LIMIT = 10;

    private ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher;

    private static final String[] TAROT_DECK = {
            "Deli (The Fool)", "Büyücü (The Magician)",
            "Başrahibe (The High Priestess)", "İmparatoriçe (The Empress)",
            "İmparator (The Emperor)", "Aziz (The Hierophant)",
            "Âşıklar (The Lovers)", "Savaş Arabası (The Chariot)",
            "Güç (Strength)", "Ermiş (The Hermit)",
            "Kader Çarkı (Wheel of Fortune)", "Adalet (Justice)",
            "Asılan Adam (The Hanged Man)", "Ölüm (Death)",
            "Denge (Temperance)", "Şeytan (The Devil)",
            "Kule (The Tower)", "Yıldız (The Star)",
            "Ay (The Moon)", "Güneş (The Sun)",
            "Mahkeme (Judgement)", "Dünya (The World)"
    };

    private String readingType;
    private int fortuneTellerId;
    private DatabaseHelper dbHelper;
    private User currentUser;
    private FortuneTeller fortuneTeller;
    private ImageHelper imageHelper;
    private NotificationHelper notificationHelper;

    private MaterialToolbar toolbar;
    private ImageView ivPhoto;
    private TextView tvFortuneTellerName;
    private TextView tvBirthDate;
    private TextView tvPhotoHint;
    private TextView tvPhotoTitle;
    private TextView tvPhotoInstruction;
    private TextView tvSelectedTarotCards;
    private EditText etName;
    private Spinner spRelationshipStatus;
    private Spinner spJobStatus;
    private Button btnSend;
    private Button btnTakePhoto;
    private Button btnChoosePhoto;
    private Button btnSelectTarotCards;
    private CardView cardPremium;
    private LinearLayout llTopics;
    private LinearLayout photoSection;
    private CardView tarotSection;

    private String selectedBirthDate;
    private String photoPath;
    private File cameraPhotoFile;
    private boolean isSubmitting;
    private final List<String> selectedTopics = new ArrayList<>();
    private final List<String> selectedTarotCards = new ArrayList<>();
    private final ExecutorService imageExecutor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        photoPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.PickVisualMedia(),
                uri -> {
                    if (uri != null) {
                        processGalleryUri(uri);
                    }
                }
        );
        setContentView(R.layout.activity_reading_detail);

        readingType = getIntent().getStringExtra("reading_type");
        fortuneTellerId = getIntent().getIntExtra("fortune_teller_id", -1);

        if (!isSupportedReadingType(readingType) || fortuneTellerId == -1) {
            Toast.makeText(this, "Geçersiz fal bilgisi!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        dbHelper = new DatabaseHelper(this);
        imageHelper = new ImageHelper(this);
        notificationHelper = new NotificationHelper(this);
        currentUser = dbHelper.getUser();
        fortuneTeller = dbHelper.getFortuneTeller(fortuneTellerId);

        if (currentUser == null || fortuneTeller == null) {
            Toast.makeText(this, "Kullanıcı veya falcı bilgisi bulunamadı!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        setupToolbar();
        setupSpinners();
        setupTopicSelection();
        setupPremiumCard();
        setupPhotoAndTarotSections();
        tvFortuneTellerName.setText(fortuneTeller.getName());
    }

    private boolean isSupportedReadingType(String type) {
        return "coffee".equals(type) || "tarot".equals(type)
                || "palm".equals(type) || "face".equals(type);
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        ivPhoto = findViewById(R.id.iv_photo);
        tvFortuneTellerName = findViewById(R.id.tv_fortune_teller_name);
        etName = findViewById(R.id.et_name);
        tvBirthDate = findViewById(R.id.tv_birth_date);
        spRelationshipStatus = findViewById(R.id.sp_relationship_status);
        spJobStatus = findViewById(R.id.sp_job_status);
        btnSend = findViewById(R.id.btn_send);
        cardPremium = findViewById(R.id.card_premium);
        llTopics = findViewById(R.id.ll_topics);
        photoSection = findViewById(R.id.photo_section);
        tarotSection = findViewById(R.id.tarot_section);
        tvPhotoHint = findViewById(R.id.tv_photo_hint);
        tvPhotoTitle = findViewById(R.id.tv_photo_title);
        tvPhotoInstruction = findViewById(R.id.tv_photo_instruction);
        tvSelectedTarotCards = findViewById(R.id.tv_selected_tarot_cards);
        btnTakePhoto = findViewById(R.id.btn_take_photo);
        btnChoosePhoto = findViewById(R.id.btn_choose_photo);
        btnSelectTarotCards = findViewById(R.id.btn_select_tarot_cards);

        tvBirthDate.setOnClickListener(v -> showDatePickerDialog());
        btnSend.setOnClickListener(v -> validateAndSendReading());
        btnTakePhoto.setOnClickListener(v -> requestCameraAndOpen());
        btnChoosePhoto.setOnClickListener(v -> openGalleryPicker());
        btnSelectTarotCards.setOnClickListener(v -> showTarotCardPicker());
        setupActionButtons();
    }

    private void setupToolbar() {
        // ActionBar zaten window decor tarafından sağlanabiliyor.
        // Bu ekranda yalnızca XML içindeki MaterialToolbar kullanılır.
        toolbar.setTitle(getReadingTypeTitle(readingType));
        toolbar.setTitleTextColor(ContextCompat.getColor(this, R.color.m3_cosmic_star));
        toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        toolbar.setNavigationIconTint(
                ContextCompat.getColor(this, R.color.m3_cosmic_star));
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupSpinners() {
        spRelationshipStatus.setAdapter(
                createStyledSpinnerAdapter(R.array.relationship_status_array));
        spJobStatus.setAdapter(
                createStyledSpinnerAdapter(R.array.job_status_array));
    }

    private ArrayAdapter<CharSequence> createStyledSpinnerAdapter(int arrayResource) {
        CharSequence[] items = getResources().getTextArray(arrayResource);

        ArrayAdapter<CharSequence> adapter =
                new ArrayAdapter<CharSequence>(
                        this, android.R.layout.simple_spinner_item, items) {
                    @NonNull
                    @Override
                    public View getView(int position, View convertView,
                                        @NonNull ViewGroup parent) {
                        TextView textView = (TextView) super.getView(
                                position, convertView, parent);
                        styleSpinnerText(textView, false);
                        return textView;
                    }

                    @NonNull
                    @Override
                    public View getDropDownView(int position, View convertView,
                                                @NonNull ViewGroup parent) {
                        TextView textView = (TextView) super.getDropDownView(
                                position, convertView, parent);
                        styleSpinnerText(textView, true);
                        return textView;
                    }
                };

        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private void styleSpinnerText(TextView textView, boolean dropdown) {
        int color = dropdown
                ? R.color.m3_cosmic_on_surface
                : R.color.m3_cosmic_star;
        textView.setTextColor(ContextCompat.getColor(this, color));
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        textView.setPadding(dp(12), dp(12), dp(12), dp(12));
        if (dropdown) {
            textView.setBackgroundColor(
                    ContextCompat.getColor(this, R.color.m3_cosmic_surface));
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void setupActionButtons() {
        styleButton(btnTakePhoto, R.color.white, 14);
        styleButton(btnChoosePhoto, R.color.m3_cosmic_primary, 14);
        styleButton(btnSelectTarotCards, R.color.m3_cosmic_primary, 14);
        styleButton(btnSend, R.color.white, 16);

        btnTakePhoto.setText("Kamerayla Çek");
        btnChoosePhoto.setText("Galeriden Seç");
        btnSelectTarotCards.setText("Tarot Kartlarını Seç");
        btnSend.setText(R.string.send);
    }

    private void styleButton(Button button, int textColorResource, int textSize) {
        button.setTextColor(ContextCompat.getColor(this, textColorResource));
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSize);
        button.setAllCaps(false);
        button.setBackgroundTintList(null);
        button.setMinHeight(dp(48));
        button.setEnabled(true);
    }

    private void setupTopicSelection() {
        String[] topics = {"aşk", "para", "sağlık", "arkadaş", "aile", "kariyer"};
        String[] emojis = {"❤️", "💰", "🏥", "👥", "👨‍👩‍👧‍👦", "💼"};

        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        int[] colors = new int[]{
                ContextCompat.getColor(this, R.color.m3_cosmic_tertiary),
                ContextCompat.getColor(this, R.color.m3_cosmic_outline)
        };
        ColorStateList checkboxTint = new ColorStateList(states, colors);

        llTopics.removeAllViews();
        llTopics.setOrientation(LinearLayout.VERTICAL);

        // Konuları ikili satırlar halinde göster: daha kompakt ve dengeli görünüm.
        for (int i = 0; i < topics.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            if (i > 0) rowParams.topMargin = dp(8);
            llTopics.addView(row, rowParams);

            for (int j = i; j < Math.min(i + 2, topics.length); j++) {
                final String topic = topics[j];

                CheckBox checkBox = new CheckBox(this);
                checkBox.setText(emojis[j] + "  " + topic);
                checkBox.setTextColor(
                        ContextCompat.getColor(this, R.color.m3_cosmic_star));
                checkBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                checkBox.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
                checkBox.setButtonTintList(checkboxTint);
                checkBox.setBackgroundResource(R.drawable.bg_topic_chip);
                checkBox.setMinHeight(dp(52));
                checkBox.setPadding(dp(10), dp(8), dp(8), dp(8));
                checkBox.setMaxLines(1);
                checkBox.setTag(topic);

                checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    String selectedTopic = (String) buttonView.getTag();
                    if (isChecked) {
                        if (selectedTopics.size() < 3) {
                            if (!selectedTopics.contains(selectedTopic)) {
                                selectedTopics.add(selectedTopic);
                            }
                        } else {
                            buttonView.setChecked(false);
                            Toast.makeText(this,
                                    "En fazla 3 konu seçebilirsiniz!",
                                    Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        selectedTopics.remove(selectedTopic);
                    }
                });

                LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                );
                if (j == i) {
                    chipParams.rightMargin = dp(5);
                } else {
                    chipParams.leftMargin = dp(5);
                }
                row.addView(checkBox, chipParams);
            }
        }
    }

    private void setupPremiumCard() {
        cardPremium.setOnClickListener(v ->
                startActivity(new Intent(this, PremiumActivity.class)));
    }

    private void setupPhotoAndTarotSections() {
        boolean isTarot = "tarot".equals(readingType);
        photoSection.setVisibility(isTarot ? View.GONE : View.VISIBLE);
        tarotSection.setVisibility(isTarot ? View.VISIBLE : View.GONE);

        // Fotoğraf kartı tüm fotoğraflı fal türlerinde aynı tasarımı kullanır;
        // başlık ve yönlendirme seçilen fal türüne göre değişir.
        switch (readingType) {
            case "face":
                tvPhotoTitle.setText("Yüz fotoğrafını ekle");
                tvPhotoInstruction.setText(
                        "Yüzün önden, net ve iyi aydınlatılmış olsun. Filtre, maske veya güneş gözlüğü kullanma.");
                ivPhoto.setContentDescription("Yüz falı için fotoğraf önizlemesi");
                break;
            case "palm":
                tvPhotoTitle.setText("Avuç içi fotoğrafını ekle");
                tvPhotoInstruction.setText(
                        "Avuç içinin tamamı görünsün. Elini düz tut ve çizgilerin net çıkması için iyi ışık kullan.");
                ivPhoto.setContentDescription("El falı için fotoğraf önizlemesi");
                break;
            case "coffee":
                tvPhotoTitle.setText("Kahve falı fotoğrafını ekle");
                tvPhotoInstruction.setText(
                        "Fincanın içindeki telve şekilleri net ve aydınlık görünsün.");
                ivPhoto.setContentDescription("Kahve falı için fotoğraf önizlemesi");
                break;
            default:
                tvPhotoTitle.setText("Fal fotoğrafını ekle");
                tvPhotoInstruction.setText("Net, aydınlık ve tek bir fotoğraf kullan.");
                ivPhoto.setContentDescription("Fal fotoğrafı önizlemesi");
                break;
        }

        if (isTarot) {
            updateSelectedTarotCardsText();
        }
    }

    private void requestCameraAndOpen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST_CODE);
        }
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) == null) {
            Toast.makeText(this, "Kamera uygulaması bulunamadı!", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            cameraPhotoFile = imageHelper.createImageFile();
            Uri outputUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", cameraPhotoFile);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, outputUri);
            intent.setClipData(ClipData.newUri(getContentResolver(), "Fal fotoğrafı", outputUri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_IMAGE_CAPTURE);
        } catch (IOException | IllegalArgumentException e) {
            if (cameraPhotoFile != null) cameraPhotoFile.delete();
            cameraPhotoFile = null;
            Toast.makeText(this, "Kamera hazırlanırken hata oluştu.", Toast.LENGTH_LONG).show();
        }
    }

    private void openGalleryPicker() {
        photoPickerLauncher.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(
                                ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE
                        )
                        .build()
        );
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openCamera();
            } else {
                Toast.makeText(this,
                        "Kamera izni verilmedi. İstersen galeriden fotoğraf seçebilirsin.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) {
            if (requestCode == REQUEST_IMAGE_CAPTURE && cameraPhotoFile != null) {
                cameraPhotoFile.delete();
                cameraPhotoFile = null;
            }
            return;
        }

        if (requestCode == REQUEST_IMAGE_CAPTURE) {
            if (cameraPhotoFile == null || !cameraPhotoFile.exists() || cameraPhotoFile.length() == 0L) {
                Toast.makeText(this, "Kamera fotoğrafı kaydedilemedi. Tekrar deneyin.", Toast.LENGTH_LONG).show();
                return;
            }
            processImageFile(cameraPhotoFile);
            cameraPhotoFile = null;
        } else if (requestCode == REQUEST_IMAGE_PICK) {
            Uri selectedUri = data == null ? null : data.getData();
            if (selectedUri == null) {
                Toast.makeText(this, "Fotoğraf seçilemedi.", Toast.LENGTH_SHORT).show();
                return;
            }
            processGalleryUri(selectedUri);
        }
    }

    private File copyUriToAppFile(Uri uri) throws IOException {
        File destination = imageHelper.createImageFile();
        try (InputStream input = getContentResolver().openInputStream(uri);
             OutputStream output = new FileOutputStream(destination)) {
            if (input == null) throw new IOException("Fotoğraf akışı açılamadı.");
            byte[] buffer = new byte[8192];
            int read;
            long totalBytes = 0L;
            while ((read = input.read(buffer)) != -1) {
                totalBytes += read;
                if (totalBytes > 50L * 1024L * 1024L) {
                    throw new IOException("Seçilen fotoğraf 50 MB sınırını aşıyor.");
                }
                output.write(buffer, 0, read);
            }
            output.flush();
            return destination;
        } catch (IOException e) {
            destination.delete();
            throw e;
        }
    }

    private void processGalleryUri(Uri uri) {
        setImageControlsEnabled(false);
        imageExecutor.execute(() -> {
            try {
                File copiedFile = copyUriToAppFile(uri);
                prepareAndDisplayImage(copiedFile);
            } catch (IOException e) {
                showImageError("Seçilen fotoğraf okunamadı.");
            }
        });
    }

    private void processImageFile(File sourceFile) {
        setImageControlsEnabled(false);
        imageExecutor.execute(() -> prepareAndDisplayImage(sourceFile));
    }

    private void prepareAndDisplayImage(File sourceFile) {
        try {
            File uploadFile = imageHelper.prepareImageForUpload(sourceFile);
            if (uploadFile == null || !uploadFile.exists() || uploadFile.length() == 0L) {
                throw new IOException("Optimize edilmiş fotoğraf oluşturulamadı.");
            }
            Bitmap preview = decodePreview(uploadFile.getAbsolutePath(), 1000, 1000);
            if (preview == null) throw new IOException("Fotoğraf önizlemesi oluşturulamadı.");
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    preview.recycle();
                    return;
                }
                photoPath = uploadFile.getAbsolutePath();
                ivPhoto.setImageBitmap(preview);
                tvPhotoHint.setText("Fotoğraf hazır. İstersen başka bir fotoğraf seçebilirsin.");
                setImageControlsEnabled(true);
            });
        } catch (IOException | RuntimeException e) {
            showImageError(e.getMessage() == null
                    ? "Fotoğraf işlenirken hata oluştu." : e.getMessage());
        }
    }

    private void showImageError(String message) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            photoPath = null;
            ivPhoto.setImageResource(R.drawable.placeholder_photo);
            tvPhotoHint.setText("Fotoğraf seçilmedi.");
            setImageControlsEnabled(true);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    private void setImageControlsEnabled(boolean enabled) {
        runOnUiThread(() -> {
            btnTakePhoto.setEnabled(enabled);
            btnChoosePhoto.setEnabled(enabled);
            if (enabled) {
                btnTakePhoto.setAlpha(1f);
                btnChoosePhoto.setAlpha(1f);
            } else {
                btnTakePhoto.setAlpha(0.55f);
                btnChoosePhoto.setAlpha(0.55f);
                tvPhotoHint.setText("Fotoğraf hazırlanıyor...");
            }
        });
    }

    private Bitmap decodePreview(String path, int reqWidth, int reqHeight) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        int sample = 1;
        while (bounds.outWidth / sample > reqWidth * 2
                || bounds.outHeight / sample > reqHeight * 2) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(path, options);
    }

    private void showTarotCardPicker() {
        boolean[] checked = new boolean[TAROT_DECK.length];
        for (int i = 0; i < TAROT_DECK.length; i++) {
            checked[i] = selectedTarotCards.contains(TAROT_DECK[i]);
        }

        AlertDialog dialog = new AlertDialog.Builder(
                new androidx.appcompat.view.ContextThemeWrapper(
                        this, R.style.AppCosmicDatePickerDialog))
                .setTitle("3 Tarot Kartı Seç")
                .setMultiChoiceItems(TAROT_DECK, checked, (dialogInterface, which, isChecked) -> {
                    String card = TAROT_DECK[which];
                    if (isChecked) {
                        if (selectedTarotCards.size() >= 3) {
                            ((AlertDialog) dialogInterface).getListView().setItemChecked(which, false);
                            Toast.makeText(this, "En fazla 3 kart seçebilirsin.", Toast.LENGTH_SHORT).show();
                        } else if (!selectedTarotCards.contains(card)) {
                            selectedTarotCards.add(card);
                        }
                    } else {
                        selectedTarotCards.remove(card);
                    }
                    updateSelectedTarotCardsText();
                })
                .setNegativeButton("İptal", null)
                .setPositiveButton("Tamam", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (selectedTarotCards.size() != 3) {
                        Toast.makeText(this, "Lütfen tam olarak 3 kart seç.", Toast.LENGTH_SHORT).show();
                    } else {
                        dialog.dismiss();
                    }
                }));
        dialog.show();
    }

    private void updateSelectedTarotCardsText() {
        if (selectedTarotCards.isEmpty()) {
            tvSelectedTarotCards.setText("Henüz kart seçilmedi. Üç kart seçmelisin.");
        } else {
            tvSelectedTarotCards.setText("Seçilen kartlar: " + android.text.TextUtils.join(", ", selectedTarotCards));
        }
    }

    private void showDatePickerDialog() {
        Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);
        if (selectedBirthDate != null && !selectedBirthDate.isEmpty()) {
            try {
                String[] parts = selectedBirthDate.split("/");
                day = Integer.parseInt(parts[0]);
                month = Integer.parseInt(parts[1]) - 1;
                year = Integer.parseInt(parts[2]);
            } catch (RuntimeException ignored) {
                // Bozuk bir kayıt varsa bugünün tarihi kullanılır.
            }
        }

        android.app.DatePickerDialog picker = new android.app.DatePickerDialog(
                this, R.style.AppCosmicDatePickerDialog,
                (view, selectedYear, selectedMonth, selectedDay) -> {
                    selectedBirthDate = selectedDay + "/" + (selectedMonth + 1) + "/" + selectedYear;
                    tvBirthDate.setText(selectedBirthDate);
                }, year, month, day);
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }

    private void validateAndSendReading() {
        if (isSubmitting) return;

        String name = etName.getText().toString().trim();
        if (name.isEmpty()) {
            etName.setError("Lütfen isim girin");
            etName.requestFocus();
            return;
        }
        if (selectedBirthDate == null || selectedBirthDate.isEmpty()) {
            Toast.makeText(this, "Lütfen doğum tarihi seçin", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedTopics.isEmpty()) {
            Toast.makeText(this, "Lütfen en az bir konu seçin", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean isTarot = "tarot".equals(readingType);
        if (isTarot && selectedTarotCards.size() != 3) {
            Toast.makeText(this, "Tarot için üç kart seçmelisin.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!isTarot && (photoPath == null || photoPath.trim().isEmpty())) {
            String photoError;
            if ("face".equals(readingType)) {
                photoError = "Yüz falı için lütfen net bir yüz fotoğrafı ekleyin.";
            } else if ("palm".equals(readingType)) {
                photoError = "El falı için lütfen avuç içinin net göründüğü bir fotoğraf ekleyin.";
            } else {
                photoError = "Lütfen kamerayla fotoğraf çekin veya galeriden fotoğraf seçin.";
            }
            Toast.makeText(this, photoError, Toast.LENGTH_SHORT).show();
            return;
        }

        boolean isPremium = getSharedPreferences("app_prefs", MODE_PRIVATE)
                .getBoolean("is_premium", currentUser.isPremium());
        if (isPremium && !FalLimitManager.canUsePremiumFal(this)) {
            Toast.makeText(this, "Bugünlük 10 Premium fal hakkınızı kullandınız.", Toast.LENGTH_LONG).show();
            return;
        }

        String topics = android.text.TextUtils.join(",", selectedTopics);
        String relationshipStatus = spRelationshipStatus.getSelectedItem() == null
                ? "Belirtilmedi" : spRelationshipStatus.getSelectedItem().toString();
        String jobStatus = spJobStatus.getSelectedItem() == null
                ? "Belirtilmedi" : spJobStatus.getSelectedItem().toString();
        String tarotCardsJson = null;
        if (isTarot) {
            tarotCardsJson = new JSONArray(selectedTarotCards).toString();
        }

        FortuneReading reading = new FortuneReading(
                readingType,
                fortuneTellerId,
                currentUser.getId(),
                topics,
                name,
                selectedBirthDate,
                relationshipStatus,
                jobStatus,
                isTarot ? null : photoPath,
                tarotCardsJson
        );

        isSubmitting = true;
        btnSend.setEnabled(false);
        btnSend.setText("Gönderiliyor...");
        btnSend.setTextColor(ContextCompat.getColor(this, R.color.white));

        long readingId = dbHelper.createReadingTransaction(
                reading,
                isPremium,
                fortuneTeller.getPrice(),
                PREMIUM_DAILY_LIMIT
        );

        if (readingId == DatabaseHelper.CREATE_READING_INSUFFICIENT_COINS) {
            resetSubmitButton();
            Toast.makeText(this, "Yeterli altınınız yok. Lütfen altın satın alın.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, CoinPurchaseActivity.class));
            return;
        }
        if (readingId == DatabaseHelper.CREATE_READING_PREMIUM_LIMIT_REACHED) {
            resetSubmitButton();
            Toast.makeText(this, "Bugünlük 10 Premium fal hakkınızı kullandınız.", Toast.LENGTH_LONG).show();
            return;
        }
        if (readingId <= 0L) {
            resetSubmitButton();
            Toast.makeText(this, "Fal kaydedilemedi. Altın veya günlük hakkınız düşülmedi.", Toast.LENGTH_LONG).show();
            return;
        }

        if (isPremium) {
            // Keep the legacy preference counter synchronized during migration.
            FalLimitManager.increasePremiumFalCount(this);
        }
        currentUser = dbHelper.getUser();
        notificationHelper.createNotificationChannels();

        try {
            Intent serviceIntent = new Intent(this, ReadingProcessService.class);
            serviceIntent.putExtra("reading_id", (int) readingId);
            startService(serviceIntent);
            showSuccessDialog();
        } catch (RuntimeException e) {
            dbHelper.markReadingFailed((int) readingId,
                    "Fal işlemi başlatılamadı. Lütfen yeniden deneyin.");
            resetSubmitButton();
            Toast.makeText(this, "Fal işlemi başlatılamadı.", Toast.LENGTH_LONG).show();
        }
    }

    private void resetSubmitButton() {
        isSubmitting = false;
        btnSend.setEnabled(true);
        btnSend.setText(R.string.send);
        btnSend.setTextColor(ContextCompat.getColor(this, R.color.white));
    }

    private void showSuccessDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Fal Gönderildi")
                .setMessage("Falınız başarıyla sıraya alındı. Sonuç hazır olduğunda Fallarım sayfasından görüntüleyebilirsiniz.")
                .setPositiveButton("Tamam", (dialog, which) -> {
                    Intent intent = new Intent(this, MyReadingsActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    finish();
                })
                .setCancelable(false)
                .show();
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
    protected void onDestroy() {
        imageExecutor.shutdownNow();
        super.onDestroy();
    }


}

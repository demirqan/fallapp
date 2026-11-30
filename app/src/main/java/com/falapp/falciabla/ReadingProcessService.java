package com.falapp.falciabla;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

import androidx.annotation.Nullable;

import com.falapp.falciabla.api.ChatGPTService;
import com.falapp.falciabla.models.FortuneReading;
import com.falapp.falciabla.models.FortuneTeller;
import com.falapp.falciabla.utils.DatabaseHelper;
import android.util.Log;
import java.io.File;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReadingProcessService extends Service {

    private DatabaseHelper dbHelper;
    private ChatGPTService chatGPTService;
    private ExecutorService executor;

    @Override
    public void onCreate() {
        super.onCreate();
        dbHelper = new DatabaseHelper(this);
        chatGPTService = new ChatGPTService();
        executor = Executors.newSingleThreadExecutor();
    }

    @Override


    public int onStartCommand(Intent intent, int flags, int startId) {

        if (intent == null) {
            stopSelfResult(startId);
            return START_NOT_STICKY;
        }

        int readingId = intent.getIntExtra("reading_id", -1);

        if (readingId == -1) {
            stopSelfResult(startId);
            return START_NOT_STICKY;
        }

        executor.execute(() -> processReading(readingId, startId));

        return START_REDELIVER_INTENT;
    }



    private static final String TAG = "ReadingProcessService";

    private void processReading(int readingId, int startId) {

        try {

            FortuneReading reading = dbHelper.getReading(readingId);

            if (reading == null) {
                Log.e(TAG, "Fal kaydı bulunamadı: " + readingId);
                return;
            }

            FortuneTeller fortuneTeller =
                    dbHelper.getFortuneTeller(reading.getFortuneTellerId());

            if (fortuneTeller == null) {
                dbHelper.markReadingFailed(
                        readingId, "Falcı bilgisi bulunamadı.");
                return;
            }

            // İşlem durumunu atomik olarak güncelle.
            if (dbHelper.markReadingProcessing(readingId) == 0) {
                Log.w(TAG, "Fal zaten işlenmiş veya tamamlanmış: " + readingId);
                return;
            }

            long waitTime =
                    reading.getAvailableTime() - System.currentTimeMillis();

            if (waitTime > 0) {
                Thread.sleep(waitTime);
            }

            String prompt = createPrompt(reading, fortuneTeller);

            String type = reading.getType();

            boolean needsImage =
                    "coffee".equals(type)
                            || "palm".equals(type)
                            || "face".equals(type);

            String result;

            if (needsImage) {

                String photoPath = reading.getPhotoPath();

                if (photoPath == null || photoPath.trim().isEmpty()) {
                    dbHelper.markReadingFailed(
                            readingId,
                            "Fal fotoğrafı bulunamadı. Lütfen tekrar fotoğraf seçin.");
                    return;
                }

                File photoFile = new File(photoPath);

                if (!photoFile.exists() || !photoFile.isFile()) {
                    dbHelper.markReadingFailed(
                            readingId,
                            "Fal fotoğrafına erişilemiyor. Lütfen tekrar fotoğraf seçin.");
                    return;
                }

                result = chatGPTService.getResponse(
                        prompt, photoPath, type);

            } else {

                result = chatGPTService.getResponse(
                        prompt, null, type);
            }

            if (isFailureResult(result)) {

                int rows = dbHelper.markReadingFailed(readingId, result);

                Log.e(TAG,
                        "Fal başarısız. ID: " + readingId
                                + " DB güncelleme: " + rows
                                + " Hata: " + result);

            } else {

                int rows = dbHelper.completeReading(readingId, result);

                Log.i(TAG,
                        "Fal sonucu kaydedildi. ID: " + readingId
                                + " DB güncelleme: " + rows
                                + " Karakter: " + result.length());

                if (rows == 0) {
                    Log.e(TAG,
                            "Fal sonucu veritabanına kaydedilemedi: "
                                    + readingId);
                }
            }

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            Log.e(TAG, "Fal işlemi kesintiye uğradı: " + readingId, e);

            dbHelper.markReadingFailed(
                    readingId,
                    "Fal işlemi kesintiye uğradı. Yeniden deneyebilirsiniz.");

        } catch (Exception e) {

            Log.e(TAG,
                    "Fal hazırlanırken gerçek hata: " + readingId, e);

            dbHelper.markReadingFailed(
                    readingId,
                    "Fal hazırlanırken beklenmeyen bir hata oluştu. Yeniden deneyebilirsiniz.");

        } finally {

            stopSelfResult(startId);
        }
    }


    private boolean isFailureResult(String result) {
        if (result == null || result.trim().isEmpty()) return true;
        String value = result.trim();
        return value.equals("Fal yorumunuz oluşturulamadı.")
                || value.equals("Fal fotoğrafı bulunamadı.")
                || value.equals("Fotoğraf boyutu çok büyük.")
                || value.equals("Fal isteği hazırlanamadı.")
                || value.equals("Oturum doğrulanamadı.")
                || value.equals("Fal oluşturulurken bir sorun oluştu.")
                || value.equals("Fal sonucu oluşturulamadı.")
                || value.equals("Fal okunurken bir bağlantı sorunu oluştu.")
                || value.equals("Tarot kartları seçilmedi.");
    }

    private String createPrompt(FortuneReading reading, FortuneTeller fortuneTeller) {
        StringBuilder prompt = new StringBuilder();
        String name = reading.getUserName() == null ? "Değerli kullanıcı" : reading.getUserName();
        String topics = reading.getTopics() == null ? "Genel" : reading.getTopics();
        String type = reading.getType() == null ? "" : reading.getType();
        String tellerName = fortuneTeller.getName() == null ? "Falcı Abla" : fortuneTeller.getName();

        prompt.append("Sen ").append(tellerName).append(" adında deneyimli bir fal yorumcususun.\n");
        prompt.append("Kullanıcıya samimi, sıcak ve doğal Türkçe ile hitap et.\n\n");
        prompt.append("KULLANICI BİLGİLERİ:\n");
        prompt.append("İsim: ").append(name).append("\n");
        prompt.append("Doğum tarihi: ").append(reading.getBirthDate()).append("\n");
        prompt.append("İlişki durumu: ").append(reading.getRelationshipStatus()).append("\n");
        prompt.append("İş durumu: ").append(reading.getJobStatus()).append("\n");
        prompt.append("Merak edilen konular: ").append(topics).append("\n\n");

        switch (type) {
            case "coffee":
                prompt.append("FAL TÜRÜ: KAHVE FALI\n\n")
                        .append("Fincan ve tabakta gerçekten görülebilen şekilleri yorumla. Görmediğin sembolleri uydurma. ")
                        .append("Aşk, iş, para, aile ve sosyal yaşamı seçilen konulara göre değerlendir. 4-5 anlamlı paragraf yaz.\n");
                break;
            case "tarot":
                prompt.append("FAL TÜRÜ: TAROT FALI\n\n");
                prompt.append("Kullanıcının seçtiği üç kartı ve kartların sırasını esas al. Başka kart seçilmiş gibi davranma.\n");
                prompt.append("SEÇİLEN KARTLAR:\n");
                appendTarotCards(prompt, reading.getTarotCardsJson());
                prompt.append("Kartların sembolik anlamlarını, birbirleriyle ilişkilerini ve ortak mesajlarını yorumla. ")
                        .append("Aşk, kariyer, para ve kişisel gelişimi seçilen konulara göre değerlendir. 3-4 anlamlı paragraf yaz.\n");
                break;
            case "palm":
                prompt.append("FAL TÜRÜ: EL FALI\n\n")
                        .append("Avuç içindeki yalnızca görüntüde gerçekten seçilebilen çizgileri sembolik olarak yorumla. ")
                        .append("Yaşam süresi veya sağlık hakkında kesin iddialarda bulunma. 3-4 anlamlı paragraf yaz.\n");
                break;
            case "face":
                prompt.append("FAL TÜRÜ: YÜZ FALI\n\n")
                        .append("Yalnızca görüntüde gözlemlenebilen genel özellikleri eğlence amaçlı değerlendir. ")
                        .append("Görünüşten karakter, gelecek veya sağlık hakkında kesin sonuçlar çıkarma. 3-4 anlamlı paragraf yaz.\n");
                break;
            default:
                prompt.append("Genel bir fal yorumu oluştur. 3-4 anlamlı paragraf yaz.\n");
                break;
        }

        prompt.append("\nGENEL YORUM KURALLARI:\n")
                .append("- Kullanıcıya ismiyle hitap et.\n")
                .append("- Merak ettiği konulara öncelik ver.\n")
                .append("- Ezberlenmiş cümleleri tekrarlama.\n")
                .append("- Olumlu ve dikkat edilmesi gereken konuları dengeli anlat.\n")
                .append("- Kesin gelecek tahminleri, sağlık teşhisi veya maddi kazanç garantisi verme.\n")
                .append("- Doğrudan yoruma başla; samimi, gizemli ve doğal bir anlatım kullan.\n")
                .append("- Sonunda kişiye özel kısa bir değerlendirme yap.\n");

        return prompt.toString();
    }

    private void appendTarotCards(StringBuilder prompt, String cardsJson) {
        if (cardsJson == null || cardsJson.trim().isEmpty()) {
            prompt.append("Kart bilgisi bulunamadı.\n");
            return;
        }
        try {
            JSONArray cards = new JSONArray(cardsJson);
            for (int i = 0; i < cards.length(); i++) {
                prompt.append(i + 1).append(". ").append(cards.optString(i)).append("\n");
            }
        } catch (JSONException e) {
            prompt.append("Kart bilgisi okunamadı.\n");
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        if (executor != null) executor.shutdownNow();
        super.onDestroy();
    }
}


package com.falapp.falciabla.api;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import android.util.Base64;
import java.io.File;
import java.io.FileInputStream;
import java.io.ByteArrayOutputStream;

import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ChatGPTService {

    private static final String TAG = "ChatGPTService";

    private static final String API_URL =
            "https://falapp-api.demirkandemirci.workers.dev/api/reading";

    static final MediaType JSON =
            MediaType.parse("application/json; charset=utf-8");

    private final OkHttpClient client;

    public ChatGPTService() {
        client = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build();
    }

    // ==========================================
    // ANA API BAĞLANTISI
    // ==========================================


    public String getResponse(String prompt) {
        return getResponse(prompt, null, "text");
    }

    public String getResponse(
            String prompt,
            String photoPath,
            String readingType) {

        if (prompt == null || prompt.trim().isEmpty()) {
            return "Fal yorumunuz oluşturulamadı.";
        }

        JSONObject requestBody = new JSONObject();

        try {
            JSONArray messagesArray = new JSONArray();

            JSONObject systemMessage = new JSONObject();
            systemMessage.put("role", "system");
            systemMessage.put("content", "FalApp reading request.");
            messagesArray.put(systemMessage);

            JSONObject userMessage = new JSONObject();
            userMessage.put("role", "user");
            userMessage.put("content", prompt);
            messagesArray.put(userMessage);

            requestBody.put("messages", messagesArray);
            requestBody.put("readingType",
                    readingType == null ? "text" : readingType);

            // Fotoğraf varsa Base64 olarak hazırla
            if (photoPath != null && !photoPath.trim().isEmpty()) {

                File imageFile = new File(photoPath);

                if (!imageFile.exists() || imageFile.length() == 0) {
                    return "Fal fotoğrafı bulunamadı.";
                }

                if (imageFile.length() > 2 * 1024 * 1024) {
                    return "Fotoğraf boyutu çok büyük.";
                }

                try (
                        FileInputStream input =
                                new FileInputStream(imageFile);

                        ByteArrayOutputStream output =
                                new ByteArrayOutputStream()
                ) {

                    byte[] buffer = new byte[8192];
                    int count;

                    while ((count = input.read(buffer)) != -1) {
                        output.write(buffer, 0, count);
                    }

                    String base64 = Base64.encodeToString(
                            output.toByteArray(),
                            Base64.NO_WRAP
                    );

                    requestBody.put(
                            "imageData",
                            "data:image/jpeg;base64," + base64
                    );
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "İstek hazırlama hatası", e);
            return "Fal isteği hazırlanamadı.";
        }

        try {

            String idToken = FirebaseTokenProvider.getIdToken();

            if (idToken == null || idToken.trim().isEmpty()) {
                return "Oturum doğrulanamadı.";
            }

            Request request = new Request.Builder()
                    .url(API_URL)
                    .addHeader("Authorization", "Bearer " + idToken)
                    .addHeader("Content-Type", "application/json")
                    .post(RequestBody.create(
                            requestBody.toString(), JSON))
                    .build();

            try (Response response = client.newCall(request).execute()) {

                String responseBody = response.body() != null
                        ? response.body().string()
                        : "";

                if (!response.isSuccessful()) {
                    Log.e(TAG, "Worker hatası: " + response.code());
                    return "Fal oluşturulurken bir sorun oluştu.";
                }

                JSONObject jsonResponse = new JSONObject(responseBody);
                JSONArray choices = jsonResponse.getJSONArray("choices");

                if (choices.length() == 0) {
                    return "Fal sonucu oluşturulamadı.";
                }

                return choices.getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content");
            }

        } catch (Exception e) {
            Log.e(TAG, "Fal API bağlantı hatası", e);
            return "Fal okunurken bir bağlantı sorunu oluştu.";
        }
    }


    // ==========================================
    // RÜYA YORUMU
    // ==========================================

    public String getDreamInterpretation(String dream) {

        String prompt =
                "Aşağıdaki rüyayı sembolik ve psikolojik açıdan yorumla.\n\n" +
                        "RÜYA:\n" + dream + "\n\n" +

                        "YORUMLAMA:\n" +
                        "1. Önemli sembolleri belirle.\n" +
                        "2. Sembollerin bağlantılarını açıkla.\n" +
                        "3. Duygusal anlamlarını değerlendir.\n" +
                        "4. Günlük hayatla olası bağlantılarını yorumla.\n\n" +

                        "ÇIKTI:\n" +
                        "3-4 anlamlı paragraf yaz. " +
                        "Kesin gelecek tahminleri üretme. " +
                        "Doğrudan yoruma başla.";

        return getResponse(prompt, null, "dream");
    }

    // ==========================================
    // BURÇ YORUMU
    // ==========================================

    public String getHoroscopeReading(String zodiacSign, String period) {

        String prompt =
                zodiacSign + " burcu için " + period +
                        " dönemine özel burç yorumu hazırla.\n\n" +

                        "AŞK:\n" +
                        "Duygusal hayat, ilişkiler ve iletişimi yorumla.\n\n" +

                        "İŞ VE PARA:\n" +
                        "Kariyer, hedefler ve maddi konuları değerlendir.\n\n" +

                        "SOSYAL HAYAT:\n" +
                        "Aile ve arkadaşlık ilişkilerini yorumla.\n\n" +

                        "KİŞİSEL GELİŞİM:\n" +
                        "Motivasyon ve kişisel hedeflere değin.\n\n" +

                        "3-4 anlamlı paragraf yaz. " +
                        "Doğrudan yoruma başla. " +
                        "Kesin gelecek tahminleri yapma.";

        return getResponse(prompt, null, "horoscope");
    }

    // ==========================================
    // AŞK UYUMU
    // ==========================================

    public String getLoveCompatibility(
            String person1Name,
            String person1BirthDate,
            String person2Name,
            String person2BirthDate) {

        String prompt =
                "İki kişinin aşk uyumunu sembolik astrolojik açıdan yorumla.\n\n" +

                        "BİRİNCİ KİŞİ:\n" +
                        "İsim: " + person1Name + "\n" +
                        "Doğum tarihi: " + person1BirthDate + "\n\n" +

                        "İKİNCİ KİŞİ:\n" +
                        "İsim: " + person2Name + "\n" +
                        "Doğum tarihi: " + person2BirthDate + "\n\n" +

                        "DEĞERLENDİRME:\n" +
                        "1. Duygusal uyum.\n" +
                        "2. İletişim uyumu.\n" +
                        "3. Romantik çekim ve tutku.\n" +
                        "4. İlişkinin güçlü ve gelişime açık yönleri.\n\n" +

                        "Aşk, iletişim ve tutku için sembolik yüzdelik puanlar ver.\n" +
                        "Puanların bilimsel ölçüm olmadığını belirt.\n" +
                        "En az 4 anlamlı paragraf yaz.\n" +
                        "Kesin gelecek tahminleri yapma.";

        return getResponse(prompt, null, "love");
    }

    // ==========================================
    // TAROT FALI
    // ==========================================

    public String getTarotReading(String[] selectedCards) {

        if (selectedCards == null || selectedCards.length == 0) {
            return "Tarot kartları seçilmedi.";
        }

        StringBuilder prompt = new StringBuilder();

        prompt.append(
                "GÖREV: Seçilen tarot kartlarına göre özgün bir tarot yorumu yap.\n\n"
        );

        prompt.append("SEÇİLEN KARTLAR:\n");

        for (int i = 0; i < selectedCards.length; i++) {

            if (selectedCards[i] == null) {
                continue;
            }

            prompt.append(i + 1)
                    .append(". ")
                    .append(selectedCards[i])
                    .append("\n");
        }

        prompt.append(
                "\nYORUMLAMA YÖNTEMİ:\n" +
                        "1. Her kartın temel sembolik anlamını değerlendir.\n" +
                        "2. Kartların birbirleriyle ilişkisini incele.\n" +
                        "3. Kartların ortak mesajını açıkla.\n" +
                        "4. Kullanıcının hayatına yönelik düşündürücü çıkarımlar yap.\n" +
                        "5. Kartları bir bütün halinde yorumla.\n\n" +

                        "ÇIKTI:\n" +
                        "İlk paragrafta açılımın genel enerjisini anlat.\n" +
                        "İkinci paragrafta kartların anlamlarını ve bağlantılarını açıkla.\n" +
                        "Üçüncü paragrafta aşk, iş ve kişisel yaşamla ilgili mesajları değerlendir.\n" +
                        "Sonunda etkileyici bir kapanış cümlesi yaz.\n\n" +

                        "Kartlara verilmemiş geçmiş, şimdi ve gelecek pozisyonları uydurma. " +
                        "Ters kart bilgisi verilmediyse kartları ters kabul etme."
        );

        return getResponse(prompt.toString(), null, "tarot");
    }

}

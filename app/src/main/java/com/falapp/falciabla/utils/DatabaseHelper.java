package com.falapp.falciabla.utils;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.falapp.falciabla.models.FortuneReading;
import com.falapp.falciabla.models.FortuneTeller;
import com.falapp.falciabla.models.User;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final int DATABASE_VERSION = 2;
    private static final String DATABASE_NAME = "FalApp.db";

    private static final String TABLE_USER = "user";
    private static final String TABLE_FORTUNE_TELLERS = "fortune_tellers";
    private static final String TABLE_READINGS = "readings";
    private static final String TABLE_PREMIUM_USAGE = "premium_fal_usage";

    private static final String KEY_ID = "id";

    private static final String KEY_USER_NAME = "name";
    private static final String KEY_USER_COINS = "coins";
    private static final String KEY_USER_IS_PREMIUM = "is_premium";

    private static final String KEY_FT_NAME = "name";
    private static final String KEY_FT_ONLINE = "online";
    private static final String KEY_FT_RATING = "rating";
    private static final String KEY_FT_SPECIALTIES = "specialties";
    private static final String KEY_FT_PRICE = "price";
    private static final String KEY_FT_ICON = "icon";

    private static final String KEY_READING_TYPE = "type";
    private static final String KEY_READING_FORTUNE_TELLER_ID = "fortune_teller_id";
    private static final String KEY_READING_USER_ID = "user_id";
    private static final String KEY_READING_TOPICS = "topics";
    private static final String KEY_READING_USER_NAME = "user_name";
    private static final String KEY_READING_BIRTH_DATE = "birth_date";
    private static final String KEY_READING_RELATIONSHIP_STATUS = "relationship_status";
    private static final String KEY_READING_JOB_STATUS = "job_status";
    private static final String KEY_READING_PHOTO_PATH = "photo_path";
    private static final String KEY_READING_RESULT = "result";
    private static final String KEY_READING_TIMESTAMP = "timestamp";
    private static final String KEY_READING_AVAILABLE_TIME = "available_time";
    private static final String KEY_READING_IS_AVAILABLE = "is_available";
    private static final String KEY_READING_STATUS = "status";
    private static final String KEY_READING_ERROR = "error_message";
    private static final String KEY_READING_ATTEMPTS = "attempt_count";
    private static final String KEY_READING_COMPLETED_AT = "completed_at";
    private static final String KEY_READING_REQUEST_ID = "request_id";
    private static final String KEY_READING_TAROT_CARDS = "tarot_cards";

    public static final long CREATE_READING_FAILED = -1L;
    public static final long CREATE_READING_INSUFFICIENT_COINS = -2L;
    public static final long CREATE_READING_PREMIUM_LIMIT_REACHED = -3L;

    public static final int DEFAULT_PREMIUM_DAILY_LIMIT = 10;

    private static final String CREATE_TABLE_USER = "CREATE TABLE " + TABLE_USER + "("
            + KEY_ID + " INTEGER PRIMARY KEY,"
            + KEY_USER_NAME + " TEXT,"
            + KEY_USER_COINS + " INTEGER,"
            + KEY_USER_IS_PREMIUM + " INTEGER DEFAULT 0)";

    private static final String CREATE_TABLE_FORTUNE_TELLERS = "CREATE TABLE " + TABLE_FORTUNE_TELLERS + "("
            + KEY_ID + " INTEGER PRIMARY KEY,"
            + KEY_FT_NAME + " TEXT,"
            + KEY_FT_ONLINE + " INTEGER,"
            + KEY_FT_RATING + " REAL,"
            + KEY_FT_SPECIALTIES + " TEXT,"
            + KEY_FT_PRICE + " INTEGER,"
            + KEY_FT_ICON + " TEXT)";

    private static final String CREATE_TABLE_READINGS = "CREATE TABLE " + TABLE_READINGS + "("
            + KEY_ID + " INTEGER PRIMARY KEY,"
            + KEY_READING_TYPE + " TEXT,"
            + KEY_READING_FORTUNE_TELLER_ID + " INTEGER,"
            + KEY_READING_USER_ID + " INTEGER,"
            + KEY_READING_TOPICS + " TEXT,"
            + KEY_READING_USER_NAME + " TEXT,"
            + KEY_READING_BIRTH_DATE + " TEXT,"
            + KEY_READING_RELATIONSHIP_STATUS + " TEXT,"
            + KEY_READING_JOB_STATUS + " TEXT,"
            + KEY_READING_PHOTO_PATH + " TEXT,"
            + KEY_READING_RESULT + " TEXT,"
            + KEY_READING_TIMESTAMP + " INTEGER,"
            + KEY_READING_AVAILABLE_TIME + " INTEGER,"
            + KEY_READING_IS_AVAILABLE + " INTEGER DEFAULT 0,"
            + KEY_READING_STATUS + " TEXT NOT NULL DEFAULT 'PENDING',"
            + KEY_READING_ERROR + " TEXT,"
            + KEY_READING_ATTEMPTS + " INTEGER NOT NULL DEFAULT 0,"
            + KEY_READING_COMPLETED_AT + " INTEGER NOT NULL DEFAULT 0,"
            + KEY_READING_REQUEST_ID + " TEXT,"
            + KEY_READING_TAROT_CARDS + " TEXT)";

    private static final String CREATE_TABLE_PREMIUM_USAGE = "CREATE TABLE " + TABLE_PREMIUM_USAGE + "("
            + "user_id INTEGER NOT NULL,"
            + "usage_date TEXT NOT NULL,"
            + "used_count INTEGER NOT NULL DEFAULT 0,"
            + "PRIMARY KEY(user_id, usage_date))";

    public DatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_TABLE_USER);
        db.execSQL(CREATE_TABLE_FORTUNE_TELLERS);
        db.execSQL(CREATE_TABLE_READINGS);
        db.execSQL(CREATE_TABLE_PREMIUM_USAGE);
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_readings_request_id ON "
                + TABLE_READINGS + "(" + KEY_READING_REQUEST_ID + ")");
        initializeFortuneTellers(db);
    }

    /**
     * Non-destructive migration from schema v1 to v2.
     * Existing user, teller and reading rows are intentionally retained.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE_READINGS + " ADD COLUMN "
                    + KEY_READING_STATUS + " TEXT NOT NULL DEFAULT 'PENDING'");
            db.execSQL("ALTER TABLE " + TABLE_READINGS + " ADD COLUMN "
                    + KEY_READING_ERROR + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_READINGS + " ADD COLUMN "
                    + KEY_READING_ATTEMPTS + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + TABLE_READINGS + " ADD COLUMN "
                    + KEY_READING_COMPLETED_AT + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + TABLE_READINGS + " ADD COLUMN "
                    + KEY_READING_REQUEST_ID + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_READINGS + " ADD COLUMN "
                    + KEY_READING_TAROT_CARDS + " TEXT");

            // Preserve the legacy availability signal, but never mark an empty result completed.
            db.execSQL("UPDATE " + TABLE_READINGS + " SET " + KEY_READING_STATUS
                    + " = CASE WHEN " + KEY_READING_IS_AVAILABLE + " = 1 AND "
                    + KEY_READING_RESULT + " IS NOT NULL AND TRIM(" + KEY_READING_RESULT
                    + ") <> '' THEN 'COMPLETED' ELSE 'PENDING' END");

            // Known legacy API error strings are migrated to FAILED, not displayed as readings.
            db.execSQL("UPDATE " + TABLE_READINGS + " SET " + KEY_READING_STATUS
                    + " = 'FAILED', " + KEY_READING_ERROR + " = " + KEY_READING_RESULT
                    + " WHERE " + KEY_READING_STATUS + " = 'COMPLETED' AND "
                    + KEY_READING_RESULT + " IN ("
                    + "'Fal yorumunuz oluşturulamadı.',"
                    + "'Fal fotoğrafı bulunamadı.',"
                    + "'Fotoğraf boyutu çok büyük.',"
                    + "'Fal isteği hazırlanamadı.',"
                    + "'Oturum doğrulanamadı.',"
                    + "'Fal oluşturulurken bir sorun oluştu.',"
                    + "'Fal sonucu oluşturulamadı.',"
                    + "'Fal okunurken bir bağlantı sorunu oluştu.',"
                    + "'Tarot kartları seçilmedi.'"
                    + ")");

            db.execSQL("UPDATE " + TABLE_READINGS + " SET " + KEY_READING_COMPLETED_AT
                    + " = " + KEY_READING_TIMESTAMP + " WHERE " + KEY_READING_STATUS
                    + " = 'COMPLETED' AND " + KEY_READING_COMPLETED_AT + " = 0");

            db.execSQL(CREATE_TABLE_PREMIUM_USAGE);
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_readings_request_id ON "
                    + TABLE_READINGS + "(" + KEY_READING_REQUEST_ID + ")");
        }
    }

    private void initializeFortuneTellers(SQLiteDatabase db) {
        String[] names = {"Falcı Abla", "Müneccim Kadın", "Kahveci Merve", "Ruhşen Ana",
                "Tarotçu Kübra", "Sırlar Kraliçesi", "Azize", "Dede"};
        String[] specialties = {"aşk,para,sağlık", "kariyer,aile,arkadaş", "aşk,sağlık,aile",
                "para,kariyer,arkadaş", "aşk,para,kariyer", "sağlık,aile,para",
                "aşk,arkadaş,kariyer", "aile,sağlık,para"};
        String[] icons = {"falci", "fortune_teller_2", "fortune_teller_3", "fortune_teller_4",
                "fortune_teller_5", "fortune_teller_6", "fortune_teller_7", "fortune_teller_8"};

        for (int i = 0; i < names.length; i++) {
            ContentValues values = new ContentValues();
            values.put(KEY_FT_NAME, names[i]);
            values.put(KEY_FT_ONLINE, 1);
            values.put(KEY_FT_RATING, 5.0);
            values.put(KEY_FT_SPECIALTIES, specialties[i]);
            values.put(KEY_FT_PRICE, 10);
            values.put(KEY_FT_ICON, icons[i]);
            db.insert(TABLE_FORTUNE_TELLERS, null, values);
        }
    }

    public long addUser(User user) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(KEY_USER_NAME, user.getName());
        values.put(KEY_USER_COINS, user.getCoins());
        values.put(KEY_USER_IS_PREMIUM, user.isPremium() ? 1 : 0);
        long id = db.insert(TABLE_USER, null, values);
        return id;
    }

    public User getUser() {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.rawQuery("SELECT * FROM " + TABLE_USER + " LIMIT 1", null)) {
            if (!cursor.moveToFirst()) return null;
            return new User(
                    cursor.getInt(cursor.getColumnIndexOrThrow(KEY_ID)),
                    cursor.getString(cursor.getColumnIndexOrThrow(KEY_USER_NAME)),
                    cursor.getInt(cursor.getColumnIndexOrThrow(KEY_USER_COINS)),
                    cursor.getInt(cursor.getColumnIndexOrThrow(KEY_USER_IS_PREMIUM)) == 1
            );
        }
    }

    public int updateUserCoins(int userId, int newCoins) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(KEY_USER_COINS, Math.max(0, newCoins));
        return db.update(TABLE_USER, values, KEY_ID + " = ?",
                new String[]{String.valueOf(userId)});
    }

    public int updateUserPremium(int userId, boolean isPremium) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(KEY_USER_IS_PREMIUM, isPremium ? 1 : 0);
        return db.update(TABLE_USER, values, KEY_ID + " = ?",
                new String[]{String.valueOf(userId)});
    }

    public List<FortuneTeller> getAllFortuneTellers() {
        List<FortuneTeller> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.rawQuery("SELECT * FROM " + TABLE_FORTUNE_TELLERS, null)) {
            while (cursor.moveToNext()) result.add(readFortuneTeller(cursor));
        }
        return result;
    }

    public FortuneTeller getFortuneTeller(int id) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_FORTUNE_TELLERS, null, KEY_ID + " = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return cursor.moveToFirst() ? readFortuneTeller(cursor) : null;
        }
    }

    private FortuneTeller readFortuneTeller(Cursor cursor) {
        return new FortuneTeller(
                cursor.getInt(cursor.getColumnIndexOrThrow(KEY_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_FT_NAME)),
                cursor.getInt(cursor.getColumnIndexOrThrow(KEY_FT_ONLINE)) == 1,
                cursor.getFloat(cursor.getColumnIndexOrThrow(KEY_FT_RATING)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_FT_SPECIALTIES)),
                cursor.getInt(cursor.getColumnIndexOrThrow(KEY_FT_PRICE)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_FT_ICON))
        );
    }

    /** Legacy insert method retained for compatibility. */
    public long addReading(FortuneReading reading) {
        SQLiteDatabase db = getWritableDatabase();
        long id = db.insert(TABLE_READINGS, null, readingToValues(reading));
        if (id > 0) reading.setId((int) id);
        return id;
    }

    /**
     * Creates a reading and consumes either coins or one Premium daily use in one SQLite transaction.
     * Return values: positive reading id, CREATE_READING_INSUFFICIENT_COINS,
     * CREATE_READING_PREMIUM_LIMIT_REACHED, or CREATE_READING_FAILED.
     */
    public long createReadingTransaction(FortuneReading reading, boolean premium,
                                         int coinPrice, int dailyPremiumLimit) {
        if (reading == null || reading.getRequestId() == null
                || reading.getRequestId().trim().isEmpty()) {
            return CREATE_READING_FAILED;
        }

        SQLiteDatabase db = getWritableDatabase();
        long result = CREATE_READING_FAILED;
        db.beginTransaction();
        try {
            // Idempotency: a repeated submission with the same request id returns the existing row.
            try (Cursor existing = db.query(TABLE_READINGS, new String[]{KEY_ID},
                    KEY_READING_REQUEST_ID + " = ?",
                    new String[]{reading.getRequestId()}, null, null, null)) {
                if (existing.moveToFirst()) {
                    result = existing.getLong(0);
                    db.setTransactionSuccessful();
                    return result;
                }
            }

            if (premium) {
                String usageDate = getLocalUsageDate();
                db.execSQL("INSERT OR IGNORE INTO " + TABLE_PREMIUM_USAGE
                                + " (user_id, usage_date, used_count) VALUES (?, ?, 0)",
                        new Object[]{reading.getUserId(), usageDate});
                db.execSQL("UPDATE " + TABLE_PREMIUM_USAGE
                                + " SET used_count = used_count + 1"
                                + " WHERE user_id = ? AND usage_date = ? AND used_count < ?",
                        new Object[]{reading.getUserId(), usageDate,
                                Math.max(1, dailyPremiumLimit)});
                long changed = DatabaseUtils.longForQuery(db, "SELECT changes()", null);
                if (changed != 1L) {
                    result = CREATE_READING_PREMIUM_LIMIT_REACHED;
                    return result;
                }
            } else {
                int safePrice = Math.max(0, coinPrice);
                db.execSQL("UPDATE " + TABLE_USER + " SET " + KEY_USER_COINS
                                + " = " + KEY_USER_COINS + " - ? WHERE " + KEY_ID
                                + " = ? AND " + KEY_USER_COINS + " >= ?",
                        new Object[]{safePrice, reading.getUserId(), safePrice});
                long changed = DatabaseUtils.longForQuery(db, "SELECT changes()", null);
                if (changed != 1L) {
                    result = CREATE_READING_INSUFFICIENT_COINS;
                    return result;
                }
            }

            ContentValues values = readingToValues(reading);
            values.put(KEY_READING_STATUS, FortuneReading.STATUS_PENDING);
            values.put(KEY_READING_IS_AVAILABLE, 0);
            long insertedId = db.insert(TABLE_READINGS, null, values);
            if (insertedId <= 0L) return CREATE_READING_FAILED;

            reading.setId((int) insertedId);
            reading.setStatus(FortuneReading.STATUS_PENDING);
            db.setTransactionSuccessful();
            result = insertedId;
            return result;
        } catch (Exception e) {
            return CREATE_READING_FAILED;
        } finally {
            db.endTransaction();
        }
    }

    private ContentValues readingToValues(FortuneReading reading) {
        ContentValues values = new ContentValues();
        values.put(KEY_READING_TYPE, reading.getType());
        values.put(KEY_READING_FORTUNE_TELLER_ID, reading.getFortuneTellerId());
        values.put(KEY_READING_USER_ID, reading.getUserId());
        values.put(KEY_READING_TOPICS, reading.getTopics());
        values.put(KEY_READING_USER_NAME, reading.getUserName());
        values.put(KEY_READING_BIRTH_DATE, reading.getBirthDate());
        values.put(KEY_READING_RELATIONSHIP_STATUS, reading.getRelationshipStatus());
        values.put(KEY_READING_JOB_STATUS, reading.getJobStatus());
        values.put(KEY_READING_PHOTO_PATH, reading.getPhotoPath());
        values.put(KEY_READING_RESULT, reading.getResult());
        values.put(KEY_READING_TIMESTAMP, reading.getTimestamp());
        values.put(KEY_READING_AVAILABLE_TIME, reading.getAvailableTime());
        values.put(KEY_READING_IS_AVAILABLE, reading.isAvailable() ? 1 : 0);
        values.put(KEY_READING_STATUS, reading.getStatus());
        values.put(KEY_READING_ERROR, reading.getErrorMessage());
        values.put(KEY_READING_ATTEMPTS, reading.getAttemptCount());
        values.put(KEY_READING_COMPLETED_AT, reading.getCompletedAt());
        values.put(KEY_READING_REQUEST_ID, reading.getRequestId());
        values.put(KEY_READING_TAROT_CARDS, reading.getTarotCardsJson());
        return values;
    }

    public List<FortuneReading> getAllReadingsForUser(int userId) {
        List<FortuneReading> readings = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_READINGS, null, KEY_READING_USER_ID + " = ?",
                new String[]{String.valueOf(userId)}, null, null,
                KEY_READING_TIMESTAMP + " DESC")) {
            while (cursor.moveToNext()) readings.add(readReading(cursor));
        }
        return readings;
    }

    public FortuneReading getReading(int readingId) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_READINGS, null, KEY_ID + " = ?",
                new String[]{String.valueOf(readingId)}, null, null, null)) {
            return cursor.moveToFirst() ? readReading(cursor) : null;
        }
    }

    private FortuneReading readReading(Cursor cursor) {
        String result = cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_RESULT));
        String status = cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_STATUS));
        boolean available = FortuneReading.STATUS_COMPLETED.equals(status);
        return new FortuneReading(
                cursor.getInt(cursor.getColumnIndexOrThrow(KEY_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_TYPE)),
                cursor.getInt(cursor.getColumnIndexOrThrow(KEY_READING_FORTUNE_TELLER_ID)),
                cursor.getInt(cursor.getColumnIndexOrThrow(KEY_READING_USER_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_TOPICS)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_USER_NAME)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_BIRTH_DATE)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_RELATIONSHIP_STATUS)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_JOB_STATUS)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_PHOTO_PATH)),
                result,
                cursor.getLong(cursor.getColumnIndexOrThrow(KEY_READING_TIMESTAMP)),
                cursor.getLong(cursor.getColumnIndexOrThrow(KEY_READING_AVAILABLE_TIME)),
                available,
                status,
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_ERROR)),
                cursor.getInt(cursor.getColumnIndexOrThrow(KEY_READING_ATTEMPTS)),
                cursor.getLong(cursor.getColumnIndexOrThrow(KEY_READING_COMPLETED_AT)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_REQUEST_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(KEY_READING_TAROT_CARDS))
        );
    }

    /** Compatibility method. New service code should call completeReading/markReadingFailed. */
    public int updateReadingResult(int readingId, String result, boolean isAvailable) {
        if (isKnownFailureText(result)) return markReadingFailed(readingId, result);
        if (isAvailable && result != null && !result.trim().isEmpty()) {
            return completeReading(readingId, result);
        }
        return updateReadingStatus(readingId, FortuneReading.STATUS_PENDING, null, null);
    }

    public int updateReadingStatus(int readingId, String status, String result, String errorMessage) {
        if (!isValidStatus(status)) return 0;
        if (FortuneReading.STATUS_COMPLETED.equals(status)
                && (result == null || result.trim().isEmpty() || isKnownFailureText(result))) {
            return 0;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(KEY_READING_STATUS, status);
        values.put(KEY_READING_IS_AVAILABLE,
                FortuneReading.STATUS_COMPLETED.equals(status) ? 1 : 0);
        values.put(KEY_READING_RESULT, result);
        values.put(KEY_READING_ERROR, errorMessage);
        if (FortuneReading.STATUS_COMPLETED.equals(status)) {
            values.put(KEY_READING_COMPLETED_AT, System.currentTimeMillis());
        } else if (FortuneReading.STATUS_PENDING.equals(status)
                || FortuneReading.STATUS_PROCESSING.equals(status)) {
            values.put(KEY_READING_COMPLETED_AT, 0L);
        }
        return db.update(TABLE_READINGS, values, KEY_ID + " = ?",
                new String[]{String.valueOf(readingId)});
    }


    public int markReadingProcessing(int readingId) {
        SQLiteDatabase db = getWritableDatabase();

        db.execSQL("UPDATE " + TABLE_READINGS + " SET "
                        + KEY_READING_STATUS + " = ?, "
                        + KEY_READING_IS_AVAILABLE + " = 0, "
                        + KEY_READING_ERROR + " = NULL, "
                        + KEY_READING_ATTEMPTS + " = "
                        + KEY_READING_ATTEMPTS + " + 1"
                        + " WHERE " + KEY_ID + " = ? AND "
                        + KEY_READING_STATUS + " IN (?, ?, ?)",
                new Object[]{
                        FortuneReading.STATUS_PROCESSING,
                        readingId,
                        FortuneReading.STATUS_PENDING,
                        FortuneReading.STATUS_FAILED,
                        FortuneReading.STATUS_PROCESSING
                });

        return (int) DatabaseUtils.longForQuery(
                db, "SELECT changes()", null);
    }


    public int completeReading(int readingId, String result) {
        if (result == null || result.trim().isEmpty() || isKnownFailureText(result)) return 0;
        return updateReadingStatus(readingId, FortuneReading.STATUS_COMPLETED, result, null);
    }

    public int markReadingFailed(int readingId, String errorMessage) {
        String safeMessage = (errorMessage == null || errorMessage.trim().isEmpty())
                ? "Fal hazırlanırken bir hata oluştu. Yeniden deneyebilirsiniz." : errorMessage;
        return updateReadingStatus(readingId, FortuneReading.STATUS_FAILED, null, safeMessage);
    }

    public int getPremiumFalUsedCount(int userId, String usageDate) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.rawQuery("SELECT used_count FROM " + TABLE_PREMIUM_USAGE
                        + " WHERE user_id = ? AND usage_date = ?",
                new String[]{String.valueOf(userId), usageDate})) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    public int getPremiumFalRemainingCount(int userId, int dailyLimit) {
        return Math.max(0, dailyLimit - getPremiumFalUsedCount(userId, getLocalUsageDate()));
    }

    private String getLocalUsageDate() {
        // App's local calendar day; server-side quota will later be authoritative.
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMdd", Locale.US);
        return format.format(new Date());
    }

    private boolean isValidStatus(String status) {
        return FortuneReading.STATUS_PENDING.equals(status)
                || FortuneReading.STATUS_PROCESSING.equals(status)
                || FortuneReading.STATUS_COMPLETED.equals(status)
                || FortuneReading.STATUS_FAILED.equals(status);
    }

    private boolean isKnownFailureText(String value) {
        if (value == null) return false;
        String text = value.trim();
        return text.equals("Fal yorumunuz oluşturulamadı.")
                || text.equals("Fal fotoğrafı bulunamadı.")
                || text.equals("Fotoğraf boyutu çok büyük.")
                || text.equals("Fal isteği hazırlanamadı.")
                || text.equals("Oturum doğrulanamadı.")
                || text.equals("Fal oluşturulurken bir sorun oluştu.")
                || text.equals("Fal sonucu oluşturulamadı.")
                || text.equals("Fal okunurken bir bağlantı sorunu oluştu.")
                || text.equals("Tarot kartları seçilmedi.");
    }
}

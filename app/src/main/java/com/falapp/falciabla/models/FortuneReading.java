package com.falapp.falciabla.models;

import java.util.UUID;

public class FortuneReading {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_FAILED = "FAILED";

    private int id;
    private String type;
    private int fortuneTellerId;
    private int userId;
    private String topics;
    private String userName;
    private String birthDate;
    private String relationshipStatus;
    private String jobStatus;
    private String photoPath;
    private String result;
    private long timestamp;
    private long availableTime;

    // Legacy compatibility field. New logic should use status.
    private boolean isAvailable;

    private String status;
    private String errorMessage;
    private int attemptCount;
    private long completedAt;
    private String requestId;
    // JSON array text, for example ["The Fool","The Star","The Sun"].
    private String tarotCardsJson;

    /** Legacy constructor retained for existing DatabaseHelper callers. */
    public FortuneReading(int id, String type, int fortuneTellerId, int userId,
                          String topics, String userName, String birthDate,
                          String relationshipStatus, String jobStatus, String photoPath,
                          String result, long timestamp, long availableTime, boolean isAvailable) {
        this(id, type, fortuneTellerId, userId, topics, userName, birthDate,
                relationshipStatus, jobStatus, photoPath, result, timestamp,
                availableTime, isAvailable,
                isAvailable && result != null && !result.trim().isEmpty()
                        ? STATUS_COMPLETED : STATUS_PENDING,
                null, 0, 0L, null, null);
    }

    /** Full constructor used when reading rows from the upgraded database. */
    public FortuneReading(int id, String type, int fortuneTellerId, int userId,
                          String topics, String userName, String birthDate,
                          String relationshipStatus, String jobStatus, String photoPath,
                          String result, long timestamp, long availableTime, boolean isAvailable,
                          String status, String errorMessage, int attemptCount,
                          long completedAt, String requestId, String tarotCardsJson) {
        this.id = id;
        this.type = type;
        this.fortuneTellerId = fortuneTellerId;
        this.userId = userId;
        this.topics = topics;
        this.userName = userName;
        this.birthDate = birthDate;
        this.relationshipStatus = relationshipStatus;
        this.jobStatus = jobStatus;
        this.photoPath = photoPath;
        this.result = result;
        this.timestamp = timestamp;
        this.availableTime = availableTime;
        this.status = normalizeStatus(status);
        this.isAvailable = STATUS_COMPLETED.equals(this.status);
        this.errorMessage = errorMessage;
        this.attemptCount = Math.max(0, attemptCount);
        this.completedAt = completedAt;
        this.requestId = (requestId == null || requestId.trim().isEmpty())
                ? UUID.randomUUID().toString() : requestId;
        this.tarotCardsJson = tarotCardsJson;
    }

    /** Constructor used when creating a new reading. */
    public FortuneReading(String type, int fortuneTellerId, int userId,
                          String topics, String userName, String birthDate,
                          String relationshipStatus, String jobStatus, String photoPath) {
        this(type, fortuneTellerId, userId, topics, userName, birthDate,
                relationshipStatus, jobStatus, photoPath, null);
    }

    /** Constructor used when creating a new reading, optionally with tarot cards. */
    public FortuneReading(String type, int fortuneTellerId, int userId,
                          String topics, String userName, String birthDate,
                          String relationshipStatus, String jobStatus, String photoPath,
                          String tarotCardsJson) {
        this.type = type;
        this.fortuneTellerId = fortuneTellerId;
        this.userId = userId;
        this.topics = topics;
        this.userName = userName;
        this.birthDate = birthDate;
        this.relationshipStatus = relationshipStatus;
        this.jobStatus = jobStatus;
        this.photoPath = photoPath;
        this.tarotCardsJson = tarotCardsJson;
        this.result = "";
        this.timestamp = System.currentTimeMillis();
        this.availableTime = this.timestamp;
        this.status = STATUS_PENDING;
        this.isAvailable = false;
        this.attemptCount = 0;
        this.completedAt = 0L;
        this.requestId = UUID.randomUUID().toString();
    }

    private static String normalizeStatus(String value) {
        if (STATUS_PENDING.equals(value)
                || STATUS_PROCESSING.equals(value)
                || STATUS_COMPLETED.equals(value)
                || STATUS_FAILED.equals(value)) {
            return value;
        }
        return STATUS_PENDING;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public int getFortuneTellerId() { return fortuneTellerId; }
    public void setFortuneTellerId(int fortuneTellerId) { this.fortuneTellerId = fortuneTellerId; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getTopics() { return topics; }
    public void setTopics(String topics) { this.topics = topics; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getBirthDate() { return birthDate; }
    public void setBirthDate(String birthDate) { this.birthDate = birthDate; }

    public String getRelationshipStatus() { return relationshipStatus; }
    public void setRelationshipStatus(String relationshipStatus) { this.relationshipStatus = relationshipStatus; }

    public String getJobStatus() { return jobStatus; }
    public void setJobStatus(String jobStatus) { this.jobStatus = jobStatus; }

    public String getPhotoPath() { return photoPath; }
    public void setPhotoPath(String photoPath) { this.photoPath = photoPath; }

    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public long getAvailableTime() { return availableTime; }
    public void setAvailableTime(long availableTime) { this.availableTime = availableTime; }

    /** Compatibility getter. True only when a non-empty completed result exists. */
    public boolean isAvailable() { return isReadyToView(); }

    /** Compatibility setter. A timer must never call this to complete a reading. */
    public void setAvailable(boolean available) {
        if (available && result != null && !result.trim().isEmpty()
                && !looksLikeLegacyError(result)) {
            setStatus(STATUS_COMPLETED);
            if (completedAt == 0L) completedAt = System.currentTimeMillis();
        } else if (!available && !STATUS_FAILED.equals(status)) {
            setStatus(STATUS_PENDING);
        }
    }

    private boolean looksLikeLegacyError(String value) {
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

    public String getStatus() { return status; }
    public void setStatus(String status) {
        this.status = normalizeStatus(status);
        this.isAvailable = STATUS_COMPLETED.equals(this.status);
    }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public int getAttemptCount() { return attemptCount; }
    public void setAttemptCount(int attemptCount) { this.attemptCount = Math.max(0, attemptCount); }

    public long getCompletedAt() { return completedAt; }
    public void setCompletedAt(long completedAt) { this.completedAt = completedAt; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public String getTarotCardsJson() { return tarotCardsJson; }
    public void setTarotCardsJson(String tarotCardsJson) { this.tarotCardsJson = tarotCardsJson; }

    public String[] getTopicsArray() {
        if (topics == null || topics.trim().isEmpty()) return new String[0];
        String[] raw = topics.split(",");
        for (int i = 0; i < raw.length; i++) raw[i] = raw[i].trim();
        return raw;
    }

    /** A reading is viewable only after a successful result has been persisted. */
    public boolean isReadyToView() {
        return STATUS_COMPLETED.equals(status)
                && result != null
                && !result.trim().isEmpty();
    }

    public long getRemainingTime() {
        if (isReadyToView() || STATUS_FAILED.equals(status)) return 0L;
        return Math.max(0L, availableTime - System.currentTimeMillis());
    }

    public String getReadableType() {
        if (type == null) return "Fal";
        switch (type) {
            case "coffee": return "Kahve Falı";
            case "tarot": return "Tarot Falı";
            case "palm": return "El Falı";
            case "face": return "Yüz Falı";
            default: return type;
        }
    }
}

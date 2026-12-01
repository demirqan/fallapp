    package com.falapp.falciabla.utils;



    import android.app.Activity;
    import android.content.Context;
    import android.content.SharedPreferences;
    import android.util.Log;
    import com.android.billingclient.api.PendingPurchasesParams;

    import androidx.annotation.NonNull;
    import androidx.annotation.Nullable;

    import com.android.billingclient.api.AcknowledgePurchaseParams;
    import com.android.billingclient.api.AcknowledgePurchaseResponseListener;
    import com.android.billingclient.api.BillingClient;
    import com.android.billingclient.api.BillingClientStateListener;
    import com.android.billingclient.api.BillingFlowParams;
    import com.android.billingclient.api.BillingResult;
    import com.android.billingclient.api.ConsumeParams;
    import com.android.billingclient.api.ConsumeResponseListener;
    import com.android.billingclient.api.Purchase;
    import com.android.billingclient.api.PurchasesResponseListener;
    import com.android.billingclient.api.PurchasesUpdatedListener;
    import com.android.billingclient.api.QueryProductDetailsParams;
    import com.android.billingclient.api.QueryPurchasesParams;
    import com.android.billingclient.api.ProductDetails;
    import com.android.billingclient.api.ProductDetailsResponseListener;
    import com.falapp.falciabla.models.User;

    import java.util.ArrayList;
    import java.util.Arrays;
    import java.util.HashMap;
    import java.util.List;
    import java.util.Map;

    public class BillingManager implements PurchasesUpdatedListener {

        private static final String TAG = "BillingManager";


        public static final String PRODUCT_COINS_50 = "coins_50_new";
        public static final String PRODUCT_COINS_120 = "coins_120_new";
        public static final String PRODUCT_COINS_300 = "coins_300_new";
        public static final String SUBSCRIPTION_PREMIUM_MONTHLY = "premium_monthly";
        public static final String SUBSCRIPTION_PREMIUM_YEARLY = "premium_yearly";
        public static final String PRODUCT_PREMIUM_LIFETIME = "premium_lifetime";


        private BillingClient billingClient;
        private Context context;
        private Activity activity;
        private DatabaseHelper dbHelper;
        private User currentUser;

        private static final String PREFS_NAME = "app_prefs";
        private static final String PREMIUM_BONUS_GIVEN = "premium_bonus_given";

        private int purchaseQueryGeneration = 0;


        private BillingCallback billingCallback;
        private Map<String, ProductDetails> productDetailsMap;

        public interface BillingCallback {
            void onBillingSetupFinished(boolean isSuccess);
            void onPurchaseSuccess(String productId, int coins, boolean isPremium);
            void onPurchaseFailed(int errorCode, String errorMessage);

            default void onPremiumStatusUpdated(boolean isPremium) {}
        }

        public BillingManager(Context context, Activity activity, DatabaseHelper dbHelper, User currentUser, BillingCallback callback) {
            this.context = context;
            this.activity = activity;
            this.dbHelper = dbHelper;
            this.currentUser = currentUser;
            this.billingCallback = callback;
            this.productDetailsMap = new HashMap<>();
            setupBillingClient();
        }


        private void setupBillingClient() {
            billingClient = BillingClient.newBuilder(context)
                    .setListener(this)
                    .enablePendingPurchases(
                            PendingPurchasesParams.newBuilder()
                                    .enableOneTimeProducts()
                                    .build()
                    )
                    .build();

            billingClient.startConnection(new BillingClientStateListener() {
                @Override
                public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
                    if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                        Log.d(TAG, "BillingClient bağlantısı başarılı.");

                        queryProductDetails();
                        queryPurchases();

                        if (billingCallback != null) {
                            billingCallback.onBillingSetupFinished(true);
                        }
                    } else {
                        Log.e(TAG, "BillingClient bağlantısı başarısız: "
                                + billingResult.getDebugMessage());

                        if (billingCallback != null) {
                            billingCallback.onBillingSetupFinished(false);
                        }
                    }
                }

                @Override
                public void onBillingServiceDisconnected() {
                    Log.d(TAG, "BillingClient bağlantısı kesildi.");
                    billingClient.startConnection(this);
                }
            });
        }

        /**
         * Ürün detaylarını sorgula
         */
        private void queryProductDetails() {
            // 🟢 INAPP (tek seferlik ürünler)
            List<QueryProductDetailsParams.Product> inappList = Arrays.asList(
                    QueryProductDetailsParams.Product.newBuilder()
                            .setProductId(PRODUCT_COINS_50)
                            .setProductType(BillingClient.ProductType.INAPP)
                            .build(),
                    QueryProductDetailsParams.Product.newBuilder()
                            .setProductId(PRODUCT_COINS_120)
                            .setProductType(BillingClient.ProductType.INAPP)
                            .build(),
                    QueryProductDetailsParams.Product.newBuilder()
                            .setProductId(PRODUCT_COINS_300)
                            .setProductType(BillingClient.ProductType.INAPP)
                            .build(),
                    QueryProductDetailsParams.Product.newBuilder()
                            .setProductId(PRODUCT_PREMIUM_LIFETIME)
                            .setProductType(BillingClient.ProductType.INAPP)
                            .build()
            );

            QueryProductDetailsParams inappParams = QueryProductDetailsParams.newBuilder()
                    .setProductList(inappList)
                    .build();

            billingClient.queryProductDetailsAsync(inappParams, (billingResult, productDetailsResult) -> {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {

                    for (ProductDetails details : productDetailsResult.getProductDetailsList()) {
                        Log.d(TAG, "INAPP Ürün: " + details.getProductId());
                        productDetailsMap.put(details.getProductId(), details);
                    }

                } else {
                    Log.e(TAG, "INAPP ürünleri alınamadı: " + billingResult.getDebugMessage());
                }
            });

            // 🟣 SUBS (abonelik ürünleri)
            List<QueryProductDetailsParams.Product> subsList = Arrays.asList(
                    QueryProductDetailsParams.Product.newBuilder()
                            .setProductId(SUBSCRIPTION_PREMIUM_MONTHLY)
                            .setProductType(BillingClient.ProductType.SUBS)
                            .build(),
                    QueryProductDetailsParams.Product.newBuilder()
                            .setProductId(SUBSCRIPTION_PREMIUM_YEARLY)
                            .setProductType(BillingClient.ProductType.SUBS)
                            .build()
            );

            QueryProductDetailsParams subsParams = QueryProductDetailsParams.newBuilder()
                    .setProductList(subsList)
                    .build();

            billingClient.queryProductDetailsAsync(subsParams, (billingResult, productDetailsResult) -> {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {

                    for (ProductDetails details : productDetailsResult.getProductDetailsList()) {
                        Log.d(TAG, "SUBS Ürün: " + details.getProductId());
                        productDetailsMap.put(details.getProductId(), details);
                    }

                } else {
                    Log.e(TAG, "SUBS ürünleri alınamadı: " + billingResult.getDebugMessage());
                }
            });
        }

        /**
         * Tamamlanmamış satın alımları sorgula
         */


        public void queryPurchases() {

            if (billingClient == null || !billingClient.isReady()) {
                Log.w(TAG, "BillingClient henüz hazır değil.");
                return;
            }

            final int queryId = ++purchaseQueryGeneration;

            final boolean[] subsDone = {false};
            final boolean[] inappDone = {false};

            final boolean[] subsPremium = {false};
            final boolean[] lifetimePremium = {false};

            Runnable finishQuery = () -> {

                if (queryId != purchaseQueryGeneration) return;

                if (subsDone[0] && inappDone[0]) {

                    boolean finalPremium =
                            subsPremium[0] || lifetimePremium[0];

                    savePremiumStatus(finalPremium);

                    Log.d(TAG, "Nihai Premium durumu: " + finalPremium);
                }
            };

            // ABONELİKLER
            billingClient.queryPurchasesAsync(
                    QueryPurchasesParams.newBuilder()
                            .setProductType(BillingClient.ProductType.SUBS)
                            .build(),
                    (result, purchases) -> {

                        if (queryId != purchaseQueryGeneration) return;

                        if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                            Log.e(TAG, "SUBS sorgu hatası: " + result.getDebugMessage());
                            return;
                        }

                        if (purchases != null) {
                            for (Purchase purchase : purchases) {

                                if (purchase.getPurchaseState()
                                        != Purchase.PurchaseState.PURCHASED) {
                                    continue;
                                }

                                boolean validSubscription = false;

                                for (String id : purchase.getProducts()) {

                                    if (id.equals(SUBSCRIPTION_PREMIUM_MONTHLY)
                                            || id.equals(SUBSCRIPTION_PREMIUM_YEARLY)) {

                                        validSubscription = true;
                                        subsPremium[0] = true;
                                    }
                                }

                                if (validSubscription) {
                                    handlePurchase(purchase, false);
                                }
                            }
                        }

                        subsDone[0] = true;
                        finishQuery.run();
                    }
            );

            // TEK SEFERLİK ÜRÜNLER
            billingClient.queryPurchasesAsync(
                    QueryPurchasesParams.newBuilder()
                            .setProductType(BillingClient.ProductType.INAPP)
                            .build(),
                    (result, purchases) -> {

                        if (queryId != purchaseQueryGeneration) return;

                        if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                            Log.e(TAG, "INAPP sorgu hatası: " + result.getDebugMessage());
                            return;
                        }

                        if (purchases != null) {

                            for (Purchase purchase : purchases) {

                                if (purchase.getPurchaseState()
                                        != Purchase.PurchaseState.PURCHASED) {
                                    continue;
                                }

                                boolean hasLifetime = false;
                                boolean hasCoins = false;

                                for (String id : purchase.getProducts()) {

                                    if (id.equals(PRODUCT_PREMIUM_LIFETIME)) {
                                        hasLifetime = true;
                                        lifetimePremium[0] = true;
                                    }

                                    if (isCoinProduct(id)) {
                                        hasCoins = true;
                                    }
                                }

                                // Ömür boyu Premium tüketilmez!
                                if (hasLifetime) {
                                    handlePurchase(purchase, false);
                                } else if (hasCoins) {
                                    consumePurchase(purchase);
                                }
                            }
                        }

                        inappDone[0] = true;
                        finishQuery.run();
                    }
            );
        }

        private boolean isCoinProduct(String productId) {
            return productId.equals(PRODUCT_COINS_50)
                    || productId.equals(PRODUCT_COINS_120)
                    || productId.equals(PRODUCT_COINS_300);
        }

        private void savePremiumStatus(boolean isPremium) {

            User latestUser = dbHelper.getUser();

            if (latestUser == null) {
                Log.e(TAG, "Premium güncellenemedi: Kullanıcı bulunamadı.");
                return;
            }

            latestUser.setPremium(isPremium);

            dbHelper.updateUserPremium(latestUser.getId(), isPremium);

            currentUser = latestUser;

            SharedPreferences prefs = context.getSharedPreferences(
                    PREFS_NAME, Context.MODE_PRIVATE);

            prefs.edit()
                    .putBoolean("is_premium", isPremium)
                    .apply();

            if (billingCallback != null) {
                billingCallback.onPremiumStatusUpdated(isPremium);
            }
        }




        /**
         * Satın alımları işle
         */


        /**
         * Satın alımı başlat
         */
        public void startPurchaseFlow(String productId) {


            ProductDetails details = productDetailsMap.get(productId);
            if (details == null) {

                return;
            }

            ProductDetails productDetails = productDetailsMap.get(productId);

            if (productDetails == null) {

                for (String key : productDetailsMap.keySet()) {
                    Log.e(TAG, " - " + key);
                }
                return;
            }

            BillingFlowParams.Builder paramsBuilder = BillingFlowParams.newBuilder();

            try {
                if (productDetails.getProductType().equals(BillingClient.ProductType.INAPP)) {
                    Log.d(TAG, "🎯 Tek seferlik ürün satın alma hazırlanıyor: " + productId);

                    paramsBuilder.setProductDetailsParamsList(
                            Arrays.asList(
                                    BillingFlowParams.ProductDetailsParams.newBuilder()
                                            .setProductDetails(productDetails)
                                            .build()
                            )
                    );

                } else if (productDetails.getProductType().equals(BillingClient.ProductType.SUBS)) {
                    Log.d(TAG, "🎯 Abonelik ürünü satın alma hazırlanıyor: " + productId);

                    String offerToken = productDetails.getSubscriptionOfferDetails().get(0).getOfferToken();

                    paramsBuilder.setProductDetailsParamsList(
                            Arrays.asList(
                                    BillingFlowParams.ProductDetailsParams.newBuilder()
                                            .setProductDetails(productDetails)
                                            .setOfferToken(offerToken)
                                            .build()
                            )
                    );
                }

                BillingFlowParams billingFlowParams = paramsBuilder.build();

                BillingResult billingResult = billingClient.launchBillingFlow(activity, billingFlowParams);

                if (billingResult.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                    Log.e(TAG, "❌ Satın alma akışı başlatılamadı: " + billingResult.getDebugMessage());
                    if (billingCallback != null) {
                        billingCallback.onPurchaseFailed(billingResult.getResponseCode(), billingResult.getDebugMessage());
                    }
                } else {
                    Log.d(TAG, "✅ Satın alma akışı başlatıldı.");
                }

            } catch (Exception e) {
                Log.e(TAG, "🛑 Hata oluştu: " + e.getMessage(), e);
            }
        }

        /**
         * Satın alımları takip et
         */
        @Override
        public void onPurchasesUpdated(@NonNull BillingResult billingResult, @Nullable List<Purchase> purchases) {
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK && purchases != null) {
                // Satın alım başarılı
                for (Purchase purchase : purchases) {
                    handlePurchase(purchase);
                }
            } else if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.USER_CANCELED) {
                // Kullanıcı iptal etti
                Log.d(TAG, "Kullanıcı satın almayı iptal etti.");
                if (billingCallback != null) {
                    billingCallback.onPurchaseFailed(billingResult.getResponseCode(), "Satın alma iptal edildi");
                }
            } else {
                // Hata
                Log.e(TAG, "Satın alma hatası: " + billingResult.getDebugMessage());
                if (billingCallback != null) {
                    billingCallback.onPurchaseFailed(billingResult.getResponseCode(), billingResult.getDebugMessage());
                }
            }
        }

        /**
         * Satın alımı işle
         */

        private void handlePurchase(Purchase purchase) {
            handlePurchase(purchase, true);
        }

        private void handlePurchase(Purchase purchase, boolean notifyUser) {

            if (purchase == null ||
                    purchase.getPurchaseState() != Purchase.PurchaseState.PURCHASED) {
                return;
            }

            List<String> products = purchase.getProducts();

            if (products == null || products.isEmpty()) return;

            for (String productId : products) {

                if (isCoinProduct(productId)) {

                    completePurchase(productId, purchase, notifyUser);
                    consumePurchase(purchase);

                } else if (productId.equals(PRODUCT_PREMIUM_LIFETIME)
                        || productId.equals(SUBSCRIPTION_PREMIUM_MONTHLY)
                        || productId.equals(SUBSCRIPTION_PREMIUM_YEARLY)) {

                    if (!purchase.isAcknowledged()) {

                        AcknowledgePurchaseParams params =
                                AcknowledgePurchaseParams.newBuilder()
                                        .setPurchaseToken(purchase.getPurchaseToken())
                                        .build();

                        billingClient.acknowledgePurchase(params, result -> {

                            if (result.getResponseCode()
                                    == BillingClient.BillingResponseCode.OK) {

                                completePurchase(productId, purchase, notifyUser);

                            } else {
                                Log.e(TAG, "Satın alma onaylanamadı: "
                                        + result.getDebugMessage());
                            }
                        });

                    } else {
                        completePurchase(productId, purchase, notifyUser);
                    }
                }
            }
        }


        private void processCompletePurchase(Purchase purchase) {
            List<String> products = purchase.getProducts();
            if (products == null || products.isEmpty()) {
                Log.e(TAG, "Satın alım ürün listesi boş!");


                return;
            }

            for (String productId : products) {
                Log.d(TAG, "✅ Satın alma ürünü işleniyor: " + productId);
                completePurchase(productId, purchase);
            }
        }

        /**
         * Satın alımı tamamla ve kullanıcıya ürünleri ver
         */

        private void completePurchase(String productId, Purchase purchase) {
            completePurchase(productId, purchase, true);
        }

        private void completePurchase(
                String productId,
                Purchase purchase,
                boolean notifyUser) {

            int coins = 0;
            boolean isPremium = false;

            switch (productId) {

                case PRODUCT_COINS_50:
                    coins = 50;
                    break;

                case PRODUCT_COINS_120:
                    coins = 120;
                    break;

                case PRODUCT_COINS_300:
                    coins = 300;
                    break;

                case PRODUCT_PREMIUM_LIFETIME:
                case SUBSCRIPTION_PREMIUM_MONTHLY:
                case SUBSCRIPTION_PREMIUM_YEARLY:
                    isPremium = true;
                    break;
            }

            User latestUser = dbHelper.getUser();

            if (latestUser != null) {
                currentUser = latestUser;
            }

            if (currentUser != null) {

                if (coins > 0) {
                    currentUser.addCoins(coins);

                    dbHelper.updateUserCoins(
                            currentUser.getId(),
                            currentUser.getCoins()
                    );
                }

                if (isPremium) {
                    savePremiumStatus(true);
                }
            }

            if (notifyUser && billingCallback != null) {
                billingCallback.onPurchaseSuccess(
                        productId, coins, isPremium
                );
            }
        }





        /**
         * Satın alımı tüket (bir sonraki satın alma için)
         */
        private void consumePurchase(Purchase purchase) {
            String token = purchase.getPurchaseToken();
            if (token == null || token.isEmpty()) {
                Log.e(TAG, "⚠️ Purchase token geçersiz!");
                return;
            }

            ConsumeParams consumeParams = ConsumeParams.newBuilder()
                    .setPurchaseToken(token)
                    .build();

            billingClient.consumeAsync(consumeParams, (billingResult, purchaseToken) -> {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    Log.d(TAG, "🟢 Satın alım tüketildi: " + purchaseToken);
                } else {
                    Log.e(TAG, "🔴 Satın alım tüketilemedi: " + billingResult.getDebugMessage());
                }
            });
        }

        /**
         * Ürün fiyatını al
         */
        public String getProductPrice(String productId) {
            ProductDetails productDetails = productDetailsMap.get(productId);
            if (productDetails != null) {
                if (productDetails.getProductType().equals(BillingClient.ProductType.INAPP)) {
                    return productDetails.getOneTimePurchaseOfferDetails().getFormattedPrice();
                } else if (productDetails.getProductType().equals(BillingClient.ProductType.SUBS)) {
                    // İlk abonelik fiyatlandırma fazını kullan
                    return productDetails.getSubscriptionOfferDetails().get(0).getPricingPhases()
                            .getPricingPhaseList().get(0).getFormattedPrice();
                }
            }
            return "Fiyat yüklenemedi";
        }

        /**
         * Bağlantıyı sonlandır
         */
        public void endConnection() {
            if (billingClient != null) {
                billingClient.endConnection();
            }
        }



    }
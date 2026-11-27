
package com.falapp.falciabla.api;

import android.os.Looper;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.concurrent.TimeUnit;

public final class FirebaseTokenProvider {

    private FirebaseTokenProvider() {
    }

    public static String getIdToken() throws Exception {

        // Ana iş parçacığında çalıştırma.
        if (Looper.myLooper() == Looper.getMainLooper()) {
            throw new IllegalStateException(
                    "Firebase token işlemi arka planda çalışmalıdır."
            );
        }

        FirebaseAuth auth = FirebaseAuth.getInstance();

        FirebaseUser user = auth.getCurrentUser();

        // İlk kullanımda anonim giriş yap.
        if (user == null) {
            user = Tasks.await(
                    auth.signInAnonymously(),
                    30,
                    TimeUnit.SECONDS
            ).getUser();
        }

        if (user == null) {
            throw new IllegalStateException(
                    "Firebase kullanıcı oluşturulamadı."
            );
        }

        // Firebase ID Token al.
        String token = Tasks.await(
                user.getIdToken(false),
                30,
                TimeUnit.SECONDS
        ).getToken();

        if (token == null || token.isEmpty()) {
            throw new IllegalStateException(
                    "Firebase ID Token alınamadı."
            );
        }

        return token;
    }
}

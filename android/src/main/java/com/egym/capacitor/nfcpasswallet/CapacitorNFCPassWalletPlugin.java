package com.egym.capacitor.nfcpasswallet;

import android.app.Activity;
import android.content.Intent;

import androidx.activity.result.ActivityResult;
import androidx.annotation.Nullable;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.pay.Pay;
import com.google.android.gms.pay.PayApiAvailabilityStatus;
import com.google.android.gms.pay.PayClient;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

@CapacitorPlugin(name = "CapacitorNFCPassWallet")
public class CapacitorNFCPassWalletPlugin extends Plugin {
    private final AtomicBoolean saveInProgress = new AtomicBoolean();

    @PluginMethod
    public void savePassToWallet(PluginCall call) {
        String jwt = resolveGooglePayJwt(
            call.getString("googlePayJwt"),
            call.getString("saveToGooglePayUrl"),
            call.getString("androidPassJwt")
        );

        if (jwt == null || jwt.isEmpty()) {
            call.reject("INVALID_PAYLOAD: Missing googlePayJwt or saveToGooglePayUrl", "INVALID_PAYLOAD");
            return;
        }

        // Capacitor keeps only one activity callback ID per plugin.
        if (!saveInProgress.compareAndSet(false, true)) {
            call.reject("NATIVE_ERROR: A Google Wallet save is already in progress", "NATIVE_ERROR");
            return;
        }
        launchWallet(call, jwt);
    }

    void launchWallet(PluginCall call, String jwt) {
        Activity activity = getActivity();
        if (activity == null) {
            saveInProgress.set(false);
            call.reject("NATIVE_ERROR: Missing activity context", "NATIVE_ERROR");
            return;
        }

        activity.runOnUiThread(() -> {
            try {
                Intent intent = new Intent(activity, WalletSaveActivity.class).putExtra(WalletSaveActivity.EXTRA_JWT, jwt);
                startActivityForResult(call, intent, "walletResult");
            } catch (RuntimeException exception) {
                saveInProgress.set(false);
                call.reject("NATIVE_ERROR: Failed to launch Google Wallet", "NATIVE_ERROR", exception);
            }
        });
    }

    @ActivityCallback
    void walletResult(@Nullable PluginCall call, ActivityResult result) {
        saveInProgress.set(false);
        if (call == null) {
            return;
        }

        int code = result.getResultCode();
        if (code == Activity.RESULT_OK) {
            call.resolve();
        } else if (code == Activity.RESULT_CANCELED) {
            call.reject("USER_CANCELED: Google Wallet save canceled", "USER_CANCELED");
        } else {
            Intent data = result.getData();
            String message = data == null ? null : normalizeValue(data.getStringExtra(PayClient.EXTRA_API_ERROR_MESSAGE));
            call.reject("NATIVE_ERROR: " + (message == null ? "Failed to save pass to Google Wallet" : message), "NATIVE_ERROR");
        }
    }

    @PluginMethod
    public void readPassFromWallet(PluginCall call) {
        call.reject("NOT_SUPPORTED: Android does not support pass presence reads.");
    }

    @PluginMethod
    public void isWalletAvailable(PluginCall call) {
        PayClient payClient = Pay.getClient(getContext());
        payClient.getPayApiAvailabilityStatus(PayClient.RequestType.SAVE_PASSES)
            .addOnSuccessListener(status -> {
                JSObject result = new JSObject();
                result.put("result", status == PayApiAvailabilityStatus.AVAILABLE);
                call.resolve(result);
            })
            .addOnFailureListener(exception -> {
                JSObject result = new JSObject();
                result.put("result", false);
                call.resolve(result);
            });
    }

    @Nullable
    static String resolveGooglePayJwt(
        @Nullable String googlePayJwt,
        @Nullable String saveToGooglePayUrl,
        @Nullable String legacyAndroidPassJwt
    ) {
        String directJwt = normalizeValue(googlePayJwt);
        if (directJwt != null) {
            return directJwt;
        }

        String urlJwt = extractJwtFromValue(saveToGooglePayUrl);
        if (urlJwt != null) {
            return urlJwt;
        }

        return extractJwtFromValue(legacyAndroidPassJwt);
    }

    @Nullable
    private static String extractJwtFromValue(@Nullable String value) {
        String normalized = normalizeValue(value);
        if (normalized == null) {
            return null;
        }

        if (!normalized.contains("://")) {
            return normalized;
        }

        int queryStart = normalized.indexOf('?');
        if (queryStart < 0 || queryStart == normalized.length() - 1) {
            return null;
        }

        String query = normalized.substring(queryStart + 1);
        for (String part : query.split("&")) {
            int separatorIndex = part.indexOf('=');
            String key = separatorIndex >= 0 ? part.substring(0, separatorIndex) : part;

            if (!"jwt".equals(key)) {
                continue;
            }

            String rawValue = separatorIndex >= 0 ? part.substring(separatorIndex + 1) : "";
            try {
                // Keep the String overload: URLDecoder.decode(String, Charset) needs API 33.
                String decodedValue = URLDecoder.decode(rawValue, StandardCharsets.UTF_8.name());
                return normalizeValue(decodedValue);
            } catch (UnsupportedEncodingException exception) {
                throw new IllegalStateException(exception);
            }
        }

        return null;
    }

    @Nullable
    private static String normalizeValue(@Nullable String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

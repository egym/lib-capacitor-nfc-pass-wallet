package com.egym.capacitor.nfcpasswallet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.app.Activity;
import android.content.Intent;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSObject;
import com.getcapacitor.PluginCall;
import com.google.android.gms.pay.PayClient;

import org.junit.Test;

public class CapacitorNFCPassWalletPluginTest {

    private PluginCall launched;
    private final CapacitorNFCPassWalletPlugin plugin = new CapacitorNFCPassWalletPlugin() {
        @Override
        void launchWallet(PluginCall call, String jwt) {
            assertEquals("test-jwt", jwt);
            launched = call;
        }
    };
    private final SaveCall call = new SaveCall();

    private static class SaveCall extends PluginCall {
        int completions;
        String code;
        String message;

        SaveCall() {
            super(null, "CapacitorNFCPassWallet", "1", "savePassToWallet", null);
        }

        @Override
        public String getString(String name) {
            return "googlePayJwt".equals(name) ? "test-jwt" : null;
        }

        @Override
        public void resolve() {
            completions++;
        }

        @Override
        public void reject(String message, String code, Exception exception, JSObject data) {
            completions++;
            this.code = code;
            this.message = message;
        }
    }

    @Test
    public void resolvesOnlyAfterWalletConfirmsSave() {
        plugin.savePassToWallet(call);
        assertSame(call, launched);
        assertEquals(0, call.completions);

        plugin.walletResult(launched, new ActivityResult(Activity.RESULT_OK, null));
        assertEquals(1, call.completions);
        assertNull(call.message);
    }

    @Test
    public void cancelRejectsAndAllowsRetry() {
        plugin.savePassToWallet(call);
        plugin.walletResult(call, new ActivityResult(Activity.RESULT_CANCELED, null));
        assertEquals(1, call.completions);
        assertEquals("USER_CANCELED", call.code);

        SaveCall retry = new SaveCall();
        plugin.savePassToWallet(retry);
        assertSame(retry, launched);
        assertEquals(0, retry.completions);
    }

    @Test
    public void concurrentSaveDoesNotReplaceFirstCall() {
        plugin.savePassToWallet(call);
        SaveCall second = new SaveCall();
        plugin.savePassToWallet(second);
        assertEquals("NATIVE_ERROR", second.code);
        assertSame(call, launched);
        assertEquals(0, call.completions);
    }

    @Test
    public void saveErrorIncludesWalletMessage() {
        Intent data = new Intent() {
            @Override
            public String getStringExtra(String key) {
                return PayClient.EXTRA_API_ERROR_MESSAGE.equals(key) ? "Invalid pass" : null;
            }
        };
        plugin.savePassToWallet(call);
        plugin.walletResult(call, new ActivityResult(PayClient.SavePassesResult.SAVE_ERROR, data));
        assertEquals("NATIVE_ERROR", call.code);
        assertEquals("NATIVE_ERROR: Invalid pass", call.message);
    }

    @Test
    public void errorWithoutDetailsAndUnexpectedResultNeverCountAsSuccess() {
        for (int code : new int[] { PayClient.SavePassesResult.SAVE_ERROR, 42 }) {
            SaveCall failed = new SaveCall();
            plugin.savePassToWallet(failed);
            plugin.walletResult(failed, new ActivityResult(code, null));
            assertEquals(1, failed.completions);
            assertEquals("NATIVE_ERROR", failed.code);
        }
    }

    @Test
    public void missingPayloadRejectsWithErrorCode() {
        SaveCall call = new SaveCall() {
            @Override
            public String getString(String name) {
                return null;
            }
        };
        new CapacitorNFCPassWalletPlugin().savePassToWallet(call);
        assertEquals("INVALID_PAYLOAD", call.code);
    }

    @Test
    public void resolveGooglePayJwtPrefersDirectJwt() {
        String jwt = CapacitorNFCPassWalletPlugin.resolveGooglePayJwt(
            "direct-jwt",
            "https://pay.google.com/gp/v/save/test?jwt=url-jwt",
            "legacy-jwt"
        );

        assertEquals("direct-jwt", jwt);
    }

    @Test
    public void resolveGooglePayJwtExtractsFromUrl() {
        String jwt = CapacitorNFCPassWalletPlugin.resolveGooglePayJwt(
            null,
            "https://pay.google.com/gp/v/save/test?jwt=url-jwt",
            null
        );

        assertEquals("url-jwt", jwt);
    }

    @Test
    public void resolveGooglePayJwtFallsBackToLegacyValue() {
        String jwt = CapacitorNFCPassWalletPlugin.resolveGooglePayJwt(
            null,
            null,
            "legacy-jwt"
        );

        assertEquals("legacy-jwt", jwt);
    }

    @Test
    public void resolveGooglePayJwtReturnsNullForMissingPayload() {
        String jwt = CapacitorNFCPassWalletPlugin.resolveGooglePayJwt(
            "   ",
            null,
            null
        );

        assertNull(jwt);
    }
}
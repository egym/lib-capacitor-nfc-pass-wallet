package com.egym.capacitor.nfcpasswallet;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.google.android.gms.pay.Pay;
import com.google.android.gms.pay.PayClient;

// Wallet requires an Activity and request code, but a Portal owns a fragment result launcher.
public class WalletSaveActivity extends Activity {
    static final String EXTRA_JWT = "googlePayJwt";
    private static final int SAVE_PASSES_REQUEST_CODE = 1001;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            return;
        }

        try {
            Pay.getClient(this).savePassesJwt(getIntent().getStringExtra(EXTRA_JWT), this, SAVE_PASSES_REQUEST_CODE);
        } catch (RuntimeException exception) {
            setResult(PayClient.SavePassesResult.SAVE_ERROR, new Intent()
                .putExtra(PayClient.EXTRA_API_ERROR_MESSAGE, "Failed to launch Google Wallet"));
            finish();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == SAVE_PASSES_REQUEST_CODE) {
            setResult(resultCode, data);
            finish();
        }
    }
}

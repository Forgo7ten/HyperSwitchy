package com.test.credprobe;

import android.app.Activity;
import android.content.Intent;
import android.credentials.CreateCredentialException;
import android.credentials.CreateCredentialRequest;
import android.credentials.CreateCredentialResponse;
import android.credentials.CredentialManager;
import android.credentials.CredentialOption;
import android.credentials.GetCredentialException;
import android.credentials.GetCredentialRequest;
import android.credentials.GetCredentialResponse;
import android.credentials.PrepareGetCredentialResponse;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.OutcomeReceiver;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.view.autofill.AutofillManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Standalone verification demo for testing Android Autofill (autofill_service)
 * and Android Credential Manager (credential_service_primary / credential_service).
 *
 * Also supports ADB intent automation:
 *   adb shell am start -n com.test.credprobe/.ProbeActivity --es mode <mode>
 * where <mode> is one of:
 *   autofill, credman_autofill, create_password, get_password, get_passkey, get_both, prepare_both
 */
public class ProbeActivity extends Activity {
    private static final String TAG = "CredProbe";
    private static final String TYPE_PASSWORD = "android.credentials.TYPE_PASSWORD_CREDENTIAL";
    private static final String TYPE_PASSKEY = "androidx.credentials.TYPE_PUBLIC_KEY_CREDENTIAL";

    private TextView logView;
    private EditText userField;
    private EditText passField;
    private AutofillManager afm;
    private CredentialManager cm;

    private final AutofillManager.AutofillCallback afCallback = new AutofillManager.AutofillCallback() {
        @Override
        public void onAutofillEvent(View view, int event) {
            String ev = event == EVENT_INPUT_SHOWN ? "INPUT_SHOWN"
                : event == EVENT_INPUT_HIDDEN ? "INPUT_HIDDEN"
                : event == EVENT_INPUT_UNAVAILABLE ? "INPUT_UNAVAILABLE"
                : ("EVENT_" + event);
            appendLog("AutofillCallback(view=" + view.getId() + "): " + ev);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        afm = getSystemService(AutofillManager.class);
        cm = getSystemService(CredentialManager.class);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 100, 40, 40);

        TextView title = new TextView(this);
        title.setText("CredProbe (Autofill & CredMan 验证工具)");
        title.setTextSize(18f);
        root.addView(title);

        userField = new EditText(this);
        userField.setId(View.generateViewId());
        userField.setHint("Username");
        userField.setAutofillHints(View.AUTOFILL_HINT_USERNAME);
        userField.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES);
        root.addView(userField);

        passField = new EditText(this);
        passField.setId(View.generateViewId());
        passField.setHint("Password");
        passField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passField.setAutofillHints(View.AUTOFILL_HINT_PASSWORD);
        passField.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES);
        root.addView(passField);

        addBtn(root, "1. 触发传统自动填充 (Autofill)", () -> triggerAutofill(false));
        addBtn(root, "2. 触发融合自动填充 (CredMan-Autofill)", () -> triggerAutofill(true));
        addBtn(root, "3. CredMan 创建密码凭据", this::triggerCreatePassword);
        addBtn(root, "4. CredMan 获取密码凭据", () -> triggerGetCredential(true, false));
        addBtn(root, "5. CredMan 获取通行密钥", () -> triggerGetCredential(false, true));
        addBtn(root, "6. CredMan 同时获取密码+通行密钥", () -> triggerGetCredential(true, true));
        addBtn(root, "7. CredMan 预查询 (PrepareGet)", this::triggerPrepareGet);
        addBtn(root, "刷新状态 / 清空日志", () -> {
            logView.setText("");
            dumpStatus();
        });

        logView = new TextView(this);
        logView.setTextSize(12f);
        ScrollView sv = new ScrollView(this);
        sv.addView(logView);
        root.addView(sv);

        setContentView(root);
        if (afm != null) afm.registerCallback(afCallback);
        dumpStatus();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        dumpStatus();
        handleIntent(intent);
    }

    @Override
    protected void onDestroy() {
        if (afm != null) afm.unregisterCallback(afCallback);
        super.onDestroy();
    }

    private void addBtn(LinearLayout root, String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(v -> action.run());
        root.addView(b);
    }

    private void appendLog(String msg) {
        Log.i(TAG, msg);
        runOnUiThread(() -> logView.append(msg + "\n"));
    }

    private void dumpStatus() {
        if (afm != null) {
            appendLog("AFM enabled=" + afm.isEnabled()
                + " hasEnabled=" + afm.hasEnabledAutofillServices()
                + " comp=" + afm.getAutofillServiceComponentName());
        }
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String mode = intent.getStringExtra("mode");
        if (mode == null) return;
        appendLog("handleIntent mode=" + mode);
        userField.postDelayed(() -> {
            switch (mode) {
                case "autofill":
                    triggerAutofill(false);
                    break;
                case "credman_autofill":
                    triggerAutofill(true);
                    break;
                case "create_password":
                    triggerCreatePassword();
                    break;
                case "get_password":
                    triggerGetCredential(true, false);
                    break;
                case "get_passkey":
                    triggerGetCredential(false, true);
                    break;
                case "get_both":
                    triggerGetCredential(true, true);
                    break;
                case "prepare_both":
                    triggerPrepareGet();
                    break;
                default:
                    appendLog("Unknown mode: " + mode);
            }
        }, 600);
    }

    private GetCredentialRequest buildGetRequest(boolean includePassword, boolean includePasskey) {
        Bundle reqData = new Bundle();
        GetCredentialRequest.Builder builder = new GetCredentialRequest.Builder(reqData);
        if (includePassword) {
            Bundle cd = new Bundle();
            cd.putBoolean("androidx.credentials.BUNDLE_KEY_IS_AUTO_SELECT_ALLOWED", false);
            Bundle qd = new Bundle();
            qd.putBoolean("androidx.credentials.BUNDLE_KEY_IS_AUTO_SELECT_ALLOWED", false);
            builder.addCredentialOption(new CredentialOption.Builder(TYPE_PASSWORD, cd, qd).build());
        }
        if (includePasskey) {
            String json = "{\"challenge\":\"dGVzdGNoYWxsZW5nZQ\",\"rpId\":\"example.com\",\"userVerification\":\"preferred\"}";
            Bundle cd = new Bundle();
            cd.putString("androidx.credentials.BUNDLE_KEY_SUBTYPE",
                "androidx.credentials.BUNDLE_VALUE_SUBTYPE_GET_PUBLIC_KEY_CREDENTIAL_OPTION");
            cd.putString("androidx.credentials.BUNDLE_KEY_REQUEST_JSON", json);
            Bundle qd = new Bundle(cd);
            builder.addCredentialOption(new CredentialOption.Builder(TYPE_PASSKEY, cd, qd).build());
        }
        return builder.build();
    }

    private void triggerAutofill(boolean withCredMan) {
        if (withCredMan) {
            userField.setIsCredential(true);
            passField.setIsCredential(true);
            GetCredentialRequest req = buildGetRequest(true, true);
            userField.setPendingCredentialRequest(req, new OutcomeReceiver<GetCredentialResponse, GetCredentialException>() {
                @Override
                public void onResult(GetCredentialResponse result) {
                    appendLog("PendingCred RESULT: " + result.getCredential().getType());
                }

                @Override
                public void onError(GetCredentialException error) {
                    appendLog("PendingCred ERROR: " + error.getType() + " | " + error.getMessage());
                }
            });
            appendLog("Configured View.setIsCredential(true) + setPendingCredentialRequest");
        } else {
            userField.setIsCredential(false);
            passField.setIsCredential(false);
            userField.clearPendingCredentialRequest();
            appendLog("Configured pure traditional Autofill (isCredential=false)");
        }
        userField.requestFocus();
        if (afm != null) {
            afm.requestAutofill(userField);
            appendLog("Called afm.requestAutofill(userField)");
        }
    }

    private void triggerCreatePassword() {
        Bundle display = new Bundle();
        display.putCharSequence("androidx.credentials.BUNDLE_KEY_USER_ID", "test_probe@example.invalid");
        display.putCharSequence("androidx.credentials.BUNDLE_KEY_USER_DISPLAY_NAME", "CredProbe Test");

        Bundle cd = new Bundle();
        cd.putString("androidx.credentials.BUNDLE_KEY_ID", "test_probe@example.invalid");
        cd.putString("androidx.credentials.BUNDLE_KEY_PASSWORD", "ProbeOnly#2026");
        cd.putBundle("androidx.credentials.BUNDLE_KEY_REQUEST_DISPLAY_INFO", display);

        Bundle qd = new Bundle();
        CreateCredentialRequest req = new CreateCredentialRequest.Builder(TYPE_PASSWORD, cd, qd)
            .setAlwaysSendAppInfoToProvider(true)
            .build();
        appendLog("Calling cm.createCredential(TYPE_PASSWORD)...");
        cm.createCredential(this, req, new CancellationSignal(), getMainExecutor(),
            new OutcomeReceiver<CreateCredentialResponse, CreateCredentialException>() {
                @Override
                public void onResult(CreateCredentialResponse result) {
                    appendLog("CreatePassword RESULT: " + result.getData());
                }

                @Override
                public void onError(CreateCredentialException error) {
                    appendLog("CreatePassword ERROR: " + error.getType() + " | " + error.getMessage());
                }
            });
    }

    private void triggerGetCredential(boolean pass, boolean passkey) {
        GetCredentialRequest req = buildGetRequest(pass, passkey);
        appendLog("Calling cm.getCredential(pass=" + pass + ", passkey=" + passkey + ")...");
        cm.getCredential(this, req, new CancellationSignal(), getMainExecutor(),
            new OutcomeReceiver<GetCredentialResponse, GetCredentialException>() {
                @Override
                public void onResult(GetCredentialResponse result) {
                    appendLog("GetCredential RESULT: " + result.getCredential().getType());
                }

                @Override
                public void onError(GetCredentialException error) {
                    appendLog("GetCredential ERROR: " + error.getType() + " | " + error.getMessage());
                }
            });
    }

    private void triggerPrepareGet() {
        GetCredentialRequest req = buildGetRequest(true, true);
        appendLog("Calling cm.prepareGetCredential(pass=true, passkey=true)...");
        cm.prepareGetCredential(req, new CancellationSignal(), getMainExecutor(),
            new OutcomeReceiver<PrepareGetCredentialResponse, GetCredentialException>() {
                @Override
                public void onResult(PrepareGetCredentialResponse result) {
                    appendLog("PrepareGet RESULT: hasPass=" + result.hasCredentialResults(TYPE_PASSWORD)
                        + " hasPasskey=" + result.hasCredentialResults(TYPE_PASSKEY)
                        + " hasAuth=" + result.hasAuthenticationResults()
                        + " hasRemote=" + result.hasRemoteResults());
                }

                @Override
                public void onError(GetCredentialException error) {
                    appendLog("PrepareGet ERROR: " + error.getType() + " | " + error.getMessage());
                }
            });
    }
}

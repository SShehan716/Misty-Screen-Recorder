package com.ss.Misty_Screen_Recoder_lite;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

/** Shows the privacy policy packed with the app, so it also works offline. */
public class PrivacyPolicyActivity extends AppCompatActivity {
    private static final String PAGE = "file:///android_asset/privacy_policy.html";
    /** The same text, as linked from Google Play. */
    private static final String ONLINE_URL =
            "https://ssgadgetstore.blogspot.com/p/misty-screen-recorder-privacy-policy.html";

    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_privacy_policy);
        Toolbar toolbar = findViewById(R.id.privacy_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        try {
            web = new WebView(this);
        } catch (Exception e) {
            // WebView can be turned off or in the middle of an update
            LogUtils.w("PrivacyPolicy", "No WebView: " + e.getMessage());
            openInBrowser(Uri.parse(ONLINE_URL));
            finish();
            return;
        }
        WebSettings settings = web.getSettings();
        settings.setAllowFileAccess(false); // assets still load
        settings.setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient() {
            // The app has no internet permission: links open in the browser
            @RequiresApi(Build.VERSION_CODES.N)
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                openInBrowser(request.getUrl());
                return true;
            }
        });
        ((ViewGroup) findViewById(R.id.privacy_root)).addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        web.loadUrl(PAGE);
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }

    private void openInBrowser(Uri uri) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Exception e) {
            Toast.makeText(this, R.string.privacy_failed, Toast.LENGTH_SHORT).show();
        }
    }
}

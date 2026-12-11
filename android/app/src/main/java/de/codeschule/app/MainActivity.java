package de.codeschule.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.webkit.WebViewAssetLoader;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Die Android-App zeigt die Web-App (Ordner web/) in einer WebView an.
 * Die Dateien liegen in der APK und werden über https://appassets.androidplatform.net
 * ausgeliefert, damit Web Worker und WebAssembly (Python) funktionieren.
 */
public class MainActivity extends Activity {

    private static final String HOST = "appassets.androidplatform.net";
    private static final String START_URL = "https://" + HOST + "/assets/www/index.html";

    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        web = new WebView(this);
        FrameLayout root = new FrameLayout(this);
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        applySystemBarInsets(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // Fortschritt speichern (localStorage)
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setTextZoom(100);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .setDomain(HOST)
                .addPathHandler("/assets/", new TypedAssetsHandler())
                .build();

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (HOST.equals(uri.getHost())) return false;
                // Externe Links (z. B. wandbox.org) im Browser öffnen
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (ActivityNotFoundException ignored) {
                }
                return true;
            }
        });
        // Standard-WebChromeClient zeigt confirm()-Dialoge (Lösung anzeigen, Zurücksetzen)
        web.setWebChromeClient(new WebChromeClient());

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(START_URL);
        }
    }

    /** Ab Android 15 zeichnen Apps unter Status- und Navigationsleiste: Abstand selbst setzen. */
    private void applySystemBarInsets(View view) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        view.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsets.CONSUMED;
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        // Erst die Web-App fragen (Menü schließen, zur Übersicht …), sonst App beenden.
        web.evaluateJavascript("(window.codeSchuleBack && window.codeSchuleBack()) || false", value -> {
            if (!"true".equals(value)) MainActivity.super.onBackPressed();
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    /** Liefert Dateien aus den Assets mit dem richtigen MIME-Typ (wichtig für .wasm). */
    private class TypedAssetsHandler implements WebViewAssetLoader.PathHandler {
        private final Map<String, String> types = new HashMap<>();

        TypedAssetsHandler() {
            types.put("html", "text/html");
            types.put("js", "text/javascript");
            types.put("mjs", "text/javascript");
            types.put("css", "text/css");
            types.put("json", "application/json");
            types.put("webmanifest", "application/manifest+json");
            types.put("wasm", "application/wasm");
            types.put("zip", "application/zip");
            types.put("svg", "image/svg+xml");
            types.put("png", "image/png");
        }

        @Override
        public WebResourceResponse handle(@NonNull String path) {
            try {
                InputStream in = getAssets().open(path);
                String ext = path.substring(path.lastIndexOf('.') + 1).toLowerCase();
                String type = types.containsKey(ext) ? types.get(ext) : "application/octet-stream";
                String enc = type.startsWith("text/") || type.endsWith("json") ? "utf-8" : null;
                WebResourceResponse r = new WebResourceResponse(type, enc, in);
                Map<String, String> headers = new HashMap<>();
                headers.put("Access-Control-Allow-Origin", "*");
                headers.put("Cache-Control", "no-cache");
                r.setResponseHeaders(headers);
                return r;
            } catch (IOException e) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, null);
            }
        }
    }
}

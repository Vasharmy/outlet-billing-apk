package com.outletbilling.app;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Outlet Billing: the billing web app, bundled inside the APK and run offline in a WebView.
 * Pages are served from the app's own assets at https://app.local/ so browser storage works.
 * Data stays on the phone (WebView localStorage). PDFs and Excel files are saved to
 * Downloads/OutletBilling through the "Android" bridge.
 */
public class MainActivity extends Activity {

    private static final String HOST = "app.local";
    private static final int PICK_FILE = 7;

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setSupportMultipleWindows(false);
        s.setTextZoom(100);

        web.addJavascriptInterface(new Bridge(), "Android");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String host = u.getHost() == null ? "" : u.getHost();
                String path = u.getPath() == null ? "" : u.getPath();
                String asset = null;
                if (HOST.equals(host)) {
                    asset = path.length() > 1 ? path.substring(1) : "index.html";
                } else if (host.endsWith("cdnjs.cloudflare.com")) {
                    if (path.contains("/jspdf/")) asset = "lib/jspdf.umd.min.js";
                    else if (path.contains("/xlsx/")) asset = "lib/xlsx.full.min.js";
                }
                if (asset == null) return null;
                try {
                    InputStream in = getAssets().open(asset);
                    return new WebResourceResponse(mimeOf(asset), "utf-8", in);
                } catch (IOException e) {
                    return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", null,
                            new ByteArrayInputStream(new byte[0]));
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (HOST.equals(u.getHost())) return false;
                openExternal(u);
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                try {
                    startActivityForResult(Intent.createChooser(i, "Choose file"), PICK_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl("https://" + HOST + "/index.html");
        }
    }

    private void openExternal(Uri u) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (Exception e) {
            Toast.makeText(this, "No app can open this link", Toast.LENGTH_SHORT).show();
        }
    }

    private static String mimeOf(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html")) return "text/html";
        if (n.endsWith(".js")) return "application/javascript";
        if (n.endsWith(".css")) return "text/css";
        if (n.endsWith(".json")) return "application/json";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == PICK_FILE && fileCallback != null) {
            Uri[] out = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    out = new Uri[n];
                    for (int i = 0; i < n; i++) out[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) {
                    out = new Uri[]{data.getData()};
                }
            }
            fileCallback.onReceiveValue(out);
            fileCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    /** Back closes an open sheet, then goes back to Home, then leaves the app. */
    @Override
    public void onBackPressed() {
        String js = "(function(){var s=document.getElementById('sheet');"
                + "if(s&&s.classList.contains('on')){s.click();return 1}"
                + "var b=document.querySelector('.view.on .back');if(b){b.click();return 1}"
                + "var h=document.getElementById('v-home');"
                + "if(h&&!h.classList.contains('on')){var t=document.querySelector('nav.tabs button[data-go=home]');if(t){t.click();return 1}}"
                + "return 0})()";
        web.evaluateJavascript(js, result -> {
            if ("0".equals(result)) finish();
        });
    }

    /** Called from the page to save a generated PDF or Excel file. */
    private class Bridge {
        @JavascriptInterface
        public String saveFile(String name, String base64, String mime) {
            try {
                byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
                String safe = name.replaceAll("[\\\\/:*?\"<>|]", "_");
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.MediaColumns.DISPLAY_NAME, safe);
                    cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                    cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/OutletBilling");
                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri == null) return "error: could not create file";
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os == null) return "error: could not write file";
                    os.write(bytes);
                    os.close();
                    final Uri fileUri = uri;
                    runOnUiThread(() -> {
                        Toast.makeText(MainActivity.this, "Saved in Downloads/OutletBilling", Toast.LENGTH_SHORT).show();
                        try {
                            Intent view = new Intent(Intent.ACTION_VIEW);
                            view.setDataAndType(fileUri, mime);
                            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(view, "Open " + safe));
                        } catch (Exception ignored) {
                        }
                    });
                } else {
                    File dir = new File(getExternalFilesDir(null), "OutletBilling");
                    if (!dir.exists()) dir.mkdirs();
                    File f = new File(dir, safe);
                    FileOutputStream os = new FileOutputStream(f);
                    os.write(bytes);
                    os.close();
                    final String where = f.getAbsolutePath();
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Saved: " + where, Toast.LENGTH_LONG).show());
                }
                return "saved";
            } catch (Exception e) {
                return "error: " + e.getMessage();
            }
        }
    }
}

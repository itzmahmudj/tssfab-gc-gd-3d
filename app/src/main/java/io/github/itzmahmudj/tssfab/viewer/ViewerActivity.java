package io.github.itzmahmudj.tssfab.viewer;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.util.Collections;
import java.util.Locale;
import java.nio.charset.StandardCharsets;

public final class ViewerActivity extends Activity {
    private static final String PAGE = "https://appassets.androidplatform.net/index.html";
    private static final int EXPORT_CSV = 85;
    private static final int MAX_CHARS = 200000;
    private String pendingCsv;
    private WebView view;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) pendingCsv = state.getString("csv");
        getWindow().setStatusBarColor(0xff162438);
        getWindow().setNavigationBarColor(0xff162438);
        view = new WebView(this);
        setContentView(view);
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(false);
        view.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView w, WebResourceRequest r) {
                if (PAGE.equals(r.getUrl().toString()) && "GET".equals(r.getMethod())) {
                    try {
                        return new WebResourceResponse("text/html", "UTF-8", getAssets().open("index.html"));
                    } catch (IOException ignored) { }
                }
                return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                        Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (PAGE.equals(u.toString())) return false;
                String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
                if (r.isForMainFrame() && r.hasGesture() && "https".equals(u.getScheme()) &&
                    (host.equals("tssfab.us") || host.equals("jdmfsm.info") ||
                     host.equals("www.jdmfsm.info") || host.equals("www.nationalprecision.com"))) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE)); }
                    catch (ActivityNotFoundException e) { notice("Браузер не найден"); }
                }
                return true;
            }
            @Override public void onPageFinished(WebView w, String url) {
                if (PAGE.equals(url)) {
                    w.evaluateJavascript("(function(){if(window.__nativeViewer)return;window.__nativeViewer=true;"
                      + "if(!('DecompressionStream' in window)){alert('Для 3D-модели обновите Android System WebView или Chrome.');}"
                      + "document.addEventListener('click',function(e){var a=e.target.closest&&e.target.closest('a');if(!a)return;"
                      + "if(a.hasAttribute('download')&&a.href.startsWith('blob:')){e.preventDefault();var u=a.href;"
                      + "fetch(u).then(function(r){return r.arrayBuffer()}).then(function(b){var t=new TextDecoder('utf-8',{ignoreBOM:true}).decode(b);prompt('tssfab:csv',t);})"
                      + ".catch(function(){alert('Не удалось сохранить CSV')});}"
                      + "else if(a.target==='_blank'&&a.protocol==='https:'){a.target='_self';}},true);})()", null);
                }
            }
        });
        view.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onJsPrompt(WebView w, String origin, String message, String data, JsPromptResult result) {
                if (!PAGE.equals(origin) || !"tssfab:csv".equals(message) || data == null || data.length() > MAX_CHARS) {
                    result.cancel();
                    return true;
                }
                result.confirm("");
                if (pendingCsv != null) return true;
                pendingCsv = data;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/csv").putExtra(Intent.EXTRA_TITLE, "TSSFAB_GC_GD_dimensions.csv");
                try { startActivityForResult(i, EXPORT_CSV); }
                catch (ActivityNotFoundException e) { pendingCsv = null; notice("Приложение «Файлы» не найдено"); }
                return true;
            }
        });
        view.loadUrl(PAGE);
    }
    private void notice(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent intent) {
        super.onActivityResult(requestCode, resultCode, intent);
        if (requestCode != EXPORT_CSV) return;
        String data = pendingCsv; pendingCsv = null;
        if (resultCode != RESULT_OK || intent == null || intent.getData() == null || data == null) return;
        try (OutputStream out = getContentResolver().openOutputStream(intent.getData(), "wt")) {
            if (out == null) throw new IOException("No stream");
            out.write(data.getBytes(StandardCharsets.UTF_8));
            notice("CSV сохранён");
        } catch (IOException | SecurityException e) { notice("Не удалось сохранить CSV"); }
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (pendingCsv != null) out.putString("csv", pendingCsv);
    }
    @Override public void onBackPressed() {
        view.evaluateJavascript("(function(){var d=document.querySelector('dialog[open]');if(d){d.close();return true;}"
          + "var p=document.getElementById('gallery');if(p&&!p.hidden){document.getElementById('closePhoto').click();return true;}"
          + "if(document.body.classList.contains('solo')){document.getElementById('expand').click();return true;}return false;})()",
          v -> { if (!"true".equals(v)) finish(); });
    }
    @Override protected void onDestroy() { view.destroy(); super.onDestroy(); }
}

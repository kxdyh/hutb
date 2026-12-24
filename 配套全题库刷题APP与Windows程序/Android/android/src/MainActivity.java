package org.hutbstudy.papers.local;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.provider.DocumentsContract;
import android.webkit.JavascriptInterface;
import org.json.JSONArray;
import org.json.JSONObject;
import java.security.MessageDigest;
import android.content.res.AssetManager;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.window.OnBackInvokedDispatcher;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.Locale;

@SuppressWarnings("deprecation") // Compatibility paths for Android 6-12.
public final class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String START = "https://" + HOST + "/index.html";
    private static final int PAPER = 0xfff5f1e9;
    private WebView browser;
    private FrameLayout frame;
    private JSONArray catalog;
    private String pendingPaper;

    @Override protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        frame = new FrameLayout(this);
        frame.setBackgroundColor(PAPER);
        // PhoneWindow needs its decor view before getInsetsController() on API 30+.
        setContentView(frame);
        if (Build.VERSION.SDK_INT >= 30) {
            Api30.fitWindow(getWindow(), frame);
        } else if (Build.VERSION.SDK_INT >= 26) {
            // Before Android 8, only light navigation icons were available.
            getWindow().setNavigationBarColor(PAPER);
            getWindow().getDecorView().setSystemUiVisibility(
                android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
                android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        browser = new WebView(this);
        browser.setBackgroundColor(PAPER);
        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setBlockNetworkLoads(true);
        catalog=readCatalog();
        browser.addJavascriptInterface(new PaperBridge(),"HutbFiles");
        browser.setWebViewClient(new LocalAssets(getAssets()));
        browser.setWebChromeClient(new WebChromeClient());
        frame.addView(browser, FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT);
        if (Build.VERSION.SDK_INT >= 33) Api33.registerBack(this);
        browser.loadUrl(START);
    }


    private final class PaperBridge {
        @JavascriptInterface public void pickFolder() {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                    startActivityForResult(i, 70);
                } catch (RuntimeException e) { notifyUser("文件管理器不可用"); }
            });
        }
        @JavascriptInterface public void forgetFolder() {
            runOnUiThread(() -> {
                String old = getPreferences(MODE_PRIVATE).getString("paperFolder", "");
                if (!old.isEmpty()) {
                    try { getContentResolver().releasePersistableUriPermission(Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION); }
                    catch (RuntimeException ignored) {}
                }
                getPreferences(MODE_PRIVATE).edit().remove("paperFolder").apply();
                notifyUser("资料文件夹已取消关联");
            });
        }
        @JavascriptInterface public void openPaper(String id) {
            runOnUiThread(() -> {
                JSONObject paper = lookupPaper(id);
                if (paper == null) { notifyUser("资料不存在"); return; }
                String folder = getPreferences(MODE_PRIVATE).getString("paperFolder", "");
                if (!folder.isEmpty()) {
                    notifyUser("正在核对原卷文件…");
                    new Thread(() -> {
                        try {
                            Uri uri = findInTree(Uri.parse(folder),paper.optString("offlinePath",paper.optString("path")));
                            if(uri==null) uri=findInTree(Uri.parse(folder),paper.optString("path"));
                            if (uri != null && matchesPaper(uri,paper)) {
                                final Uri verified=uri; runOnUiThread(() -> viewDocument(verified,paper)); return;
                            }
                        } catch (Exception ignored) {}
                        runOnUiThread(() -> {
                            notifyUser("关联文件夹中未找到匹配原卷，请手动选择文件");
                            pickOne(paper);
                        });
                    }).start();
                } else pickOne(paper);
            });
        }
        @JavascriptInterface public void openSource(String id) {
            runOnUiThread(() -> {
                JSONObject p = lookupPaper(id);
                if (p==null) return;
                Uri uri=Uri.parse(p.optString("source"));
                if (!"https".equals(uri.getScheme()) || !"github.com".equals(uri.getAuthority()) ||
                    uri.getPath()==null || !uri.getPath().startsWith("/Xunguoyeqiaoxi/hutb/blob/")) {
                    notifyUser("暂无安全的公开原卷链接"); return;
                }
                try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                catch (RuntimeException e) { notifyUser("请安装浏览器后打开来源"); }
            });
        }
    }
    private JSONObject lookupPaper(String id) {
        if (id==null || id.length()>128 || catalog==null) return null;
        for (int k=0;k<catalog.length();k++) {
            JSONObject row=catalog.optJSONObject(k);
            if (row!=null && id.equals(row.optString("paperId"))) return row;
        }
        return null;
    }
    private JSONArray readCatalog() {
        try (java.io.InputStream in=getAssets().open("papers.json")) {
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            byte[] buffer=new byte[8192]; int n;
            while((n=in.read(buffer))!=-1) out.write(buffer,0,n);
            return new JSONArray(out.toString("UTF-8"));
        } catch (Exception failure) { return new JSONArray(); }
    }
    private void pickOne(JSONObject paper) {
        if(isFinishing())return;
        pendingPaper=paper.optString("paperId");
        getPreferences(MODE_PRIVATE).edit().putString("pendingPaper",pendingPaper).apply();
        try {
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType(mimePaper(paper));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i,71);
        } catch (RuntimeException e) { notifyUser("无法打开系统文件选择器"); pendingPaper=null; }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if (request==71 && result!=RESULT_OK) {
            pendingPaper=null;
            getPreferences(MODE_PRIVATE).edit().remove("pendingPaper").apply();
            return;
        }
        if (result!=RESULT_OK || data==null || data.getData()==null) return;
        Uri uri=data.getData();
        if (!"content".equals(uri.getScheme())) { notifyUser("只接受系统文件选择器提供的文档"); return; }
        if (request==70) {
            try {
                String prior=getPreferences(MODE_PRIVATE).getString("paperFolder","");
                getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                getPreferences(MODE_PRIVATE).edit().putString("paperFolder",uri.toString()).apply();
                if (!prior.isEmpty() && !prior.equals(uri.toString())) {
                    try { getContentResolver().releasePersistableUriPermission(Uri.parse(prior),Intent.FLAG_GRANT_READ_URI_PERMISSION); }
                    catch (RuntimeException ignored) {}
                }
                notifyUser("关联成功：现在可从该文件夹按目录查找原卷");
            } catch (RuntimeException e) { notifyUser("无法保留该文件夹的只读授权"); }
            return;
        }
        if (request==71) {
            String id=pendingPaper!=null?pendingPaper:getPreferences(MODE_PRIVATE).getString("pendingPaper","");
            JSONObject p=lookupPaper(id);
            pendingPaper=null;
            getPreferences(MODE_PRIVATE).edit().remove("pendingPaper").apply();
            if (p==null) return;
            notifyUser("正在核对原卷文件…");
            new Thread(() -> {
                try {
                    if (matchesPaper(uri,p)) {
                        runOnUiThread(() -> viewDocument(uri,p)); return;
                    }
                } catch (Exception ignored) {}
                runOnUiThread(() -> notifyUser("文件校验不符，未打开：请选原始资料（不是 Git LFS 指针）"));
            }).start();
        }
    }
    private Uri findInTree(Uri tree, String relative) {
        if (relative.isEmpty() || relative.startsWith("/") || relative.contains("\\") || relative.contains(":")) return null;
        String parent=DocumentsContract.getTreeDocumentId(tree);
        String[] names=relative.split("/");
        for (String name:names) {
            if (name.isEmpty()||".".equals(name)||"..".equals(name)) return null;
            Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent);
            String found=null;
            try (Cursor cursor=getContentResolver().query(children,
                  new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                  null,null,null)) {
                if (cursor==null) return null;
                while(cursor.moveToNext()) {
                    if (name.equals(cursor.getString(1))) { found=cursor.getString(0); break; }
                }
            }
            if (found==null) return null;
            parent=found;
        }
        return DocumentsContract.buildDocumentUriUsingTree(tree,parent);
    }
    private boolean matchesPaper(Uri uri, JSONObject paper) throws Exception {
        String expected=paper.optString("sha256");
        if(!expected.matches("(?i)[a-f0-9]{64}") || !"content".equals(uri.getScheme())) return false;
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        long nread=0;
        try (java.io.InputStream in=getContentResolver().openInputStream(uri)) {
            if(in==null) return false;
            byte[] bytes=new byte[128*1024]; int n;
            while((n=in.read(bytes))!=-1) {
                nread+=n;
                if(nread>800L*1024*1024) return false;
                digest.update(bytes,0,n);
            }
        }
        StringBuilder computed=new StringBuilder();
        for (byte v:digest.digest()) computed.append(String.format(Locale.US,"%02x",v&255));
        return expected.equalsIgnoreCase(computed.toString());
    }
    private String mimePaper(JSONObject p) {
        switch(p.optString("format").toLowerCase(Locale.US)) {
            case "pdf": return "application/pdf";
            case "doc": return "application/msword";
            case "docx": return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "png": return "image/png";
            case "jpg": case "jpeg": return "image/jpeg";
            case "webp": return "image/webp";
            default: return "*/*";
        }
    }
    private void viewDocument(Uri uri, JSONObject p) {
        if(isFinishing()) return;
        Intent i=new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri,mimePaper(p));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(android.content.ClipData.newRawUri("原卷",uri));
        try { startActivity(Intent.createChooser(i,"打开原卷")); }
        catch (RuntimeException e) { notifyUser("没有兼容的文档查看器。请安装 PDF / Office / 图片查看器。"); }
    }
    private void notifyUser(String s) { android.widget.Toast.makeText(this,s,android.widget.Toast.LENGTH_LONG).show(); }

    // Keep newer platform types out of Android 6-10's class verification.
    private static final class Api30 {
        static void fitWindow(Window window, FrameLayout frame) {
            window.setDecorFitsSystemWindows(false);
            window.setNavigationBarColor(PAPER);
            window.setNavigationBarContrastEnforced(false);
            window.setStatusBarContrastEnforced(false);
            int bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) controller.setSystemBarsAppearance(bars, bars);
            frame.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return WindowInsets.CONSUMED;
            });
        }
    }

    private static final class Api33 {
        static void registerBack(MainActivity activity) {
            activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, activity::handleBack);
        }
    }

    @Override public void onBackPressed() {
        handleBack();
    }

    private void handleBack() {
        if (browser == null || isFinishing()) return;
        browser.evaluateJavascript(
            "typeof window.mobileBack === 'function' && !!window.mobileBack()",
            result -> {
                if (browser != null && !"true".equals(result)) finish();
            });
    }

    @Override protected void onPause() {
        browser.onPause();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        browser.onResume();
    }

    @Override protected void onDestroy() {
        frame.removeView(browser);
        browser.destroy();
        browser = null;
        super.onDestroy();
    }

    // A stable origin gives DOM storage the same key after app upgrades. Resources
    // are served by AssetManager; no network or filesystem access is required.
    private static final class LocalAssets extends WebViewClient {
        private final AssetManager assets;

        LocalAssets(AssetManager assets) {
            this.assets = assets;
        }

        @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return !START.equals(url) && !url.startsWith(START + "#");
        }

        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return shouldOverrideUrlLoading(view,request.getUrl().toString());
        }
        @Override public WebResourceResponse shouldInterceptRequest(
                WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            String path = uri.getPath();
            if ("GET".equals(request.getMethod()) && "https".equals(uri.getScheme())
                    && HOST.equals(uri.getAuthority()) && path != null && path.startsWith("/")
                    && !path.contains("..") && !path.contains("//") && !path.contains("\\")) {
                String mime = mimeType(path);
                String encoding = mime.startsWith("text/") || mime.equals("application/json")
                    ? "UTF-8" : null;
                try {
                    return new WebResourceResponse(mime, encoding,
                        assets.open(path.substring(1), AssetManager.ACCESS_STREAMING));
                } catch (IOException ignored) {
                    // Never attempt a network fallback if a bundled asset is missing.
                }
            }
            return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
        }

        private static String mimeType(String path) {
            switch (path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.US)) {
                case "html": return "text/html";
                case "css": return "text/css";
                case "mjs":
                case "js": return "text/javascript";
                case "json": return "application/json";
                case "svg": return "image/svg+xml";
                case "jpg":
                case "jpeg": return "image/jpeg";
                case "webp": return "image/webp";
                case "avif": return "image/avif";
                case "png": return "image/png";
                case "gif": return "image/gif";
                case "woff": return "font/woff";
                case "woff2": return "font/woff2";
                case "otf": return "font/otf";
                case "ttf": return "font/ttf";
                case "mp3": return "audio/mpeg";
                case "ogg": return "audio/ogg";
                case "wav": return "audio/wav";
                default: return "application/octet-stream";
            }
        }
    }
}

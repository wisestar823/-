package com.dujon.sicgong;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String START_URL = "https://wisestar823.github.io/-/sicgong.html";
    private static final String ALLOWED_HOST = "wisestar823.github.io";
    private static final String ORIGIN_RULE = "https://wisestar823.github.io";
    private static final int NAVY = 0xFF0F1F38;

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private ActivityResultLauncher<Intent> fileChooserLauncher;
    private Dialog popupDialog;
    private WebView popupWebView;
    private boolean exitDialogShowing = false;
    private ActivityResultLauncher<String> storagePermissionLauncher;
    private String pendingDownloadUrl;
    private String pendingDownloadUA;
    private String pendingDownloadCD;
    private String pendingDownloadMime;

    // window.print() → Android 인쇄 프레임워크(PrintManager) 연결.
    // 문서 시작 시점에 후킹되어 페이지 스크립트가 인쇄를 호출해도 앱이 멈추지 않는다.
    private static final String PRINT_HOOK_SCRIPT =
            "(function(){try{window.print=function(){try{if(window.DujonApp){window.DujonApp.printPage();}}catch(e){}};}" +
            "window.__dujonNativePrint=true;}catch(e){}})();";

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 캡처 원천 차단: 전원+볼륨 캡처, 화면 녹화, 최근 앱 미리보기까지 OS 레벨 차단
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(NAVY);
        getWindow().setNavigationBarColor(NAVY);

        storagePermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    String url = pendingDownloadUrl;
                    String ua = pendingDownloadUA;
                    String cd = pendingDownloadCD;
                    String mime = pendingDownloadMime;
                    pendingDownloadUrl = null;
                    pendingDownloadUA = null;
                    pendingDownloadCD = null;
                    pendingDownloadMime = null;
                    if (granted && url != null) {
                        enqueueDownloadInternal(url, ua, cd, mime);
                    } else if (!granted) {
                        Toast.makeText(this, "다운로드를 저장하려면 저장소 권한이 필요합니다.",
                                Toast.LENGTH_SHORT).show();
                    }
                });

        fileChooserLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    ValueCallback<Uri[]> callback = filePathCallback;
                    filePathCallback = null;
                    if (callback == null) {
                        return;
                    }
                    Uri[] results = null;
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        Intent data = result.getData();
                        ClipData clip = data.getClipData();
                        if (clip != null && clip.getItemCount() > 0) {
                            results = new Uri[clip.getItemCount()];
                            for (int i = 0; i < clip.getItemCount(); i++) {
                                results[i] = clip.getItemAt(i).getUri();
                            }
                        } else if (data.getData() != null) {
                            results = new Uri[]{data.getData()};
                        }
                    }
                    callback.onReceiveValue(results);
                });

        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webview);
        webView.setBackgroundColor(NAVY);
        webView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

        WebSettings settings = webView.getSettings();
        applyWebSettings(settings);

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(Uri.parse(url));
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (filePathCallback != null) {
                    try {
                        filePathCallback.onReceiveValue(null);
                    } catch (Exception ignored) {
                    }
                    filePathCallback = null;
                }
                filePathCallback = callback;
                try {
                    Intent intent = buildFileChooserIntent(params);
                    fileChooserLauncher.launch(Intent.createChooser(intent, "파일 선택"));
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    try {
                        callback.onReceiveValue(null);
                    } catch (Exception ignored) {
                    }
                    return false;
                }
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture,
                                          Message resultMsg) {
                return openPopupWindow(resultMsg);
            }
        });

        webView.setDownloadListener(buildDownloadListener(webView));

        webView.addJavascriptInterface(new AppBridge(webView), "DujonApp");
        installPrintHook(webView);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (popupDialog != null && popupDialog.isShowing()) {
                    popupDialog.onBackPressed();
                    return;
                }
                if (webView != null && webView.canGoBack()) {
                    webView.goBack();
                    return;
                }
                confirmExit();
            }
        });

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        }
        if (webView.getUrl() == null) {
            webView.loadUrl(START_URL);
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void applyWebSettings(WebSettings settings) {
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setMediaPlaybackRequiresUserGesture(false);
    }

    /** wisestar823.github.io 도메인은 웹뷰 내부에서, 그 외 외부 앱/링크는 외부 Intent로 실행 */
    private boolean handleUrl(Uri uri) {
        if (uri == null) {
            return false;
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);

        if (scheme.equals("http") || scheme.equals("https")) {
            if (host.equals(ALLOWED_HOST)) {
                return false;
            }
            openExternal(uri);
            return true;
        }
        if (scheme.equals("about") || scheme.equals("blob") || scheme.equals("data")
                || scheme.equals("javascript") || scheme.equals("content")) {
            return false;
        }
        // tel:, mailto:, nmap://, kakaomap://, intent://, market:// 등
        openExternal(uri);
        return true;
    }

    private void openExternal(Uri uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Uri fallback = webFallbackFor(scheme, uri);
            if (fallback != null) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, fallback);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    return;
                } catch (Exception ignored) {
                }
            }
            Toast.makeText(this, "실행할 수 있는 앱이 없습니다.", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "링크를 열 수 없습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private Uri webFallbackFor(String scheme, Uri uri) {
        if (scheme.equals("nmap")) {
            String query = uri.getQuery();
            return Uri.parse("https://map.naver.com/p/search/" + Uri.encode(query == null ? "" : query));
        }
        if (scheme.equals("kakaomap")) {
            return Uri.parse("https://map.kakao.com/");
        }
        return null;
    }

    private Intent buildFileChooserIntent(WebChromeClient.FileChooserParams params) {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        List<String> mimeTypes = new ArrayList<>();
        boolean anyType = false;
        String[] accept = params != null ? params.getAcceptTypes() : null;
        if (accept != null) {
            for (String raw : accept) {
                if (raw == null) {
                    continue;
                }
                for (String token : raw.split(",")) {
                    String t = token.trim().toLowerCase(Locale.ROOT);
                    if (t.isEmpty() || t.equals("*/*") || t.equals("*")) {
                        anyType = true;
                        break;
                    }
                    int semi = t.indexOf(';');
                    if (semi >= 0) {
                        t = t.substring(0, semi).trim();
                    }
                    if (t.startsWith(".")) {
                        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(t.substring(1));
                        if (mime != null) {
                            mimeTypes.add(mime);
                        }
                    } else if (t.contains("/")) {
                        mimeTypes.add(t);
                    }
                }
                if (anyType) {
                    break;
                }
            }
        }

        String type;
        if (anyType || mimeTypes.isEmpty()) {
            type = "*/*";
        } else {
            type = mimeTypes.get(0);
            if (mimeTypes.size() > 1) {
                intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes.toArray(new String[0]));
            }
        }
        intent.setType(type);
        // 사진대지 탭 사진 다중 선택 지원
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        return intent;
    }

    private DownloadListener buildDownloadListener(final WebView target) {
        return (url, userAgent, contentDisposition, mimetype, contentLength) -> {
            if (url == null || url.isEmpty()) {
                return;
            }
            if (url.startsWith("data:")) {
                handleDataUrl(url, contentDisposition, mimetype);
                return;
            }
            if (url.startsWith("blob:")) {
                handleBlobDownload(target, url, contentDisposition, mimetype);
                return;
            }
            if (url.startsWith("http://") || url.startsWith("https://")) {
                enqueueDownload(url, userAgent, contentDisposition, mimetype);
                return;
            }
            Uri uri = Uri.parse(url);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("about") && !scheme.equals("javascript")) {
                openExternal(uri);
            }
        };
    }

    private void enqueueDownload(String url, String userAgent, String contentDisposition,
                                 String mimetype) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingDownloadUrl = url;
            pendingDownloadUA = userAgent;
            pendingDownloadCD = contentDisposition;
            pendingDownloadMime = mimetype;
            try {
                storagePermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
            } catch (Exception e) {
                pendingDownloadUrl = null;
                openExternal(Uri.parse(url));
            }
            return;
        }
        enqueueDownloadInternal(url, userAgent, contentDisposition, mimetype);
    }

    private void enqueueDownloadInternal(String url, String userAgent, String contentDisposition,
                                         String mimetype) {
        try {
            String fileName = URLUtil.guessFileName(url, contentDisposition, mimetype);
            if (fileName == null || fileName.trim().isEmpty()) {
                fileName = "download_" + System.currentTimeMillis();
            }
            android.app.DownloadManager.Request request =
                    new android.app.DownloadManager.Request(Uri.parse(url));
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null) {
                request.addRequestHeader("cookie", cookies);
            }
            if (userAgent != null) {
                request.addRequestHeader("User-Agent", userAgent);
            }
            if (mimetype != null) {
                request.setMimeType(mimetype);
            }
            request.setTitle(fileName);
            request.setDescription("더존시공관리 다운로드");
            request.setNotificationVisibility(
                    android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                    "DujonSicgong/" + fileName);
            android.app.DownloadManager dm =
                    (android.app.DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm != null) {
                dm.enqueue(request);
                Toast.makeText(this, "다운로드 시작: " + fileName, Toast.LENGTH_SHORT).show();
            } else {
                openExternal(Uri.parse(url));
            }
        } catch (Exception e) {
            try {
                openExternal(Uri.parse(url));
            } catch (Exception ignored) {
                Toast.makeText(this, "다운로드를 시작할 수 없습니다.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /** blob: URL은 JS로 읽어 base64로 브리지에 전달해 Downloads에 저장 */
    private void handleBlobDownload(final WebView target, String blobUrl,
                                    String contentDisposition, String mimetype) {
        String fileName = URLUtil.guessFileName(blobUrl, contentDisposition, mimetype);
        if (fileName == null || fileName.trim().isEmpty()) {
            fileName = "download_" + System.currentTimeMillis();
        }
        String mime = (mimetype == null || mimetype.isEmpty())
                ? "application/octet-stream" : mimetype;
        String js = "(function(){try{fetch(" + jsQuote(blobUrl) + ").then(function(r){return r.blob();})"
                + ".then(function(b){var fr=new FileReader();fr.onload=function(){var s=String(fr.result);"
                + "var i=s.indexOf(',');if(window.DujonApp){window.DujonApp.saveBase64("
                + jsQuote(fileName) + "," + jsQuote(mime) + ",s.substring(i+1));}};"
                + "fr.readAsDataURL(b);}).catch(function(e){if(window.DujonApp){window.DujonApp.toast('다운로드 실패: '+e);}});"
                + "}catch(e){if(window.DujonApp){window.DujonApp.toast('다운로드 실패');}}})()";
        target.evaluateJavascript(js, null);
    }

    private void handleDataUrl(String url, String contentDisposition, String mimetype) {
        try {
            int comma = url.indexOf(',');
            if (comma < 0) {
                return;
            }
            String header = url.substring(5, comma);
            String data = url.substring(comma + 1);
            String mime = header.split(";")[0].trim();
            if (mime.isEmpty()) {
                mime = (mimetype == null || mimetype.isEmpty())
                        ? "application/octet-stream" : mimetype;
            }
            if (!header.toLowerCase(Locale.ROOT).contains("base64")) {
                String decoded = Uri.decode(data);
                data = Base64.encodeToString(decoded.getBytes(StandardCharsets.UTF_8),
                        Base64.NO_WRAP);
            }
            String fileName = URLUtil.guessFileName("download.bin", contentDisposition, mime);
            saveBase64ToDownloads(fileName, mime, data);
        } catch (Exception e) {
            Toast.makeText(this, "파일을 저장할 수 없습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveBase64ToDownloads(String name, String mime, String base64) {
        String safeName = sanitizeFileName(name);
        if (safeName.isEmpty()) {
            safeName = "download_" + System.currentTimeMillis();
        }
        byte[] bytes;
        try {
            bytes = Base64.decode(base64, Base64.DEFAULT);
        } catch (Exception e) {
            Toast.makeText(this, "저장 실패: 데이터 오류", Toast.LENGTH_SHORT).show();
            return;
        }
        String mimeType = (mime == null || mime.isEmpty()) ? "application/octet-stream" : mime;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, safeName);
                values.put(MediaStore.Downloads.MIME_TYPE, mimeType);
                values.put(MediaStore.Downloads.RELATIVE_PATH,
                        Environment.DIRECTORY_DOWNLOADS + "/DujonSicgong");
                Uri uri = getContentResolver()
                        .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) {
                    throw new IllegalStateException("저장 위치를 만들 수 없습니다.");
                }
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) {
                        throw new IllegalStateException("출력 스트림을 열 수 없습니다.");
                    }
                    os.write(bytes);
                    os.flush();
                }
                Toast.makeText(this, "저장 완료: 다운로드/DujonSicgong/" + safeName,
                        Toast.LENGTH_LONG).show();
            } else {
                File baseDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (baseDir == null) {
                    baseDir = getFilesDir();
                }
                File dir = new File(baseDir, "DujonSicgong");
                if (!dir.exists() && !dir.mkdirs()) {
                    throw new IllegalStateException("저장 폴더를 만들 수 없습니다.");
                }
                File out = new File(dir, safeName);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(bytes);
                }
                Toast.makeText(this, "저장 완료: " + out.getAbsolutePath(),
                        Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "저장 실패: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static String sanitizeFileName(String name) {
        if (name == null) {
            return "";
        }
        String trimmed = name.trim();
        int q = trimmed.indexOf('?');
        if (q >= 0) {
            trimmed = trimmed.substring(0, q);
        }
        return trimmed.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_");
    }

    private static String jsQuote(String value) {
        if (value == null) {
            return "''";
        }
        StringBuilder sb = new StringBuilder("'");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\'':
                    sb.append("\\'");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '<':
                    sb.append("\\x3c");
                    break;
                case '>':
                    sb.append("\\x3e");
                    break;
                case '&':
                    sb.append("\\x26");
                    break;
                default:
                    sb.append(c);
            }
        }
        sb.append("'");
        return sb.toString();
    }

    private void installPrintHook(WebView target) {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(target, PRINT_HOOK_SCRIPT,
                        Collections.singleton(ORIGIN_RULE));
            }
        } catch (Exception ignored) {
        }
    }

    private void printWebView(WebView target) {
        try {
            if (target == null) {
                return;
            }
            PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
            if (printManager == null) {
                Toast.makeText(this, "인쇄 서비스를 사용할 수 없습니다.", Toast.LENGTH_SHORT).show();
                return;
            }
            String jobName = getString(R.string.app_name) + " 문서";
            PrintDocumentAdapter adapter = target.createPrintDocumentAdapter(jobName);
            printManager.print(jobName, adapter, new PrintAttributes.Builder().build());
        } catch (Exception e) {
            Toast.makeText(this, "인쇄를 시작할 수 없습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * window.open(...) 팝업(인쇄 미리보기 등)을 별도 다이얼로그 웹뷰로 표시.
     * 외부 도메인 링크는 shouldOverrideUrlLoading에서 외부 브라우저로 넘긴다.
     */
    private boolean openPopupWindow(Message resultMsg) {
        try {
            final WebView popup = new WebView(this);
            popup.setBackgroundColor(NAVY);
            applyWebSettings(popup.getSettings());
            popup.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    return handleUrl(request.getUrl());
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, String url) {
                    return handleUrl(Uri.parse(url));
                }
            });
            popup.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onCloseWindow(WebView window) {
                    if (popupDialog != null) {
                        popupDialog.dismiss();
                    }
                }
            });
            popup.setDownloadListener(buildDownloadListener(popup));
            popup.addJavascriptInterface(new AppBridge(popup), "DujonApp");
            installPrintHook(popup);

            Dialog dialog = new Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar) {
                @Override
                public void onBackPressed() {
                    if (popupWebView != null && popupWebView.canGoBack()) {
                        popupWebView.goBack();
                    } else {
                        dismiss();
                    }
                }
            };
            Window window = dialog.getWindow();
            if (window != null) {
                window.setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE);
                window.setStatusBarColor(NAVY);
                window.setNavigationBarColor(NAVY);
            }
            FrameLayout container = new FrameLayout(this);
            container.setBackgroundColor(NAVY);
            container.addView(popup, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            dialog.setContentView(container);
            dialog.setOnDismissListener(d -> cleanupPopup());
            popupDialog = dialog;
            popupWebView = popup;
            dialog.show();
            if (window != null) {
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT);
            }

            WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
            transport.setWebView(popup);
            resultMsg.sendToTarget();
            return true;
        } catch (Exception e) {
            cleanupPopup();
            return false;
        }
    }

    private void cleanupPopup() {
        final WebView popup = popupWebView;
        popupWebView = null;
        popupDialog = null;
        if (popup != null) {
            try {
                ViewGroup parent = (ViewGroup) popup.getParent();
                if (parent != null) {
                    parent.removeView(popup);
                }
                popup.stopLoading();
                popup.setWebChromeClient(null);
                popup.destroy();
            } catch (Exception ignored) {
            }
        }
    }

    private void confirmExit() {
        if (exitDialogShowing) {
            return;
        }
        exitDialogShowing = true;
        new AlertDialog.Builder(this)
                .setTitle(R.string.app_name)
                .setMessage("앱을 종료하시겠습니까?")
                .setPositiveButton("종료", (dialog, which) -> {
                    exitDialogShowing = false;
                    finish();
                })
                .setNegativeButton("취소", (dialog, which) -> exitDialogShowing = false)
                .setOnCancelListener(dialog -> exitDialogShowing = false)
                .show();
    }

    public class AppBridge {
        private final WebView target;

        AppBridge(WebView target) {
            this.target = target;
        }

        @JavascriptInterface
        public void printPage() {
            runOnUiThread(() -> printWebView(target));
        }

        @JavascriptInterface
        public void toast(final String message) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this,
                    message == null ? "" : message, Toast.LENGTH_SHORT).show());
        }

        @JavascriptInterface
        public void saveBase64(final String name, final String mime, final String base64) {
            runOnUiThread(() -> saveBase64ToDownloads(name, mime, base64));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) {
            webView.onPause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.onResume();
        }
    }

    @Override
    protected void onDestroy() {
        if (popupDialog != null) {
            try {
                popupDialog.dismiss();
            } catch (Exception ignored) {
            }
        }
        cleanupPopup();
        if (webView != null) {
            try {
                webView.stopLoading();
                ViewGroup parent = (ViewGroup) webView.getParent();
                if (parent != null) {
                    parent.removeView(webView);
                }
                webView.setWebChromeClient(null);
                webView.destroy();
            } catch (Exception ignored) {
            }
            webView = null;
        }
        super.onDestroy();
    }
}

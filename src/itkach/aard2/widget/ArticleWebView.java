package itkach.aard2.widget;

import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Handler;
import android.util.AttributeSet;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.webkit.WebResourceErrorCompat;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewClientCompat;
import androidx.webkit.WebViewFeature;

import com.google.android.material.color.MaterialColors;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.Timer;
import java.util.TimerTask;
import java.util.TreeSet;

import itkach.aard2.R;
import itkach.aard2.SlobHelper;
import itkach.aard2.article.ArticleCollectionActivity;
import itkach.aard2.audio.DictAudioPlayer;
import itkach.aard2.descriptor.BlobDescriptor;
import itkach.aard2.prefs.ArticleViewPrefs;
import itkach.aard2.prefs.UserStylesPrefs;
import itkach.aard2.utils.StyleJsUtils;
import itkach.aard2.utils.Utils;

public class ArticleWebView extends SearchableWebView {
    public static final String TAG = ArticleWebView.class.getSimpleName();

    /**
     * Adds lightweight disclosure controls to dictionary article headings. Core parts of
     * speech and etymology stay open; secondary sections start collapsed to keep long
     * entries readable. The original article markup and dictionary data remain untouched.
     */
    private static final String COLLAPSIBLE_SECTIONS_SCRIPT = """
            (function () {
              if (document.getElementById('wordwise-section-style')) return;
              var style = document.createElement('style');
              style.id = 'wordwise-section-style';
              style.textContent =
                '.ww-section-card{display:block!important;margin:1em 0!important;padding:.55em .7em .65em!important;border:1px solid rgba(90,110,150,.16)!important;border-radius:20px!important;background:rgba(100,120,170,.075)!important;overflow:hidden!important}' +
                '.ww-section-card:nth-of-type(6n+2){background:rgba(20,145,125,.075)!important;border-color:rgba(20,145,125,.2)!important}' +
                '.ww-section-card:nth-of-type(6n+3){background:rgba(205,135,45,.085)!important;border-color:rgba(205,135,45,.22)!important}' +
                '.ww-section-card:nth-of-type(6n+4){background:rgba(145,90,175,.075)!important;border-color:rgba(145,90,175,.2)!important}' +
                '.ww-section-card:nth-of-type(6n+5){background:rgba(55,130,190,.075)!important;border-color:rgba(55,130,190,.2)!important}' +
                '.ww-section-card:nth-of-type(6n){background:rgba(195,95,105,.075)!important;border-color:rgba(195,95,105,.2)!important}' +
                '.ww-section-heading{display:flex!important;align-items:center!important;gap:.55em!important;cursor:pointer!important;font-size:1em!important;line-height:1.35!important;font-weight:650!important;margin:0!important;padding:.35em .25em!important;border:0!important;border-radius:12px!important;background:transparent!important;color:#5265a8!important}' +
                '.ww-section-card:nth-of-type(6n+2)>.ww-section-heading{color:#087d6d!important}' +
                '.ww-section-card:nth-of-type(6n+3)>.ww-section-heading{color:#986018!important}' +
                '.ww-section-card:nth-of-type(6n+4)>.ww-section-heading{color:#80519b!important}' +
                '.ww-section-card:nth-of-type(6n+5)>.ww-section-heading{color:#276b9d!important}' +
                '.ww-section-card:nth-of-type(6n)>.ww-section-heading{color:#a34f5a!important}' +
                '.ww-section-heading:after{content:"⌄";font-size:1.05em;font-weight:500;margin-left:auto;opacity:.75;transition:transform .18s ease}' +
                '.ww-section-heading[aria-expanded="false"]:after{transform:rotate(-90deg)}' +
                '.ww-section-body{padding:.35em .25em .2em!important}' +
                '.ww-section-body[hidden]{display:none!important}' +
                '@media(prefers-color-scheme:dark){.ww-section-card{border-color:rgba(190,200,230,.16)!important;background:rgba(140,160,210,.09)!important}.ww-section-heading{color:#c0caff!important}.ww-section-card:nth-of-type(6n+2)>.ww-section-heading{color:#8de0d0!important}.ww-section-card:nth-of-type(6n+3)>.ww-section-heading{color:#f0c27d!important}.ww-section-card:nth-of-type(6n+4)>.ww-section-heading{color:#d9b4f0!important}.ww-section-card:nth-of-type(6n+5)>.ww-section-heading{color:#9bd0f5!important}.ww-section-card:nth-of-type(6n)>.ww-section-heading{color:#f1aab1!important}}';
              (document.head || document.documentElement).appendChild(style);
              var headings = Array.prototype.slice.call(document.querySelectorAll('h2,h3,h4,h5,h6')).reverse();
              headings.forEach(function (heading, index) {
                if (heading.dataset.wwProcessed) return;
                var level = Number(heading.tagName.substring(1));
                var card = document.createElement('section');
                card.className = 'ww-section-card';
                var body = document.createElement('div');
                body.className = 'ww-section-body';
                var next = heading.nextElementSibling;
                while (next) {
                  var nextLevel = /^H[2-6]$/.test(next.tagName) ? Number(next.tagName.substring(1)) : 99;
                  if (nextLevel <= level) break;
                  var current = next;
                  next = next.nextElementSibling;
                  body.appendChild(current);
                }
                if (!body.childNodes.length) return;
                heading.dataset.wwProcessed = '1';
                heading.classList.add('ww-section-heading');
                heading.setAttribute('role', 'button');
                heading.setAttribute('tabindex', '0');
                heading.setAttribute('aria-expanded', 'true');
                heading.parentNode.insertBefore(card, heading);
                card.appendChild(heading);
                card.appendChild(body);
                function toggle() {
                  var open = heading.getAttribute('aria-expanded') !== 'true';
                  heading.setAttribute('aria-expanded', open ? 'true' : 'false');
                  body.hidden = !open;
                }
                heading.addEventListener('click', function (event) {
                  if (event.target.closest && event.target.closest('a')) return;
                  toggle();
                });
                heading.addEventListener('keydown', function (event) {
                  if (event.key === 'Enter' || event.key === ' ') {
                    event.preventDefault();
                    toggle();
                  }
                });
              });
            })();
            """;

    public static final String LOCALHOST = SlobHelper.LOCALHOST;

    private static final Set<String> EXTERNAL_SCHEMES = new HashSet<String>() {{
        add("https");
        add("ftp");
        add("sftp");
        add("mailto");
        add("geo");
    }};

    private final String defaultStyleTitle;
    private final String autoStyleTitle;

    private boolean isExternal(Uri uri) {
        String scheme = uri.getScheme();
        String host = uri.getHost();

        return EXTERNAL_SCHEMES.contains(scheme) || ("http".equals(scheme) && !LOCALHOST.equals(host));
    }

    private SortedSet<String> styleTitles = new TreeSet<>();

    private String currentSlobId;
    private String currentSlobUri;

    private final ConnectivityManager connectivityManager;
    private final Timer timer;
    private final TimerTask applyStylePref;
    private final DictAudioPlayer audioPlayer = new DictAudioPlayer();

    private boolean forceLoadRemoteContent;

    @Nullable
    private Runnable onHistoryChangedListener;

    @JavascriptInterface
    public void setStyleTitles(String[] titles) {
        Log.d(TAG, String.format("Got %d style titles", titles.length));
        if (titles.length == 0) {
            return;
        }
        SortedSet<String> newStyleTitlesSet = new TreeSet<>(Arrays.asList(titles));
        if (!styleTitles.equals(newStyleTitlesSet)) {
            styleTitles = newStyleTitlesSet;
            ArticleViewPrefs.setAvailableStyles(currentSlobUri, styleTitles);
        }

        if (Log.isLoggable(TAG, Log.DEBUG)) {
            for (String title : titles) {
                Log.d(TAG, title);
            }
        }
    }

    public ArticleWebView(Context context) {
        this(context, null);
    }

    public ArticleWebView(Context context, AttributeSet attrs) {
        super(context, attrs);

        connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);

        WebSettings settings = getSettings();
        settings.setJavaScriptEnabled(!ArticleViewPrefs.disableJavaScript());
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);


        // always load from cache if possible to prevent remote access as much as possible
        if (ArticleViewPrefs.loadRemoteContentOnlyIfNotCached()) {
            settings.setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK) && ArticleViewPrefs.enableForceDark()) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true);
        }

        Resources r = getResources();
        defaultStyleTitle = r.getString(R.string.default_style_title);
        autoStyleTitle = r.getString(R.string.auto_style_title);

        addJavascriptInterface(this, "$SLOB");

        timer = new Timer();

        final Runnable applyStyleRunnable = this::applyStylePref;

        applyStylePref = new TimerTask() {
            @Override
            public void run() {
                Handler handler = getHandler();
                if (handler != null) {
                    handler.post(applyStyleRunnable);
                }
            }
        };

        setWebViewClient(new WebViewClient());

        setOnLongClickListener(view -> {
            HitTestResult hitTestResult = getHitTestResult();
            int resultType = hitTestResult.getType();
            Log.d(TAG, String.format(
                    "Long tap on element %s (%s)",
                    resultType,
                    hitTestResult.getExtra()));
            if (resultType == HitTestResult.SRC_ANCHOR_TYPE ||
                    resultType == HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                String url = hitTestResult.getExtra();
                Uri uri = Uri.parse(url);
                if (isExternal(uri)) {
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("text/plain");
                    share.addFlags(Intent.FLAG_ACTIVITY_CLEAR_WHEN_TASK_RESET);
                    share.putExtra(Intent.EXTRA_TEXT, url);
                    getContext().startActivity(Intent.createChooser(share, "Share Link"));
                    return true;
                }
            }
            return false;
        });

        applyTextZoomPref();
    }

    public void setForceLoadRemoteContent(boolean forceLoadRemoteContent) {
        this.forceLoadRemoteContent = forceLoadRemoteContent;
    }

    public void setOnHistoryChangedListener(@Nullable Runnable onHistoryChangedListener) {
        this.onHistoryChangedListener = onHistoryChangedListener;
    }

    private boolean allowRemoteContent() {
        if (forceLoadRemoteContent) {
            return true;
        }
        String prefValue = ArticleViewPrefs.getRemoteContentPreference();
        switch (prefValue) {
            case ArticleViewPrefs.PREF_REMOTE_CONTENT_ALWAYS:
                return true;
            case ArticleViewPrefs.PREF_REMOTE_CONTENT_NEVER:
                return false;
            case ArticleViewPrefs.PREF_REMOTE_CONTENT_WIFI:
                NetworkInfo networkInfo = connectivityManager.getActiveNetworkInfo();
                if (networkInfo != null) {
                    int networkType = networkInfo.getType();
                    return networkType == ConnectivityManager.TYPE_WIFI || networkType == ConnectivityManager.TYPE_ETHERNET;
                }
                break;
        }
        return false;
    }

    public String[] getAvailableStyles() {
        List<String> names = UserStylesPrefs.listStyleNames();
        Collections.sort(names);
        names.addAll(styleTitles);
        names.add(defaultStyleTitle);
        names.add(autoStyleTitle);
        return names.toArray(new String[0]);
    }

    private String getAutoStyle() {
        if (Utils.isNightMode(getContext())) {
            for (String title : styleTitles) {
                String titleLower = title.toLowerCase(Locale.ROOT);
                if (titleLower.contains("night") || titleLower.contains("dark")) {
                    return title;
                }
            }
        }
        Log.d(TAG, "Auto style will return " + defaultStyleTitle);
        return defaultStyleTitle;
    }

    private void setStyle(String styleTitle) {
        String js;
        if (UserStylesPrefs.hasStyle(styleTitle)) {
            String css = UserStylesPrefs.getStylesheet(styleTitle);
            String elementId = getCurrentSlobId();
            js = String.format("javascript:" + StyleJsUtils.getUserStyleJs(), elementId, css);
        } else {
            js = String.format(
                    "javascript:" + StyleJsUtils.getClearUserStyleJs() + StyleJsUtils.getSetCannedStyleJs(),
                    getCurrentSlobId(), styleTitle);
        }
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            Log.d(TAG, js);
        }
        loadUrl(js);
    }

    public void applyTextZoomPref() {
        int textZoom = ArticleViewPrefs.getPreferredZoomLevel();
        WebSettings settings = getSettings();
        settings.setTextZoom(textZoom);
    }

    private void saveTextZoomPref() {
        int textZoom = getSettings().getTextZoom();
        ArticleViewPrefs.setPreferredZoomLevel(textZoom);
    }

    private String getCurrentSlobId() {
        return currentSlobId;
    }

    private void loadAvailableStylesPref() {
        if (currentSlobUri == null) {
            Log.w(TAG, "Can't load article view available styles pref - slob uri is null");
            return;
        }
        Log.d(TAG, "Available styles before pref load: " + styleTitles.size());
        styleTitles = ArticleViewPrefs.getAvailableStyles(currentSlobUri);
        Log.d(TAG, "Loaded available styles: " + styleTitles.size());
    }

    public void saveStylePref(String styleTitle) {
        if (currentSlobUri == null) {
            Log.w(TAG, "Can't save article view style pref - slob uri is null");
            return;
        }
        ArticleViewPrefs.setDefaultStyle(currentSlobUri, styleTitle);
    }

    private boolean isAutoStyle(String title) {
        return title.equals(autoStyleTitle);
    }

    @JavascriptInterface
    public String getPreferredStyle() {
        if (currentSlobUri == null) {
            return "";
        }
        String styleTitle = ArticleViewPrefs.getDefaultStyle(currentSlobUri, autoStyleTitle);
        String result = isAutoStyle(styleTitle) ? getAutoStyle() : styleTitle;
        Log.d(TAG, "getPreferredStyle() will return " + result);
        return result;
    }

    @JavascriptInterface
    public String exportStyleSwitcherAs() {
        return "$styleSwitcher";
    }

    @JavascriptInterface
    public void onStyleSet(String title) {
        applyStylePref.cancel();
    }

    /**
     * Called from JavaScript (via the {@code $SLOB} interface) to play an audio
     * resource fetched from the SlobServer.  Handles both standard formats
     * (MP3, OGG Vorbis, WAV…) and Ogg-Speex ({@code .spx}).
     *
     * @param url absolute URL of the audio resource (localhost SlobServer URL)
     */
    @JavascriptInterface
    public void playAudio(String url) {
        if (url != null && !url.isEmpty()) {
            audioPlayer.play(url);
        }
    }

    public void applyStylePref() {
        String styleTitle = getPreferredStyle();
        setStyle(styleTitle);
    }

    public boolean textZoomIn() {
        WebSettings settings = getSettings();
        int newZoom = settings.getTextZoom() + 20;
        if (newZoom <= 200) {
            settings.setTextZoom(newZoom);
            saveTextZoomPref();
            return true;
        } else {
            return false;
        }
    }

    public boolean textZoomOut() {
        WebSettings settings = getSettings();
        int newZoom = settings.getTextZoom() - 20;
        if (newZoom >= 40) {
            settings.setTextZoom(newZoom);
            saveTextZoomPref();
            return true;
        } else {
            return false;
        }
    }

    public void resetTextZoom() {
        getSettings().setTextZoom(100);
        saveTextZoomPref();
    }


    @Override
    public void loadUrl(String url, Map<String, String> additionalHttpHeaders) {
        beforeLoadUrl(url);
        super.loadUrl(url, additionalHttpHeaders);
    }

    @Override
    public void loadUrl(String url) {
        beforeLoadUrl(url);
        super.loadUrl(url);
    }

    private void beforeLoadUrl(String url) {
        setCurrentSlobIdFromUrl(url);
        if (!url.startsWith("javascript:")) {
            updateBackgrounColor();
        }
    }

    private void updateBackgrounColor() {
        int color = Color.WHITE;
        String preferredStyle = getPreferredStyle().toLowerCase(Locale.ROOT);
        // webview's default background may "show through" before page
        // load started and/or before page's style applies (and even after that if
        // style doesn't explicitly set background).
        // this is a hack to preemptively set "right" background and prevent
        // extra flash
        //
        // TODO Hack it even more - allow style title to include background color spec
        // so that this can work with "strategically" named user css
        if (preferredStyle.contains("night") || preferredStyle.contains("dark")) {
            color = Color.BLACK;
        }
        setBackgroundColor(color);
    }

    private void setCurrentSlobIdFromUrl(String url) {
        if (!url.startsWith("javascript:")) {
            Uri uri = Uri.parse(url);
            BlobDescriptor bd = BlobDescriptor.fromUri(uri);
            if (bd != null) {
                currentSlobId = bd.slobId;
                // Try format-agnostic URI first, fall back to slob-specific
                currentSlobUri = SlobHelper.getInstance().getDictionaryUri(currentSlobId);
                if (currentSlobUri == null) {
                    currentSlobUri = SlobHelper.getInstance().getSlobUri(currentSlobId);
                }
                loadAvailableStylesPref();
            } else {
                currentSlobId = null;
                currentSlobUri = null;
            }
            if (Log.isLoggable(TAG, Log.DEBUG)) {
                Log.d(TAG, String.format("currentSlobId set from url %s to %s, uri %s",
                        url, currentSlobId, currentSlobUri));
            }
        }
    }

    @Override
    public void destroy() {
        super.destroy();
        timer.cancel();
        audioPlayer.release();
    }

    public class WebViewClient extends WebViewClientCompat {
        private final byte[] EMPTY_BYTE = new byte[0];

        private final Map<String, List<Long>> times = new HashMap<>();

        @Override
        public void onReceivedError(@NonNull WebView view, @NonNull WebResourceRequest request, @NonNull WebResourceErrorCompat error) {
            super.onReceivedError(view, request, error);
            Log.e(TAG, "error while loading article resource: " + request.getUrl() +": " + error.getDescription() );

        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            Log.d(TAG, "onPageStarted: " + url);
            if (url.startsWith("about:")) {
                return;
            }
            List<Long> tsList = times.get(url);
            if (tsList != null) {
                Log.d(TAG, "onPageStarted: already ready seen " + url);
                tsList.add(System.currentTimeMillis());
            } else {
                tsList = new ArrayList<>();
                times.put(url, tsList);
                tsList.add(System.currentTimeMillis());
                view.loadUrl("javascript:" + StyleJsUtils.getStyleSwitcherJs());
                applyStylePref();
//                try {
//                    timer.schedule(applyStylePref, 0, 20);
//                } catch (IllegalStateException ex) {
//                    Log.w(TAG, "Failed to schedule applyStylePref in view " + view.getId(), ex);
//                }
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            Log.d(TAG, "onPageFinished: " + url);
            if (url.startsWith("about:")) {
                return;
            }
            List<Long> tsList = times.get(url);
            if (tsList != null) {
                long ts = tsList.remove(tsList.size() - 1);
                Log.d(TAG, "onPageFinished: finished: " + url + " in " + (System.currentTimeMillis() - ts));
                if (tsList.isEmpty()) {
                    Log.d(TAG, "onPageFinished: really done with " + url);
                    times.remove(url);
                    applyStylePref.cancel();
                }
            } else {
                Log.w(TAG, "onPageFinished: Unexpected page finished event for " + url);
            }
            view.loadUrl("javascript:" + StyleJsUtils.getStyleSwitcherJs() + ";$SLOB.setStyleTitles($styleSwitcher.getTitles())");
            applyStylePref();
            if (view.getSettings().getJavaScriptEnabled()) {
                view.evaluateJavascript(COLLAPSIBLE_SECTIONS_SCRIPT, null);
            }
            view.setVisibility(WebView.VISIBLE);
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            super.doUpdateVisitedHistory(view, url, isReload);
            if (onHistoryChangedListener != null) {
                onHistoryChangedListener.run();
            }
        }

        @Nullable
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (uri.isRelative()) {
                return null;
            }
            String host = uri.getHost();
            if (host == null || host.toLowerCase(Locale.ROOT).equals(LOCALHOST)) {
                return null;
            }
            if (allowRemoteContent()) {
                return null;
            }
            return new WebResourceResponse("text/plain", "UTF-8", new ByteArrayInputStream(EMPTY_BYTE));
        }

        @Override
        public boolean shouldOverrideUrlLoading(@NonNull WebView view, @NonNull WebResourceRequest request) {
            Uri uri = request.getUrl();
            Log.d(TAG, String.format("shouldOverrideUrlLoading: %s (current %s)", uri, view.getUrl()));
            String scheme = uri.getScheme();
            String host = uri.getHost();

            if (isExternal(uri)) {
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, uri);
                getContext().startActivity(browserIntent);
                return true;
            }

            String fragment = uri.getFragment();
            if (fragment != null) {
                Uri current = Uri.parse(view.getUrl());
                Log.d(TAG, "shouldOverrideUrlLoading URL with fragment: " + uri);
                if (scheme.equals(current.getScheme()) &&
                        host.equals(current.getHost()) &&
                        uri.getPort() == current.getPort() &&
                        uri.getPath().equals(current.getPath())) {
                    Log.d(TAG, "NOT overriding loading of same page link " + uri);
                    return false;
                }
            }

            if (scheme.equals("http") && host.equals(LOCALHOST) && uri.getQueryParameter("blob") == null) {
                Intent intent = new Intent(getContext(), ArticleCollectionActivity.class);
                intent.setData(uri);
                getContext().startActivity(intent);
                Log.d(TAG, "Overriding loading of " + uri);
                return true;
            }
            Log.d(TAG, "NOT overriding loading of " + uri);
            return false;
        }
    }
}

package com.slevelcc.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Message;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class MainActivity extends Activity {
    private static final String TAG = "slevelcc";
    private static final String HOME_URL = "https://slevelcc.github.io/slevelcc/";
    private static final String[] SITE_HOSTS = {"slevelcc.github.io", "slevelcc.com", "www.slevelcc.com"};
    private static final String PREFS = "slevelcc_learning";
    private static final String BOOKMARKS = "bookmarks";
    private static final String PROGRESS = "progress";
    private static final String TOTAL_LESSONS = "total_lessons";
    private static final int INK = Color.rgb(23, 21, 44);
    private static final int PURPLE = Color.rgb(108, 99, 255);
    private static final int PAPER = Color.rgb(247, 245, 239);
    private static final int MUTED = Color.rgb(119, 115, 142);

    private WebView webView;
    private FrameLayout contentFrame;
    private LinearLayout nativePanel;
    private LinearLayout navigation;
    private SharedPreferences preferences;
    private boolean pendingOfflineSave;
    private String currentScreen = "read";
    private String offlineStatus = "पाठ ऑफलाइन सेव करने के लिए बटन दबाएँ।";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        Window window = getWindow();
        window.setStatusBarColor(INK);
        window.setNavigationBarColor(INK);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(PAPER);

        contentFrame = new FrameLayout(this);
        root.addView(contentFrame, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        webView = new WebView(this);
        webView.setBackgroundColor(PAPER);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(true);
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView popup = new WebView(MainActivity.this);
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView popupView, WebResourceRequest request) {
                        openExternal(request.getUrl());
                        popupView.destroy();
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("https".equals(uri.getScheme()) && isSiteHost(uri.getHost())) return false;
                openExternal(uri);
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (!isSiteUrl(url)) return;
                if (isLessonUrl(url)) recordLesson(url, view.getTitle());
                if (isHomeUrl(url)) refreshLessonCount();
                updateNavigation();
                if (pendingOfflineSave && isHomeUrl(url)) cacheLessonsForOffline();
            }
        });
        contentFrame.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        ScrollView panelScroll = new ScrollView(this);
        panelScroll.setFillViewport(true);
        nativePanel = new LinearLayout(this);
        nativePanel.setOrientation(LinearLayout.VERTICAL);
        nativePanel.setBackgroundColor(PAPER);
        panelScroll.addView(nativePanel);
        panelScroll.setVisibility(android.view.View.GONE);
        contentFrame.addView(panelScroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        navigation = new LinearLayout(this);
        navigation.setOrientation(LinearLayout.HORIZONTAL);
        navigation.setPadding(dp(4), dp(6), dp(4), dp(6));
        navigation.setBackgroundColor(Color.WHITE);
        addNavigationButton("पाठ", "read", "⌂");
        addNavigationButton("सहेजें", "save", "☆");
        addNavigationButton("बुकमार्क", "bookmarks", "★");
        addNavigationButton("प्रगति", "progress", "◔");
        addNavigationButton("ऑफलाइन", "offline", "↓");
        root.addView(navigation, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(62)));
        setContentView(root);

        if (savedInstanceState == null) {
            webView.loadUrl(HOME_URL);
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    private boolean isSiteHost(String host) {
        if (host == null) return false;
        for (String siteHost : SITE_HOSTS) {
            if (siteHost.equalsIgnoreCase(host)) return true;
        }
        return false;
    }

    private boolean isSiteUrl(String value) {
        Uri uri = Uri.parse(value);
        return "https".equals(uri.getScheme()) && isSiteHost(uri.getHost());
    }

    private boolean isHomeUrl(String value) {
        String path = Uri.parse(value).getPath();
        return path == null || path.endsWith("/") || path.endsWith("/index.html");
    }

    private boolean isLessonUrl(String value) {
        String path = Uri.parse(value).getPath();
        return path != null && path.endsWith(".html") && !isHomeUrl(value);
    }

    private void addNavigationButton(String label, String screen, String icon) {
        TextView button = new TextView(this);
        button.setGravity(Gravity.CENTER);
        button.setText(icon + "\n" + label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(MUTED);
        button.setContentDescription(label);
        button.setOnClickListener(view -> {
            if ("save".equals(screen)) {
                toggleCurrentBookmark();
            } else if ("read".equals(screen)) {
                showScreen("read");
            } else {
                showScreen(screen);
            }
        });
        navigation.addView(button, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
        button.setTag(screen);
    }

    private void updateNavigation() {
        if (navigation == null) return;
        for (int i = 0; i < navigation.getChildCount(); i++) {
            TextView button = (TextView) navigation.getChildAt(i);
            String screen = (String) button.getTag();
            boolean selected = screen.equals(currentScreen);
            if ("save".equals(screen)) {
                selected = isLessonUrl(webView.getUrl()) && isCurrentBookmarked();
            }
            button.setTextColor(selected ? PURPLE : MUTED);
        }
    }

    private void showScreen(String screen) {
        currentScreen = screen;
        boolean showWeb = "read".equals(screen);
        webView.setVisibility(showWeb ? android.view.View.VISIBLE : android.view.View.GONE);
        View panelScroll = (View) nativePanel.getParent();
        panelScroll.setVisibility(showWeb ? android.view.View.GONE : android.view.View.VISIBLE);
        if (!showWeb) {
            nativePanel.removeAllViews();
            if ("bookmarks".equals(screen)) renderBookmarks();
            else if ("progress".equals(screen)) renderProgress();
            else if ("offline".equals(screen)) renderOffline();
        }
        updateNavigation();
    }

    private void toggleCurrentBookmark() {
        String url = webView.getUrl();
        if (url == null || !isLessonUrl(url)) {
            Toast.makeText(this, "पहले कोई पाठ खोलें, फिर उसे सहेजें।", Toast.LENGTH_SHORT).show();
            return;
        }
        JSONObject bookmarks = readObject(BOOKMARKS);
        if (bookmarks.has(url)) {
            bookmarks.remove(url);
            writeObject(BOOKMARKS, bookmarks);
            Toast.makeText(this, "बुकमार्क हटाया गया।", Toast.LENGTH_SHORT).show();
        } else {
            try {
                bookmarks.put(url, safeTitle(webView.getTitle(), url));
            } catch (JSONException exception) {
                Log.e(TAG, "बुकमार्क सहेजा नहीं जा सका।", exception);
                Toast.makeText(this, "बुकमार्क सहेजने में समस्या हुई।", Toast.LENGTH_SHORT).show();
                return;
            }
            writeObject(BOOKMARKS, bookmarks);
            Toast.makeText(this, "पाठ बुकमार्क में सहेजा गया।", Toast.LENGTH_SHORT).show();
        }
        updateNavigation();
        if ("bookmarks".equals(currentScreen)) renderBookmarks();
    }

    private boolean isCurrentBookmarked() {
        String url = webView.getUrl();
        return url != null && readObject(BOOKMARKS).has(url);
    }

    private void recordLesson(String url, String title) {
        JSONObject progress = readObject(PROGRESS);
        try {
            JSONObject item = progress.optJSONObject(url);
            if (item == null) item = new JSONObject();
            item.put("title", safeTitle(title, url));
            item.put("lastOpened", System.currentTimeMillis());
            progress.put(url, item);
            writeObject(PROGRESS, progress);
        } catch (JSONException exception) {
            Log.e(TAG, "पढ़ाई की प्रगति सहेजी नहीं जा सकी।", exception);
            Toast.makeText(this, "पढ़ाई की प्रगति सहेजने में समस्या हुई।", Toast.LENGTH_SHORT).show();
        }
    }

    private JSONObject readObject(String key) {
        String value = preferences.getString(key, "{}");
        try {
            return new JSONObject(value);
        } catch (JSONException exception) {
            Log.e(TAG, "सहेजा हुआ ऐप डेटा पढ़ा नहीं जा सका: " + key, exception);
            Toast.makeText(this, "सहेजा हुआ डेटा पढ़ने में समस्या हुई।", Toast.LENGTH_SHORT).show();
            return new JSONObject();
        }
    }

    private void writeObject(String key, JSONObject value) {
        if (!preferences.edit().putString(key, value.toString()).commit()) {
            Log.e(TAG, "ऐप डेटा डिस्क पर सहेजने में विफल: " + key);
            Toast.makeText(this, "डेटा सहेजा नहीं जा सका।", Toast.LENGTH_SHORT).show();
        }
    }

    private String safeTitle(String title, String url) {
        if (title != null && !title.trim().isEmpty()) return title.trim();
        String path = Uri.parse(url).getLastPathSegment();
        return path == null ? "पाठ" : Uri.decode(path).replace(".html", "").replace('_', ' ');
    }

    private List<Entry> readEntries(String key) {
        JSONObject data = readObject(key);
        List<Entry> entries = new ArrayList<>();
        Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String url = keys.next();
            Object value = data.opt(url);
            String title;
            long opened = 0;
            if (value instanceof JSONObject) {
                JSONObject item = (JSONObject) value;
                title = item.optString("title", safeTitle(null, url));
                opened = item.optLong("lastOpened", 0);
            } else {
                title = value == null ? safeTitle(null, url) : value.toString();
            }
            entries.add(new Entry(url, title, opened));
        }
        entries.sort((a, b) -> Long.compare(b.lastOpened, a.lastOpened));
        return entries;
    }

    private void refreshLessonCount() {
        String script =
                "(async()=>{" +
                "for(let i=0;i<40;i++){" +
                "const count=document.querySelectorAll('.topic-card').length;" +
                "if(count)return count;" +
                "await new Promise(resolve=>setTimeout(resolve,500));" +
                "}return 0})()";
        webView.evaluateJavascript(script, value -> {
            try {
                int count = Integer.parseInt(value);
                if (count > 0) {
                    preferences.edit().putInt(TOTAL_LESSONS, count).apply();
                    if ("progress".equals(currentScreen)) renderProgress();
                }
            } catch (NumberFormatException exception) {
                Log.w(TAG, "टॉपिक सूची से पाठों की संख्या नहीं मिल सकी: " + value, exception);
            }
        });
    }

    private void renderBookmarks() {
        addPanelTitle("मेरे बुकमार्क", "जिन पाठों को सहेजा है, उन्हें यहाँ से फिर खोलें।");
        List<Entry> entries = readEntries(BOOKMARKS);
        if (entries.isEmpty()) {
            addMessage("अभी कोई बुकमार्क नहीं।\nपाठ पढ़ते समय नीचे ☆ सहेजें दबाएँ।");
            return;
        }
        for (Entry entry : entries) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(8), dp(8), dp(8));
            row.setBackground(cardBackground());
            LinearLayout.LayoutParams rowParams = panelItemParams();
            nativePanel.addView(row, rowParams);

            TextView title = new TextView(this);
            title.setText(entry.title);
            title.setTextColor(INK);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            title.setPadding(0, dp(8), dp(8), dp(8));
            title.setOnClickListener(view -> openLesson(entry.url));
            row.addView(title, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));

            Button remove = smallButton("हटाएँ");
            remove.setOnClickListener(view -> {
                JSONObject bookmarks = readObject(BOOKMARKS);
                bookmarks.remove(entry.url);
                writeObject(BOOKMARKS, bookmarks);
                renderBookmarks();
                updateNavigation();
            });
            row.addView(remove);
        }
    }

    private void renderProgress() {
        List<Entry> entries = readEntries(PROGRESS);
        int total = Math.max(preferences.getInt(TOTAL_LESSONS, 40), entries.size());
        int percent = total == 0 ? 0 : Math.min(100, entries.size() * 100 / total);
        addPanelTitle("मेरी पढ़ाई", "कितने अलग-अलग पाठ आपने खोले हैं, यह डिवाइस पर सेव रहता है।");

        TextView count = new TextView(this);
        count.setText(entries.size() + " / " + total + " पाठ खोले");
        count.setTextColor(INK);
        count.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        count.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        nativePanel.addView(count, panelItemParams());

        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(percent);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(PURPLE));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(226, 223, 239)));
        nativePanel.addView(bar, panelItemParams());

        TextView percentage = new TextView(this);
        percentage.setText(percent + "% पाठ देखे");
        percentage.setTextColor(MUTED);
        percentage.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        nativePanel.addView(percentage, panelItemParams());

        addSectionTitle("हाल में पढ़े");
        if (entries.isEmpty()) {
            addMessage("अभी तक कोई पाठ नहीं खोला। पाठ खोलते ही आपकी प्रगति यहाँ दिखेगी।");
            return;
        }
        for (Entry entry : entries) {
            addLessonRow(entry.title, entry.url, "पढ़ें");
        }

        Button reset = smallButton("प्रगति रीसेट करें");
        reset.setOnClickListener(view -> {
            if (!preferences.edit().remove(PROGRESS).commit()) {
                Log.e(TAG, "पढ़ाई की प्रगति रीसेट नहीं हो सकी।");
                Toast.makeText(this, "प्रगति रीसेट नहीं हो सकी।", Toast.LENGTH_SHORT).show();
                return;
            }
            renderProgress();
        });
        nativePanel.addView(reset, panelItemParams());
    }

    private void renderOffline() {
        addPanelTitle("ऑफलाइन पाठ", "पाठों को पहले से सेव करें, ताकि इंटरनेट न होने पर भी पढ़ सकें।");
        addMessage(offlineStatus);
        Button download = smallButton(pendingOfflineSave ? "पाठ सेव हो रहे हैं…" : "सभी पाठ डाउनलोड / अपडेट करें");
        download.setEnabled(!pendingOfflineSave);
        download.setOnClickListener(view -> beginOfflineSave());
        nativePanel.addView(download, panelItemParams());
        addMessage("वीडियो और कुछ बाहरी सूत्र/फ़ॉन्ट के लिए इंटरनेट चाहिए। ऑफलाइन cache इसी ऐप में रखा जाता है।");
    }

    private void beginOfflineSave() {
        pendingOfflineSave = true;
        offlineStatus = "पाठों की सूची खोली जा रही है…";
        renderOffline();
        if (isHomeUrl(webView.getUrl() == null ? HOME_URL : webView.getUrl())) {
            cacheLessonsForOffline();
        } else {
            webView.loadUrl(HOME_URL);
        }
    }

    private void cacheLessonsForOffline() {
        String script =
                "(async()=>{" +
                "try{" +
                "let urls=[];" +
                "for(let i=0;i<60&&!urls.length;i++){" +
                "urls=Array.from(document.querySelectorAll('.topic-card')).map(a=>a.href);" +
                "if(!urls.length)await new Promise(resolve=>setTimeout(resolve,500));" +
                "}" +
                "if(!urls.length)return {error:'पाठों की सूची नहीं मिली।'};" +
                "const registration=await navigator.serviceWorker.ready;" +
                "if(!registration.active)return {error:'ऑफलाइन सेवा शुरू नहीं हुई।'};" +
                "return await new Promise(resolve=>{" +
                "const channel=new MessageChannel();let finished=false;" +
                "const done=value=>{if(finished)return;finished=true;clearTimeout(timer);resolve(value)};" +
                "const timer=setTimeout(async()=>{" +
                "try{const matches=await Promise.all(urls.map(url=>caches.match(url)));" +
                "const cached=matches.filter(Boolean).length;" +
                "done({total:urls.length,cached,failed:urls.length-cached});" +
                "}catch(error){done({error:'ऑफलाइन स्थिति जाँची नहीं जा सकी: '+String(error)})}" +
                "},30000);" +
                "channel.port1.onmessage=event=>done(event.data);" +
                "registration.active.postMessage({type:'CACHE_LESSONS',urls},[channel.port2]);" +
                "});" +
                "}catch(error){return {error:String(error)}}})()";
        webView.evaluateJavascript(script, result -> {
            pendingOfflineSave = false;
            try {
                Object decoded = new JSONTokener(result == null ? "null" : result).nextValue();
                if (!(decoded instanceof JSONObject)) throw new JSONException("डाउनलोड स्थिति का जवाब गलत है।");
                JSONObject response = (JSONObject) decoded;
                if (response.has("error")) {
                    offlineStatus = response.optString("error");
                    Toast.makeText(this, offlineStatus, Toast.LENGTH_LONG).show();
                } else {
                    int cached = response.optInt("cached", 0);
                    int total = response.optInt("total", 0);
                    int failed = response.optInt("failed", Math.max(0, total - cached));
                    offlineStatus = cached + " / " + total + " पाठ ऑफलाइन सेव हैं।";
                    if (failed > 0) offlineStatus += " " + failed + " पाठ सेव नहीं हुए—फिर कोशिश करें।";
                    Toast.makeText(this, offlineStatus, Toast.LENGTH_LONG).show();
                }
            } catch (JSONException exception) {
                Log.e(TAG, "ऑफलाइन डाउनलोड का जवाब पढ़ा नहीं जा सका: " + result, exception);
                offlineStatus = "डाउनलोड की स्थिति नहीं पढ़ी जा सकी। फिर कोशिश करें।";
                Toast.makeText(this, offlineStatus, Toast.LENGTH_LONG).show();
            }
            if ("offline".equals(currentScreen)) renderOffline();
        });
    }

    private void addPanelTitle(String title, String subtitle) {
        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(INK);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        nativePanel.addView(heading, panelItemParams());
        TextView description = new TextView(this);
        description.setText(subtitle);
        description.setTextColor(MUTED);
        description.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        description.setPadding(0, 0, 0, dp(6));
        nativePanel.addView(description, panelItemParams());
    }

    private void addSectionTitle(String title) {
        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(INK);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        nativePanel.addView(heading, panelItemParams());
    }

    private void addMessage(String message) {
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(MUTED);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        text.setPadding(dp(15), dp(14), dp(15), dp(14));
        text.setBackground(cardBackground());
        nativePanel.addView(text, panelItemParams());
    }

    private void addLessonRow(String title, String url, String action) {
        TextView row = new TextView(this);
        row.setText(title + "   → " + action);
        row.setTextColor(INK);
        row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        row.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.setPadding(dp(14), dp(16), dp(14), dp(16));
        row.setBackground(cardBackground());
        row.setOnClickListener(view -> openLesson(url));
        nativePanel.addView(row, panelItemParams());
    }

    private Button smallButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setAllCaps(false);
        button.setBackground(buttonBackground());
        return button;
    }

    private GradientDrawable cardBackground() {
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dp(14));
        background.setStroke(dp(1), Color.rgb(232, 228, 217));
        return background;
    }

    private GradientDrawable buttonBackground() {
        GradientDrawable background = new GradientDrawable();
        background.setColor(PURPLE);
        background.setCornerRadius(dp(12));
        return background;
    }

    private LinearLayout.LayoutParams panelItemParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(16), dp(7), dp(16), dp(7));
        return params;
    }

    private void openLesson(String url) {
        if (!isSiteUrl(url)) {
            Toast.makeText(this, "यह पाठ slevelcc वेबसाइट का नहीं है।", Toast.LENGTH_SHORT).show();
            return;
        }
        currentScreen = "read";
        ((View) nativePanel.getParent()).setVisibility(android.view.View.GONE);
        webView.setVisibility(android.view.View.VISIBLE);
        webView.loadUrl(url);
        updateNavigation();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void openExternal(Uri uri) {
        String scheme = uri.getScheme();
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            Toast.makeText(this, "यह लिंक इस ऐप में नहीं खोला जा सकता।", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, "इस लिंक को खोलने के लिए कोई ऐप उपलब्ध नहीं है।", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (!"read".equals(currentScreen)) {
            showScreen("read");
        } else if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
        }
        super.onDestroy();
    }

    private static final class Entry {
        final String url;
        final String title;
        final long lastOpened;

        Entry(String url, String title, long lastOpened) {
            this.url = url;
            this.title = title;
            this.lastOpened = lastOpened;
        }
    }
}

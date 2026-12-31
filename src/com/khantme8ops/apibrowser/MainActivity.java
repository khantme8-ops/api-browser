package com.khantme8ops.apibrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.FrameLayout;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Switch;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Outline;
import android.view.ViewOutlineProvider;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.Proxy;
import java.net.InetSocketAddress;
import java.net.Authenticator;
import java.net.PasswordAuthentication;
import android.text.InputType;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import org.json.JSONArray;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    static class Req {
        String method = "?";
        String url = "";
        String type = "api"; // api | resource
        int status = 0;
        String payload = "";
        String response = "";
    }

    // Dark developer theme
    private static final int BG = Color.parseColor("#010409");
    private static final int PANEL = Color.parseColor("#161b22");
    private static final int CARD = Color.parseColor("#0d1117");
    private static final int BORDER = Color.parseColor("#21262d");
    private static final int GREEN = Color.parseColor("#238636");
    private static final int GREEN_TXT = Color.parseColor("#3fb950");
    private static final int BLUE_TXT = Color.parseColor("#58a6ff");
    private static final int RED_TXT = Color.parseColor("#f85149");
    private static final int TXT = Color.parseColor("#e6edf3");
    private static final int MUTED = Color.parseColor("#7d8590");

    private WebView web;
    private EditText address;
    private ListView list;
    private TextView badge;
    private Button chipApi;
    private Button chipAll;
    private final List<Req> all = new ArrayList<>();
    private final List<Req> shown = new ArrayList<>();
    private ArrayAdapter<Req> adapter;
    private boolean apiOnly = true;
    private LinearLayout websiteScreen;
    private ScrollView apkScreen;
    private Button navWeb;
    private Button navApk;
    private Button navHistory;
    private ScrollView historyScreen;
    private ScrollView settingsScreen;
    private LinearLayout historyList;
    private int currentTab = 0;
    private SharedPreferences prefs;
    private boolean desktopUa = true;
    private boolean saveHistory = true;
    private int previewLen = 2000;
    private boolean proxyEnabled = false;
    private String proxyType = "HTTP";
    private String proxyHost = "";
    private int proxyPort = 0;
    private String proxyUser = "";
    private String proxyPass = "";
    private TextView proxyChip;
    private static final String DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";
    private TextView apkStatus;
    private LinearLayout apkResults;
    private EditText apkFilter;
    private ApkAnalyzer.Result apkResult;
    private static final int PICK_APK = 42;

    private static final String HOOK_JS =
        "(function(){if(window.__apiHooked)return;window.__apiHooked=true;" +
        "function send(o){try{ApiBridge.report(JSON.stringify(o));}catch(e){}}" +
        "function trunc(s){if(!s)return '';s=String(s);var L=window.__apiPreviewLen||2000;return s.length>L?s.substring(0,L):s;}" +
        "var of=window.fetch;" +
        "if(of){window.fetch=function(input,init){" +
        "var url=(typeof input==='string')?input:(input&&input.url)||'';" +
        "var method=(init&&init.method)||(input&&input.method)||'GET';" +
        "var body=(init&&init.body)?String(init.body):'';" +
        "var p=of.apply(this,arguments);" +
        "p.then(function(res){try{var c=res.clone();c.text().then(function(t){" +
        "send({method:method,url:url,status:res.status,payload:trunc(body),response:trunc(t)});" +
        "}).catch(function(){send({method:method,url:url,status:res.status,payload:trunc(body),response:''});});" +
        "}catch(e){send({method:method,url:url,status:res.status,payload:trunc(body),response:''});}" +
        "}).catch(function(e){send({method:method,url:url,status:0,payload:trunc(body),response:'Error: '+e});});" +
        "return p;};}" +
        "var XO=XMLHttpRequest.prototype.open,XS=XMLHttpRequest.prototype.send;" +
        "XMLHttpRequest.prototype.open=function(m,u){this.__m=m;this.__u=u;return XO.apply(this,arguments);};" +
        "XMLHttpRequest.prototype.send=function(body){var x=this;" +
        "x.addEventListener('loadend',function(){var t='';try{t=x.responseText||'';}catch(e){}" +
        "send({method:x.__m||'GET',url:x.__u||'',status:x.status,payload:trunc(body?String(body):''),response:trunc(t)});});" +
        "return XS.apply(this,arguments);};" +
        "})();";

    // Detailed Burmese explanation — see ApiExplainer.
    static String purposeLabel(String method, String url, String payload) {
        return ApiExplainer.shortLabel(method, url, payload);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != 0) d.setStroke(Math.max(1, dp(1)), stroke);
        return d;
    }

    private GradientDrawable gradient() {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{GREEN, Color.parseColor("#2ea043")});
        d.setCornerRadius(dp(14));
        return d;
    }

    private void fadeIn(View v) {
        v.setAlpha(0f);
        v.setTranslationY(dp(8));
        v.animate().alpha(1f).translationY(0f).setDuration(220).start();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        desktopUa = prefs.getBoolean("desktopUa", true);
        apiOnly = prefs.getBoolean("apiOnlyDefault", true);
        saveHistory = prefs.getBoolean("saveHistory", true);
        previewLen = prefs.getInt("previewLen", 2000);
        proxyEnabled = prefs.getBoolean("proxyEnabled", false);
        proxyType = prefs.getString("proxyType", "HTTP");
        proxyHost = prefs.getString("proxyHost", "");
        proxyPort = prefs.getInt("proxyPort", 0);
        proxyUser = prefs.getString("proxyUser", "");
        proxyPass = prefs.getString("proxyPass", "");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        websiteScreen = root;

        // ---- Header ----
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(10), dp(2));
        TextView logo = new TextView(this);
        logo.setText("⚡");
        logo.setTextSize(19);
        logo.setGravity(Gravity.CENTER);
        GradientDrawable logoBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{GREEN, Color.parseColor("#2ea043")});
        logoBg.setCornerRadius(dp(11));
        logo.setBackground(logoBg);
        header.addView(logo, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tiLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tiLp.setMargins(dp(10), 0, 0, 0);
        TextView appName = new TextView(this);
        appName.setText("API Browser");
        appName.setTextColor(TXT);
        appName.setTextSize(16);
        appName.setTypeface(Typeface.DEFAULT_BOLD);
        titles.addView(appName);
        TextView sub = new TextView(this);
        sub.setText("Network tab ပါတဲ့ browser");
        sub.setTextColor(MUTED);
        sub.setTextSize(11);
        titles.addView(sub);
        header.addView(titles, tiLp);
        proxyChip = new TextView(this);
        proxyChip.setText("🛡️ Proxy");
        proxyChip.setTextColor(GREEN_TXT);
        proxyChip.setTextSize(11);
        proxyChip.setTypeface(Typeface.DEFAULT_BOLD);
        proxyChip.setBackground(rounded(Color.parseColor("#12261a"), GREEN, 999));
        proxyChip.setPadding(dp(10), dp(5), dp(10), dp(5));
        proxyChip.setVisibility(proxyEnabled && !proxyHost.isEmpty() && proxyPort > 0
                ? View.VISIBLE : View.GONE);
        header.addView(proxyChip);
        Button gear = new Button(this);
        gear.setText("⚙️");
        gear.setTextSize(19);
        gear.setAllCaps(false);
        gear.setBackgroundColor(Color.TRANSPARENT);
        gear.setPadding(dp(8), dp(6), dp(8), dp(6));
        gear.setMinWidth(0);
        gear.setMinimumWidth(0);
        gear.setOnClickListener(v -> showTab(3));
        header.addView(gear);
        root.addView(header);

        // ---- Address bar ----
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(10), dp(10), dp(10));

        top.addView(navButton("‹", v -> { if (web.canGoBack()) web.goBack(); }));
        top.addView(navButton("›", v -> { if (web.canGoForward()) web.goForward(); }));
        top.addView(navButton("⟳", v -> web.reload()));

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(rounded(CARD, BORDER, 14));
        pill.setPadding(dp(12), 0, dp(8), 0);
        TextView lock = new TextView(this);
        lock.setText("🔒");
        lock.setTextSize(12);
        pill.addView(lock);
        address = new EditText(this);
        address.setText("music.youtube.com");
        address.setSingleLine(true);
        address.setTextSize(14);
        address.setTextColor(TXT);
        address.setHintTextColor(MUTED);
        address.setHint("website လိပ်စာ ရိုက်ပါ");
        address.setBackgroundColor(Color.TRANSPARENT);
        address.setPadding(dp(6), dp(9), dp(4), dp(9));
        address.setOnEditorActionListener((v, actionId, event) -> { loadAddress(); return true; });
        pill.addView(address, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pillLp.setMargins(dp(4), 0, dp(8), 0);
        top.addView(pill, pillLp);

        Button go = new Button(this);
        go.setText("သွားမယ်");
        go.setTextColor(Color.WHITE);
        go.setTextSize(13);
        go.setTypeface(Typeface.DEFAULT_BOLD);
        go.setAllCaps(false);
        go.setBackground(gradient());
        go.setPadding(dp(16), dp(9), dp(16), dp(9));
        go.setOnClickListener(v -> loadAddress());
        top.addView(go);
        root.addView(top);

        // ---- WebView ----
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        if (desktopUa) s.setUserAgentString(DESKTOP_UA);
        web.addJavascriptInterface(new Bridge(), "ApiBridge");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                address.setText(url);
                inject();
            }
            @Override
            public void onPageFinished(WebView view, String url) {
                address.setText(url);
                inject();
            }
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (!url.startsWith("data:") && !url.startsWith("blob:")) {
                    Req r = new Req();
                    r.method = request.getMethod();
                    r.url = url;
                    r.type = "resource";
                    addReq(r);
                }
                return null;
            }
        });
        FrameLayout webCard = new FrameLayout(this);
        webCard.setBackground(rounded(CARD, BORDER, 18));
        webCard.setClipToOutline(true);
        webCard.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(18));
            }
        });
        webCard.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams wcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        wcLp.setMargins(dp(14), dp(2), dp(14), dp(10));
        root.addView(webCard, wcLp);

        // ---- Network panel ----
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(rounded(CARD, BORDER, 18));
        panel.setClipToOutline(true);
        panel.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(18));
            }
        });

        View handle = new View(this);
        handle.setBackground(rounded(BORDER, 0, 99));
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(dp(40), dp(4));
        hLp.gravity = Gravity.CENTER_HORIZONTAL;
        hLp.setMargins(0, dp(8), 0, dp(2));
        panel.addView(handle, hLp);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(14), dp(6), dp(10), dp(6));
        View dot = new View(this);
        dot.setBackground(rounded(GREEN_TXT, 0, 99));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotLp.setMargins(0, 0, dp(8), 0);
        head.addView(dot, dotLp);
        TextView title = new TextView(this);
        title.setText("Network");
        title.setTextColor(TXT);
        title.setTextSize(14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title);
        badge = new TextView(this);
        badge.setText("0");
        badge.setTextColor(Color.WHITE);
        badge.setTextSize(11);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setBackground(rounded(GREEN, 0, 999));
        badge.setPadding(dp(8), dp(1), dp(8), dp(1));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.setMargins(dp(8), 0, 0, 0);
        head.addView(badge, bLp);

        View spacer = new View(this);
        head.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        chipApi = chip("API ပဲ", apiOnly);
        chipApi.setOnClickListener(v -> setFilter(true));
        head.addView(chipApi);
        chipAll = chip("အားလုံး", !apiOnly);
        chipAll.setOnClickListener(v -> setFilter(false));
        head.addView(chipAll);
        Button clear = new Button(this);
        clear.setText("ရှင်းမယ်");
        clear.setTextColor(MUTED);
        clear.setTextSize(12);
        clear.setAllCaps(false);
        clear.setBackgroundColor(Color.TRANSPARENT);
        clear.setPadding(dp(6), dp(4), dp(6), dp(4));
        clear.setOnClickListener(v -> { all.clear(); refresh(); });
        head.addView(clear);
        panel.addView(head);

        list = new ListView(this);
        list.setBackgroundColor(Color.TRANSPARENT);
        list.setDivider(null);
        list.setDividerHeight(0);
        adapter = new ArrayAdapter<Req>(this, 0, shown) {
            @Override
            public View getView(int pos, View convert, ViewGroup parent) {
                return rowView(shown.get(pos));
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, pos, id) -> showDetail(shown.get(pos)));
        int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.30);
        panel.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h));
        LinearLayout.LayoutParams panelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        panelLp.setMargins(dp(14), 0, dp(14), dp(12));
        root.addView(panel, panelLp);

        // ---- Outer layout: screens + bottom navigation ----
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(BG);
        FrameLayout container = new FrameLayout(this);
        container.addView(websiteScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        apkScreen = buildApkScreen();
        apkScreen.setVisibility(View.GONE);
        container.addView(apkScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        historyScreen = buildHistoryScreen();
        historyScreen.setVisibility(View.GONE);
        container.addView(historyScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        settingsScreen = buildSettingsScreen();
        settingsScreen.setVisibility(View.GONE);
        container.addView(settingsScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        outer.addView(container, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(buildBottomNav());
        setContentView(outer);
        loadAddress();
    }

    private Button navButton(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(MUTED);
        b.setTextSize(18);
        b.setAllCaps(false);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setPadding(dp(6), dp(4), dp(6), dp(4));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(click);
        return b;
    }

    private Button chip(String text, boolean on) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setPadding(dp(12), dp(5), dp(12), dp(5));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), 0, 0, 0);
        b.setLayoutParams(lp);
        styleChip(b, on);
        return b;
    }

    private void styleChip(Button b, boolean on) {
        if (on) {
            b.setBackground(rounded(Color.parseColor("#1f6feb"), Color.parseColor("#1f6feb"), 999));
            b.setTextColor(Color.WHITE);
        } else {
            b.setBackground(rounded(PANEL, BORDER, 999));
            b.setTextColor(TXT);
        }
    }

    private void setFilter(boolean api) {
        apiOnly = api;
        styleChip(chipApi, api);
        styleChip(chipAll, !api);
        refresh();
    }

    private View rowView(Req r) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(9), dp(14), dp(9));
        row.setBackgroundColor(Color.TRANSPARENT);

        boolean error = r.status >= 400;
        TextView method = new TextView(this);
        method.setText(r.method == null ? "?" : r.method.toUpperCase(Locale.US));
        method.setTextSize(10.5f);
        method.setTypeface(Typeface.DEFAULT_BOLD);
        int mColor;
        int mBg;
        if (error) {
            mColor = RED_TXT; mBg = Color.parseColor("#3d1d1d");
        } else if ("POST".equalsIgnoreCase(r.method)) {
            mColor = BLUE_TXT; mBg = Color.parseColor("#12283f");
        } else if ("GET".equalsIgnoreCase(r.method)) {
            mColor = GREEN_TXT; mBg = Color.parseColor("#12351f");
        } else {
            mColor = RED_TXT; mBg = Color.parseColor("#3d1d1d");
        }
        method.setTextColor(mColor);
        method.setBackground(rounded(mBg, 0, 6));
        method.setPadding(dp(7), dp(3), dp(7), dp(3));
        row.addView(method);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMargins(dp(10), 0, dp(8), 0);
        TextView urlTv = new TextView(this);
        urlTv.setText(displayUrl(r.url));
        urlTv.setTextColor(TXT);
        urlTv.setTextSize(12);
        urlTv.setTypeface(Typeface.MONOSPACE);
        urlTv.setSingleLine(true);
        urlTv.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(urlTv);
        TextView label = new TextView(this);
        label.setText(purposeLabel(r.method, r.url, r.payload));
        label.setTextColor(GREEN_TXT);
        label.setTextSize(11.5f);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(label);
        row.addView(texts, tLp);

        if (r.status > 0) {
            TextView st = new TextView(this);
            st.setText(String.valueOf(r.status));
            st.setTextSize(11.5f);
            st.setTypeface(Typeface.DEFAULT_BOLD);
            boolean ok = r.status >= 200 && r.status < 300;
            st.setTextColor(ok ? GREEN_TXT : RED_TXT);
            st.setBackground(rounded(Color.parseColor(ok ? "#12351f" : "#3d1d1d"), 0, 999));
            st.setPadding(dp(8), dp(3), dp(8), dp(3));
            row.addView(st);
        }
        return row;
    }

    private String displayUrl(String url) {
        if (url == null) return "";
        try {
            Uri u = Uri.parse(url);
            String host = u.getHost();
            if (host == null) return url;
            StringBuilder sb = new StringBuilder(host);
            if (u.getPath() != null) sb.append(u.getPath());
            if (u.getQuery() != null) sb.append("?").append(u.getQuery());
            return sb.toString();
        } catch (Exception e) {
            return url;
        }
    }

    private void loadAddress() {
        String url = address.getText().toString().trim().replace(" ", "");
        if (url.isEmpty()) return;
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            if (url.contains(".")) url = "https://" + url;
            else url = "https://www.google.com/search?q=" + Uri.encode(url);
        }
        web.loadUrl(url);
    }

    private void inject() {
        try { web.evaluateJavascript("window.__apiPreviewLen=" + previewLen + ";" + HOOK_JS, null); } catch (Exception ignored) {}
    }

    private void addReq(Req r) {
        runOnUiThread(() -> {
            if (!all.isEmpty()) {
                Req last = all.get(all.size() - 1);
                if ("resource".equals(r.type) && last.url.equals(r.url) && last.method.equals(r.method)) return;
            }
            all.add(r);
            if (all.size() > 500) all.remove(0);
            refresh();
        });
    }

    private void refresh() {
        shown.clear();
        for (Req r : all) {
            if (apiOnly && !"api".equals(r.type)) continue;
            shown.add(r);
        }
        adapter.notifyDataSetChanged();
        long apiCount = 0;
        for (Req r : all) if ("api".equals(r.type)) apiCount++;
        badge.setText(String.valueOf(apiOnly ? apiCount : all.size()));
        if (!shown.isEmpty()) list.setSelection(shown.size() - 1);
    }

    // Detail section; secret values masked by default with 👁️ eye toggle to reveal.
    private void addDetailSection(LinearLayout parent, String heading,
                                  String rawText, boolean maskable) {
        if (heading != null) {
            TextView h = new TextView(this);
            h.setText(heading);
            h.setTextColor(MUTED);
            h.setTextSize(11);
            h.setTypeface(Typeface.DEFAULT_BOLD);
            h.setPadding(0, dp(12), 0, dp(4));
            parent.addView(h);
        }
        String masked = maskable ? ApiExplainer.maskSecrets(rawText) : rawText;
        boolean hasSecret = maskable && !masked.equals(rawText);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        TextView body = new TextView(this);
        body.setText(masked);
        body.setTextColor(TXT);
        body.setTextSize(12);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        row.addView(body, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (hasSecret) {
            Button eye = new Button(this);
            eye.setText("👁️");
            eye.setTextSize(16);
            eye.setAllCaps(false);
            eye.setBackgroundColor(Color.TRANSPARENT);
            eye.setPadding(dp(8), 0, dp(2), 0);
            eye.setMinWidth(0);
            eye.setMinimumWidth(0);
            final boolean[] shown = {false};
            eye.setOnClickListener(v -> {
                shown[0] = !shown[0];
                body.setText(shown[0] ? rawText : masked);
                eye.setText(shown[0] ? "🙈" : "👁️");
            });
            row.addView(eye);
        }
        parent.addView(row);
    }

    private void showDetail(Req r) {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(PANEL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(18));

        View handle = new View(this);
        handle.setBackground(rounded(BORDER, 0, 99));
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(dp(40), dp(4));
        hLp.gravity = Gravity.CENTER_HORIZONTAL;
        hLp.setMargins(0, 0, 0, dp(12));
        sheet.addView(handle, hLp);

        TextView title = new TextView(this);
        title.setText((r.method == null ? "?" : r.method.toUpperCase(Locale.US))
                + " — ဒီ API က ဘာလုပ်တာလဲ");
        title.setTextColor(TXT);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackground(rounded(BG, BORDER, 10));
        content.setPadding(dp(12), dp(12), dp(12), dp(12));
        addDetailSection(content, null,
                ApiExplainer.fullExplanation(r.method, r.url, r.payload, r.status), false);
        addDetailSection(content, "URL", r.url, true);
        if (r.payload != null && !r.payload.isEmpty())
            addDetailSection(content, "Payload (ပို့တာ)", r.payload, true);
        if (r.response != null && !r.response.isEmpty())
            addDetailSection(content, "Response (ပြန်ရတာ)", r.response, true);
        if ("resource".equals(r.type))
            addDetailSection(content, null,
                    "(ဒါက page resource — API အစစ်တွေက Network စာရင်းထဲက အရောင်နဲ့ ပြထားတာတွေ)", false);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.42));
        sLp.setMargins(0, dp(12), 0, dp(12));
        sheet.addView(scroll, sLp);

        Button test = new Button(this);
        test.setText("🧪 စမ်းသပ်မယ်");
        test.setTextColor(Color.WHITE);
        test.setTextSize(14);
        test.setTypeface(Typeface.DEFAULT_BOLD);
        test.setAllCaps(false);
        test.setBackground(gradient());
        test.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams testLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        testLp.setMargins(0, 0, 0, dp(10));
        sheet.addView(test, testLp);

        Button copy = new Button(this);
        copy.setText("URL ကူးမယ်");
        copy.setTextColor(Color.WHITE);
        copy.setTextSize(14);
        copy.setTypeface(Typeface.DEFAULT_BOLD);
        copy.setAllCaps(false);
        copy.setBackground(rounded(GREEN, 0, 10));
        copy.setPadding(dp(16), dp(12), dp(16), dp(12));
        sheet.addView(copy, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(sheet)
                .create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(rounded(PANEL, BORDER, 16));
            w.setGravity(Gravity.BOTTOM);
        }
        test.setOnClickListener(v -> { dialog.dismiss(); openTester(r); });
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("url", r.url));
            Toast.makeText(this, "URL ကူးပြီးပြီ ✅", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });
        dialog.show();
    }

    public class Bridge {
        @JavascriptInterface
        public void report(String json) {
            try {
                JSONObject o = new JSONObject(json);
                Req r = new Req();
                r.method = o.optString("method", "GET").toUpperCase(Locale.US);
                r.url = o.optString("url", "");
                if (r.url.startsWith("/")) {
                    try {
                        Uri base = Uri.parse(web.getUrl());
                        r.url = base.getScheme() + "://" + base.getHost() + r.url;
                    } catch (Exception ignored) {}
                }
                r.status = o.optInt("status", 0);
                r.payload = o.optString("payload", "");
                r.response = o.optString("response", "");
                r.type = "api";
                if (!r.url.isEmpty()) addReq(r);
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onBackPressed() {
        if (currentTab != 0) showTab(0);
        else if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    // ================= APK tab =================

    private LinearLayout buildBottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(CARD);
        nav.setPadding(dp(14), dp(6), dp(14), dp(14));
        navWeb = navTab("🌐\nWebsite", true);
        navWeb.setOnClickListener(v -> showTab(0));
        nav.addView(navWeb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        navApk = navTab("📦\nAPK", false);
        navApk.setOnClickListener(v -> showTab(1));
        LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        midLp.setMargins(dp(10), 0, dp(10), 0);
        nav.addView(navApk, midLp);
        navHistory = navTab("🕘\nHistory", false);
        navHistory.setOnClickListener(v -> showTab(2));
        nav.addView(navHistory, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return nav;
    }

    private Button navTab(String text, boolean on) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setPadding(0, dp(9), 0, dp(9));
        styleNavTab(b, on);
        return b;
    }

    private void styleNavTab(Button b, boolean on) {
        b.setTextColor(on ? GREEN_TXT : MUTED);
        b.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        b.setBackground(on ? rounded(Color.parseColor("#12291a"), 0, 14)
                : rounded(Color.TRANSPARENT, 0, 14));
    }

    private void showTab(int tab) {
        currentTab = tab;
        websiteScreen.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        apkScreen.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        historyScreen.setVisibility(tab == 2 ? View.VISIBLE : View.GONE);
        settingsScreen.setVisibility(tab == 3 ? View.VISIBLE : View.GONE);
        styleNavTab(navWeb, tab == 0);
        styleNavTab(navApk, tab == 1);
        styleNavTab(navHistory, tab == 2);
        View shown = tab == 0 ? websiteScreen : tab == 1 ? apkScreen
                : tab == 2 ? historyScreen : settingsScreen;
        fadeIn(shown);
        if (tab == 2) renderHistory();
    }

    private ScrollView buildApkScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(16), dp(16), dp(24));

        // Dashed pick card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable dashed = new GradientDrawable();
        dashed.setColor(BG);
        dashed.setCornerRadius(dp(18));
        dashed.setStroke(Math.max(1, dp(2)), BORDER, dp(8), dp(6));
        card.setBackground(dashed);
        card.setPadding(dp(16), dp(26), dp(16), dp(26));
        TextView big = new TextView(this);
        big.setText("📦");
        big.setTextSize(40);
        big.setGravity(Gravity.CENTER);
        card.addView(big);
        TextView cardTitle = new TextView(this);
        cardTitle.setText("APK ဖိုင် ရွေးပါ");
        cardTitle.setTextColor(TXT);
        cardTitle.setTextSize(16);
        cardTitle.setTypeface(Typeface.DEFAULT_BOLD);
        cardTitle.setGravity(Gravity.CENTER);
        cardTitle.setPadding(0, dp(8), 0, dp(4));
        card.addView(cardTitle);
        TextView cardSub = new TextView(this);
        cardSub.setText("APK ကို ခွဲဖတ်ပြီး code ထဲက\nAPI လိပ်စာတွေ ထုတ်ပြပေးမယ်");
        cardSub.setTextColor(MUTED);
        cardSub.setTextSize(12.5f);
        cardSub.setGravity(Gravity.CENTER);
        card.addView(cardSub);
        Button pick = new Button(this);
        pick.setText("APK ရွေးမယ်");
        pick.setTextColor(Color.WHITE);
        pick.setTextSize(14);
        pick.setTypeface(Typeface.DEFAULT_BOLD);
        pick.setAllCaps(false);
        pick.setBackground(gradient());
        pick.setPadding(dp(24), dp(11), dp(24), dp(11));
        LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pickLp.setMargins(0, dp(14), 0, 0);
        pick.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            try { startActivityForResult(intent, PICK_APK); }
            catch (Exception e) {
                Toast.makeText(this, "ဖိုင်ရွေးတဲ့ app မတွေ့ဘူး", Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(pick, pickLp);
        col.addView(card);

        apkStatus = new TextView(this);
        apkStatus.setTextColor(MUTED);
        apkStatus.setTextSize(12.5f);
        apkStatus.setPadding(dp(2), dp(14), dp(2), dp(6));
        col.addView(apkStatus);

        apkFilter = new EditText(this);
        apkFilter.setHint("API လိပ်စာ ရှာရန်…");
        apkFilter.setHintTextColor(MUTED);
        apkFilter.setTextColor(TXT);
        apkFilter.setTextSize(13);
        apkFilter.setSingleLine(true);
        apkFilter.setBackground(rounded(CARD, BORDER, 14));
        apkFilter.setPadding(dp(16), dp(10), dp(16), dp(10));
        apkFilter.setVisibility(View.GONE);
        apkFilter.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { renderApkResults(); }
        });
        col.addView(apkFilter);

        apkResults = new LinearLayout(this);
        apkResults.setOrientation(LinearLayout.VERTICAL);
        col.addView(apkResults);

        scroll.addView(col);
        return scroll;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_APK || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        String name = "app.apk";
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0 && c.getString(idx) != null) name = c.getString(idx);
            }
        } catch (Exception ignored) {}
        final String fileName = name;
        apkStatus.setText("ဖိုင်ကူးနေတယ်… " + fileName);
        apkResults.removeAllViews();
        apkFilter.setVisibility(View.GONE);
        new Thread(() -> {
            try {
                File tmp = new File(getCacheDir(), "picked.apk");
                long total = 0;
                try (InputStream in = getContentResolver().openInputStream(uri);
                     FileOutputStream out = new FileOutputStream(tmp)) {
                    if (in == null) throw new Exception("no stream");
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        total += n;
                        if (total > 600L * 1024 * 1024) throw new Exception("too big");
                    }
                }
                // App info
                String infoText = null;
                String hLabel = fileName, hPkg = "", hVer = "";
                try {
                    PackageManager pm = getPackageManager();
                    PackageInfo info = pm.getPackageArchiveInfo(tmp.getAbsolutePath(),
                            PackageManager.GET_PERMISSIONS);
                    if (info != null) {
                        info.applicationInfo.sourceDir = tmp.getAbsolutePath();
                        info.applicationInfo.publicSourceDir = tmp.getAbsolutePath();
                        CharSequence label = pm.getApplicationLabel(info.applicationInfo);
                        int perms = info.requestedPermissions == null
                                ? 0 : info.requestedPermissions.length;
                        hLabel = String.valueOf(label);
                        hPkg = info.packageName;
                        hVer = info.versionName == null ? "" : info.versionName;
                        infoText = "📱 " + label + "\n" + info.packageName
                                + "\nversion " + info.versionName
                                + " • permission " + perms + " ခု";
                    }
                } catch (Exception ignored) {}
                final String appInfo = infoText;
                final String fhLabel = hLabel, fhPkg = hPkg, fhVer = hVer;
                runOnUiThread(() -> apkStatus.setText("ခွဲဖတ်နေတယ်… " + fileName));
                ApkAnalyzer.Result result = new ApkAnalyzer().analyze(tmp,
                        msg -> runOnUiThread(() -> apkStatus.setText(msg)));
                runOnUiThread(() -> {
                    if (result.error != null) {
                        apkStatus.setText("⚠️ " + result.error);
                        return;
                    }
                    apkResult = result;
                    apkStatus.setText((appInfo == null ? "📱 " + fileName : appInfo)
                            + "\nစာသား " + result.stringsScanned + " ခု စစ်ပြီးပြီ");
                    apkFilter.setVisibility(View.VISIBLE);
                    renderApkResults();
                    if (saveHistory) saveHistoryEntry(fhLabel, fhPkg, fhVer, result);
                });
            } catch (Exception e) {
                runOnUiThread(() -> apkStatus.setText(
                        "⚠️ ဖိုင်ဖတ်လို့ မရဘူး — APK ဖိုင် မှန်ရဲ့လား စစ်ကြည့်ပါ"));
            }
        }).start();
    }

    private void renderApkResults() {
        if (apkResult == null) return;
        apkResults.removeAllViews();
        String q = apkFilter.getText().toString().trim().toLowerCase(Locale.US);
        addSection("တွေ့တဲ့ API လိပ်စာများ (" + apkResult.endpoints.size() + " ခု)",
                apkResult.endpoints, q, true);
        if (!apkResult.reconstructed.isEmpty())
            addSection("ဆက်စပ်တွေ့တာ — host + path ဆက်ထားတာ ("
                    + apkResult.reconstructed.size() + " ခု)",
                    apkResult.reconstructed, q, true);
        if (!apkResult.hosts.isEmpty())
            addSection("Host များ (" + apkResult.hosts.size() + " ခု)",
                    apkResult.hosts, q, true);
        if (!apkResult.paths.isEmpty())
            addSection("Path အပိုင်းများ (" + apkResult.paths.size() + " ခု)",
                    apkResult.paths, q, true);
        if (apkResult.endpoints.isEmpty() && apkResult.hosts.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("API လိပ်စာ မတွေ့ဘူး — ဒီ app က လိပ်စာတွေကို ဝှက်ထားနိုင်တယ်");
            none.setTextColor(MUTED);
            none.setTextSize(13);
            none.setPadding(dp(2), dp(12), dp(2), dp(12));
            apkResults.addView(none);
        }
    }

    private void addSection(String title, List<String> items, String q, boolean labelIt) {
        List<String> filtered = new ArrayList<>();
        for (String item : items) {
            if (q.isEmpty() || item.toLowerCase(Locale.US).contains(q)) filtered.add(item);
        }
        if (filtered.isEmpty()) return;
        TextView head = new TextView(this);
        head.setText(title);
        head.setTextColor(MUTED);
        head.setTextSize(12.5f);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setPadding(dp(2), dp(16), dp(2), dp(4));
        apkResults.addView(head);
        int cap = Math.min(filtered.size(), 300);
        for (int i = 0; i < cap; i++) {
            final String item = filtered.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(9), dp(4), dp(9));
            TextView pill = new TextView(this);
            pill.setText("API");
            pill.setTextSize(10.5f);
            pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setTextColor(BLUE_TXT);
            pill.setBackground(rounded(Color.parseColor("#12283f"), 0, 6));
            pill.setPadding(dp(7), dp(3), dp(7), dp(3));
            row.addView(pill);
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tLp.setMargins(dp(10), 0, 0, 0);
            TextView urlTv = new TextView(this);
            urlTv.setText(item.startsWith("http") ? displayUrl(item) : item);
            urlTv.setTextColor(TXT);
            urlTv.setTextSize(12);
            urlTv.setTypeface(Typeface.MONOSPACE);
            texts.addView(urlTv);
            if (labelIt) {
                TextView label = new TextView(this);
                StringBuilder lt = new StringBuilder(purposeLabel("API", item, ""));
                if (apkResult.recovered.contains(item))
                    lt.append(" • ဝှက်ထားတာကို ဖော်တွေ့တာ");
                String src = apkResult.sourceOf.get(item);
                if (src != null && !src.isEmpty()) lt.append("\n📁 ").append(src);
                label.setText(lt.toString());
                label.setTextColor(GREEN_TXT);
                label.setTextSize(11.5f);
                texts.addView(label);
            }
            row.addView(texts, tLp);
            row.setOnClickListener(v -> {
                Req r = new Req();
                r.method = "API";
                r.url = item;
                r.type = "api";
                String src = apkResult.sourceOf.get(item);
                if (src != null && !src.isEmpty())
                    r.payload = "တွေ့တဲ့နေရာ: " + src
                            + (apkResult.recovered.contains(item)
                               ? "\nဝှက်ထားတာကို ဖော်တွေ့တာ" : "");
                showDetail(r);
            });
            apkResults.addView(row);
        }
        if (filtered.size() > cap) {
            TextView more = new TextView(this);
            more.setText("… နောက်ထပ် " + (filtered.size() - cap) + " ခု ရှိသေးတယ် — အပေါ်က ရှာတဲ့နေရာမှာ ရှာကြည့်");
            more.setTextColor(MUTED);
            more.setTextSize(12);
            more.setPadding(dp(2), dp(8), dp(2), dp(8));
            apkResults.addView(more);
        }
    }

    // ================= Settings =================

    private ScrollView buildSettingsScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(18), dp(16), dp(24));
        TextView title = new TextView(this);
        title.setText("⚙️ Settings");
        title.setTextColor(TXT);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(title);
        TextView sub = new TextView(this);
        sub.setText("လိုအပ်သလို ပြောင်းလို့ရတယ် — အလိုအလျောက် သိမ်းပေးမယ်");
        sub.setTextColor(MUTED);
        sub.setTextSize(12.5f);
        sub.setPadding(0, dp(4), 0, dp(16));
        col.addView(sub);

        col.addView(settingSwitch("Desktop user agent",
                "Website တွေကို computer ပုံစံနဲ့ ဖွင့်မယ်", desktopUa, on -> {
                    desktopUa = on;
                    prefs.edit().putBoolean("desktopUa", on).apply();
                    web.getSettings().setUserAgentString(on ? DESKTOP_UA : null);
                    web.reload();
                }));
        col.addView(settingSwitch("API ပဲ အရင်ပြမယ်",
                "Network မှာ API request တွေပဲ အရင် ပြမယ်", apiOnly, on -> {
                    prefs.edit().putBoolean("apiOnlyDefault", on).apply();
                    setFilter(on);
                }));
        col.addView(settingSwitch("History သိမ်းမယ်",
                "APK ခွဲခြမ်းထားတာတွေကို History မှာ သိမ်းမယ်", saveHistory, on -> {
                    saveHistory = on;
                    prefs.edit().putBoolean("saveHistory", on).apply();
                }));

        // Response preview length
        LinearLayout lenCard = settingCard();
        TextView lenTitle = settingTitle("Response preview အရှည်");
        lenCard.addView(lenTitle);
        TextView lenSub = settingSub("Response ကို ဘယ်နှလုံး ပြမလဲ");
        lenCard.addView(lenSub);
        LinearLayout lenRow = new LinearLayout(this);
        lenRow.setOrientation(LinearLayout.HORIZONTAL);
        lenRow.setPadding(0, dp(10), 0, 0);
        int[] lens = {500, 2000, 5000};
        Button[] lenBtns = new Button[lens.length];
        for (int i = 0; i < lens.length; i++) {
            final int len = lens[i];
            Button b = chip(String.valueOf(len), previewLen == len);
            lenBtns[i] = b;
            b.setOnClickListener(v -> {
                previewLen = len;
                prefs.edit().putInt("previewLen", len).apply();
                for (int j = 0; j < lens.length; j++)
                    styleChip(lenBtns[j], lens[j] == len);
                inject();
            });
            lenRow.addView(b);
        }
        lenCard.addView(lenRow);
        col.addView(lenCard);


        // ---- Proxy ----
        LinearLayout proxyCard = settingCard();
        proxyCard.addView(settingTitle("🛡️ Proxy — လိပ်စာ (IP) ဝှက်မယ်"));
        proxyCard.addView(settingSub(
                "Proxy ဖြတ်သွားရင် server တွေ မြင်ရမှာက proxy ရဲ့ လိပ်စာပဲ၊ "
                + "မင်းရဲ့ လိပ်စာ အစစ် မဟုတ်ဘူး။ API tester နဲ့ စမ်းတဲ့ request တွေမှာ သက်ရောက်မယ်။"));
        // toggle row
        LinearLayout proxyToggleRow = new LinearLayout(this);
        proxyToggleRow.setOrientation(LinearLayout.HORIZONTAL);
        proxyToggleRow.setGravity(Gravity.CENTER_VERTICAL);
        proxyToggleRow.setPadding(0, dp(10), 0, 0);
        TextView proxyToggleLabel = settingTitle("Proxy သုံးမယ်");
        proxyToggleRow.addView(proxyToggleLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch proxySwitch = new Switch(this);
        proxySwitch.setChecked(proxyEnabled);
        proxySwitch.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{GREEN_TXT, MUTED}));
        proxySwitch.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{GREEN, BORDER}));
        proxySwitch.setOnCheckedChangeListener((v, on) -> {
            proxyEnabled = on;
            prefs.edit().putBoolean("proxyEnabled", on).apply();
            updateProxyChip();
        });
        proxyToggleRow.addView(proxySwitch);
        proxyCard.addView(proxyToggleRow);
        // type chips
        LinearLayout typeRow = new LinearLayout(this);
        typeRow.setOrientation(LinearLayout.HORIZONTAL);
        typeRow.setPadding(0, dp(10), 0, 0);
        Button chipHttp = chip("HTTP", "HTTP".equals(proxyType));
        Button chipSocks = chip("SOCKS5", "SOCKS5".equals(proxyType));
        chipHttp.setOnClickListener(v -> {
            proxyType = "HTTP";
            prefs.edit().putString("proxyType", proxyType).apply();
            styleChip(chipHttp, true); styleChip(chipSocks, false);
        });
        chipSocks.setOnClickListener(v -> {
            proxyType = "SOCKS5";
            prefs.edit().putString("proxyType", proxyType).apply();
            styleChip(chipHttp, false); styleChip(chipSocks, true);
        });
        typeRow.addView(chipHttp);
        typeRow.addView(chipSocks);
        proxyCard.addView(typeRow);
        // host + port
        LinearLayout hostRow = new LinearLayout(this);
        hostRow.setOrientation(LinearLayout.HORIZONTAL);
        hostRow.setPadding(0, dp(10), 0, 0);
        EditText hostField = testerField(proxyHost, "Proxy host (ဥပမာ 1.2.3.4)", true);
        hostField.setSingleLine(true);
        LinearLayout.LayoutParams hostLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hostLp.setMargins(0, 0, dp(8), 0);
        hostRow.addView(hostField, hostLp);
        EditText portField = testerField(proxyPort > 0 ? String.valueOf(proxyPort) : "",
                "Port", true);
        portField.setSingleLine(true);
        portField.setInputType(InputType.TYPE_CLASS_NUMBER);
        hostRow.addView(portField, new LinearLayout.LayoutParams(
                dp(96), ViewGroup.LayoutParams.WRAP_CONTENT));
        proxyCard.addView(hostRow);
        // username + password with eye
        EditText userField = testerField(proxyUser, "Username (မလိုရင် အလွတ်ထား)", true);
        userField.setSingleLine(true);
        LinearLayout.LayoutParams userLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        userLp.setMargins(0, dp(8), 0, 0);
        proxyCard.addView(userField, userLp);
        LinearLayout passRow = new LinearLayout(this);
        passRow.setOrientation(LinearLayout.HORIZONTAL);
        passRow.setGravity(Gravity.CENTER_VERTICAL);
        passRow.setPadding(0, dp(8), 0, 0);
        EditText passField = testerField(proxyPass, "Password (မလိုရင် အလွတ်ထား)", true);
        passField.setSingleLine(true);
        passField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams passLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        passLp.setMargins(0, 0, dp(8), 0);
        passRow.addView(passField, passLp);
        Button eye = new Button(this);
        eye.setText("👁️");
        eye.setTextSize(16);
        eye.setAllCaps(false);
        eye.setBackground(rounded(CARD, BORDER, 12));
        eye.setPadding(dp(12), dp(8), dp(12), dp(8));
        eye.setMinWidth(0);
        eye.setMinimumWidth(0);
        final boolean[] passShown = {false};
        eye.setOnClickListener(v -> {
            passShown[0] = !passShown[0];
            passField.setInputType(InputType.TYPE_CLASS_TEXT | (passShown[0]
                    ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            eye.setText(passShown[0] ? "🙈" : "👁️");
            passField.setSelection(passField.getText().length());
        });
        passRow.addView(eye);
        proxyCard.addView(passRow);
        // save on change
        TextWatcher proxyWatcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(Editable e) {
                proxyHost = hostField.getText().toString().trim();
                try {
                    proxyPort = Integer.parseInt(portField.getText().toString().trim());
                } catch (Exception ex) { proxyPort = 0; }
                proxyUser = userField.getText().toString().trim();
                proxyPass = passField.getText().toString();
                prefs.edit()
                        .putString("proxyHost", proxyHost)
                        .putInt("proxyPort", proxyPort)
                        .putString("proxyUser", proxyUser)
                        .putString("proxyPass", proxyPass)
                        .apply();
                updateProxyChip();
            }
        };
        hostField.addTextChangedListener(proxyWatcher);
        portField.addTextChangedListener(proxyWatcher);
        userField.addTextChangedListener(proxyWatcher);
        passField.addTextChangedListener(proxyWatcher);
        // test button + result
        Button proxyTest = new Button(this);
        proxyTest.setText("🧪 Proxy စမ်းမယ်");
        proxyTest.setTextColor(Color.WHITE);
        proxyTest.setTextSize(14);
        proxyTest.setTypeface(Typeface.DEFAULT_BOLD);
        proxyTest.setAllCaps(false);
        proxyTest.setBackground(gradient());
        proxyTest.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams ptLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptLp.setMargins(0, dp(12), 0, 0);
        proxyCard.addView(proxyTest, ptLp);
        TextView proxyResult = settingSub("");
        proxyResult.setPadding(0, dp(10), 0, 0);
        proxyCard.addView(proxyResult);
        proxyTest.setOnClickListener(v -> {
            proxyTest.setEnabled(false);
            proxyTest.setText("စမ်းနေတယ်… ⏳");
            proxyResult.setText("");
            new Thread(() -> {
                String direct = fetchIp(null);
                String via = null;
                boolean wantProxy = proxyEnabled && !proxyHost.isEmpty() && proxyPort > 0;
                if (wantProxy) via = fetchIp(currentProxy());
                final String fDirect = direct;
                final String fVia = via;
                final boolean fWant = wantProxy;
                runOnUiThread(() -> {
                    proxyTest.setEnabled(true);
                    proxyTest.setText("🧪 Proxy စမ်းမယ်");
                    StringBuilder sb = new StringBuilder();
                    sb.append("Proxy မပါဘဲ လိပ်စာ: ")
                      .append(fDirect == null ? "မရဘူး ⚠️" : fDirect);
                    if (fWant) {
                        sb.append("\nProxy ဖြတ်ပြီး လိပ်စာ: ")
                          .append(fVia == null
                                  ? "မရဘူး ⚠️ — proxy host/port မှန်ရဲ့လား၊ proxy အလုပ်လုပ်ရဲ့လား စစ်ပါ"
                                  : fVia);
                        if (fVia != null && !fVia.equals(fDirect))
                            sb.append("\n✅ လိပ်စာ ပြောင်းသွားပြီ — server တွေ မြင်ရမယ့် လိပ်စာက proxy ရဲ့ဟာပဲ");
                        else if (fVia != null)
                            sb.append("\n⚠️ လိပ်စာ မပြောင်းဘူး — proxy က တကယ် မဖြတ်ပေးတာ ဖြစ်နိုင်တယ်");
                    } else {
                        sb.append("\nProxy ဖွင့်ပြီး host/port ထည့်မှ နှိုင်းယှဉ်လို့ရမယ်");
                    }
                    proxyResult.setText(sb.toString());
                });
            }).start();
        });
        TextView proxyWarn = settingSub(
                "⚠️ Free proxy တွေကို မယုံရဘူး — login data တွေ ဖြတ်သွားရင် "
                + "ကြားကနေ ခိုးကြည့်ခံရနိုင်တယ်။ ကိုယ်ယုံတဲ့ proxy ပဲ သုံးပါ။\n"
                + "မှတ်ချက်: Website tab (WebView) က Android ကန့်သတ်ချက်ကြောင့် "
                + "proxy ဖြတ်တာ အာမ မခံနိုင်ဘူး — API tester နဲ့ စမ်းတဲ့ request တွေကတော့ "
                + "proxy ဖြတ်ပြီး သွားတာ သေချာတယ်။");
        proxyWarn.setTextColor(Color.parseColor("#d29922"));
        proxyWarn.setPadding(0, dp(12), 0, 0);
        proxyCard.addView(proxyWarn);
        col.addView(proxyCard);

        Button clearHistory = new Button(this);
        clearHistory.setText("🗑️ History အကုန်ဖျက်မယ်");
        clearHistory.setTextColor(RED_TXT);
        clearHistory.setTextSize(14);
        clearHistory.setAllCaps(false);
        clearHistory.setBackground(rounded(CARD, BORDER, 14));
        clearHistory.setPadding(dp(16), dp(13), dp(16), dp(13));
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chLp.setMargins(0, dp(14), 0, 0);
        clearHistory.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("History ဖျက်မလား?")
                .setMessage("ခွဲခြမ်းထားတဲ့ မှတ်တမ်းအကုန် ပျက်သွားမယ်။")
                .setPositiveButton("ဖျက်မယ်", (d, w) -> {
                    historyFile().delete();
                    Toast.makeText(this, "History ဖျက်ပြီးပြီ ✅", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("မဖျက်ဘူး", null)
                .show());
        col.addView(clearHistory, chLp);

        LinearLayout about = settingCard();
        TextView aboutTitle = settingTitle("API Browser v1.3.1");
        about.addView(aboutTitle);
        TextView aboutSub = settingSub("Developed by Hein Min Khant");
        about.addView(aboutSub);
        Button repo = new Button(this);
        repo.setText("🐙 GitHub repo ဖွင့်မယ်");
        repo.setTextColor(GREEN_TXT);
        repo.setTextSize(13.5f);
        repo.setAllCaps(false);
        repo.setBackgroundColor(Color.TRANSPARENT);
        repo.setPadding(0, dp(8), 0, 0);
        repo.setGravity(Gravity.START);
        repo.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/khantme8-ops/api-browser")));
            } catch (Exception e) {
                Toast.makeText(this, "Browser မတွေ့ဘူး", Toast.LENGTH_SHORT).show();
            }
        });
        about.addView(repo);
        col.addView(about);
        scroll.addView(col);
        return scroll;
    }

    private LinearLayout settingCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(CARD, BORDER, 18));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(lp);
        return card;
    }

    private TextView settingTitle(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(TXT);
        t.setTextSize(14.5f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView settingSub(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(MUTED);
        t.setTextSize(12);
        t.setPadding(0, dp(3), 0, 0);
        return t;
    }

    private interface SwitchAction { void run(boolean on); }

    private View settingSwitch(String title, String sub, boolean initial, SwitchAction action) {
        LinearLayout card = settingCard();
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(settingTitle(title));
        texts.addView(settingSub(sub));
        card.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(initial);
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{GREEN_TXT, MUTED}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{GREEN, BORDER}));
        sw.setOnCheckedChangeListener((v, on) -> action.run(on));
        card.addView(sw);
        return card;
    }

    // ================= History =================

    private File historyFile() {
        return new File(getFilesDir(), "apk-history.json");
    }

    private JSONArray loadHistory() {
        try {
            File f = historyFile();
            if (!f.exists()) return new JSONArray();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    new FileInputStream(f), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
            return new JSONArray(sb.toString());
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void writeHistory(JSONArray arr) {
        try (FileOutputStream out = new FileOutputStream(historyFile())) {
            out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    private void saveHistoryEntry(String label, String pkg, String ver,
                                  ApkAnalyzer.Result result) {
        new Thread(() -> {
            try {
                JSONObject entry = new JSONObject();
                entry.put("label", label);
                entry.put("pkg", pkg);
                entry.put("ver", ver);
                entry.put("time", System.currentTimeMillis());
                JSONArray eps = new JSONArray();
                for (String ep : result.endpoints) {
                    JSONObject o = new JSONObject();
                    o.put("url", ep);
                    o.put("label", purposeLabel("API", ep, ""));
                    String src = result.sourceOf.get(ep);
                    o.put("src", src == null ? "" : src);
                    o.put("recovered", result.recovered.contains(ep));
                    eps.put(o);
                }
                entry.put("endpoints", eps);
                JSONArray old = loadHistory();
                JSONArray arr = new JSONArray();
                arr.put(entry);
                for (int i = 0; i < old.length() && arr.length() < 50; i++)
                    arr.put(old.get(i));
                writeHistory(arr);
            } catch (Exception ignored) {}
        }).start();
    }

    private ScrollView buildHistoryScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(18), dp(16), dp(24));
        TextView title = new TextView(this);
        title.setText("🕘 History");
        title.setTextColor(TXT);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(title);
        TextView sub = new TextView(this);
        sub.setText("APK ခွဲခြမ်းထားတဲ့ မှတ်တမ်းတွေ");
        sub.setTextColor(MUTED);
        sub.setTextSize(12.5f);
        sub.setPadding(0, dp(4), 0, dp(16));
        col.addView(sub);
        historyList = new LinearLayout(this);
        historyList.setOrientation(LinearLayout.VERTICAL);
        col.addView(historyList);
        scroll.addView(col);
        return scroll;
    }

    private void renderHistory() {
        if (historyList == null) return;
        historyList.removeAllViews();
        JSONArray arr = loadHistory();
        if (arr.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("မှတ်တမ်း မရှိသေးဘူး 📭\nAPK tab မှာ APK တစ်ခု ခွဲခြမ်းကြည့်လိုက် — ဒီမှာ သိမ်းပေးထားမယ်");
            empty.setTextColor(MUTED);
            empty.setTextSize(13.5f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(40), dp(16), dp(40));
            empty.setBackground(rounded(CARD, BORDER, 18));
            historyList.addView(empty);
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        for (int i = 0; i < arr.length(); i++) {
            final int index = i;
            JSONObject e = arr.optJSONObject(i);
            if (e == null) continue;
            LinearLayout card = settingCard();
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView name = settingTitle("📱 " + e.optString("label", "APK"));
            texts.addView(name);
            int count = e.optJSONArray("endpoints") == null
                    ? 0 : e.optJSONArray("endpoints").length();
            TextView meta = settingSub(e.optString("pkg", "")
                    + (e.optString("ver", "").isEmpty() ? "" : " • v" + e.optString("ver", ""))
                    + "\n" + fmt.format(new Date(e.optLong("time", 0)))
                    + " • API " + count + " ခု");
            texts.addView(meta);
            card.addView(texts, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button trash = new Button(this);
            trash.setText("🗑️");
            trash.setTextSize(16);
            trash.setAllCaps(false);
            trash.setBackgroundColor(Color.TRANSPARENT);
            trash.setMinWidth(0);
            trash.setMinimumWidth(0);
            trash.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("ဒီမှတ်တမ်း ဖျက်မလား?")
                    .setPositiveButton("ဖျက်မယ်", (d, w) -> {
                        JSONArray cur = loadHistory();
                        JSONArray next = new JSONArray();
                        for (int j = 0; j < cur.length(); j++)
                            if (j != index) next.put(cur.opt(j));
                        writeHistory(next);
                        renderHistory();
                    })
                    .setNegativeButton("မဖျက်ဘူး", null)
                    .show());
            card.addView(trash);
            card.setOnClickListener(v -> showHistoryDetail(e));
            historyList.addView(card);
            fadeIn(card);
        }
    }

    private void showHistoryDetail(JSONObject entry) {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(PANEL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(18));
        TextView title = new TextView(this);
        title.setText("📱 " + entry.optString("label", "APK"));
        title.setTextColor(TXT);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);
        TextView meta = settingSub(entry.optString("pkg", "")
                + (entry.optString("ver", "").isEmpty() ? "" : " • v" + entry.optString("ver", "")));
        sheet.addView(meta);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        JSONArray eps = entry.optJSONArray("endpoints");
        if (eps == null || eps.length() == 0) {
            TextView none = settingSub("API လိပ်စာ မတွေ့ခဲ့ဘူး");
            content.addView(none);
        } else {
            for (int i = 0; i < eps.length(); i++) {
                JSONObject o = eps.optJSONObject(i);
                if (o == null) continue;
                final String url = o.optString("url", "");
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(0, dp(9), 0, dp(9));
                TextView urlTv = new TextView(this);
                urlTv.setText(url.startsWith("http") ? displayUrl(url) : url);
                urlTv.setTextColor(TXT);
                urlTv.setTextSize(12);
                urlTv.setTypeface(Typeface.MONOSPACE);
                row.addView(urlTv);
                TextView label = new TextView(this);
                String lt = o.optString("label", "")
                        + (o.optBoolean("recovered", false) ? " • ဝှက်ထားတာကို ဖော်တွေ့တာ" : "")
                        + (o.optString("src", "").isEmpty() ? "" : "\n📁 " + o.optString("src", ""));
                label.setText(lt);
                label.setTextColor(GREEN_TXT);
                label.setTextSize(11.5f);
                row.addView(label);
                final String src = o.optString("src", "");
                final boolean rec = o.optBoolean("recovered", false);
                row.setOnClickListener(v -> {
                    Req r = new Req();
                    r.method = "API";
                    r.url = url;
                    r.type = "api";
                    if (!src.isEmpty())
                        r.payload = "တွေ့တဲ့နေရာ: " + src
                                + (rec ? "\nဝှက်ထားတာကို ဖော်တွေ့တာ" : "");
                    showDetail(r);
                });
                content.addView(row);
            }
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.55));
        sLp.setMargins(0, dp(10), 0, 0);
        sheet.addView(scroll, sLp);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(sheet).create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(rounded(PANEL, BORDER, 16));
            w.setGravity(Gravity.BOTTOM);
        }
        dialog.show();
    }

    // ================= API tester =================

    private String guessMethod(Req r) {
        String m = r.method == null ? "" : r.method.toUpperCase(Locale.US);
        if (m.equals("GET") || m.equals("POST") || m.equals("PUT") || m.equals("DELETE"))
            return m;
        String u = r.url == null ? "" : r.url.toLowerCase(Locale.US);
        if (u.contains("login") || u.contains("otp") || u.contains("search")
                || u.contains("player") || u.contains("browse") || u.contains("next")
                || u.contains("register") || u.contains("signup") || u.contains("auth"))
            return "POST";
        return "GET";
    }

    private String templateBody(String url) {
        String u = url == null ? "" : url.toLowerCase(Locale.US);
        List<String> fields = new ArrayList<>();
        if (u.contains("otp") || u.contains("phone")) fields.add("\"phone\": \"\"");
        if (u.contains("email")) fields.add("\"email\": \"\"");
        if (u.contains("username") || u.contains("login") || u.contains("signin"))
            fields.add("\"username\": \"\"");
        if (u.contains("password") || u.contains("login") || u.contains("signin")
                || u.contains("register") || u.contains("signup"))
            fields.add("\"password\": \"\"");
        if (u.contains("search") || u.contains("youtubei"))
            fields.add("\"query\": \"\"");
        if (u.contains("player") || u.contains("video")) fields.add("\"videoId\": \"\"");
        if (u.contains("browse")) fields.add("\"browseId\": \"\"");
        if (u.contains("playlist")) fields.add("\"playlistId\": \"\"");
        if (u.contains("comment")) fields.add("\"comment\": \"\"");
        if (fields.isEmpty()) fields.add("\"id\": \"\"");
        StringBuilder sb = new StringBuilder("{\n");
        for (int i = 0; i < fields.size(); i++) {
            sb.append("  ").append(fields.get(i));
            if (i < fields.size() - 1) sb.append(",");
            sb.append("\n");
        }
        sb.append("}");
        return sb.toString();
    }

    private EditText testerField(String text, String hint, boolean mono) {
        EditText e = new EditText(this);
        e.setText(text);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(TXT);
        e.setTextSize(13);
        if (mono) e.setTypeface(Typeface.MONOSPACE);
        e.setBackground(rounded(CARD, BORDER, 12));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        return e;
    }

    private void openTester(Req r) {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(PANEL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(18));
        TextView title = new TextView(this);
        title.setText("🧪 API စမ်းသပ်မယ်");
        title.setTextColor(TXT);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);
        String host = "";
        try { host = Uri.parse(r.url).getHost(); } catch (Exception ignored) {}
        TextView target = settingSub("ပို့မယ့်နေရာ: " + (host == null ? r.url : host)
                + "\n" + purposeLabel(r.method, r.url, r.payload));
        sheet.addView(target);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(10), 0, 0);

        // Method selector
        TextView mHead = settingSub("Method");
        content.addView(mHead);
        LinearLayout mRow = new LinearLayout(this);
        mRow.setOrientation(LinearLayout.HORIZONTAL);
        mRow.setPadding(0, dp(6), 0, dp(4));
        String[] methods = {"GET", "POST", "PUT", "DELETE"};
        Button[] mBtns = new Button[methods.length];
        final String[] method = {guessMethod(r)};
        for (int i = 0; i < methods.length; i++) {
            final String mm = methods[i];
            Button b = chip(mm, mm.equals(method[0]));
            mBtns[i] = b;
            b.setOnClickListener(v -> {
                method[0] = mm;
                for (int j = 0; j < methods.length; j++)
                    styleChip(mBtns[j], methods[j].equals(mm));
            });
            mRow.addView(b);
        }
        content.addView(mRow);

        content.addView(settingSub("URL"));
        EditText urlField = testerField(r.url, "https://…", true);
        urlField.setSingleLine(false);
        LinearLayout.LayoutParams ufLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ufLp.setMargins(0, dp(6), 0, dp(10));
        content.addView(urlField, ufLp);

        // Headers
        content.addView(settingSub("Headers"));
        LinearLayout headerRows = new LinearLayout(this);
        headerRows.setOrientation(LinearLayout.VERTICAL);
        content.addView(headerRows);
        List<EditText[]> headerFields = new ArrayList<>();
        Runnable addHeaderRow = () -> {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            EditText k = testerField("", "Key", true);
            k.setSingleLine(true);
            EditText val = testerField("", "Value", true);
            val.setSingleLine(true);
            Button del = new Button(this);
            del.setText("✕");
            del.setTextColor(RED_TXT);
            del.setAllCaps(false);
            del.setBackgroundColor(Color.TRANSPARENT);
            del.setMinWidth(0);
            del.setMinimumWidth(0);
            EditText[] pair = {k, val};
            headerFields.add(pair);
            del.setOnClickListener(v -> {
                headerRows.removeView(row);
                headerFields.remove(pair);
            });
            LinearLayout.LayoutParams kLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            kLp.setMargins(0, dp(6), dp(6), 0);
            row.addView(k, kLp);
            LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f);
            vLp.setMargins(0, dp(6), 0, 0);
            row.addView(val, vLp);
            row.addView(del);
            headerRows.addView(row);
        };
        boolean hasPayload = r.payload != null && !r.payload.trim().isEmpty()
                && !r.payload.startsWith("တွေ့တဲ့နေရာ");
        addHeaderRow.run();
        if (hasPayload || "POST".equals(method[0])) {
            headerFields.get(0)[0].setText("Content-Type");
            headerFields.get(0)[1].setText("application/json");
        }
        Button addHeader = new Button(this);
        addHeader.setText("+ Header ထည့်မယ်");
        addHeader.setTextColor(GREEN_TXT);
        addHeader.setTextSize(13);
        addHeader.setAllCaps(false);
        addHeader.setBackgroundColor(Color.TRANSPARENT);
        addHeader.setGravity(Gravity.START);
        addHeader.setPadding(0, dp(6), 0, dp(4));
        addHeader.setOnClickListener(v -> addHeaderRow.run());
        content.addView(addHeader);

        // Body
        content.addView(settingSub("Body — ပို့မယ့် data (ကိုယ့်အချက်အလက် ကိုယ်ဖြည့်ပါ)"));
        EditText bodyField = testerField(
                hasPayload ? r.payload : templateBody(r.url), "{ }", true);
        bodyField.setMinLines(4);
        bodyField.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams bfLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bfLp.setMargins(0, dp(6), 0, dp(4));
        content.addView(bodyField, bfLp);

        TextView result = new TextView(this);
        result.setTextColor(TXT);
        result.setTextSize(12.5f);
        result.setPadding(0, dp(12), 0, 0);
        content.addView(result);
        LinearLayout resultBox = new LinearLayout(this);
        resultBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(resultBox);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.58));
        sLp.setMargins(0, dp(6), 0, dp(12));
        sheet.addView(scroll, sLp);

        Button send = new Button(this);
        send.setText("🚀 ပို့မယ်");
        send.setTextColor(Color.WHITE);
        send.setTextSize(15);
        send.setTypeface(Typeface.DEFAULT_BOLD);
        send.setAllCaps(false);
        send.setBackground(gradient());
        send.setPadding(dp(16), dp(13), dp(16), dp(13));
        sheet.addView(send, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(sheet).create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(rounded(PANEL, BORDER, 16));
            w.setGravity(Gravity.BOTTOM);
        }
        send.setOnClickListener(v -> {
            String url = urlField.getText().toString().trim();
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                result.setText("⚠️ URL က https:// နဲ့ စရမယ်");
                return;
            }
            List<String[]> headers = new ArrayList<>();
            for (EditText[] pair : headerFields) {
                String k = pair[0].getText().toString().trim();
                String val = pair[1].getText().toString().trim();
                if (!k.isEmpty()) headers.add(new String[]{k, val});
            }
            String body = bodyField.getText().toString();
            send.setEnabled(false);
            send.setText("ပို့နေတယ်… ⏳");
            result.setText("");
            resultBox.removeAllViews();
            new Thread(() -> {
                long t0 = System.currentTimeMillis();
                String statusLine;
                String respBody = "";
                String respHeaders = "";
                try {
                    HttpURLConnection conn = openConn(url);
                    conn.setRequestMethod(method[0]);
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(20000);
                    conn.setInstanceFollowRedirects(true);
                    conn.setRequestProperty("User-Agent", DESKTOP_UA);
                    for (String[] h : headers) conn.setRequestProperty(h[0], h[1]);
                    if (!"GET".equals(method[0]) && !body.trim().isEmpty()) {
                        conn.setDoOutput(true);
                        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                        conn.setFixedLengthStreamingMode(bytes.length);
                        try (java.io.OutputStream out = conn.getOutputStream()) {
                            out.write(bytes);
                        }
                    }
                    int code = conn.getResponseCode();
                    long ms = System.currentTimeMillis() - t0;
                    StringBuilder hb = new StringBuilder();
                    for (java.util.Map.Entry<String, List<String>> e
                            : conn.getHeaderFields().entrySet()) {
                        if (e.getKey() != null)
                            hb.append(e.getKey()).append(": ")
                              .append(String.join(", ", e.getValue())).append("\n");
                    }
                    respHeaders = hb.toString().trim();
                    InputStream in = code >= 400 ? conn.getErrorStream()
                            : conn.getInputStream();
                    if (in != null) {
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0 && bos.size() < 200_000)
                            bos.write(buf, 0, n);
                        in.close();
                        respBody = bos.toString("UTF-8");
                    }
                    conn.disconnect();
                    statusLine = (code >= 200 && code < 300 ? "✅ " : "⚠️ ")
                            + "Status " + code + " — " + ApiExplainer.statusMeaning(code)
                            + " • " + ms + "ms";
                } catch (Exception e) {
                    statusLine = "⚠️ ပို့လို့ မရဘူး — " + e.getMessage()
                            + "\nInternet ရှိရဲ့လား၊ URL မှန်ရဲ့လား စစ်ကြည့်ပါ";
                }
                final String fStatus = statusLine;
                final String fBody = prettyJson(respBody);
                final String fHeaders = respHeaders;
                runOnUiThread(() -> {
                    send.setEnabled(true);
                    send.setText("🚀 ပို့မယ်");
                    result.setText(fStatus);
                    resultBox.removeAllViews();
                    if (!fHeaders.isEmpty())
                        addDetailSection(resultBox, "Response Headers", fHeaders, true);
                    if (!fBody.isEmpty()) {
                        String shown = fBody.length() > 20000
                                ? fBody.substring(0, 20000) + "\n… (ရှည်လို့ ဖြတ်ထားတယ်)"
                                : fBody;
                        addDetailSection(resultBox, "Response", shown, true);
                        Button copyResp = new Button(this);
                        copyResp.setText("Response ကူးမယ်");
                        copyResp.setTextColor(GREEN_TXT);
                        copyResp.setTextSize(13);
                        copyResp.setAllCaps(false);
                        copyResp.setBackground(rounded(CARD, BORDER, 12));
                        copyResp.setPadding(dp(14), dp(10), dp(14), dp(10));
                        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                        crLp.setMargins(0, dp(12), 0, 0);
                        copyResp.setOnClickListener(vv -> {
                            ClipboardManager cm = (ClipboardManager)
                                    getSystemService(Context.CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(ClipData.newPlainText("response", fBody));
                            Toast.makeText(this, "Response ကူးပြီးပြီ ✅",
                                    Toast.LENGTH_SHORT).show();
                        });
                        resultBox.addView(copyResp, crLp);
                    }
                });
            }).start();
        });
        dialog.show();
    }


    // ================= Proxy =================

    private void updateProxyChip() {
        if (proxyChip != null)
            proxyChip.setVisibility(proxyEnabled && !proxyHost.isEmpty() && proxyPort > 0
                    ? View.VISIBLE : View.GONE);
    }

    private Proxy currentProxy() {
        if (!proxyEnabled || proxyHost.isEmpty() || proxyPort <= 0) return null;
        Proxy.Type type = "SOCKS5".equals(proxyType) ? Proxy.Type.SOCKS : Proxy.Type.HTTP;
        return new Proxy(type, new InetSocketAddress(proxyHost, proxyPort));
    }

    // Open a connection through the configured proxy (tester + IP test).
    private HttpURLConnection openConn(String url) throws Exception {
        Proxy proxy = currentProxy();
        HttpURLConnection conn;
        if (proxy != null) {
            if (!proxyUser.isEmpty()) {
                final String u = proxyUser;
                final String pw = proxyPass;
                Authenticator.setDefault(new Authenticator() {
                    @Override
                    protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(u, pw.toCharArray());
                    }
                });
            }
            conn = (HttpURLConnection) new URL(url).openConnection(proxy);
            if (proxy.type() == Proxy.Type.HTTP && !proxyUser.isEmpty()) {
                String cred = Base64.encodeToString(
                        (proxyUser + ":" + proxyPass).getBytes(StandardCharsets.UTF_8),
                        Base64.NO_WRAP);
                conn.setRequestProperty("Proxy-Authorization", "Basic " + cred);
            }
        } else {
            conn = (HttpURLConnection) new URL(url).openConnection();
        }
        return conn;
    }

    // Apparent IP via ipify; proxy == null means direct, Proxy.NO_PROXY forces direct.
    private String fetchIp(Proxy proxy) {
        try {
            HttpURLConnection conn;
            if (proxy == null) {
                conn = (HttpURLConnection) new URL("https://api.ipify.org?format=json")
                        .openConnection(Proxy.NO_PROXY);
            } else {
                if (!proxyUser.isEmpty()) {
                    final String u = proxyUser;
                    final String pw = proxyPass;
                    Authenticator.setDefault(new Authenticator() {
                        @Override
                        protected PasswordAuthentication getPasswordAuthentication() {
                            return new PasswordAuthentication(u, pw.toCharArray());
                        }
                    });
                }
                conn = (HttpURLConnection) new URL("https://api.ipify.org?format=json")
                        .openConnection(proxy);
                if (proxy.type() == Proxy.Type.HTTP && !proxyUser.isEmpty()) {
                    String cred = Base64.encodeToString(
                            (proxyUser + ":" + proxyPass).getBytes(StandardCharsets.UTF_8),
                            Base64.NO_WRAP);
                    conn.setRequestProperty("Proxy-Authorization", "Basic " + cred);
                }
            }
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("User-Agent", DESKTOP_UA);
            if (conn.getResponseCode() != 200) { conn.disconnect(); return null; }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (InputStream in = conn.getInputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0 && bos.size() < 10000) bos.write(buf, 0, n);
            }
            conn.disconnect();
            String ip = new JSONObject(bos.toString("UTF-8")).optString("ip", "");
            return ip.isEmpty() ? null : ip;
        } catch (Exception e) {
            return null;
        }
    }

    private String prettyJson(String body) {
        if (body == null) return "";
        String t = body.trim();
        try {
            if (t.startsWith("{")) return new JSONObject(t).toString(2);
            if (t.startsWith("[")) return new JSONArray(t).toString(2);
        } catch (Exception ignored) {}
        return body;
    }
}

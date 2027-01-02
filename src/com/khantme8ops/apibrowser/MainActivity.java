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
import android.provider.MediaStore;
import android.os.Build;
import android.os.Environment;
import android.content.ContentValues;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.content.res.Configuration;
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
import rikka.shizuku.Shizuku;
import moe.shizuku.server.IShizukuService;
import moe.shizuku.server.IRemoteProcess;
import android.os.ParcelFileDescriptor;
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
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {

    static class Req {
        String method = "?";
        String url = "";
        String type = "api"; // api | resource
        int status = 0;
        String payload = "";
        String response = "";
        String note = "";
    }

    // Theme palette — clean iOS-settings style, light + dark.
    private int BG, PANEL, CARD, BORDER, GREEN, GREEN2, GREEN_TXT, BLUE_TXT,
            RED_TXT, TXT, MUTED, CHIP_ON, SOFT_GREEN, SOFT_BLUE, SOFT_RED,
            ICON_BG, WARN;
    private boolean darkMode = false;
    private boolean langEn = false;
    private boolean maskSecretsPref = true;
    private String lastApiResponse = "";

    private String s(String mm, String en) { return langEn ? en : mm; }

    private void applyPalette() {
        String theme = prefs.getString("theme", "system");
        if ("dark".equals(theme)) darkMode = true;
        else if ("light".equals(theme)) darkMode = false;
        else darkMode = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (darkMode) {
            BG = Color.parseColor("#010409"); PANEL = Color.parseColor("#161b22");
            CARD = Color.parseColor("#0d1117"); BORDER = Color.parseColor("#21262d");
            GREEN = Color.parseColor("#238636"); GREEN2 = Color.parseColor("#2ea043");
            GREEN_TXT = Color.parseColor("#3fb950"); BLUE_TXT = Color.parseColor("#58a6ff");
            RED_TXT = Color.parseColor("#f85149"); TXT = Color.parseColor("#e6edf3");
            MUTED = Color.parseColor("#7d8590"); CHIP_ON = CHIP_ON;
            SOFT_GREEN = SOFT_GREEN; SOFT_BLUE = SOFT_BLUE;
            SOFT_RED = SOFT_RED; ICON_BG = Color.parseColor("#21262d");
            WARN = WARN;
        } else {
            BG = Color.parseColor("#f5f5f7"); PANEL = Color.parseColor("#ffffff");
            CARD = Color.parseColor("#ffffff"); BORDER = Color.parseColor("#e5e5ea");
            GREEN = Color.parseColor("#34c759"); GREEN2 = Color.parseColor("#28a745");
            GREEN_TXT = Color.parseColor("#248a3d"); BLUE_TXT = Color.parseColor("#007aff");
            RED_TXT = Color.parseColor("#ff3b30"); TXT = Color.parseColor("#111111");
            MUTED = Color.parseColor("#8a8a8e"); CHIP_ON = Color.parseColor("#007aff");
            SOFT_GREEN = Color.parseColor("#e6f7ec"); SOFT_BLUE = Color.parseColor("#e8f1fe");
            SOFT_RED = Color.parseColor("#ffe9e8"); ICON_BG = Color.parseColor("#f5f5f7");
            WARN = Color.parseColor("#b25e09");
        }
    }

    // ---- line icons (vector drawables, tinted per theme) ----
    private ImageView icon(String name, int sizeDp, int tint) {
        ImageView iv = new ImageView(this);
        int id = getResources().getIdentifier(name, "drawable", getPackageName());
        if (id != 0) iv.setImageResource(id);
        iv.setColorFilter(tint);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return iv;
    }

    private void setBtnIcon(Button b, String name) {
        int id = getResources().getIdentifier(name, "drawable", getPackageName());
        if (id == 0) return;
        android.graphics.drawable.Drawable d =
                getResources().getDrawable(id, getTheme()).mutate();
        d.setTint(Color.WHITE);
        int sz = dp(18);
        d.setBounds(0, 0, sz, sz);
        b.setCompoundDrawables(d, null, null, null);
        b.setCompoundDrawablePadding(dp(8));
    }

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
    private LinearLayout navWeb;
    private LinearLayout navApk;
    private LinearLayout navHistory;
    private LinearLayout navTools;
    private LinearLayout navSettings;
    private ScrollView toolsScreen;
    private LinearLayout savedList;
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
    private File lastApkFile;
    private String lastApkName = "";
    private String lastApkLabel = "";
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
                new int[]{GREEN, GREEN2});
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
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        langEn = "en".equals(prefs.getString("lang", "mm"));
        ApiExplainer.EN = langEn;
        ApkAnalyzer.EN = langEn;
        maskSecretsPref = prefs.getBoolean("maskSecrets", true);
        applyPalette();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        int sysUi = getWindow().getDecorView().getSystemUiVisibility();
        if (!darkMode) sysUi |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        else sysUi &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().getDecorView().setSystemUiVisibility(sysUi);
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
        FrameLayout logo = new FrameLayout(this);
        GradientDrawable logoBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{GREEN, GREEN2});
        logoBg.setCornerRadius(dp(11));
        logo.setBackground(logoBg);
        ImageView bolt = icon("ic_bolt", 22, Color.WHITE);
        FrameLayout.LayoutParams boltLp = new FrameLayout.LayoutParams(dp(22), dp(22));
        boltLp.gravity = Gravity.CENTER;
        logo.addView(bolt, boltLp);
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
        sub.setText(s("Network tab ပါတဲ့ browser", "Browser with a Network tab"));
        sub.setTextColor(MUTED);
        sub.setTextSize(11);
        titles.addView(sub);
        header.addView(titles, tiLp);
        proxyChip = new TextView(this);
        proxyChip.setText("Proxy");
        proxyChip.setTextColor(GREEN_TXT);
        proxyChip.setTextSize(11);
        proxyChip.setTypeface(Typeface.DEFAULT_BOLD);
        proxyChip.setBackground(rounded(SOFT_GREEN, GREEN, 999));
        proxyChip.setPadding(dp(10), dp(5), dp(10), dp(5));
        proxyChip.setVisibility(proxyEnabled && !proxyHost.isEmpty() && proxyPort > 0
                ? View.VISIBLE : View.GONE);
        header.addView(proxyChip);
        ImageView gear = icon("ic_gear", 24, MUTED);
        gear.setPadding(dp(6), dp(6), dp(6), dp(6));
        LinearLayout.LayoutParams gearLp =
                new LinearLayout.LayoutParams(dp(38), dp(38));
        gearLp.setMargins(dp(4), 0, 0, 0);
        gear.setOnClickListener(v -> showTab(4));
        header.addView(gear, gearLp);
        root.addView(header);

        // ---- Address bar ----
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(10), dp(10), dp(10));

        top.addView(navButton("ic_back", v -> { if (web.canGoBack()) web.goBack(); }));
        top.addView(navButton("ic_forward", v -> { if (web.canGoForward()) web.goForward(); }));
        top.addView(navButton("ic_refresh", v -> web.reload()));

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(rounded(CARD, BORDER, 14));
        pill.setPadding(dp(12), 0, dp(8), 0);
        pill.addView(icon("ic_lock", 15, MUTED));
        address = new EditText(this);
        address.setText("music.youtube.com");
        address.setSingleLine(true);
        address.setTextSize(14);
        address.setTextColor(TXT);
        address.setHintTextColor(MUTED);
        address.setHint(s("website လိပ်စာ ရိုက်ပါ", "Type a website address"));
        address.setBackgroundColor(Color.TRANSPARENT);
        address.setPadding(dp(6), dp(9), dp(4), dp(9));
        address.setOnEditorActionListener((v, actionId, event) -> { loadAddress(); return true; });
        pill.addView(address, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pillLp.setMargins(dp(4), 0, dp(8), 0);
        top.addView(pill, pillLp);

        Button go = new Button(this);
        go.setText(s("သွားမယ်", "Go"));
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

        chipApi = chip(s("API ပဲ", "API only"), apiOnly);
        chipApi.setOnClickListener(v -> setFilter(true));
        head.addView(chipApi);
        chipAll = chip(s("အားလုံး", "All"), !apiOnly);
        chipAll.setOnClickListener(v -> setFilter(false));
        head.addView(chipAll);
        Button clear = new Button(this);
        clear.setText(s("ရှင်းမယ်", "Clear"));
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
        toolsScreen = buildToolsScreen();
        toolsScreen.setVisibility(View.GONE);
        container.addView(toolsScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        settingsScreen = buildSettingsScreen();
        settingsScreen.setVisibility(View.GONE);
        container.addView(settingsScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        outer.addView(container, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(buildBottomNav());
        setContentView(outer);
        String restoreUrl = prefs.getString("restoreUrl", "");
        if (!restoreUrl.isEmpty()) {
            address.setText(restoreUrl);
            prefs.edit().remove("restoreUrl").apply();
        }
        loadAddress();
        if (!prefs.getBoolean("introSeen", false)) showIntro(false);
        int restoreTab = prefs.getInt("restoreTab", 0);
        if (restoreTab != 0) {
            prefs.edit().remove("restoreTab").apply();
            showTab(restoreTab);
        }
    }

    private ImageView navButton(String iconName, View.OnClickListener click) {
        ImageView b = icon(iconName, 20, MUTED);
        b.setPadding(dp(5), dp(5), dp(5), dp(5));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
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
            b.setBackground(rounded(CHIP_ON, CHIP_ON, 999));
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
            mColor = RED_TXT; mBg = SOFT_RED;
        } else if ("POST".equalsIgnoreCase(r.method)) {
            mColor = BLUE_TXT; mBg = SOFT_BLUE;
        } else if ("GET".equalsIgnoreCase(r.method)) {
            mColor = GREEN_TXT; mBg = SOFT_GREEN;
        } else {
            mColor = RED_TXT; mBg = SOFT_RED;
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
            st.setBackground(rounded(ok ? SOFT_GREEN : SOFT_RED, 0, 999));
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
        String masked = (maskable && maskSecretsPref) ? ApiExplainer.maskSecrets(rawText) : rawText;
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
            ImageView eye = icon("ic_eye", 22, MUTED);
            eye.setPadding(dp(4), dp(2), dp(2), dp(2));
            eye.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(30)));
            final boolean[] shown = {false};
            eye.setOnClickListener(v -> {
                shown[0] = !shown[0];
                body.setText(shown[0] ? rawText : masked);
                int id = getResources().getIdentifier(
                        shown[0] ? "ic_eye_off" : "ic_eye", "drawable", getPackageName());
                if (id != 0) eye.setImageResource(id);
                eye.setColorFilter(MUTED);
            });
            row.addView(eye);
        }
        parent.addView(row);
    }

    private void addGuideSection(LinearLayout parent, String heading, String text) {
        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextColor(GREEN_TXT);
        h.setTextSize(13);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setPadding(0, dp(14), 0, dp(4));
        parent.addView(h);
        TextView body = new TextView(this);
        body.setText(text);
        body.setTextColor(TXT);
        body.setTextSize(13.5f);
        body.setLineSpacing(0, 1.35f);
        body.setTextIsSelectable(true);
        parent.addView(body);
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
                + s(" — ဒီ API က ဘာလုပ်တာလဲ", " — what does this API do"));
        title.setTextColor(TXT);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackground(rounded(BG, BORDER, 10));
        content.setPadding(dp(12), dp(12), dp(12), dp(12));
        addGuideSection(content, s("ဒီ API က ဘာလုပ်တာလဲ", "What it does"),
                ApiExplainer.fullExplanation(r.method, r.url, r.payload, r.status));
        addGuideSection(content, s("အသုံးပြုနည်း လမ်းညွှန်", "Usage guide"),
                ApiExplainer.usageGuide(r.method, r.url, r.payload, r.status));
        addDetailSection(content, "URL", r.url, true);
        if (r.payload != null && !r.payload.isEmpty())
            addDetailSection(content, s("Payload (ပို့တာ)", "Payload (sent)"), r.payload, true);
        if (r.response != null && !r.response.isEmpty())
            addDetailSection(content, s("Response (ပြန်ရတာ)", "Response (received)"), r.response, true);
        if (r.note != null && !r.note.isEmpty())
            addDetailSection(content, s("တွေ့တဲ့နေရာ", "Found in"), r.note, false);
        if ("resource".equals(r.type))
            addDetailSection(content, null,
                    s("(ဒါက page resource — API အစစ်တွေက Network စာရင်းထဲက အရောင်နဲ့ ပြထားတာတွေ)",
                      "(This is a page resource — real APIs are the colored rows in the Network list)"), false);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.58));
        sLp.setMargins(0, dp(12), 0, dp(12));
        sheet.addView(scroll, sLp);

        Button test = new Button(this);
        test.setText(s("စမ်းသပ်မယ်", "Test it"));
        setBtnIcon(test, "ic_flask");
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
        copy.setText(s("URL ကူးမယ်", "Copy URL"));
        setBtnIcon(copy, "ic_copy");
        copy.setTextColor(Color.WHITE);
        copy.setTextSize(14);
        copy.setTypeface(Typeface.DEFAULT_BOLD);
        copy.setAllCaps(false);
        copy.setBackground(rounded(GREEN, 0, 10));
        copy.setPadding(dp(16), dp(12), dp(16), dp(12));
        sheet.addView(copy, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout detailActions = new LinearLayout(this);
        detailActions.setOrientation(LinearLayout.HORIZONTAL);
        Button saveBtn = new Button(this);
        saveBtn.setText(s("သိမ်းမယ်", "Save API"));
        saveBtn.setTextColor(GREEN_TXT);
        saveBtn.setTextSize(13.5f);
        saveBtn.setTypeface(Typeface.DEFAULT_BOLD);
        saveBtn.setAllCaps(false);
        saveBtn.setBackground(rounded(CARD, BORDER, 10));
        saveBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        saveBtn.setOnClickListener(v -> promptSaveApi(guessMethod(r), r.url,
                new ArrayList<>(), r.payload == null ? "" : r.payload));
        LinearLayout.LayoutParams daLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        daLp.setMargins(0, dp(10), dp(8), 0);
        detailActions.addView(saveBtn, daLp);
        Button exportBtn = new Button(this);
        exportBtn.setText(s("Code ထုတ်မယ်", "Export code"));
        exportBtn.setTextColor(GREEN_TXT);
        exportBtn.setTextSize(13.5f);
        exportBtn.setTypeface(Typeface.DEFAULT_BOLD);
        exportBtn.setAllCaps(false);
        exportBtn.setBackground(rounded(CARD, BORDER, 10));
        exportBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        exportBtn.setOnClickListener(v -> showExport(guessMethod(r), r.url,
                new ArrayList<>(), r.payload == null ? "" : r.payload));
        LinearLayout.LayoutParams deLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        deLp.setMargins(0, dp(10), 0, 0);
        detailActions.addView(exportBtn, deLp);
        sheet.addView(detailActions);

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
            Toast.makeText(this, s("URL ကူးပြီးပြီ ✅", "URL copied ✅"), Toast.LENGTH_SHORT).show();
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

    private View buildBottomNav() {
        // Floating pill navigation, iOS style.
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setBackgroundColor(BG);
        wrap.setPadding(dp(16), dp(4), dp(16), dp(14));
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackground(rounded(CARD, BORDER, 999));
        nav.setPadding(dp(8), dp(6), dp(8), dp(6));
        nav.setElevation(dp(6));
        navWeb = navTab("ic_globe", "Website", true);
        navWeb.setOnClickListener(v -> showTab(0));
        nav.addView(navWeb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        navApk = navTab("ic_package", "APK", false);
        navApk.setOnClickListener(v -> showTab(1));
        nav.addView(navApk, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        navHistory = navTab("ic_clock", "History", false);
        navHistory.setOnClickListener(v -> showTab(2));
        nav.addView(navHistory, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        navTools = navTab("ic_flask", "Tools", false);
        navTools.setOnClickListener(v -> showTab(3));
        nav.addView(navTools, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        navSettings = navTab("ic_gear", "Settings", false);
        navSettings.setOnClickListener(v -> showTab(4));
        nav.addView(navSettings, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        wrap.addView(nav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private LinearLayout navTab(String iconName, String label, boolean on) {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setGravity(Gravity.CENTER);
        tab.setPadding(0, dp(6), 0, dp(6));
        tab.addView(icon(iconName, 22, on ? GREEN_TXT : MUTED));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(10.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, dp(2), 0, 0);
        tab.addView(tv);
        styleNavTab(tab, on);
        return tab;
    }

    private void styleNavTab(LinearLayout tab, boolean on) {
        if (tab == null) return;
        tab.setBackground(on ? rounded(SOFT_GREEN, 0, 999)
                : rounded(Color.TRANSPARENT, 0, 999));
        ImageView iv = (ImageView) tab.getChildAt(0);
        iv.setColorFilter(on ? GREEN_TXT : MUTED);
        TextView tv = (TextView) tab.getChildAt(1);
        tv.setTextColor(on ? GREEN_TXT : MUTED);
        tv.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private void showTab(int tab) {
        currentTab = tab;
        websiteScreen.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        apkScreen.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        historyScreen.setVisibility(tab == 2 ? View.VISIBLE : View.GONE);
        toolsScreen.setVisibility(tab == 3 ? View.VISIBLE : View.GONE);
        settingsScreen.setVisibility(tab == 4 ? View.VISIBLE : View.GONE);
        styleNavTab(navWeb, tab == 0);
        styleNavTab(navApk, tab == 1);
        styleNavTab(navHistory, tab == 2);
        styleNavTab(navTools, tab == 3);
        styleNavTab(navSettings, tab == 4);
        View shown = tab == 0 ? websiteScreen : tab == 1 ? apkScreen
                : tab == 2 ? historyScreen : tab == 3 ? toolsScreen : settingsScreen;
        fadeIn(shown);
        if (tab == 2) renderHistory();
        if (tab == 3) renderSavedApis();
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
        ImageView big = icon("ic_package", 56, GREEN_TXT);
        card.addView(big);
        TextView cardTitle = new TextView(this);
        cardTitle.setText(s("APK ဖိုင် ရွေးပါ", "Choose an APK file"));
        cardTitle.setTextColor(TXT);
        cardTitle.setTextSize(16);
        cardTitle.setTypeface(Typeface.DEFAULT_BOLD);
        cardTitle.setGravity(Gravity.CENTER);
        cardTitle.setPadding(0, dp(8), 0, dp(4));
        card.addView(cardTitle);
        TextView cardSub = new TextView(this);
        cardSub.setText(s("APK ကို ခွဲဖတ်ပြီး code ထဲက\nAPI လိပ်စာတွေ ထုတ်ပြပေးမယ်",
                "Reads the APK and shows the\nAPI addresses inside its code"));
        cardSub.setTextColor(MUTED);
        cardSub.setTextSize(12.5f);
        cardSub.setGravity(Gravity.CENTER);
        card.addView(cardSub);
        Button pick = new Button(this);
        pick.setText(s("APK ရွေးမယ်", "Choose APK"));
        setBtnIcon(pick, "ic_package");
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
                Toast.makeText(this, s("ဖိုင်ရွေးတဲ့ app မတွေ့ဘူး", "No file picker app found"), Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(pick, pickLp);
        col.addView(card);
        col.addView(buildShizukuCard());

        apkStatus = new TextView(this);
        apkStatus.setTextColor(MUTED);
        apkStatus.setTextSize(12.5f);
        apkStatus.setPadding(dp(2), dp(14), dp(2), dp(6));
        col.addView(apkStatus);

        apkFilter = new EditText(this);
        apkFilter.setHint(s("API လိပ်စာ ရှာရန်…", "Search API addresses…"));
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
        apkStatus.setText(s("ဖိုင်ကူးနေတယ်… ", "Copying file… ") + fileName);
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
                                + " • " + perms + s(" ခု permission", " permissions");
                    }
                } catch (Exception ignored) {}
                final String appInfo = infoText;
                final String fhLabel = hLabel, fhPkg = hPkg, fhVer = hVer;
                runOnUiThread(() -> apkStatus.setText(s("ခွဲဖတ်နေတယ်… ", "Analyzing… ") + fileName));
                ApkAnalyzer.Result result = new ApkAnalyzer().analyze(tmp,
                        msg -> runOnUiThread(() -> apkStatus.setText(msg)));
                runOnUiThread(() -> {
                    if (result.error != null) {
                        apkStatus.setText("⚠️ " + result.error);
                        return;
                    }
                    apkResult = result;
                    lastApkFile = tmp;
                    lastApkName = fileName;
                    lastApkLabel = fhLabel;
                    apkStatus.setText((appInfo == null ? "📱 " + fileName : appInfo)
                            + s("\nစာသား ", "\nChecked ") + result.stringsScanned
                            + s(" ခု စစ်ပြီးပြီ", " strings"));
                    apkFilter.setVisibility(View.VISIBLE);
                    renderApkResults();
                    if (saveHistory) saveHistoryEntry(fhLabel, fhPkg, fhVer, result);
                });
            } catch (Exception e) {
                runOnUiThread(() -> apkStatus.setText(
                        s("⚠️ ဖိုင်ဖတ်လို့ မရဘူး — APK ဖိုင် မှန်ရဲ့လား စစ်ကြည့်ပါ",
                          "⚠️ Could not read the file — check it is a real APK")));
            }
        }).start();
    }

    // Analyze an APK file already on disk (file picker copy or Shizuku copy).
    private void analyzePickedFile(File tmp, String fileName) {
        apkStatus.setText(s("ခွဲဖတ်နေတယ်… ", "Analyzing… ") + fileName);
        apkResults.removeAllViews();
        apkFilter.setVisibility(View.GONE);
        new Thread(() -> {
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
                            + " • " + perms + s(" ခု permission", " permissions");
                }
            } catch (Exception ignored) {}
            final String appInfo = infoText;
            final String fhLabel = hLabel, fhPkg = hPkg, fhVer = hVer;
            ApkAnalyzer.Result result = new ApkAnalyzer().analyze(tmp,
                    msg -> runOnUiThread(() -> apkStatus.setText(msg)));
            runOnUiThread(() -> {
                if (result.error != null) {
                    apkStatus.setText("⚠️ " + result.error);
                    return;
                }
                apkResult = result;
                lastApkFile = tmp;
                lastApkName = fileName;
                lastApkLabel = fhLabel;
                apkStatus.setText((appInfo == null ? "📱 " + fileName : appInfo)
                        + s("\nစာသား ", "\nChecked ") + result.stringsScanned
                        + s(" ခု စစ်ပြီးပြီ", " strings"));
                apkFilter.setVisibility(View.VISIBLE);
                renderApkResults();
                if (saveHistory) saveHistoryEntry(fhLabel, fhPkg, fhVer, result);
            });
        }).start();
    }

    private void renderApkResults() {
        if (apkResult == null) return;
        apkResults.removeAllViews();
        if (lastApkFile != null && lastApkFile.exists()) {
            Button reportBtn = new Button(this);
            reportBtn.setText(s("Report ထုတ်မယ် — Muse ကို ပို့ဖို့",
                    "Export report — send to Muse"));
            reportBtn.setTextColor(Color.WHITE);
            reportBtn.setTextSize(14);
            reportBtn.setTypeface(Typeface.DEFAULT_BOLD);
            reportBtn.setAllCaps(false);
            reportBtn.setBackground(gradient());
            reportBtn.setPadding(dp(20), dp(12), dp(20), dp(12));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.setMargins(0, dp(12), 0, dp(4));
            reportBtn.setOnClickListener(v -> exportApkReport());
            apkResults.addView(reportBtn, rLp);
            TextView reportSub = new TextView(this);
            reportSub.setText(s("APK အကြီးကြီး ပို့စရာ မလိုဘူး — ဒီ report ဖိုင်သေးသေးလေးကို Muse ကို ပို့လိုက်၊ အကုန် နားလည်မယ်",
                    "No need to send the big APK — send this small report file to Muse instead"));
            reportSub.setTextColor(MUTED);
            reportSub.setTextSize(12);
            reportSub.setPadding(dp(2), dp(4), dp(2), dp(4));
            apkResults.addView(reportSub);
        }
        String q = apkFilter.getText().toString().trim().toLowerCase(Locale.US);
        addSection(s("တွေ့တဲ့ API လိပ်စာများ (", "API addresses found (")
                + apkResult.endpoints.size() + s(" ခု)", ")"),
                apkResult.endpoints, q, true);
        if (!apkResult.reconstructed.isEmpty())
            addSection(s("ဆက်စပ်တွေ့တာ — host + path ဆက်ထားတာ (",
                    "Reconstructed — host + path joined (")
                    + apkResult.reconstructed.size() + s(" ခု)", ")"),
                    apkResult.reconstructed, q, true);
        if (!apkResult.hosts.isEmpty())
            addSection(s("Host များ (", "Hosts (") + apkResult.hosts.size() + s(" ခု)", ")"),
                    apkResult.hosts, q, true);
        if (!apkResult.paths.isEmpty())
            addSection(s("Path အပိုင်းများ (", "Path fragments (")
                    + apkResult.paths.size() + s(" ခု)", ")"),
                    apkResult.paths, q, true);
        if (apkResult.endpoints.isEmpty() && apkResult.hosts.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(s("API လိပ်စာ မတွေ့ဘူး — ဒီ app က လိပ်စာတွေကို ဝှက်ထားနိုင်တယ်",
                    "No API addresses found — this app may hide them"));
            none.setTextColor(MUTED);
            none.setTextSize(13);
            none.setPadding(dp(2), dp(12), dp(2), dp(12));
            apkResults.addView(none);
        }
    }

    private void exportApkReport() {
        if (apkResult == null || lastApkFile == null) return;
        final File apk = lastApkFile;
        final ApkAnalyzer.Result result = apkResult;
        Toast.makeText(this, s("Report ထုတ်နေတယ်…", "Building report…"),
                Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                ApkReport.Info info = new ApkReport.Info();
                info.label = lastApkLabel;
                info.fileName = lastApkName;
                String md = ApkReport.generate(apk, result, info);
                String name = ApkReport.fileNameFor(
                        lastApkLabel.isEmpty() ? lastApkName : lastApkLabel);
                saveAndShareReport(name, md);
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        s("⚠️ Report ထုတ်လို့ မရဘူး", "⚠️ Could not build the report"),
                        Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void saveAndShareReport(String name, String md) {
        try {
            byte[] bytes = md.getBytes(StandardCharsets.UTF_8);
            // 1) Save to Downloads (visible to the user)
            boolean savedDownloads = false;
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    cv.put(MediaStore.Downloads.MIME_TYPE, "text/markdown");
                    cv.put(MediaStore.Downloads.RELATIVE_PATH,
                            Environment.DIRECTORY_DOWNLOADS);
                    Uri uri = getContentResolver().insert(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        try (java.io.OutputStream out =
                                     getContentResolver().openOutputStream(uri)) {
                            if (out != null) { out.write(bytes); savedDownloads = true; }
                        }
                    }
                } catch (Exception ignored) {}
            }
            // 2) Cache copy for the share sheet (via ReportProvider)
            File dir = new File(getCacheDir(), "reports");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, name);
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(bytes); }
            Uri shareUri = Uri.parse("content://" + getPackageName()
                    + ".report/" + Uri.encode(name));
            final boolean saved = savedDownloads;
            runOnUiThread(() -> {
                Toast.makeText(this, saved
                        ? s("Report ကို Downloads ထဲ သိမ်းပြီးပြီ: ", "Report saved to Downloads: ") + name
                        : s("Report ထုတ်ပြီးပြီ: ", "Report ready: ") + name,
                        Toast.LENGTH_LONG).show();
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/markdown");
                send.putExtra(Intent.EXTRA_STREAM, shareUri);
                send.putExtra(Intent.EXTRA_SUBJECT, name);
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    startActivity(Intent.createChooser(send,
                            s("Report ကို Muse ကို ပို့မယ်", "Send report to Muse")));
                } catch (Exception e) {
                    Toast.makeText(this, s("Share လုပ်စရာ app မတွေ့ဘူး — Downloads ထဲက ဖိုင်ကို ကိုယ်တိုင် ပို့ပါ",
                            "No share app found — send the file from Downloads"),
                            Toast.LENGTH_LONG).show();
                }
            });
        } catch (Exception e) {
            runOnUiThread(() -> Toast.makeText(this,
                    s("⚠️ Report သိမ်းလို့ မရဘူး", "⚠️ Could not save the report"),
                    Toast.LENGTH_LONG).show());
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
            pill.setBackground(rounded(SOFT_BLUE, 0, 6));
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
                    lt.append(s(" • ဝှက်ထားတာကို ဖော်တွေ့တာ", " • recovered from hiding"));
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
                    r.note = src
                            + (apkResult.recovered.contains(item)
                               ? s("\nဝှက်ထားတာကို ဖော်တွေ့တာ",
                                   "\nRecovered from hiding") : "");
                showDetail(r);
            });
            apkResults.addView(row);
        }
        if (filtered.size() > cap) {
            TextView more = new TextView(this);
            more.setText(s("… နောက်ထပ် ", "… ") + (filtered.size() - cap)
                    + s(" ခု ရှိသေးတယ် — အပေါ်က ရှာတဲ့နေရာမှာ ရှာကြည့်",
                        " more — use the search box above"));
            more.setTextColor(MUTED);
            more.setTextSize(12);
            more.setPadding(dp(2), dp(8), dp(2), dp(8));
            apkResults.addView(more);
        }
    }



    // ================= Intro (onboarding) =================

    private void showIntro(boolean replay) {
        String[][] pages = {
            {"ic_globe", s("API Browser မှ ကြိုဆိုပါတယ်", "Welcome to API Browser"),
             s("Website တစ်ခုကို ဖွင့်လိုက်တာနဲ့ သူက နောက်ကွယ်မှာ ခေါ်နေတဲ့ "
               + "API request တွေကို Network tab မှာ တိုက်ရိုက် မြင်ရမယ်။",
               "Open any website and watch the API requests it makes "
               + "behind the scenes, live in the Network tab.")},
            {"ic_package", s("APK ခွဲခြမ်းမယ်", "Analyze APKs"),
             s("APK ဖိုင်ကို ခွဲဖတ်ပြီး code ထဲမှာ ဝှက်ထားတဲ့ API လိပ်စာတွေကိုပါ "
               + "ဖော်ထုတ်ပြပေးမယ်။",
               "Reads an APK and uncovers the API addresses hidden "
               + "inside its code.")},
            {"ic_flask", s("စမ်းသပ်ပြီး နားလည်မယ်", "Test and understand"),
             s("API တစ်ခုကို နှိပ်လိုက်ရင် ဘာလုပ်တာလဲ၊ ဘယ်လို သုံးရမလဲ ဆိုတာ "
               + "လူလို ရှင်းပြပေးပြီး တိုက်ရိုက် စမ်းသပ်လို့လည်း ရတယ်။",
               "Tap any API for a friendly explanation of what it does "
               + "and how to use it — then test it right away.")},
            {"ic_shield", s("Shizuku နဲ့ Proxy", "Shizuku and Proxy"),
             s("Shizuku ချိတ်ရင် ဖုန်းထဲက app တွေကို တိုက်ရိုက် ခွဲခြမ်းလို့ရပြီး "
               + "Proxy နဲ့ ကိုယ့်လိပ်စာကို ဝှက်ထားလို့ရတယ်။",
               "Connect Shizuku to analyze installed apps directly, "
               + "and hide your address behind a proxy.")},
        };
        final int[] page = {0};
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(28), dp(36), dp(28), dp(28));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.END);
        TextView skip = new TextView(this);
        skip.setText(s("ကျော်မယ်", "Skip"));
        skip.setTextColor(MUTED);
        skip.setTextSize(14);
        skip.setPadding(dp(10), dp(6), dp(2), dp(6));
        topRow.addView(skip);
        root.addView(topRow);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(content, cLp);

        LinearLayout dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER);
        dots.setPadding(0, dp(10), 0, dp(20));
        root.addView(dots);

        Button next = new Button(this);
        next.setTextColor(Color.WHITE);
        next.setTextSize(15);
        next.setTypeface(Typeface.DEFAULT_BOLD);
        next.setAllCaps(false);
        next.setBackground(gradient());
        next.setPadding(dp(16), dp(14), dp(16), dp(14));
        root.addView(next, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView credit = new TextView(this);
        credit.setText(s("ဖန်တီးသူ — ", "Developer — ") + "Hein Min Khant");
        credit.setTextColor(MUTED);
        credit.setTextSize(12);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(16), 0, 0);
        root.addView(credit);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(root).create();
        dialog.setCancelable(false);
        Window w = dialog.getWindow();
        if (w != null) w.setBackgroundDrawable(rounded(BG, 0, 0));

        Runnable finish = () -> {
            prefs.edit().putBoolean("introSeen", true).apply();
            dialog.dismiss();
        };
        skip.setOnClickListener(v -> finish.run());

        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            content.removeAllViews();
            View spacer1 = new View(this);
            content.addView(spacer1, new LinearLayout.LayoutParams(1, 0, 1f));
            FrameLayout circle = new FrameLayout(this);
            circle.setBackground(rounded(SOFT_GREEN, 0, 999));
            ImageView iv = icon(pages[page[0]][0], 64, GREEN_TXT);
            FrameLayout.LayoutParams ivLp = new FrameLayout.LayoutParams(dp(64), dp(64));
            ivLp.gravity = Gravity.CENTER;
            circle.addView(iv, ivLp);
            content.addView(circle, new LinearLayout.LayoutParams(dp(132), dp(132)));
            TextView title = new TextView(this);
            title.setText(pages[page[0]][1]);
            title.setTextColor(TXT);
            title.setTextSize(23);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setGravity(Gravity.CENTER);
            title.setPadding(0, dp(28), 0, dp(10));
            content.addView(title);
            TextView desc = new TextView(this);
            desc.setText(pages[page[0]][2]);
            desc.setTextColor(MUTED);
            desc.setTextSize(14.5f);
            desc.setGravity(Gravity.CENTER);
            desc.setLineSpacing(0, 1.4f);
            content.addView(desc);
            View spacer2 = new View(this);
            content.addView(spacer2, new LinearLayout.LayoutParams(1, 0, 1.2f));
            fadeIn(content);
            dots.removeAllViews();
            for (int i = 0; i < pages.length; i++) {
                View dot = new View(this);
                boolean on = i == page[0];
                dot.setBackground(rounded(on ? GREEN : BORDER, 0, 999));
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                        dp(on ? 22 : 8), dp(8));
                dLp.setMargins(dp(3), 0, dp(3), 0);
                dots.addView(dot, dLp);
            }
            boolean last = page[0] == pages.length - 1;
            next.setText(last ? s("စတင်မယ်", "Get started")
                    : s("နောက်တစ်ခု", "Next"));
            skip.setVisibility(last ? View.INVISIBLE : View.VISIBLE);
        };
        next.setOnClickListener(v -> {
            if (page[0] < pages.length - 1) {
                page[0]++;
                render[0].run();
            } else {
                finish.run();
            }
        });
        // swipe left/right
        final float[] downX = {0};
        root.setOnTouchListener((v, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                downX[0] = e.getX();
            } else if (e.getAction() == android.view.MotionEvent.ACTION_UP) {
                float dx = e.getX() - downX[0];
                if (dx < -dp(48) && page[0] < pages.length - 1) {
                    page[0]++;
                    render[0].run();
                } else if (dx > dp(48) && page[0] > 0) {
                    page[0]--;
                    render[0].run();
                }
            }
            return true;
        });
        render[0].run();
        dialog.show();
        if (w != null) w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
    }

    // ================= Shizuku =================
    // Scope: list installed apps and read their APK for analysis only.

    private TextView shizukuStatus;
    private Button shizukuAction;
    private Button shizukuApps;
    private boolean shizukuListenerAdded = false;

    private View buildShizukuCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(CARD, darkMode ? BORDER : 0, 20));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(14), 0, 0);
        card.setLayoutParams(lp);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(iconBadge("ic_shield"));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView tt = settingTitle(s("Shizuku နဲ့ ချိတ်မယ်", "Connect with Shizuku"));
        texts.addView(tt);
        shizukuStatus = settingSub("");
        texts.addView(shizukuStatus);
        head.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(head);
        TextView desc = settingSub(s(
                "Shizuku ချိတ်ထားရင် ဖုန်းထဲက app တွေကို စာရင်းကြည့်ပြီး "
                + "APK ဖိုင် ရွေးစရာ မလိုဘဲ တိုက်ရိုက် ခွဲခြမ်းလို့ရတယ်။",
                "With Shizuku connected you can list installed apps and "
                + "analyze their APK directly, no file picker needed."));
        desc.setPadding(0, dp(8), 0, 0);
        card.addView(desc);
        shizukuAction = new Button(this);
        shizukuAction.setTextColor(Color.WHITE);
        shizukuAction.setTextSize(14);
        shizukuAction.setTypeface(Typeface.DEFAULT_BOLD);
        shizukuAction.setAllCaps(false);
        shizukuAction.setBackground(gradient());
        shizukuAction.setPadding(dp(16), dp(11), dp(16), dp(11));
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aLp.setMargins(0, dp(12), 0, 0);
        card.addView(shizukuAction, aLp);
        shizukuApps = new Button(this);
        shizukuApps.setText(s("ဖုန်းထဲက app တွေ ကြည့်မယ်", "Browse installed apps"));
        setBtnIcon(shizukuApps, "ic_package");
        shizukuApps.setTextColor(Color.WHITE);
        shizukuApps.setTextSize(14);
        shizukuApps.setTypeface(Typeface.DEFAULT_BOLD);
        shizukuApps.setAllCaps(false);
        shizukuApps.setBackground(gradient());
        shizukuApps.setPadding(dp(16), dp(11), dp(16), dp(11));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.setMargins(0, dp(10), 0, 0);
        shizukuApps.setOnClickListener(v -> showInstalledApps());
        card.addView(shizukuApps, bLp);
        if (!shizukuListenerAdded) {
            shizukuListenerAdded = true;
            try {
                Shizuku.addBinderReceivedListenerSticky(() ->
                        runOnUiThread(this::refreshShizuku));
                Shizuku.addBinderDeadListener(() ->
                        runOnUiThread(this::refreshShizuku));
                Shizuku.addRequestPermissionResultListener((requestCode, grantResult) ->
                        runOnUiThread(this::refreshShizuku));
            } catch (Exception ignored) {}
        }
        refreshShizuku();
        return card;
    }

    private boolean shizukuInstalled() {
        try {
            getPackageManager().getPackageInfo("moe.shizuku.privileged.api", 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void refreshShizuku() {
        if (shizukuStatus == null) return;
        boolean installed = shizukuInstalled();
        boolean running = false;
        boolean granted = false;
        try {
            running = Shizuku.pingBinder();
            if (running) granted = Shizuku.checkSelfPermission()
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Exception ignored) {}
        shizukuApps.setVisibility(granted ? View.VISIBLE : View.GONE);
        if (!installed) {
            shizukuStatus.setText(s("Shizuku app မသွင်းရသေးဘူး",
                    "Shizuku app is not installed"));
            shizukuAction.setVisibility(View.VISIBLE);
            shizukuAction.setText(s("Shizuku ရယူမယ်", "Get Shizuku"));
            shizukuAction.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                            "https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api")));
                } catch (Exception e) {
                    Toast.makeText(this, s("Browser မတွေ့ဘူး", "No browser found"),
                            Toast.LENGTH_SHORT).show();
                }
            });
        } else if (!running) {
            shizukuStatus.setText(s("Shizuku မဖွင့်ရသေးဘူး — Shizuku app ထဲမှာ Start နှိပ်ပါ",
                    "Shizuku is not running — tap Start in the Shizuku app"));
            shizukuAction.setVisibility(View.VISIBLE);
            shizukuAction.setText(s("Shizuku app ဖွင့်မယ်", "Open Shizuku app"));
            shizukuAction.setOnClickListener(v -> {
                try {
                    Intent i = getPackageManager()
                            .getLaunchIntentForPackage("moe.shizuku.privileged.api");
                    if (i != null) startActivity(i);
                } catch (Exception ignored) {}
            });
        } else if (!granted) {
            shizukuStatus.setText(s("ခွင့်ပြုချက် လိုတယ်",
                    "Permission needed"));
            shizukuAction.setVisibility(View.VISIBLE);
            shizukuAction.setText(s("ခွင့်ပြုချက် တောင်းမယ်", "Request permission"));
            shizukuAction.setOnClickListener(v -> {
                try { Shizuku.requestPermission(1001); }
                catch (Exception e) {
                    Toast.makeText(this, s("တောင်းလို့ မရဘူး", "Could not request"),
                            Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            shizukuStatus.setText(s("ချိတ်ပြီး ✅", "Connected ✅"));
            shizukuAction.setVisibility(View.GONE);
        }
    }

    // Run a shell command through Shizuku (uid 2000), return stdout.
    private String shizukuShell(String cmd) throws Exception {
        IShizukuService svc = IShizukuService.Stub.asInterface(Shizuku.getBinder());
        IRemoteProcess proc = svc.newProcess(
                new String[]{"sh", "-c", cmd}, null, null);
        StringBuilder sb = new StringBuilder();
        try (ParcelFileDescriptor.AutoCloseInputStream in =
                     new ParcelFileDescriptor.AutoCloseInputStream(proc.getInputStream())) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
        }
        proc.waitFor();
        return sb.toString();
    }

    private void showInstalledApps() {
        apkStatus.setText(s("App စာရင်း ယူနေတယ်…", "Loading app list…"));
        new Thread(() -> {
            try {
                String out = shizukuShell("pm list packages -3");
                List<String[]> apps = new ArrayList<>();
                PackageManager pm = getPackageManager();
                for (String line : out.split("\n")) {
                    String pkg = line.trim().replace("package:", "");
                    if (pkg.isEmpty()) continue;
                    String label = pkg;
                    try {
                        android.content.pm.ApplicationInfo ai =
                                pm.getApplicationInfo(pkg, 0);
                        label = String.valueOf(pm.getApplicationLabel(ai));
                    } catch (Exception ignored) {}
                    apps.add(new String[]{label, pkg});
                }
                apps.sort((a, b) -> a[0].compareToIgnoreCase(b[0]));
                runOnUiThread(() -> {
                    apkStatus.setText(s("App ", "") + apps.size()
                            + s(" ခု တွေ့တယ် — ခွဲခြမ်းချင်တဲ့ app ကို ရွေးပါ",
                                " apps found — pick one to analyze"));
                    String[] labels = new String[apps.size()];
                    for (int i = 0; i < apps.size(); i++)
                        labels[i] = apps.get(i)[0] + "\n" + apps.get(i)[1];
                    new AlertDialog.Builder(this)
                            .setTitle(s("ဖုန်းထဲက app တွေ", "Installed apps"))
                            .setItems(labels, (d, w) ->
                                    analyzeInstalledApp(apps.get(w)[1], apps.get(w)[0]))
                            .show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> apkStatus.setText(s(
                        "⚠️ App စာရင်း ယူလို့ မရဘူး — Shizuku ချိတ်ထားရဲ့လား စစ်ပါ",
                        "⚠️ Could not list apps — check Shizuku is connected")));
            }
        }).start();
    }

    private void analyzeInstalledApp(String pkg, String label) {
        apkStatus.setText(s("APK ကူးနေတယ်… ", "Copying APK… ") + label);
        new Thread(() -> {
            try {
                String pathOut = shizukuShell("pm path " + pkg).trim();
                String apkPath = null;
                for (String line : pathOut.split("\n")) {
                    String l = line.trim().replace("package:", "");
                    if (l.endsWith("base.apk")) { apkPath = l; break; }
                    if (apkPath == null && l.endsWith(".apk")) apkPath = l;
                }
                if (apkPath == null) throw new Exception("no apk path");
                File dir = getExternalFilesDir(null);
                if (dir == null) dir = getCacheDir();
                File dest = new File(dir, "shizuku-picked.apk");
                shizukuShell("cp '" + apkPath + "' '" + dest.getAbsolutePath() + "'");
                if (!dest.exists() || dest.length() == 0)
                    throw new Exception("copy failed");
                runOnUiThread(() -> analyzePickedFile(dest, label + ".apk"));
            } catch (Exception e) {
                runOnUiThread(() -> apkStatus.setText(s(
                        "⚠️ APK ကူးလို့ မရဘူး — ဖိုင်ရွေးတဲ့ နည်းနဲ့ စမ်းကြည့်ပါ",
                        "⚠️ Could not copy the APK — try the file picker instead")));
            }
        }).start();
    }

    // ================= Settings =================

    private TextView sectionHeader(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(MUTED);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(4), dp(18), dp(4), dp(8));
        return t;
    }

    private FrameLayout iconBadge(String iconName) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(rounded(ICON_BG, 0, 10));
        ImageView iv = icon(iconName, 19, TXT);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(19), dp(19));
        lp.gravity = Gravity.CENTER;
        f.addView(iv, lp);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(dp(34), dp(34));
        flp.setMargins(0, 0, dp(12), 0);
        f.setLayoutParams(flp);
        return f;
    }

    private LinearLayout settingRow(String iconName, String title, String sub, View right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(11), dp(14), dp(11));
        row.addView(iconBadge(iconName));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView tt = new TextView(this);
        tt.setText(title);
        tt.setTextColor(TXT);
        tt.setTextSize(14.5f);
        texts.addView(tt);
        if (sub != null && !sub.isEmpty()) {
            TextView st = new TextView(this);
            st.setText(sub);
            st.setTextColor(MUTED);
            st.setTextSize(11.5f);
            st.setPadding(0, dp(2), 0, 0);
            texts.addView(st);
        }
        row.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null) row.addView(right);
        return row;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        lp.setMargins(dp(60), 0, 0, 0);
        v.setLayoutParams(lp);
        return v;
    }

    private LinearLayout groupCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(CARD, darkMode ? BORDER : 0, 20));
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(20));
            }
        });
        return card;
    }

    private Switch makeSwitch(boolean initial, SwitchAction action) {
        Switch sw = new Switch(this);
        sw.setChecked(initial);
        sw.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{Color.WHITE, Color.WHITE}));
        sw.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{Color.parseColor("#34c759"),
                        darkMode ? BORDER : Color.parseColor("#e5e5ea")}));
        sw.setOnCheckedChangeListener((v, on) -> action.run(on));
        return sw;
    }

    private void restartApp() {
        prefs.edit().putInt("restoreTab", 3)
                .putString("restoreUrl", web == null || web.getUrl() == null ? "" : web.getUrl())
                .apply();
        recreate();
    }

    private ScrollView buildSettingsScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(18), dp(16), dp(24));
        TextView title = new TextView(this);
        title.setText("Settings");
        title.setTextColor(TXT);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(title);
        TextView sub = new TextView(this);
        sub.setText(s("လိုအပ်သလို ပြောင်းလို့ရတယ် — အလိုအလျောက် သိမ်းပေးမယ်",
                "Change anything — it saves automatically"));
        sub.setTextColor(MUTED);
        sub.setTextSize(12.5f);
        sub.setPadding(0, dp(4), 0, dp(4));
        col.addView(sub);

        // ---- Appearance ----
        col.addView(sectionHeader(s("အသွင်အပြင်", "Appearance")));
        LinearLayout appearance = groupCard();
        String themePref = prefs.getString("theme", "system");
        LinearLayout themeRow = settingRow(darkMode ? "ic_moon" : "ic_sun",
                s("အလင်းအမှောင်", "Theme"),
                "light".equals(themePref) ? s("အလင်း", "Light")
                        : "dark".equals(themePref) ? s("အမှောင်", "Dark")
                        : s("ဖုန်းအတိုင်း", "System"),
                icon("ic_chevron", 18, MUTED));
        themeRow.setOnClickListener(v -> {
            String[] labels = {s("အလင်း (Light)", "Light"),
                    s("အမှောင် (Dark)", "Dark"), s("ဖုန်းအတိုင်း (System)", "System")};
            String[] vals = {"light", "dark", "system"};
            new AlertDialog.Builder(this)
                    .setTitle(s("အလင်းအမှောင် ရွေးပါ", "Choose theme"))
                    .setItems(labels, (d, w) -> {
                        prefs.edit().putString("theme", vals[w]).apply();
                        restartApp();
                    }).show();
        });
        appearance.addView(themeRow);
        appearance.addView(divider());
        LinearLayout langRow = settingRow("ic_language",
                s("ဘာသာစကား", "Language"),
                langEn ? "English" : "မြန်မာ",
                icon("ic_chevron", 18, MUTED));
        langRow.setOnClickListener(v -> {
            String[] labels = {"မြန်မာ", "English"};
            new AlertDialog.Builder(this)
                    .setTitle(s("ဘာသာစကား ရွေးပါ", "Choose language"))
                    .setItems(labels, (d, w) -> {
                        prefs.edit().putString("lang", w == 1 ? "en" : "mm").apply();
                        restartApp();
                    }).show();
        });
        appearance.addView(langRow);
        col.addView(appearance);

        // ---- Security ----
        col.addView(sectionHeader(s("လုံခြုံရေး", "Security")));
        LinearLayout security = groupCard();
        security.addView(settingRow("ic_eye",
                s("Secret တွေ ဝှက်ထားမယ်", "Hide secrets"),
                s("Password/token တွေကို ••• နဲ့ ပြမယ်",
                  "Show passwords/tokens as •••"),
                makeSwitch(maskSecretsPref, on -> {
                    maskSecretsPref = on;
                    prefs.edit().putBoolean("maskSecrets", on).apply();
                })));
        security.addView(divider());
        security.addView(settingRow("ic_clock",
                s("History သိမ်းမယ်", "Save history"),
                s("APK ခွဲခြမ်းထားတာတွေကို History မှာ သိမ်းမယ်",
                  "Save APK analyses in History"),
                makeSwitch(saveHistory, on -> {
                    saveHistory = on;
                    prefs.edit().putBoolean("saveHistory", on).apply();
                })));
        col.addView(security);

        // ---- Proxy ----
        LinearLayout proxyCard = settingCard();
        proxyCard.addView(settingTitle(s("Proxy — လိပ်စာ (IP) ဝှက်မယ်", "Proxy — hide your address (IP)")));
        proxyCard.addView(settingSub(s(
                "Proxy ဖြတ်သွားရင် server တွေ မြင်ရမှာက proxy ရဲ့ လိပ်စာပဲ၊ "
                + "မင်းရဲ့ လိပ်စာ အစစ် မဟုတ်ဘူး။ API tester နဲ့ စမ်းတဲ့ request တွေမှာ သက်ရောက်မယ်။",
                "Through a proxy, servers see the proxy address, not yours. "
                + "Applies to API tester requests.")));
        // toggle row
        LinearLayout proxyToggleRow = new LinearLayout(this);
        proxyToggleRow.setOrientation(LinearLayout.HORIZONTAL);
        proxyToggleRow.setGravity(Gravity.CENTER_VERTICAL);
        proxyToggleRow.setPadding(0, dp(10), 0, 0);
        TextView proxyToggleLabel = settingTitle(s("Proxy သုံးမယ်", "Use proxy"));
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
        EditText hostField = testerField(proxyHost, s("Proxy host (ဥပမာ 1.2.3.4)", "Proxy host (e.g. 1.2.3.4)"), true);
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
        EditText userField = testerField(proxyUser, s("Username (မလိုရင် အလွတ်ထား)", "Username (leave empty if none)"), true);
        userField.setSingleLine(true);
        LinearLayout.LayoutParams userLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        userLp.setMargins(0, dp(8), 0, 0);
        proxyCard.addView(userField, userLp);
        LinearLayout passRow = new LinearLayout(this);
        passRow.setOrientation(LinearLayout.HORIZONTAL);
        passRow.setGravity(Gravity.CENTER_VERTICAL);
        passRow.setPadding(0, dp(8), 0, 0);
        EditText passField = testerField(proxyPass, s("Password (မလိုရင် အလွတ်ထား)", "Password (leave empty if none)"), true);
        passField.setSingleLine(true);
        passField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams passLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        passLp.setMargins(0, 0, dp(8), 0);
        passRow.addView(passField, passLp);
        ImageView eye = icon("ic_eye", 22, MUTED);
        eye.setBackground(rounded(BG, BORDER, 12));
        eye.setPadding(dp(10), dp(10), dp(10), dp(10));
        eye.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        final boolean[] passShown = {false};
        eye.setOnClickListener(v -> {
            passShown[0] = !passShown[0];
            passField.setInputType(InputType.TYPE_CLASS_TEXT | (passShown[0]
                    ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            int eyeId = getResources().getIdentifier(
                    passShown[0] ? "ic_eye_off" : "ic_eye", "drawable", getPackageName());
            if (eyeId != 0) eye.setImageResource(eyeId);
            eye.setColorFilter(MUTED);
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
        proxyTest.setText(s("Proxy စမ်းမယ်", "Test proxy"));
        setBtnIcon(proxyTest, "ic_flask");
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
            proxyTest.setText(s("စမ်းနေတယ်… ⏳", "Testing… ⏳"));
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
                    proxyTest.setText(s("Proxy စမ်းမယ်", "Test proxy"));
        setBtnIcon(proxyTest, "ic_flask");
                    StringBuilder sb = new StringBuilder();
                    sb.append(s("Proxy မပါဘဲ လိပ်စာ: ", "Address without proxy: "))
                      .append(fDirect == null ? s("မရဘူး ⚠️", "failed ⚠️") : fDirect);
                    if (fWant) {
                        sb.append(s("\nProxy ဖြတ်ပြီး လိပ်စာ: ", "\nAddress through proxy: "))
                          .append(fVia == null
                                  ? s("မရဘူး ⚠️ — proxy host/port မှန်ရဲ့လား၊ proxy အလုပ်လုပ်ရဲ့လား စစ်ပါ",
                                  "failed ⚠️ — check the proxy host/port and that it works")
                                  : fVia);
                        if (fVia != null && !fVia.equals(fDirect))
                            sb.append(s("\n✅ လိပ်စာ ပြောင်းသွားပြီ — server တွေ မြင်ရမယ့် လိပ်စာက proxy ရဲ့ဟာပဲ",
                                    "\n✅ Address changed — servers will see the proxy address"));
                        else if (fVia != null)
                            sb.append(s("\n⚠️ လိပ်စာ မပြောင်းဘူး — proxy က တကယ် မဖြတ်ပေးတာ ဖြစ်နိုင်တယ်",
                                    "\n⚠️ Address did not change — the proxy may not be forwarding"));
                    } else {
                        sb.append(s("\nProxy ဖွင့်ပြီး host/port ထည့်မှ နှိုင်းယှဉ်လို့ရမယ်",
                                "\nTurn the proxy on and enter host/port to compare"));
                    }
                    proxyResult.setText(sb.toString());
                });
            }).start();
        });
        TextView proxyWarn = settingSub(s(
                "⚠️ Free proxy တွေကို မယုံရဘူး — login data တွေ ဖြတ်သွားရင် "
                + "ကြားကနေ ခိုးကြည့်ခံရနိုင်တယ်။ ကိုယ်ယုံတဲ့ proxy ပဲ သုံးပါ။\n"
                + "မှတ်ချက်: Website tab (WebView) က Android ကန့်သတ်ချက်ကြောင့် "
                + "proxy ဖြတ်တာ အာမ မခံနိုင်ဘူး — API tester နဲ့ စမ်းတဲ့ request တွေကတော့ "
                + "proxy ဖြတ်ပြီး သွားတာ သေချာတယ်။",
                "⚠️ Do not trust free proxies — login data passing through "
                + "could be stolen. Only use a proxy you trust.\n"
                + "Note: the Website tab (WebView) cannot be guaranteed to use "
                + "the proxy due to Android limits — API tester requests do."));
        proxyWarn.setTextColor(WARN);
        proxyWarn.setPadding(0, dp(12), 0, 0);
        proxyCard.addView(proxyWarn);
        


        col.addView(proxyCard);

        // ---- General ----
        col.addView(sectionHeader(s("အထွေထွေ", "General")));
        LinearLayout general = groupCard();
        general.addView(settingRow("ic_phone",
                "Desktop user agent",
                s("Website တွေကို computer ပုံစံနဲ့ ဖွင့်မယ်",
                  "Open websites like a computer"),
                makeSwitch(desktopUa, on -> {
                    desktopUa = on;
                    prefs.edit().putBoolean("desktopUa", on).apply();
                    web.getSettings().setUserAgentString(on ? DESKTOP_UA : null);
                    web.reload();
                })));
        general.addView(divider());
        general.addView(settingRow("ic_filter",
                s("API ပဲ အရင်ပြမယ်", "API only by default"),
                s("Network မှာ API request တွေပဲ အရင် ပြမယ်",
                  "Show only API requests in Network first"),
                makeSwitch(apiOnly, on -> {
                    prefs.edit().putBoolean("apiOnlyDefault", on).apply();
                    setFilter(on);
                })));
        general.addView(divider());
        // Response preview length
        LinearLayout lenRowWrap = new LinearLayout(this);
        lenRowWrap.setOrientation(LinearLayout.VERTICAL);
        lenRowWrap.addView(settingRow("ic_info",
                s("Response preview အရှည်", "Response preview length"),
                s("Response ကို ဘယ်နှလုံး ပြမလဲ",
                  "How many characters of the response to show"), null));
        LinearLayout lenRow = new LinearLayout(this);
        lenRow.setOrientation(LinearLayout.HORIZONTAL);
        lenRow.setPadding(dp(60), 0, dp(14), dp(12));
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
        lenRowWrap.addView(lenRow);
        general.addView(lenRowWrap);
        col.addView(general);

        // Clear history
        LinearLayout clearCard = groupCard();
        LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ccLp.setMargins(0, dp(14), 0, 0);
        clearCard.setLayoutParams(ccLp);
        LinearLayout clearRow = settingRow("ic_trash",
                s("History အကုန်ဖျက်မယ်", "Clear all history"), "", null);
        ((TextView) ((LinearLayout) clearRow.getChildAt(1)).getChildAt(0))
                .setTextColor(RED_TXT);
        clearRow.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(s("History ဖျက်မလား?", "Clear history?"))
                .setMessage(s("ခွဲခြမ်းထားတဲ့ မှတ်တမ်းအကုန် ပျက်သွားမယ်။",
                        "All saved analysis records will be deleted."))
                .setPositiveButton(s("ဖျက်မယ်", "Delete"), (d, w) -> {
                    historyFile().delete();
                    Toast.makeText(this, s("History ဖျက်ပြီးပြီ ✅", "History cleared ✅"),
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(s("မဖျက်ဘူး", "Cancel"), null)
                .show());
        clearCard.addView(clearRow);
        col.addView(clearCard);

        // ---- About / Developer ----
        col.addView(sectionHeader(s("အကြောင်း", "About")));
        LinearLayout about = groupCard();
        about.addView(settingRow("ic_bolt", "API Browser", "v1.6.1", null));
        about.addView(divider());
        LinearLayout devRow = settingRow("ic_key",
                s("ဖန်တီးသူ", "Developer"), "", null);
        TextView devName = new TextView(this);
        devName.setText("Hein Min Khant");
        devName.setTextColor(TXT);
        devName.setTextSize(15);
        devName.setTypeface(Typeface.DEFAULT_BOLD);
        devRow.addView(devName);
        about.addView(devRow);
        about.addView(divider());
        LinearLayout introRow = settingRow("ic_info",
                s("Intro ပြန်ကြည့်မယ်", "Replay intro"), "",
                icon("ic_chevron", 18, MUTED));
        introRow.setOnClickListener(v -> showIntro(true));
        about.addView(introRow);
        about.addView(divider());
        LinearLayout repoRow = settingRow("ic_globe",
                s("GitHub repo ဖွင့်မယ်", "Open GitHub repo"),
                "github.com/Hein-Min-Khant/api-browser",
                icon("ic_chevron", 18, MUTED));
        repoRow.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/Hein-Min-Khant/api-browser")));
            } catch (Exception e) {
                Toast.makeText(this, s("Browser မတွေ့ဘူး", "No browser found"),
                        Toast.LENGTH_SHORT).show();
            }
        });
        about.addView(repoRow);
        col.addView(about);

        TextView footer = new TextView(this);
        footer.setText("API Browser v1.6.1\n"
                + s("ဖန်တီးသူ — ", "Developer — ") + "Hein Min Khant");
        footer.setTextColor(MUTED);
        footer.setTextSize(12);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(22), 0, dp(6));
        col.addView(footer);
        scroll.addView(col);
        return scroll;
    }

    private LinearLayout settingCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(CARD, darkMode ? BORDER : 0, 20));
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
        title.setText("History");
        title.setTextColor(TXT);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(title);
        TextView sub = new TextView(this);
        sub.setText(s("APK ခွဲခြမ်းထားတဲ့ မှတ်တမ်းတွေ", "Saved APK analysis records"));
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
            empty.setText(s("မှတ်တမ်း မရှိသေးဘူး 📭\nAPK tab မှာ APK တစ်ခု ခွဲခြမ်းကြည့်လိုက် — ဒီမှာ သိမ်းပေးထားမယ်",
                    "No records yet 📭\nAnalyze an APK in the APK tab — it will be saved here"));
            empty.setTextColor(MUTED);
            empty.setTextSize(13.5f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(40), dp(16), dp(40));
            empty.setBackground(rounded(CARD, darkMode ? BORDER : 0, 20));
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
                    + " • API " + count + s(" ခု", ""));
            texts.addView(meta);
            card.addView(texts, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            ImageView trash = icon("ic_trash", 21, RED_TXT);
            trash.setPadding(dp(6), dp(6), dp(6), dp(6));
            trash.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
            trash.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle(s("ဒီမှတ်တမ်း ဖျက်မလား?", "Delete this record?"))
                    .setPositiveButton(s("ဖျက်မယ်", "Delete"), (d, w) -> {
                        JSONArray cur = loadHistory();
                        JSONArray next = new JSONArray();
                        for (int j = 0; j < cur.length(); j++)
                            if (j != index) next.put(cur.opt(j));
                        writeHistory(next);
                        renderHistory();
                    })
                    .setNegativeButton(s("မဖျက်ဘူး", "Cancel"), null)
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
        Button histReport = new Button(this);
        histReport.setText(s("Report ထုတ်မယ် — Muse ကို ပို့ဖို့",
                "Export report — send to Muse"));
        histReport.setTextColor(Color.WHITE);
        histReport.setTextSize(13.5f);
        histReport.setTypeface(Typeface.DEFAULT_BOLD);
        histReport.setAllCaps(false);
        histReport.setBackground(gradient());
        histReport.setPadding(dp(18), dp(11), dp(18), dp(11));
        LinearLayout.LayoutParams hrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hrLp.setMargins(0, dp(10), 0, dp(6));
        histReport.setOnClickListener(v -> {
            java.util.List<String[]> eps2 = new ArrayList<>();
            JSONArray arr2 = entry.optJSONArray("endpoints");
            if (arr2 != null) for (int i = 0; i < arr2.length(); i++) {
                JSONObject o = arr2.optJSONObject(i);
                if (o != null) eps2.add(new String[]{
                        o.optString("url", ""), o.optString("src", "")});
            }
            String label2 = entry.optString("label", "APK");
            String md = ApkReport.generateFromHistory(label2,
                    entry.optString("pkg", ""), entry.optString("ver", ""), eps2);
            new Thread(() -> saveAndShareReport(
                    ApkReport.fileNameFor(label2), md)).start();
        });
        sheet.addView(histReport, hrLp);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        JSONArray eps = entry.optJSONArray("endpoints");
        if (eps == null || eps.length() == 0) {
            TextView none = settingSub(s("API လိပ်စာ မတွေ့ခဲ့ဘူး", "No API addresses were found"));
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
                String lt = purposeLabel("API", url, "")
                        + (o.optBoolean("recovered", false)
                            ? s(" • ဝှက်ထားတာကို ဖော်တွေ့တာ", " • recovered from hiding") : "")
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
                        r.note = src
                                + (rec ? s("\nဝှက်ထားတာကို ဖော်တွေ့တာ",
                                        "\nRecovered from hiding") : "");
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
        openTesterInternal(r, AutoFill.build(r.url, r.method, r.payload));
    }

    private void openTesterSaved(String method, String url,
                                 List<String[]> headers, String body) {
        Req r = new Req();
        r.method = method;
        r.url = url;
        r.type = "api";
        r.payload = body;
        AutoFill.Result auto = new AutoFill.Result();
        auto.method = method;
        auto.url = url;
        auto.body = body;
        auto.headers.addAll(headers);
        openTesterInternal(r, auto);
    }

    private void openTesterInternal(Req r, AutoFill.Result autoIn) {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(PANEL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(18));
        TextView title = new TextView(this);
        title.setText(s("API စမ်းသပ်မယ်", "API tester"));
        title.setTextColor(TXT);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);
        String host = "";
        try { host = Uri.parse(r.url).getHost(); } catch (Exception ignored) {}
        TextView target = settingSub(s("ပို့မယ့်နေရာ: ", "Sending to: ")
                + (host == null ? r.url : host)
                + "\n" + purposeLabel(r.method, r.url, r.payload));
        sheet.addView(target);
        final AutoFill.Result auto = autoIn;
        if (auto.templated) {
            TextView badge = new TextView(this);
            badge.setText(s("✓ Auto ပြည့်ပြီးသား — လိုအပ်တာ အကုန် ဖြည့်ထားတယ်၊ "
                            + "အဓိက တန်ဖိုးပဲ ပြင်ပြီး ပို့လိုက်",
                    "✓ Auto-filled — everything required is filled in, "
                            + "just edit the main value and send"));
            badge.setTextColor(GREEN_TXT);
            badge.setTextSize(12.5f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setBackground(rounded(SOFT_GREEN, GREEN, 12));
            badge.setPadding(dp(12), dp(9), dp(12), dp(9));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.setMargins(0, dp(10), 0, 0);
            sheet.addView(badge, bLp);
        }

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
        final String[] method = {auto.method};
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
        EditText urlField = testerField(auto.url, "https://…", true);
        urlField.setSingleLine(false);
        LinearLayout.LayoutParams ufLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ufLp.setMargins(0, dp(6), 0, dp(10));
        content.addView(urlField, ufLp);

        // Fillable fields for URL query parameters (including empty ones
        // like ?q=&page=) — values are written back into the URL on send.
        final List<String> queryKeys = new ArrayList<>();
        final List<EditText> queryFields = new ArrayList<>();
        List<String[]> queryParams = parseQueryParams(auto.url);
        if (!queryParams.isEmpty()) {
            content.addView(settingSub(s("Query တန်ဖိုးများ — ဒီမှာဖြည့်ပါ",
                    "Query values — fill them in here")));
            for (String[] qp : queryParams) {
                LinearLayout qRow = new LinearLayout(this);
                qRow.setOrientation(LinearLayout.HORIZONTAL);
                qRow.setGravity(Gravity.CENTER_VERTICAL);
                TextView qKey = new TextView(this);
                qKey.setText(qp[0] + " =");
                qKey.setTextColor(GREEN_TXT);
                qKey.setTextSize(13);
                qKey.setTypeface(Typeface.MONOSPACE);
                qRow.addView(qKey);
                EditText qVal = testerField(qp[1],
                        s("တန်ဖိုး ရိုက်ပါ", "type a value"), true);
                qVal.setSingleLine(true);
                LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                qLp.setMargins(dp(8), dp(6), 0, 0);
                qRow.addView(qVal, qLp);
                content.addView(qRow);
                queryKeys.add(qp[0]);
                queryFields.add(qVal);
            }
            TextView qNote = settingSub(s(
                    "ဖြည့်လိုက်တဲ့ တန်ဖိုးတွေကို ပို့တဲ့အခါ URL ထဲ အလိုအလျောက် ထည့်ပေးမယ်",
                    "Filled values are written into the URL automatically when you send"));
            qNote.setPadding(0, dp(4), 0, dp(6));
            content.addView(qNote);
        }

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
        boolean hasPayload = r.payload != null && !r.payload.trim().isEmpty();
        if (auto.headers.isEmpty()) {
            addHeaderRow.run();
        } else {
            for (String[] h : auto.headers) {
                addHeaderRow.run();
                EditText[] pair = headerFields.get(headerFields.size() - 1);
                pair[0].setText(h[0]);
                pair[1].setText(h[1]);
            }
        }
        Button addHeader = new Button(this);
        addHeader.setText(s("+ Header ထည့်မယ်", "+ Add header"));
        addHeader.setTextColor(GREEN_TXT);
        addHeader.setTextSize(13);
        addHeader.setAllCaps(false);
        addHeader.setBackgroundColor(Color.TRANSPARENT);
        addHeader.setGravity(Gravity.START);
        addHeader.setPadding(0, dp(6), 0, dp(4));
        addHeader.setOnClickListener(v -> addHeaderRow.run());
        content.addView(addHeader);

        // Body
        content.addView(settingSub(s("Body — ပို့မယ့် data (ကိုယ့်အချက်အလက် ကိုယ်ဖြည့်ပါ)",
                "Body — data to send (fill in your own values)")));
        EditText bodyField = testerField(auto.body, "{ }", true);
        bodyField.setMinLines(4);
        bodyField.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams bfLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bfLp.setMargins(0, dp(6), 0, dp(4));
        content.addView(bodyField, bfLp);

        // Field guidance: what each auto-filled field means, which to edit.
        if (!auto.fields.isEmpty()) {
            content.addView(settingSub(s("Field လမ်းညွှန် — နှိပ်ရင် Body ဆီ သွားမယ်",
                    "Field guide — tap to jump to the body")));
            for (AutoFill.Field f : auto.fields) {
                TextView row = new TextView(this);
                String marker = f.editable
                        ? s("✏️ ဒါကိုပဲ ပြင်ပါ", "✏️ Edit this one")
                        : s("🔒 ပုံသေ — မပြင်နဲ့", "🔒 Fixed — don't edit");
                row.setText(f.name + "  •  " + marker + "\n"
                        + (langEn ? f.meaningEn : f.meaningMm));
                row.setTextColor(f.editable ? TXT : MUTED);
                row.setTextSize(12.5f);
                row.setBackground(rounded(CARD, BORDER, 12));
                row.setPadding(dp(12), dp(9), dp(12), dp(9));
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                rLp.setMargins(0, dp(6), 0, 0);
                row.setOnClickListener(v -> {
                    bodyField.requestFocus();
                    String text = bodyField.getText().toString();
                    int idx = text.indexOf("\"" + f.name + "\"");
                    if (idx >= 0) bodyField.setSelection(
                            Math.min(idx + f.name.length() + 2, text.length()));
                });
                content.addView(row, rLp);
            }
        }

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

        LinearLayout testerActions = new LinearLayout(this);
        testerActions.setOrientation(LinearLayout.HORIZONTAL);
        Button tSave = new Button(this);
        tSave.setText(s("သိမ်းမယ်", "Save API"));
        tSave.setTextColor(GREEN_TXT);
        tSave.setTextSize(13.5f);
        tSave.setTypeface(Typeface.DEFAULT_BOLD);
        tSave.setAllCaps(false);
        tSave.setBackground(rounded(CARD, BORDER, 10));
        tSave.setPadding(dp(12), dp(11), dp(12), dp(11));
        LinearLayout.LayoutParams tsLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tsLp.setMargins(0, 0, dp(8), dp(10));
        testerActions.addView(tSave, tsLp);
        Button tExport = new Button(this);
        tExport.setText(s("Code ထုတ်မယ်", "Export code"));
        tExport.setTextColor(GREEN_TXT);
        tExport.setTextSize(13.5f);
        tExport.setTypeface(Typeface.DEFAULT_BOLD);
        tExport.setAllCaps(false);
        tExport.setBackground(rounded(CARD, BORDER, 10));
        tExport.setPadding(dp(12), dp(11), dp(12), dp(11));
        LinearLayout.LayoutParams teLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        teLp.setMargins(0, 0, 0, dp(10));
        testerActions.addView(tExport, teLp);
        sheet.addView(testerActions);

        Button send = new Button(this);
        send.setText(s("ပို့မယ်", "Send"));
        setBtnIcon(send, "ic_send");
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
        tSave.setOnClickListener(v -> promptSaveApi(method[0],
                applyQueryValues(urlField.getText().toString().trim(), queryKeys, queryFields),
                collectHeaders(headerFields), bodyField.getText().toString()));
        tExport.setOnClickListener(v -> showExport(method[0],
                applyQueryValues(urlField.getText().toString().trim(), queryKeys, queryFields),
                collectHeaders(headerFields), bodyField.getText().toString()));
        send.setOnClickListener(v -> {
            String url = applyQueryValues(urlField.getText().toString().trim(),
                    queryKeys, queryFields);
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                result.setText(s("⚠️ URL က https:// နဲ့ စရမယ်", "⚠️ URL must start with https://"));
                return;
            }
            List<String[]> headers = collectHeaders(headerFields);
            String body = bodyField.getText().toString();
            send.setEnabled(false);
            send.setText(s("ပို့နေတယ်… ⏳", "Sending… ⏳"));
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
                    long sizeBytes = respBody.getBytes(StandardCharsets.UTF_8).length;
                    statusLine = (code >= 200 && code < 300 ? "✅ " : "⚠️ ")
                            + "Status " + code + " — " + ApiExplainer.statusMeaning(code)
                            + " • " + ms + "ms • " + formatSize(sizeBytes);
                } catch (Exception e) {
                    statusLine = s("⚠️ ပို့လို့ မရဘူး — ", "⚠️ Could not send — ")
                            + e.getMessage()
                            + s("\nInternet ရှိရဲ့လား၊ URL မှန်ရဲ့လား စစ်ကြည့်ပါ",
                                "\nCheck your internet and the URL");
                }
                final String fStatus = statusLine;
                final String fBody = prettyJson(respBody);
                final String fHeaders = respHeaders;
                runOnUiThread(() -> {
                    lastApiResponse = fStatus + "\n" + fBody;
                    send.setEnabled(true);
                    send.setText(s("ပို့မယ်", "Send"));
                    result.setText(fStatus);
                    resultBox.removeAllViews();
                    if (!fHeaders.isEmpty())
                        addDetailSection(resultBox, "Response Headers", fHeaders, true);
                    if (!fBody.isEmpty()) {
                        String shown = fBody.length() > 20000
                                ? fBody.substring(0, 20000) + s("\n… (ရှည်လို့ ဖြတ်ထားတယ်)", "\n… (truncated)")
                                : fBody;
                        addResponseViewer(resultBox, shown);
                        Button copyResp = new Button(this);
                        copyResp.setText(s("Response ကူးမယ်", "Copy response"));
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
                            Toast.makeText(this, s("Response ကူးပြီးပြီ ✅", "Response copied ✅"),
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

    // ================= v1.5.0: Saved APIs, Export, Dev Tools =================

    private void copyText(String label, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(label, text));
        Toast.makeText(this, s("ကူးပြီးပြီ ✅", "Copied ✅"), Toast.LENGTH_SHORT).show();
    }

    private void shareText(String text) {
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(i, s("မျှဝေမယ်", "Share")));
        } catch (Exception e) {
            Toast.makeText(this, s("မျှဝေလို့ မရဘူး", "Could not share"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private List<String[]> collectHeaders(List<EditText[]> headerFields) {
        List<String[]> headers = new ArrayList<>();
        for (EditText[] pair : headerFields) {
            String k = pair[0].getText().toString().trim();
            String val = pair[1].getText().toString().trim();
            if (!k.isEmpty()) headers.add(new String[]{k, val});
        }
        return headers;
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024)
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    // ---- Query parameter fillable fields ----

    private List<String[]> parseQueryParams(String url) {
        List<String[]> out = new ArrayList<>();
        if (url == null) return out;
        int q = url.indexOf('?');
        if (q < 0 || q == url.length() - 1) return out;
        String query = url.substring(q + 1);
        int hash = query.indexOf('#');
        if (hash >= 0) query = query.substring(0, hash);
        for (String pair : query.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String k = eq >= 0 ? pair.substring(0, eq) : pair;
            String v = eq >= 0 ? pair.substring(eq + 1) : "";
            try { k = URLDecoder.decode(k, "UTF-8"); } catch (Exception ignored) {}
            try { v = URLDecoder.decode(v, "UTF-8"); } catch (Exception ignored) {}
            if (!k.isEmpty()) out.add(new String[]{k, v});
        }
        return out;
    }

    private String applyQueryValues(String url, List<String> keys,
                                    List<EditText> fields) {
        if (url == null || keys.isEmpty()) return url;
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < keys.size(); i++)
            values.put(keys.get(i), fields.get(i).getText().toString().trim());
        String fragment = "";
        int hash = url.indexOf('#');
        if (hash >= 0) { fragment = url.substring(hash); url = url.substring(0, hash); }
        int q = url.indexOf('?');
        if (q < 0) return url + fragment;
        String base = url.substring(0, q);
        String query = url.substring(q + 1);
        StringBuilder sb = new StringBuilder(base).append('?');
        String[] pairs = query.split("&", -1);
        for (int i = 0; i < pairs.length; i++) {
            if (i > 0) sb.append('&');
            String pair = pairs[i];
            int eq = pair.indexOf('=');
            String rawKey = eq >= 0 ? pair.substring(0, eq) : pair;
            String key = rawKey;
            try { key = URLDecoder.decode(rawKey, "UTF-8"); } catch (Exception ignored) {}
            if (values.containsKey(key)) {
                sb.append(rawKey).append('=')
                  .append(Uri.encode(values.get(key)));
            } else {
                sb.append(pair);
            }
        }
        return sb.toString() + fragment;
    }

    // ---- Saved APIs ----

    private File savedApisFile() {
        return new File(getFilesDir(), "saved-apis.json");
    }

    private JSONArray loadSavedApis() {
        try {
            File f = savedApisFile();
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

    private void writeSavedApis(JSONArray arr) {
        try (FileOutputStream out = new FileOutputStream(savedApisFile())) {
            out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    private void promptSaveApi(String method, String url,
                               List<String[]> headers, String body) {
        EditText nameField = testerField("", s("နာမည် ပေးပါ", "Give it a name"), false);
        nameField.setSingleLine(true);
        String suggested = "";
        try {
            Uri u = Uri.parse(url);
            suggested = (u.getHost() == null ? "" : u.getHost())
                    + (u.getPath() == null ? "" : u.getPath());
        } catch (Exception ignored) {}
        nameField.setText(suggested);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(20), dp(10), dp(20), dp(4));
        wrap.addView(nameField);
        new AlertDialog.Builder(this)
                .setTitle(s("API သိမ်းမယ်", "Save API"))
                .setView(wrap)
                .setPositiveButton(s("သိမ်းမယ်", "Save"), (d, w) -> {
                    try {
                        String name = nameField.getText().toString().trim();
                        if (name.isEmpty()) name = url;
                        JSONObject entry = new JSONObject();
                        entry.put("name", name);
                        entry.put("method", method);
                        entry.put("url", url);
                        JSONArray hs = new JSONArray();
                        for (String[] h : headers) {
                            JSONArray pair = new JSONArray();
                            pair.put(h[0]);
                            pair.put(h[1]);
                            hs.put(pair);
                        }
                        entry.put("headers", hs);
                        entry.put("body", body == null ? "" : body);
                        entry.put("time", System.currentTimeMillis());
                        JSONArray old = loadSavedApis();
                        JSONArray arr = new JSONArray();
                        arr.put(entry);
                        for (int i = 0; i < old.length() && arr.length() < 200; i++)
                            arr.put(old.get(i));
                        writeSavedApis(arr);
                        Toast.makeText(this, s("သိမ်းပြီးပြီ ✅ Tools tab မှာ ကြည့်လို့ရတယ်",
                                "Saved ✅ Find it in the Tools tab"),
                                Toast.LENGTH_SHORT).show();
                        renderSavedApis();
                    } catch (Exception e) {
                        Toast.makeText(this, s("သိမ်းလို့ မရဘူး", "Could not save"),
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(s("မသိမ်းဘူး", "Cancel"), null)
                .show();
    }

    private void renderSavedApis() {
        if (savedList == null) return;
        savedList.removeAllViews();
        JSONArray arr = loadSavedApis();
        if (arr.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText(s("သိမ်းထားတဲ့ API မရှိသေးဘူး\nAPI တစ်ခုကို နှိပ်ပြီး \"သိမ်းမယ်\" နှိပ်လိုက် — ဒီမှာ ပေါ်လာမယ်",
                    "No saved APIs yet\nTap an API and press \"Save API\" — it will appear here"));
            empty.setTextColor(MUTED);
            empty.setTextSize(13);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(24), dp(16), dp(24));
            empty.setBackground(rounded(CARD, darkMode ? BORDER : 0, 20));
            savedList.addView(empty);
            return;
        }
        for (int i = 0; i < arr.length(); i++) {
            final int index = i;
            JSONObject e = arr.optJSONObject(i);
            if (e == null) continue;
            LinearLayout card = settingCard();
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(settingTitle(e.optString("name", "API")));
            TextView meta = settingSub(e.optString("method", "GET")
                    + "  " + displayUrl(e.optString("url", "")));
            meta.setTypeface(Typeface.MONOSPACE);
            texts.addView(meta);
            card.addView(texts, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            ImageView trash = icon("ic_trash", 21, RED_TXT);
            trash.setPadding(dp(6), dp(6), dp(6), dp(6));
            trash.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
            trash.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle(s("ဒီ API ဖျက်မလား?", "Delete this saved API?"))
                    .setPositiveButton(s("ဖျက်မယ်", "Delete"), (d, w) -> {
                        JSONArray cur = loadSavedApis();
                        JSONArray next = new JSONArray();
                        for (int j = 0; j < cur.length(); j++)
                            if (j != index) next.put(cur.opt(j));
                        writeSavedApis(next);
                        renderSavedApis();
                    })
                    .setNegativeButton(s("မဖျက်ဘူး", "Cancel"), null)
                    .show());
            card.addView(trash);
            card.setOnClickListener(v -> {
                List<String[]> headers = new ArrayList<>();
                JSONArray hs = e.optJSONArray("headers");
                if (hs != null) {
                    for (int j = 0; j < hs.length(); j++) {
                        JSONArray pair = hs.optJSONArray(j);
                        if (pair != null && pair.length() >= 2)
                            headers.add(new String[]{pair.optString(0), pair.optString(1)});
                    }
                }
                openTesterSaved(e.optString("method", "GET"), e.optString("url", ""),
                        headers, e.optString("body", ""));
            });
            savedList.addView(card);
            fadeIn(card);
        }
    }

    // ---- Export as code ----

    private String escShell(String v) {
        return v.replace("'", "'\\''");
    }

    private String escJava(String v) {
        return v.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    private String exportCurl(String method, String url,
                              List<String[]> headers, String body) {
        StringBuilder sb = new StringBuilder("curl -X ").append(method)
                .append(" '").append(escShell(url)).append("'");
        for (String[] h : headers)
            sb.append(" \\\n  -H '").append(escShell(h[0] + ": " + h[1])).append("'");
        if (body != null && !body.trim().isEmpty() && !"GET".equals(method))
            sb.append(" \\\n  --data '").append(escShell(body)).append("'");
        return sb.toString();
    }

    private String exportJava(String method, String url,
                              List<String[]> headers, String body) {
        StringBuilder sb = new StringBuilder();
        sb.append("import java.io.*;\nimport java.net.*;\nimport java.nio.charset.StandardCharsets;\n\n");
        sb.append("HttpURLConnection conn = (HttpURLConnection) new URL(\"")
          .append(escJava(url)).append("\").openConnection();\n");
        sb.append("conn.setRequestMethod(\"").append(method).append("\");\n");
        for (String[] h : headers)
            sb.append("conn.setRequestProperty(\"").append(escJava(h[0]))
              .append("\", \"").append(escJava(h[1])).append("\");\n");
        if (body != null && !body.trim().isEmpty() && !"GET".equals(method)) {
            sb.append("conn.setDoOutput(true);\n");
            sb.append("String body = \"").append(escJava(body)).append("\";\n");
            sb.append("try (OutputStream out = conn.getOutputStream()) {\n");
            sb.append("    out.write(body.getBytes(StandardCharsets.UTF_8));\n}\n");
        }
        sb.append("int status = conn.getResponseCode();\n");
        sb.append("InputStream in = status >= 400 ? conn.getErrorStream() : conn.getInputStream();\n");
        sb.append("String response = new String(in.readAllBytes(), StandardCharsets.UTF_8);\n");
        sb.append("System.out.println(status);\nSystem.out.println(response);");
        return sb.toString();
    }

    private String exportKotlin(String method, String url,
                                List<String[]> headers, String body) {
        StringBuilder sb = new StringBuilder();
        sb.append("import java.net.HttpURLConnection\nimport java.net.URL\n\n");
        sb.append("val conn = URL(\"").append(escJava(url))
          .append("\").openConnection() as HttpURLConnection\n");
        sb.append("conn.requestMethod = \"").append(method).append("\"\n");
        for (String[] h : headers)
            sb.append("conn.setRequestProperty(\"").append(escJava(h[0]))
              .append("\", \"").append(escJava(h[1])).append("\")\n");
        if (body != null && !body.trim().isEmpty() && !"GET".equals(method)) {
            sb.append("conn.doOutput = true\n");
            sb.append("val body = \"").append(escJava(body)).append("\"\n");
            sb.append("conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }\n");
        }
        sb.append("val status = conn.responseCode\n");
        sb.append("val stream = if (status >= 400) conn.errorStream else conn.inputStream\n");
        sb.append("val response = stream.bufferedReader().readText()\n");
        sb.append("println(status)\nprintln(response)");
        return sb.toString();
    }

    private String exportPython(String method, String url,
                                List<String[]> headers, String body) {
        StringBuilder sb = new StringBuilder("import requests\n\n");
        sb.append("url = \"").append(escJava(url)).append("\"\n");
        if (!headers.isEmpty()) {
            sb.append("headers = {\n");
            for (String[] h : headers)
                sb.append("    \"").append(escJava(h[0])).append("\": \"")
                  .append(escJava(h[1])).append("\",\n");
            sb.append("}\n");
        }
        boolean hasBody = body != null && !body.trim().isEmpty() && !"GET".equals(method);
        if (hasBody)
            sb.append("data = \"").append(escJava(body)).append("\"\n");
        sb.append("\nresponse = requests.request(\"").append(method).append("\", url");
        if (!headers.isEmpty()) sb.append(", headers=headers");
        if (hasBody) sb.append(", data=data");
        sb.append(")\nprint(response.status_code)\nprint(response.text)");
        return sb.toString();
    }

    private void showExport(String method, String url,
                            List<String[]> headers, String body) {
        String[] names = {"cURL", "Java", "Kotlin", "Python"};
        new AlertDialog.Builder(this)
                .setTitle(s("Code အဖြစ် ထုတ်မယ်", "Export as code"))
                .setItems(names, (d, w) -> {
                    String code;
                    if (w == 0) code = exportCurl(method, url, headers, body);
                    else if (w == 1) code = exportJava(method, url, headers, body);
                    else if (w == 2) code = exportKotlin(method, url, headers, body);
                    else code = exportPython(method, url, headers, body);
                    showCodeDialog(names[w], code);
                })
                .show();
    }

    private void showCodeDialog(String title, String code) {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(PANEL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(18));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(TXT);
        t.setTextSize(16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(t);
        TextView codeTv = new TextView(this);
        codeTv.setText(code);
        codeTv.setTextColor(TXT);
        codeTv.setTextSize(12);
        codeTv.setTypeface(Typeface.MONOSPACE);
        codeTv.setTextIsSelectable(true);
        codeTv.setBackground(rounded(CARD, BORDER, 12));
        codeTv.setPadding(dp(12), dp(10), dp(12), dp(10));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(codeTv);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.45));
        sLp.setMargins(0, dp(10), 0, dp(12));
        sheet.addView(scroll, sLp);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button copy = new Button(this);
        copy.setText(s("ကူးမယ်", "Copy"));
        copy.setTextColor(Color.WHITE);
        copy.setTextSize(14);
        copy.setTypeface(Typeface.DEFAULT_BOLD);
        copy.setAllCaps(false);
        copy.setBackground(gradient());
        copy.setPadding(dp(14), dp(11), dp(14), dp(11));
        copy.setOnClickListener(v -> copyText("code", code));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp.setMargins(0, 0, dp(8), 0);
        row.addView(copy, cLp);
        Button share = new Button(this);
        share.setText(s("မျှဝေမယ်", "Share"));
        share.setTextColor(GREEN_TXT);
        share.setTextSize(14);
        share.setTypeface(Typeface.DEFAULT_BOLD);
        share.setAllCaps(false);
        share.setBackground(rounded(CARD, BORDER, 10));
        share.setPadding(dp(14), dp(11), dp(14), dp(11));
        share.setOnClickListener(v -> shareText(code));
        row.addView(share, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sheet.addView(row);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(sheet).create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(rounded(PANEL, BORDER, 16));
            w.setGravity(Gravity.BOTTOM);
        }
        dialog.show();
    }

    // ---- Response viewer (colored JSON + search) ----

    private CharSequence colorizeJson(String text) {
        SpannableString span = new SpannableString(text);
        try {
            Pattern p = Pattern.compile(
                    "\"(?:\\\\.|[^\"\\\\])*\"(\\s*:)?|-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?|\\btrue\\b|\\bfalse\\b|\\bnull\\b");
            Matcher m = p.matcher(text);
            while (m.find()) {
                String tok = m.group();
                int color;
                if (tok.startsWith("\""))
                    color = m.group(1) != null ? BLUE_TXT : GREEN_TXT;
                else if (tok.equals("true") || tok.equals("false") || tok.equals("null"))
                    color = RED_TXT;
                else color = WARN;
                span.setSpan(new ForegroundColorSpan(color), m.start(), m.end(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        } catch (Exception ignored) {}
        return span;
    }

    private void addResponseViewer(LinearLayout parent, String shown) {
        TextView h = new TextView(this);
        h.setText("Response");
        h.setTextColor(MUTED);
        h.setTextSize(11);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setPadding(0, dp(12), 0, dp(4));
        parent.addView(h);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText searchField = testerField("",
                s("Response ထဲ ရှာမယ်", "Search in response"), false);
        searchField.setSingleLine(true);
        searchRow.addView(searchField, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button find = new Button(this);
        find.setText(s("ရှာ", "Find"));
        find.setTextColor(GREEN_TXT);
        find.setTextSize(13);
        find.setTypeface(Typeface.DEFAULT_BOLD);
        find.setAllCaps(false);
        find.setBackground(rounded(CARD, BORDER, 10));
        find.setPadding(dp(14), dp(9), dp(14), dp(9));
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.setMargins(dp(8), 0, 0, 0);
        searchRow.addView(find, fLp);
        parent.addView(searchRow);
        TextView matchCount = settingSub("");
        parent.addView(matchCount);

        String masked = maskSecretsPref ? ApiExplainer.maskSecrets(shown) : shown;
        TextView body = new TextView(this);
        body.setText(colorizeJson(masked));
        body.setTextColor(TXT);
        body.setTextSize(12);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        body.setPadding(0, dp(6), 0, 0);
        parent.addView(body);

        find.setOnClickListener(v -> {
            String q = searchField.getText().toString();
            if (q.isEmpty()) {
                body.setText(colorizeJson(masked));
                matchCount.setText("");
                return;
            }
            SpannableString span = new SpannableString(colorizeJson(masked));
            String lower = masked.toLowerCase(Locale.US);
            String needle = q.toLowerCase(Locale.US);
            int count = 0;
            int idx = 0;
            int hl = darkMode ? Color.parseColor("#9e6a03")
                    : Color.parseColor("#fff3b0");
            while (true) {
                int found = lower.indexOf(needle, idx);
                if (found < 0) break;
                span.setSpan(new BackgroundColorSpan(hl), found,
                        found + needle.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                count++;
                idx = found + Math.max(1, needle.length());
            }
            body.setText(span);
            matchCount.setText(count == 0
                    ? s("မတွေ့ဘူး", "No matches")
                    : count + s(" ခု တွေ့တယ်", " match(es) found"));
        });
    }

    // ---- Dev Tools screen ----

    private interface ToolFn {
        String apply(String in1, String in2, int action) throws Exception;
    }

    private ScrollView buildToolsScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(18), dp(16), dp(24));
        TextView title = new TextView(this);
        title.setText("Tools");
        title.setTextColor(TXT);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(title);
        TextView sub = new TextView(this);
        sub.setText(s("သိမ်းထားတဲ့ API တွေနဲ့ developer tool တွေ",
                "Saved APIs and developer tools"));
        sub.setTextColor(MUTED);
        sub.setTextSize(12.5f);
        sub.setPadding(0, dp(4), 0, dp(8));
        col.addView(sub);

        col.addView(sectionHeader(s("သိမ်းထားတဲ့ API များ", "Saved APIs")));
        savedList = new LinearLayout(this);
        savedList.setOrientation(LinearLayout.VERTICAL);
        col.addView(savedList);

        col.addView(sectionHeader("Dev Tools"));
        LinearLayout tools = groupCard();
        tools.addView(toolRow("ic_flask", "JSON Formatter",
                s("JSON ကို လှလှစီပြီး မှန်မမှန် စစ်မယ်",
                        "Pretty-print and validate JSON"),
                () -> showToolDialog("JSON Formatter",
                        s("JSON ထည့်ပါ", "Paste JSON"), null,
                        new String[]{s("လှလှစီမယ်", "Pretty"),
                                s("တစ်ကြောင်းတည်း", "Minify"),
                                s("စစ်မယ်", "Validate")},
                        (in1, in2, action) -> {
                            String t = in1.trim();
                            Object parsed;
                            if (t.startsWith("{")) parsed = new JSONObject(t);
                            else if (t.startsWith("[")) parsed = new JSONArray(t);
                            else throw new Exception(s(
                                    "JSON က { ဒါမှမဟုတ် [ နဲ့ စရမယ်",
                                    "JSON must start with { or ["));
                            if (action == 1) return parsed.toString();
                            if (action == 2) return s("✅ JSON မှန်တယ်", "✅ Valid JSON")
                                    + "\n\n" + (parsed instanceof JSONObject
                                        ? ((JSONObject) parsed).toString(2)
                                        : ((JSONArray) parsed).toString(2));
                            return parsed instanceof JSONObject
                                    ? ((JSONObject) parsed).toString(2)
                                    : ((JSONArray) parsed).toString(2);
                        })));
        tools.addView(divider());
        tools.addView(toolRow("ic_key", "Base64",
                s("စာသားကို code ပြောင်း / ပြန်ဖော်", "Encode / decode text"),
                () -> showToolDialog("Base64",
                        s("စာသား ထည့်ပါ", "Type or paste text"), null,
                        new String[]{"Encode", "Decode"},
                        (in1, in2, action) -> action == 0
                                ? Base64.encodeToString(
                                    in1.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP)
                                : new String(Base64.decode(in1.trim(), Base64.DEFAULT),
                                    StandardCharsets.UTF_8))));
        tools.addView(divider());
        tools.addView(toolRow("ic_shield", "JWT Decoder",
                s("Token ထဲမှာ ဘာပါလဲ ဖတ်မယ်", "Read what is inside a token"),
                () -> showToolDialog("JWT Decoder",
                        s("JWT token ထည့်ပါ", "Paste a JWT token"), null,
                        new String[]{s("ဖတ်မယ်", "Decode")},
                        (in1, in2, action) -> decodeJwt(in1.trim()))));
        tools.addView(divider());
        tools.addView(toolRow("ic_lock", "Hash",
                "MD5 / SHA-1 / SHA-256",
                () -> showToolDialog("Hash",
                        s("စာသား ထည့်ပါ", "Type or paste text"), null,
                        new String[]{s("ထုတ်မယ်", "Hash it")},
                        (in1, in2, action) -> "MD5\n" + hashHex("MD5", in1)
                                + "\n\nSHA-1\n" + hashHex("SHA-1", in1)
                                + "\n\nSHA-256\n" + hashHex("SHA-256", in1))));
        tools.addView(divider());
        tools.addView(toolRow("ic_search", "Regex Tester",
                s("Pattern နဲ့ စာသား တိုက်စစ်မယ်", "Test a pattern against text"),
                () -> showToolDialog("Regex Tester",
                        s("Pattern (ဥပမာ \\d+)", "Pattern (e.g. \\d+)"),
                        s("စမ်းမယ့် စာသား", "Test text"),
                        new String[]{s("ရှာမယ်", "Find matches")},
                        (in1, in2, action) -> {
                            Matcher m = Pattern.compile(in1).matcher(in2);
                            StringBuilder sb = new StringBuilder();
                            int count = 0;
                            while (m.find()) {
                                count++;
                                sb.append(count).append(". \"").append(m.group())
                                  .append("\"  (").append(m.start())
                                  .append("–").append(m.end()).append(")\n");
                                if (count >= 200) break;
                            }
                            if (count == 0)
                                return s("မတွေ့ဘူး", "No matches");
                            return count + s(" ခု တွေ့တယ်\n\n", " match(es)\n\n")
                                    + sb.toString().trim();
                        })));
        tools.addView(divider());
        tools.addView(toolRow("ic_globe", "URL Encode / Decode",
                s("URL စာသားပြောင်း", "Encode / decode URL text"),
                () -> showToolDialog("URL Encode / Decode",
                        s("စာသား ထည့်ပါ", "Type or paste text"), null,
                        new String[]{"Encode", "Decode"},
                        (in1, in2, action) -> action == 0
                                ? URLEncoder.encode(in1, "UTF-8")
                                : URLDecoder.decode(in1, "UTF-8"))));
        tools.addView(divider());
        tools.addView(toolRow("ic_clock", "Timestamp Converter",
                s("Epoch နဲ့ ရက်စွဲ အပြန်အလှန် ပြောင်းမယ်",
                        "Convert epoch time and dates"),
                () -> showToolDialog("Timestamp Converter",
                        s("Epoch (စက္ကန့်/ms) ဒါမှမဟုတ် 2027-01-02 11:40:00",
                                "Epoch (s/ms) or 2027-01-02 11:40:00"), null,
                        new String[]{s("Epoch → ရက်စွဲ", "Epoch → Date"),
                                s("ရက်စွဲ → Epoch", "Date → Epoch"),
                                s("အခုအချိန်", "Now")},
                        (in1, in2, action) -> convertTimestamp(in1.trim(), action))));
        tools.addView(divider());
        tools.addView(toolRow("ic_bell", "OTP Test",
                s("OTP ပို့ပြီး code နဲ့ confirm လုပ်တာ စမ်းမယ်",
                        "Send an OTP and confirm the code"),
                () -> showOtpTest()));
        tools.addView(divider());
        tools.addView(toolRow("ic_bolt", "AI Analyst",
                s("Gemini AI က API / error ကို မြန်မာလို ရှင်းပြမယ်",
                        "Gemini AI explains an API / error in Burmese"),
                () -> showAiAnalyst()));
        col.addView(tools);
        scroll.addView(col);
        return scroll;
    }

    private LinearLayout toolRow(String iconName, String title, String sub,
                                 Runnable open) {
        LinearLayout row = settingRow(iconName, title, sub, icon("ic_chevron", 18, MUTED));
        row.setOnClickListener(v -> open.run());
        return row;
    }

    private void showToolDialog(String title, String hint1, String hint2,
                                String[] actions, ToolFn fn) {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(PANEL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(18));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(TXT);
        t.setTextSize(16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(t);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(10), 0, 0);
        EditText input1 = testerField("", hint1, true);
        input1.setMinLines(3);
        input1.setGravity(Gravity.TOP);
        content.addView(input1, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        EditText input2 = null;
        if (hint2 != null) {
            input2 = testerField("", hint2, true);
            input2.setMinLines(3);
            input2.setGravity(Gravity.TOP);
            LinearLayout.LayoutParams i2Lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            i2Lp.setMargins(0, dp(10), 0, 0);
            content.addView(input2, i2Lp);
        }
        final EditText fInput2 = input2;

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setPadding(0, dp(12), 0, 0);
        TextView output = new TextView(this);
        output.setTextColor(TXT);
        output.setTextSize(12.5f);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextIsSelectable(true);
        output.setBackground(rounded(CARD, BORDER, 12));
        output.setPadding(dp(12), dp(10), dp(12), dp(10));
        output.setText(s("ရလဒ် ဒီမှာ ပေါ်မယ်", "Result will appear here"));
        output.setTextColor(MUTED);

        for (int i = 0; i < actions.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(actions[i]);
            b.setTextColor(Color.WHITE);
            b.setTextSize(13);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setAllCaps(false);
            b.setBackground(gradient());
            b.setPadding(dp(10), dp(10), dp(10), dp(10));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) bLp.setMargins(dp(8), 0, 0, 0);
            b.setOnClickListener(v -> {
                try {
                    String out = fn.apply(input1.getText().toString(),
                            fInput2 == null ? "" : fInput2.getText().toString(), idx);
                    output.setTextColor(TXT);
                    output.setText(out);
                } catch (Exception e) {
                    output.setTextColor(RED_TXT);
                    output.setText("⚠️ " + (e.getMessage() == null
                            ? e.toString() : e.getMessage()));
                }
            });
            actionRow.addView(b, bLp);
        }
        content.addView(actionRow);

        TextView outHead = settingSub(s("ရလဒ်", "Result"));
        outHead.setPadding(0, dp(12), 0, dp(6));
        content.addView(outHead);
        content.addView(output, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Button copy = new Button(this);
        copy.setText(s("ရလဒ် ကူးမယ်", "Copy result"));
        copy.setTextColor(GREEN_TXT);
        copy.setTextSize(13.5f);
        copy.setTypeface(Typeface.DEFAULT_BOLD);
        copy.setAllCaps(false);
        copy.setBackground(rounded(CARD, BORDER, 10));
        copy.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        copyLp.setMargins(0, dp(12), 0, 0);
        copy.setOnClickListener(v -> copyText("result", output.getText().toString()));
        content.addView(copy, copyLp);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        sheet.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.62)));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(sheet).create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(rounded(PANEL, BORDER, 16));
            w.setGravity(Gravity.BOTTOM);
        }
        dialog.show();
    }

    private String decodeJwt(String token) throws Exception {
        String[] parts = token.split("\\.");
        if (parts.length < 2)
            throw new Exception(s("JWT ပုံစံ မမှန်ဘူး (အပိုင်း ၃ ပိုင်း ရှိရမယ်)",
                    "Not a JWT (it should have 3 parts)"));
        String header = new String(Base64.decode(parts[0],
                Base64.URL_SAFE | Base64.NO_WRAP), StandardCharsets.UTF_8);
        String payload = new String(Base64.decode(parts[1],
                Base64.URL_SAFE | Base64.NO_WRAP), StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder();
        sb.append("Header\n").append(prettyJson(header));
        sb.append("\n\nPayload\n").append(prettyJson(payload));
        try {
            JSONObject o = new JSONObject(payload);
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            if (o.has("iat"))
                sb.append("\n\n").append(s("ထုတ်ပေးချိန် (iat): ", "Issued at (iat): "))
                  .append(fmt.format(new Date(o.getLong("iat") * 1000L)));
            if (o.has("exp")) {
                long exp = o.getLong("exp") * 1000L;
                sb.append("\n").append(s("သက်တမ်းကုန်ချိန် (exp): ", "Expires (exp): "))
                  .append(fmt.format(new Date(exp)))
                  .append(exp < System.currentTimeMillis()
                          ? s("  ⚠️ ကုန်ပြီးသား", "  ⚠️ already expired")
                          : s("  ✅ သက်တမ်း ရှိသေးတယ်", "  ✅ still valid"));
            }
        } catch (Exception ignored) {}
        sb.append("\n\n").append(s(
                "(Signature ကို ဒီ tool က မစစ်ပေးဘူး — ဖတ်ပြတာပဲ)",
                "(This tool only reads the token — it does not verify the signature)"));
        return sb.toString();
    }

    private String hashHex(String algo, String text) throws Exception {
        MessageDigest md = MessageDigest.getInstance(algo);
        byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    private String convertTimestamp(String input, int action) throws Exception {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        if (action == 2) {
            long now = System.currentTimeMillis();
            return s("အခုအချိန်: ", "Now: ") + fmt.format(new Date(now))
                    + "\nEpoch (seconds): " + (now / 1000L)
                    + "\nEpoch (milliseconds): " + now;
        }
        if (action == 0) {
            long v = Long.parseLong(input.replaceAll("[^0-9-]", ""));
            long ms = Math.abs(v) < 100_000_000_000L ? v * 1000L : v;
            SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            utc.setTimeZone(TimeZone.getTimeZone("UTC"));
            return s("ဒေသအချိန်: ", "Local time: ") + fmt.format(new Date(ms))
                    + "\nUTC: " + utc.format(new Date(ms))
                    + "\nEpoch (seconds): " + (ms / 1000L)
                    + "\nEpoch (milliseconds): " + ms;
        }
        Date d = fmt.parse(input);
        if (d == null) throw new Exception(s(
                "ပုံစံက 2027-01-02 11:40:00 ဖြစ်ရမယ်",
                "Use the format 2027-01-02 11:40:00"));
        return "Epoch (seconds): " + (d.getTime() / 1000L)
                + "\nEpoch (milliseconds): " + d.getTime();
    }

    // ---- OTP Test (v1.5.1, expanded v1.6.0) ----

    private interface OtpCallback {
        void done(int code, String body, long ms, String error);
    }

    /** Generic OTP request: GET or POST, custom headers (one "Name: value"
     *  per line, placeholders supported), bodyText null = no body (GET). */
    private void otpRequest(String method, String url, String appKey,
                            String headersText, String bodyText,
                            String id, String otp, OtpCallback cb) {
        new Thread(() -> {
            long t0 = System.currentTimeMillis();
            try {
                String email = id != null && id.contains("@") ? id : "";
                HttpURLConnection conn = openConn(url);
                conn.setRequestMethod(method);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("User-Agent", DESKTOP_UA);
                if (appKey != null && !appKey.trim().isEmpty())
                    conn.setRequestProperty("x-app-key", appKey.trim());
                boolean hasContentType = false;
                if (headersText != null) {
                    for (String line : headersText.split("\n")) {
                        String ln = line.trim();
                        if (ln.isEmpty()) continue;
                        int colon = ln.indexOf(':');
                        if (colon <= 0) continue;
                        String name = ln.substring(0, colon).trim();
                        String value = ApiExplainer.fillPlaceholders(
                                ln.substring(colon + 1).trim(), id, id, otp, email);
                        if (name.isEmpty()) continue;
                        if (name.equalsIgnoreCase("Content-Type"))
                            hasContentType = true;
                        conn.setRequestProperty(name, value);
                    }
                }
                if (bodyText != null && !"GET".equals(method)) {
                    if (!hasContentType)
                        conn.setRequestProperty("Content-Type", "application/json");
                    byte[] bytes = bodyText.getBytes(StandardCharsets.UTF_8);
                    conn.setDoOutput(true);
                    conn.setFixedLengthStreamingMode(bytes.length);
                    try (java.io.OutputStream out = conn.getOutputStream()) {
                        out.write(bytes);
                    }
                }
                int code = conn.getResponseCode();
                InputStream in = code >= 400 ? conn.getErrorStream()
                        : conn.getInputStream();
                String resp = "";
                if (in != null) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0 && bos.size() < 200_000)
                        bos.write(buf, 0, n);
                    in.close();
                    resp = bos.toString("UTF-8");
                }
                conn.disconnect();
                final int fCode = code;
                final String fResp = resp;
                final long fMs = System.currentTimeMillis() - t0;
                runOnUiThread(() -> cb.done(fCode, fResp, fMs, null));
            } catch (Exception e) {
                final String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                final long fMs = System.currentTimeMillis() - t0;
                runOnUiThread(() -> cb.done(0, "", fMs, msg));
            }
        }).start();
    }

    /** Build the full OTP URL: path may be a full URL or a path appended to
     *  the base. Placeholders are URL-encoded; query field values are
     *  written back into the query string (placeholders inside them too). */
    private String buildOtpUrl(String base, String path, String id, String otp,
                               List<String> queryKeys,
                               List<EditText> queryFields) {
        String p = path == null ? "" : path.trim();
        String url;
        if (p.startsWith("http://") || p.startsWith("https://")) {
            url = p;
        } else {
            url = base.replaceAll("/+$", "")
                    + (p.startsWith("/") ? p : "/" + p);
        }
        String email = id != null && id.contains("@") ? id : "";
        url = ApiExplainer.fillPlaceholders(url,
                Uri.encode(id == null ? "" : id),
                Uri.encode(id == null ? "" : id),
                Uri.encode(otp == null ? "" : otp),
                Uri.encode(email));
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < queryKeys.size(); i++) {
            String v = queryFields.get(i).getText().toString().trim();
            v = ApiExplainer.fillPlaceholders(v, id, id, otp, email);
            values.put(queryKeys.get(i), v);
        }
        if (values.isEmpty()) return url;
        String fragment = "";
        int hash = url.indexOf('#');
        if (hash >= 0) { fragment = url.substring(hash); url = url.substring(0, hash); }
        int q = url.indexOf('?');
        if (q < 0) return url + fragment;
        StringBuilder sb = new StringBuilder(url.substring(0, q)).append('?');
        String[] pairs = url.substring(q + 1).split("&", -1);
        for (int i = 0; i < pairs.length; i++) {
            if (i > 0) sb.append('&');
            String pair = pairs[i];
            int eq = pair.indexOf('=');
            String rawKey = eq >= 0 ? pair.substring(0, eq) : pair;
            String key = rawKey;
            try { key = URLDecoder.decode(rawKey, "UTF-8"); } catch (Exception ignored) {}
            if (values.containsKey(key)) {
                sb.append(rawKey).append('=')
                  .append(Uri.encode(values.get(key)));
            } else {
                sb.append(pair);
            }
        }
        return sb.toString() + fragment;
    }

    private LinearLayout otpMethodRow(String label, String prefKey,
                                      String[] holder) {
        holder[0] = prefs.getString(prefKey, "POST");
        if (!"GET".equals(holder[0])) holder[0] = "POST";
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        TextView lab = settingSub(label);
        lab.setPadding(0, dp(12), 0, dp(5));
        wrap.addView(lab);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] methods = {"GET", "POST"};
        Button[] btns = new Button[methods.length];
        for (int i = 0; i < methods.length; i++) {
            final String mm = methods[i];
            Button b = chip(mm, mm.equals(holder[0]));
            btns[i] = b;
            b.setOnClickListener(v -> {
                holder[0] = mm;
                for (int j = 0; j < methods.length; j++)
                    styleChip(btns[j], methods[j].equals(mm));
            });
            row.addView(b);
        }
        wrap.addView(row);
        return wrap;
    }


    private JSONObject otpPayload(String id, String otp) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id);
        if (id.contains("@")) o.put("email", id);
        else o.put("phone", id);
        if (otp != null) o.put("otp", otp);
        return o;
    }

    private Button otpButton(String text, boolean primary) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(primary ? Color.WHITE : GREEN_TXT);
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setBackground(primary ? gradient() : rounded(CARD, BORDER, 10));
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        return b;
    }

    private void showOtpTest() {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(PANEL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(18));
        TextView t = new TextView(this);
        t.setText("OTP Test");
        t.setTextColor(TXT);
        t.setTextSize(16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(t);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(6), 0, 0);
        TextView explain = settingSub(s(
                "အဆင့် ၂ ဆင့်ပါ — ① Send OTP နှိပ်ရင် server က code ပို့ပေးမယ် "
                        + "② ရတဲ့ code ကို ဖြည့်ပြီး Confirm OTP နှိပ်ရင် "
                        + "server က စစ်ပြီး token ပြန်ပေးမယ်။ "
                        + "Demo server မှာတော့ code ကို response ထဲမှာပါ ပြပေးလို့ "
                        + "အလိုအလျောက် ဖြည့်ပေးမယ်။",
                "Two steps — ① Send OTP asks the server for a code, "
                        + "② enter the code and Confirm OTP to verify it "
                        + "and get a token back. The demo server returns the "
                        + "code in its response, so it is filled in for you."));
        content.addView(explain);

        EditText baseField = testerField(
                prefs.getString("otp_base", "https://khant-api-khantme8-6543.vercel.app"),
                s("Server လိပ်စာ", "Server base URL"), true);
        EditText sendPathField = testerField(
                prefs.getString("otp_send_path", "/api/user/login_send_otp"),
                s("Send OTP လမ်းကြောင်း", "Send OTP path"), true);
        EditText verifyPathField = testerField(
                prefs.getString("otp_verify_path", "/api/user/login_verify_otp"),
                s("Confirm OTP လမ်းကြောင်း", "Confirm OTP path"), true);
        EditText idField = testerField(prefs.getString("otp_id", ""),
                s("ဖုန်းနံပါတ် / Email / ID", "Phone / Email / ID"), true);
        EditText keyField = testerField(prefs.getString("otp_key", ""),
                s("App key (x-app-key) — ကိုယ့်ဟာကို ထည့်ပါ",
                        "App key (x-app-key) — paste your own"), true);
        keyField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText codeField = testerField("",
                s("OTP code (၆ လုံး)", "OTP code (6 digits)"), true);
        codeField.setInputType(InputType.TYPE_CLASS_NUMBER);

        String[] labels = {
                s("Server လိပ်စာ", "Server base URL"),
                s("Send OTP လမ်းကြောင်း", "Send OTP path"),
                s("Confirm OTP လမ်းကြောင်း", "Confirm OTP path"),
                s("ဖုန်းနံပါတ် / Email / ID", "Phone / Email / ID"),
                s("App key", "App key")};
        EditText[] fields = {baseField, sendPathField, verifyPathField, idField, keyField};
        for (int i = 0; i < fields.length; i++) {
            TextView lab = settingSub(labels[i]);
            lab.setPadding(0, dp(10), 0, dp(5));
            content.addView(lab);
            content.addView(fields[i], new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        final boolean[] keyShown = {false};
        Button eye = otpButton(s("App key ပြမယ်", "Show app key"), false);
        LinearLayout.LayoutParams eyeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        eyeLp.setMargins(0, dp(8), 0, 0);
        eye.setOnClickListener(v -> {
            keyShown[0] = !keyShown[0];
            keyField.setInputType(InputType.TYPE_CLASS_TEXT | (keyShown[0]
                    ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            eye.setText(keyShown[0]
                    ? s("App key ဖုံးမယ်", "Hide app key")
                    : s("App key ပြမယ်", "Show app key"));
        });
        content.addView(eye, eyeLp);

        // ---- v1.6.0 advanced OTP options ----
        final String[] sendMethod = {"POST"};
        final String[] verifyMethod = {"POST"};
        content.addView(otpMethodRow(
                s("Send OTP method", "Send OTP method"),
                "otp_send_method", sendMethod));
        content.addView(otpMethodRow(
                s("Confirm OTP method", "Confirm OTP method"),
                "otp_verify_method", verifyMethod));

        TextView advNote = settingSub(s(
                "URL / Headers / Body ထဲမှာ {{phone}} {{id}} {{otp}} {{email}} "
                        + "လို့ ရေးထားရင် ဖြည့်ထားတဲ့ တန်ဖိုးတွေ အလိုအလျောက် "
                        + "အစားထိုး ပေးမယ်။ Path နေရာမှာ URL အပြည့်အစုံလည်း "
                        + "ထည့်လို့ရတယ်။",
                "Write {{phone}} {{id}} {{otp}} {{email}} in the URL, headers "
                        + "or body and they are replaced with your values. "
                        + "A full URL also works in the path fields."));
        advNote.setPadding(0, dp(10), 0, dp(2));
        content.addView(advNote);

        // Fillable query fields, rebuilt when either path changes.
        final List<String> queryKeys = new ArrayList<>();
        final List<EditText> queryFields = new ArrayList<>();
        LinearLayout queryBox = new LinearLayout(this);
        queryBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(queryBox);
        final String[] querySig = {""};
        Runnable rebuildQuery = () -> {
            Map<String, String> current = new LinkedHashMap<>();
            for (int i = 0; i < queryKeys.size(); i++)
                current.put(queryKeys.get(i),
                        queryFields.get(i).getText().toString());
            Map<String, String> found = new LinkedHashMap<>();
            for (String[] qp : parseQueryParams(sendPathField.getText().toString()))
                if (!found.containsKey(qp[0])) found.put(qp[0], qp[1]);
            for (String[] qp : parseQueryParams(verifyPathField.getText().toString()))
                if (!found.containsKey(qp[0])) found.put(qp[0], qp[1]);
            String sig = String.join(",", found.keySet());
            if (sig.equals(querySig[0])) return;
            querySig[0] = sig;
            queryBox.removeAllViews();
            queryKeys.clear();
            queryFields.clear();
            if (found.isEmpty()) return;
            TextView qHead = settingSub(s(
                    "Query တန်ဖိုးများ — ဒီမှာ ဖြည့်ပါ ({{phone}} လို့လည်း ရတယ်)",
                    "Query values — fill them in here ({{phone}} works too)"));
            qHead.setPadding(0, dp(12), 0, dp(2));
            queryBox.addView(qHead);
            for (Map.Entry<String, String> e : found.entrySet()) {
                LinearLayout qRow = new LinearLayout(this);
                qRow.setOrientation(LinearLayout.HORIZONTAL);
                qRow.setGravity(Gravity.CENTER_VERTICAL);
                TextView qKey = new TextView(this);
                qKey.setText(e.getKey() + " =");
                qKey.setTextColor(GREEN_TXT);
                qKey.setTextSize(13);
                qKey.setTypeface(Typeface.MONOSPACE);
                qRow.addView(qKey);
                String initial = current.containsKey(e.getKey())
                        ? current.get(e.getKey())
                        : prefs.getString("otp_query_" + e.getKey(),
                                e.getValue());
                EditText qVal = testerField(initial,
                        s("တန်ဖိုး ရိုက်ပါ", "type a value"), true);
                qVal.setSingleLine(true);
                LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                qLp.setMargins(dp(8), dp(6), 0, 0);
                qRow.addView(qVal, qLp);
                queryBox.addView(qRow);
                queryKeys.add(e.getKey());
                queryFields.add(qVal);
            }
        };
        TextWatcher pathWatcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { rebuildQuery.run(); }
        };
        sendPathField.addTextChangedListener(pathWatcher);
        verifyPathField.addTextChangedListener(pathWatcher);
        rebuildQuery.run();

        TextView headersLab = settingSub(s(
                "Headers အပို — တစ်ကြောင်းမှာ တစ်ခု (Name: value)",
                "Extra headers — one per line (Name: value)"));
        headersLab.setPadding(0, dp(12), 0, dp(5));
        content.addView(headersLab);
        EditText headersField = testerField(
                prefs.getString("otp_headers", ""),
                "X-Example: value", true);
        headersField.setMinLines(2);
        headersField.setGravity(Gravity.TOP);
        content.addView(headersField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView bodyLab = settingSub(s(
                "Body ပုံစံ (POST အတွက်) — အလွတ်ထားရင် ပုံမှန် JSON ပို့မယ်",
                "Body template (POST) — leave empty for the default JSON"));
        bodyLab.setPadding(0, dp(12), 0, dp(5));
        content.addView(bodyLab);
        EditText bodyTemplateField = testerField(
                prefs.getString("otp_body_template", ""),
                "{\"phone\": \"{{phone}}\", \"otp\": \"{{otp}}\"}", true);
        bodyTemplateField.setMinLines(3);
        bodyTemplateField.setGravity(Gravity.TOP);
        content.addView(bodyTemplateField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView status = new TextView(this);
        status.setTextColor(MUTED);
        status.setTextSize(13);
        status.setTypeface(Typeface.DEFAULT_BOLD);
        status.setPadding(0, dp(14), 0, dp(6));
        status.setText(s("အဆင့် ၁ — Send OTP အရင် နှိပ်ပါ",
                "Step 1 — tap Send OTP first"));
        content.addView(status);

        TextView output = new TextView(this);
        output.setTextColor(MUTED);
        output.setTextSize(12.5f);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextIsSelectable(true);
        output.setBackground(rounded(CARD, BORDER, 12));
        output.setPadding(dp(12), dp(10), dp(12), dp(10));
        output.setText(s("Server အဖြေ ဒီမှာ ပေါ်မယ်", "Server response will appear here"));
        content.addView(output, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        Button sendBtn = otpButton(s("① Send OTP ပို့မယ်", "① Send OTP"), true);
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        sendLp.setMargins(0, dp(14), 0, 0);
        content.addView(sendBtn, sendLp);

        TextView codeLab = settingSub(s("OTP code", "OTP code"));
        codeLab.setPadding(0, dp(14), 0, dp(5));
        content.addView(codeLab);
        content.addView(codeField, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        Button confirmBtn = otpButton(s("② Confirm OTP အတည်ပြုမယ်", "② Confirm OTP"), true);
        LinearLayout.LayoutParams confLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        confLp.setMargins(0, dp(12), 0, 0);
        content.addView(confirmBtn, confLp);

        Button copyBtn = otpButton(s("Response ကူးမယ်", "Copy response"), false);
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        copyLp.setMargins(0, dp(10), 0, 0);
        copyBtn.setOnClickListener(v -> copyText("otp-response", output.getText().toString()));
        content.addView(copyBtn, copyLp);

        Runnable savePrefs = () -> {
            SharedPreferences.Editor ed = prefs.edit()
                    .putString("otp_base", baseField.getText().toString().trim())
                    .putString("otp_send_path", sendPathField.getText().toString().trim())
                    .putString("otp_verify_path", verifyPathField.getText().toString().trim())
                    .putString("otp_id", idField.getText().toString().trim())
                    .putString("otp_key", keyField.getText().toString().trim())
                    .putString("otp_send_method", sendMethod[0])
                    .putString("otp_verify_method", verifyMethod[0])
                    .putString("otp_headers", headersField.getText().toString())
                    .putString("otp_body_template",
                            bodyTemplateField.getText().toString());
            for (int i = 0; i < queryKeys.size(); i++)
                ed.putString("otp_query_" + queryKeys.get(i),
                        queryFields.get(i).getText().toString().trim());
            ed.apply();
        };

        sendBtn.setOnClickListener(v -> {
            String base = baseField.getText().toString().trim();
            String path = sendPathField.getText().toString().trim();
            String id = idField.getText().toString().trim();
            if (!base.startsWith("http://") && !base.startsWith("https://")) {
                status.setTextColor(RED_TXT);
                status.setText(s("⚠️ Server လိပ်စာက https:// နဲ့ စရမယ်",
                        "⚠️ Server URL must start with https://"));
                return;
            }
            if (id.isEmpty()) {
                status.setTextColor(RED_TXT);
                status.setText(s("⚠️ ဖုန်းနံပါတ် / Email အရင် ဖြည့်ပါ",
                        "⚠️ Enter a phone / email first"));
                return;
            }
            savePrefs.run();
            String url = buildOtpUrl(base, path, id, "", queryKeys, queryFields);
            sendBtn.setEnabled(false);
            confirmBtn.setEnabled(false);
            sendBtn.setText(s("ပို့နေတယ်… ⏳", "Sending… ⏳"));
            status.setTextColor(MUTED);
            status.setText(s("Server ကို OTP တောင်းနေတယ်…",
                    "Asking the server for an OTP…"));
            try {
                String template = bodyTemplateField.getText().toString().trim();
                String reqBody = "GET".equals(sendMethod[0]) ? null
                        : template.isEmpty() ? otpPayload(id, null).toString()
                        : ApiExplainer.fillPlaceholders(template, id, id, "",
                                id.contains("@") ? id : "");
                otpRequest(sendMethod[0], url, keyField.getText().toString(),
                        headersField.getText().toString(), reqBody, id, "",
                        (code, body, ms, error) -> {
                            sendBtn.setEnabled(true);
                            confirmBtn.setEnabled(true);
                            sendBtn.setText(s("① Send OTP ပို့မယ်", "① Send OTP"));
                            if (error != null) {
                                status.setTextColor(RED_TXT);
                                status.setText(s("⚠️ ပို့လို့ မရဘူး — ",
                                        "⚠️ Could not send — ") + error);
                                output.setTextColor(MUTED);
                                output.setText(s("Internet ရှိရဲ့လား၊ Server လိပ်စာ မှန်ရဲ့လား စစ်ကြည့်ပါ",
                                        "Check your internet and the server URL"));
                                return;
                            }
                            lastApiResponse = "Status " + code + "\n"
                                    + prettyJson(body);
                            output.setTextColor(TXT);
                            output.setText(colorizeJson(prettyJson(body)));
                            String demo = "";
                            try {
                                demo = new JSONObject(body).optString("demo_otp", "");
                            } catch (Exception ignored) {}
                            if (code >= 200 && code < 300) {
                                status.setTextColor(GREEN_TXT);
                                if (!demo.isEmpty()) {
                                    codeField.setText(demo);
                                    status.setText(s(
                                            "✅ OTP ပို့ပြီးပြီ (Status " + code + " • " + ms
                                                    + "ms) — Demo code ကို အလိုအလျောက် "
                                                    + "ဖြည့်ပေးထားတယ်၊ Confirm နှိပ်ပါ",
                                            "✅ OTP sent (Status " + code + " • " + ms
                                                    + "ms) — demo code filled in, tap Confirm"));
                                } else {
                                    status.setText(s(
                                            "✅ OTP ပို့ပြီးပြီ (Status " + code + " • " + ms
                                                    + "ms) — ရတဲ့ code ကို ဖြည့်ပြီး Confirm နှိပ်ပါ",
                                            "✅ OTP sent (Status " + code + " • " + ms
                                                    + "ms) — enter the code and tap Confirm"));
                                }
                            } else {
                                status.setTextColor(RED_TXT);
                                status.setText(s(
                                        "⚠️ OTP ပို့လို့ မရဘူး (Status " + code + " • " + ms
                                                + "ms) — App key မှန်ရဲ့လား စစ်ကြည့်ပါ",
                                        "⚠️ Send failed (Status " + code + " • " + ms
                                                + "ms) — check the app key"));
                            }
                        });
            } catch (Exception e) {
                sendBtn.setEnabled(true);
                confirmBtn.setEnabled(true);
                sendBtn.setText(s("① Send OTP ပို့မယ်", "① Send OTP"));
                status.setTextColor(RED_TXT);
                status.setText("⚠️ " + e.getMessage());
            }
        });

        confirmBtn.setOnClickListener(v -> {
            String base = baseField.getText().toString().trim();
            String path = verifyPathField.getText().toString().trim();
            String id = idField.getText().toString().trim();
            String code = codeField.getText().toString().trim();
            if (id.isEmpty() || code.isEmpty()) {
                status.setTextColor(RED_TXT);
                status.setText(s("⚠️ ဖုန်းနံပါတ်နဲ့ OTP code နှစ်ခုလုံး ဖြည့်ပါ",
                        "⚠️ Enter both the phone/email and the OTP code"));
                return;
            }
            savePrefs.run();
            String url = buildOtpUrl(base, path, id, code, queryKeys, queryFields);
            sendBtn.setEnabled(false);
            confirmBtn.setEnabled(false);
            confirmBtn.setText(s("စစ်နေတယ်… ⏳", "Verifying… ⏳"));
            status.setTextColor(MUTED);
            status.setText(s("Code မှန်မမှန် server ကို စစ်ခိုင်းနေတယ်…",
                    "Asking the server to verify the code…"));
            try {
                String template = bodyTemplateField.getText().toString().trim();
                String reqBody = "GET".equals(verifyMethod[0]) ? null
                        : template.isEmpty() ? otpPayload(id, code).toString()
                        : ApiExplainer.fillPlaceholders(template, id, id, code,
                                id.contains("@") ? id : "");
                otpRequest(verifyMethod[0], url, keyField.getText().toString(),
                        headersField.getText().toString(), reqBody, id, code,
                        (respCode, body, ms, error) -> {
                            sendBtn.setEnabled(true);
                            confirmBtn.setEnabled(true);
                            confirmBtn.setText(s("② Confirm OTP အတည်ပြုမယ်",
                                    "② Confirm OTP"));
                            if (error != null) {
                                status.setTextColor(RED_TXT);
                                status.setText(s("⚠️ စစ်လို့ မရဘူး — ",
                                        "⚠️ Could not verify — ") + error);
                                return;
                            }
                            lastApiResponse = "Status " + respCode + "\n"
                                    + prettyJson(body);
                            output.setTextColor(TXT);
                            output.setText(colorizeJson(prettyJson(body)));
                            boolean ok = respCode >= 200 && respCode < 300;
                            try {
                                JSONObject o = new JSONObject(body);
                                if (o.has("ok")) ok = ok && o.optBoolean("ok", false);
                            } catch (Exception ignored) {}
                            if (ok) {
                                status.setTextColor(GREEN_TXT);
                                status.setText(s(
                                        "✅ OTP မှန်တယ် — Login အောင်မြင်ပြီ (Status "
                                                + respCode + " • " + ms + "ms) Token ကို "
                                                + "response ထဲမှာ ကြည့်ပါ",
                                        "✅ OTP correct — login succeeded (Status "
                                                + respCode + " • " + ms
                                                + "ms). See the token in the response"));
                            } else if (respCode == 401) {
                                status.setTextColor(RED_TXT);
                                status.setText(s(
                                        "❌ OTP မှားတယ် ဒါမှမဟုတ် သက်တမ်းကုန်ပြီ (Status 401) "
                                                + "— Send OTP ပြန်နှိပ်ပြီး code အသစ် တောင်းပါ",
                                        "❌ Wrong or expired OTP (Status 401) — "
                                                + "tap Send OTP again for a new code"));
                            } else {
                                status.setTextColor(RED_TXT);
                                status.setText(s(
                                        "⚠️ Confirm မအောင်ဘူး (Status " + respCode + " • "
                                                + ms + "ms) — App key နဲ့ လမ်းကြောင်း စစ်ကြည့်ပါ",
                                        "⚠️ Confirm failed (Status " + respCode + " • "
                                                + ms + "ms) — check the app key and path"));
                            }
                        });
            } catch (Exception e) {
                sendBtn.setEnabled(true);
                confirmBtn.setEnabled(true);
                confirmBtn.setText(s("② Confirm OTP အတည်ပြုမယ်", "② Confirm OTP"));
                status.setTextColor(RED_TXT);
                status.setText("⚠️ " + e.getMessage());
            }
        });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        sheet.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.78)));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(sheet).create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(rounded(PANEL, BORDER, 16));
            w.setGravity(Gravity.BOTTOM);
        }
        dialog.show();
    }

    // ---- AI Analyst (v1.6.0, model picker v1.6.1) — user's own Gemini key ----

    private void showAiAnalyst() {
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundColor(PANEL);
        sheet.setPadding(dp(18), dp(14), dp(18), dp(18));
        TextView t = new TextView(this);
        t.setText("AI Analyst");
        t.setTextColor(TXT);
        t.setTextSize(16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(t);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(6), 0, 0);
        content.addView(settingSub(s(
                "API request / response / error ကို ထည့်လိုက်ရင် Gemini AI က "
                        + "မြန်မာလို ရှင်းပြပေးမယ်။ ကိုယ့် Gemini API key ကိုယ်တိုင် "
                        + "ထည့်ရမယ် (Google AI Studio မှာ အခမဲ့ ရတယ်)။ "
                        + "မပို့ခင် token / password / OTP code တွေကို *** နဲ့ "
                        + "အလိုအလျောက် ဖုံးပေးထားတယ်။",
                "Paste an API request / response / error and Gemini AI explains "
                        + "it in Burmese. Enter your own Gemini API key (free from "
                        + "Google AI Studio). Tokens, passwords and OTP codes are "
                        + "masked with *** before anything is sent.")));

        EditText keyField = testerField(prefs.getString("ai_gemini_key", ""),
                s("Gemini API key — ကိုယ့်ဟာကို ထည့်ပါ",
                        "Gemini API key — paste your own"), true);
        keyField.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText modelField = testerField(
                prefs.getString("ai_model", ""),
                s("Model — API key ထည့်ရင် ရနိုင်တဲ့ model စာရင်း ပေါ်လာမယ်",
                        "Model — enter your API key to load available models"),
                true);
        EditText inputField = testerField("",
                s("API request / response / error ဒီမှာ ထည့်ပါ",
                        "Paste the API request / response / error here"), true);
        inputField.setMinLines(5);
        inputField.setGravity(Gravity.TOP);
        EditText questionField = testerField(
                s("ဒီ API က ဘာလုပ်တာလဲ ရှင်းပြပါ",
                        "Explain what this API does"),
                s("မေးချင်တာ ရေးပါ", "Your question"), false);
        questionField.setMinLines(2);
        questionField.setGravity(Gravity.TOP);

        // Model picker (v1.6.1): fetched from the user's own key
        Button fetchModelsBtn = otpButton(
                s("Model တွေ ယူမယ်", "Fetch models"), false);
        TextView modelStatus = settingSub(s(
                "API key ထည့်လိုက်တာနဲ့ ဒီ key နဲ့ သုံးလို့ရတဲ့ model "
                        + "အကုန်လုံးကို အလိုအလျောက် ယူပြပေးမယ်",
                "Enter your API key and all models available to it "
                        + "will load automatically"));
        LinearLayout modelList = new LinearLayout(this);
        modelList.setOrientation(LinearLayout.VERTICAL);

        String[][] aiFields = {
                {s("Gemini API key", "Gemini API key")},
                {"Model"},
                {s("ခွဲခြမ်းစိတ်ဖြာမယ့် စာသား", "Text to analyze")},
                {s("မေးခွန်း", "Question")}};
        EditText[] aiEdits = {keyField, modelField, inputField, questionField};
        for (int i = 0; i < aiEdits.length; i++) {
            TextView lab = settingSub(aiFields[i][0]);
            lab.setPadding(0, dp(10), 0, dp(5));
            content.addView(lab);
            content.addView(aiEdits[i], new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            if (i == 0) {
                final boolean[] shown = {false};
                Button eye = otpButton(s("API key ပြမယ်", "Show API key"), false);
                LinearLayout.LayoutParams eyeLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                eyeLp.setMargins(0, dp(8), 0, 0);
                eye.setOnClickListener(v -> {
                    shown[0] = !shown[0];
                    keyField.setInputType(InputType.TYPE_CLASS_TEXT | (shown[0]
                            ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                            : InputType.TYPE_TEXT_VARIATION_PASSWORD));
                    eye.setText(shown[0]
                            ? s("API key ဖုံးမယ်", "Hide API key")
                            : s("API key ပြမယ်", "Show API key"));
                });
                content.addView(eye, eyeLp);
            }
            if (i == 1) {
                LinearLayout.LayoutParams fetchLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                fetchLp.setMargins(0, dp(8), 0, 0);
                content.addView(fetchModelsBtn, fetchLp);
                modelStatus.setPadding(0, dp(8), 0, dp(2));
                content.addView(modelStatus);
                content.addView(modelList, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (i == 2 && !lastApiResponse.isEmpty()) {
                Button lastBtn = otpButton(
                        s("နောက်ဆုံး response ထည့်မယ်", "Use last response"), false);
                LinearLayout.LayoutParams lastLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                lastLp.setMargins(0, dp(8), 0, 0);
                lastBtn.setOnClickListener(v -> inputField.setText(lastApiResponse));
                content.addView(lastBtn, lastLp);
            }
        }

        // Fetch available models for the entered key (v1.6.1)
        final boolean[] fetchingModels = {false};
        final boolean[] forceFetch = {false};
        final String[] lastFetchedKey = {""};
        Runnable fetchModels = () -> {
            String key = keyField.getText().toString().trim();
            if (key.isEmpty()) {
                modelStatus.setTextColor(RED_TXT);
                modelStatus.setText(s(
                        "⚠️ Gemini API key အရင် ထည့်ပါ — Google AI Studio "
                                + "(aistudio.google.com) မှာ အခမဲ့ ထုတ်လို့ရတယ်",
                        "⚠️ Enter your Gemini API key first — get one free at "
                                + "Google AI Studio (aistudio.google.com)"));
                return;
            }
            if (fetchingModels[0]) return;
            if (!forceFetch[0] && key.equals(lastFetchedKey[0])) return;
            forceFetch[0] = false;
            fetchingModels[0] = true;
            fetchModelsBtn.setEnabled(false);
            fetchModelsBtn.setText(s("Model တွေ ယူနေတယ်… ⏳",
                    "Fetching models… ⏳"));
            modelStatus.setTextColor(MUTED);
            modelStatus.setText(s("Model တွေ ယူနေတယ်…",
                    "Fetching available models…"));
            geminiFetchModels(key, (code, body, ms, error) -> {
                fetchingModels[0] = false;
                fetchModelsBtn.setEnabled(true);
                fetchModelsBtn.setText(s("Model တွေ ယူမယ်", "Fetch models"));
                if (error != null) {
                    modelStatus.setTextColor(RED_TXT);
                    modelStatus.setText(s("⚠️ Model စာရင်း ယူလို့ မရဘူး — ",
                            "⚠️ Could not fetch models — ") + error
                            + s("\nInternet ရှိရဲ့လား စစ်ကြည့်ပါ",
                                    "\nCheck your internet connection"));
                    return;
                }
                if (code >= 200 && code < 300) {
                    List<String[]> raw = new ArrayList<>();
                    try {
                        JSONArray arr = new JSONObject(body)
                                .optJSONArray("models");
                        if (arr != null) {
                            for (int j = 0; j < arr.length(); j++) {
                                JSONObject mo = arr.getJSONObject(j);
                                JSONArray methods = mo.optJSONArray(
                                        "supportedGenerationMethods");
                                StringBuilder csv = new StringBuilder();
                                if (methods != null) {
                                    for (int k = 0; k < methods.length(); k++) {
                                        if (csv.length() > 0) csv.append(",");
                                        csv.append(methods.optString(k, ""));
                                    }
                                }
                                raw.add(new String[]{
                                        mo.optString("name", ""),
                                        mo.optString("displayName", ""),
                                        csv.toString()});
                            }
                        }
                    } catch (Exception ignored) {}
                    List<String[]> models =
                            ApiExplainer.filterSortGeminiModels(raw);
                    if (models.isEmpty()) {
                        modelStatus.setTextColor(RED_TXT);
                        modelStatus.setText(s(
                                "⚠️ ဒီ key နဲ့ သုံးလို့ရတဲ့ model မတွေ့ဘူး — "
                                        + "key မှန်ရဲ့လား စစ်ကြည့်ပါ",
                                "⚠️ No usable models found for this key — "
                                        + "check the key"));
                        return;
                    }
                    lastFetchedKey[0] = key;
                    prefs.edit().putString("ai_gemini_key", key).apply();
                    saveCachedAiModels(key, models);
                    String current = modelField.getText().toString().trim();
                    if (current.isEmpty()) {
                        current = models.get(0)[0];
                        modelField.setText(current);
                        prefs.edit().putString("ai_model", current).apply();
                    }
                    renderAiModelList(modelList, models, modelField,
                            modelStatus);
                    boolean inList = false;
                    for (String[] mo : models)
                        if (mo[0].equals(current)) { inList = true; break; }
                    modelStatus.setTextColor(inList ? GREEN_TXT : RED_TXT);
                    modelStatus.setText(s(
                            "✅ Model " + models.size() + " ခု ရပြီ (" + ms
                                    + "ms) — သုံးချင်တာ နှိပ်ရွေးပါ",
                            "✅ " + models.size() + " models loaded (" + ms
                                    + "ms) — tap one to select it")
                            + (inList ? "" : s(
                                    "\n⚠️ အခု ရွေးထားတဲ့ \"" + current
                                            + "\" က ဒီစာရင်းထဲမှာ မပါဘူး — "
                                            + "သုံးလို့ မရနိုင်ဘူး၊ စာရင်းထဲက "
                                            + "တစ်ခု ရွေးပါ",
                                    "\n⚠️ Selected \"" + current
                                            + "\" is not in this list and may "
                                            + "be unavailable — pick one above")));
                    return;
                }
                String detail = "";
                try {
                    detail = new JSONObject(body).optJSONObject("error")
                            .optString("message", "");
                } catch (Exception ignored) {}
                modelStatus.setTextColor(RED_TXT);
                if (code == 400 || code == 401 || code == 403) {
                    modelStatus.setText(s(
                            "⚠️ API key မှားနေတယ် (Status " + code + ") — "
                                    + "Google AI Studio ကနေ key ကို "
                                    + "ပြန်ကူးပြီး စစ်ကြည့်ပါ",
                            "⚠️ API key looks wrong (Status " + code
                                    + ") — re-copy it from Google AI Studio"));
                } else if (code == 429) {
                    modelStatus.setText(s(
                            "⚠️ အခမဲ့ quota ကုန်သွားပြီ (Status 429) — "
                                    + "ခဏစောင့်ပြီး ပြန်စမ်းပါ",
                            "⚠️ Free quota used up (Status 429) — wait a "
                                    + "bit and try again"));
                } else {
                    modelStatus.setText(s(
                            "⚠️ Model စာရင်း ယူလို့ မရဘူး (Status " + code + ")",
                            "⚠️ Could not fetch models (Status " + code + ")"));
                }
                if (!detail.isEmpty())
                    modelStatus.append("\n" + detail);
            });
        };
        fetchModelsBtn.setOnClickListener(v -> {
            forceFetch[0] = true;
            fetchModels.run();
        });
        // Auto-fetch when a key is pasted/typed (debounced) or focus leaves
        final Runnable[] debounce = new Runnable[1];
        keyField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence cs, int a,
                    int b, int c) {}
            @Override public void onTextChanged(CharSequence cs, int a,
                    int b, int c) {}
            @Override public void afterTextChanged(Editable e) {
                if (debounce[0] != null)
                    keyField.removeCallbacks(debounce[0]);
                String key = e.toString().trim();
                if (key.length() < 10 || key.equals(lastFetchedKey[0]))
                    return;
                debounce[0] = fetchModels;
                keyField.postDelayed(debounce[0], 900);
            }
        });
        keyField.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus
                    && keyField.getText().toString().trim().length() >= 10)
                fetchModels.run();
        });
        // Cached list instantly, then refresh if a key is already saved
        String savedKey = keyField.getText().toString().trim();
        if (!savedKey.isEmpty()) {
            List<String[]> cached = loadCachedAiModels(savedKey);
            if (!cached.isEmpty()) {
                renderAiModelList(modelList, cached, modelField, modelStatus);
                modelStatus.setTextColor(MUTED);
                modelStatus.setText(s(
                        "Model " + cached.size() + " ခု (သိမ်းထားတာ) — "
                                + "အသစ် ပြန်ယူနေတယ်…",
                        cached.size() + " models (cached) — refreshing…"));
            }
            fetchModels.run();
        }

        // Quick questions
        LinearLayout qRow = new LinearLayout(this);
        qRow.setOrientation(LinearLayout.VERTICAL);
        qRow.setPadding(0, dp(10), 0, 0);
        String[] quick = {
                s("ဒီ API က ဘာလုပ်တာလဲ ရှင်းပြပါ", "Explain what this API does"),
                s("ဒီ error ဘာလို့ ဖြစ်တာလဲ", "Why did this error happen?"),
                s("နောက်တစ်ဆင့် ဘာလုပ်ရမလဲ", "What should I do next?")};
        for (String q : quick) {
            Button b = otpButton(q, false);
            LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            qLp.setMargins(0, dp(6), 0, 0);
            b.setOnClickListener(v -> questionField.setText(q));
            qRow.addView(b, qLp);
        }
        content.addView(qRow);

        TextView status = new TextView(this);
        status.setTextColor(MUTED);
        status.setTextSize(13);
        status.setTypeface(Typeface.DEFAULT_BOLD);
        status.setPadding(0, dp(14), 0, dp(6));
        status.setText(s("API key နဲ့ စာသား ထည့်ပြီး ခွဲခြမ်းစိတ်ဖြာမယ် နှိပ်ပါ",
                "Enter your API key and text, then tap Analyze"));
        content.addView(status);

        TextView output = new TextView(this);
        output.setTextColor(MUTED);
        output.setTextSize(13.5f);
        output.setTextIsSelectable(true);
        output.setBackground(rounded(CARD, BORDER, 12));
        output.setPadding(dp(12), dp(10), dp(12), dp(10));
        output.setText(s("AI အဖြေ ဒီမှာ ပေါ်မယ်", "The AI answer will appear here"));
        content.addView(output, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        Button analyzeBtn = otpButton(
                s("AI နဲ့ ခွဲခြမ်းစိတ်ဖြာမယ်", "Analyze with AI"), true);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        aLp.setMargins(0, dp(14), 0, 0);
        content.addView(analyzeBtn, aLp);

        Button copyBtn = otpButton(s("အဖြေ ကူးမယ်", "Copy answer"), false);
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        copyLp.setMargins(0, dp(10), 0, 0);
        copyBtn.setOnClickListener(v -> copyText("ai-answer",
                output.getText().toString()));
        content.addView(copyBtn, copyLp);

        analyzeBtn.setOnClickListener(v -> {
            String key = keyField.getText().toString().trim();
            String model = modelField.getText().toString().trim();
            String input = inputField.getText().toString().trim();
            String question = questionField.getText().toString().trim();
            if (key.isEmpty()) {
                status.setTextColor(RED_TXT);
                status.setText(s(
                        "⚠️ Gemini API key အရင် ထည့်ပါ — Google AI Studio "
                                + "(aistudio.google.com) မှာ အခမဲ့ ထုတ်လို့ရတယ်",
                        "⚠️ Enter your Gemini API key first — get one free at "
                                + "Google AI Studio (aistudio.google.com)"));
                return;
            }
            if (model.isEmpty()) {
                status.setTextColor(RED_TXT);
                status.setText(s(
                        "⚠️ Model အရင် ရွေးပါ — API key ထည့်ပြီး "
                                + "\"Model တွေ ယူမယ်\" နှိပ်ရင် စာရင်း ပေါ်လာမယ်",
                        "⚠️ Pick a model first — enter your API key and tap "
                                + "\"Fetch models\""));
                return;
            }
            if (input.isEmpty()) {
                status.setTextColor(RED_TXT);
                status.setText(s("⚠️ ခွဲခြမ်းစိတ်ဖြာမယ့် စာသား အရင် ထည့်ပါ",
                        "⚠️ Paste the text to analyze first"));
                return;
            }
            prefs.edit()
                    .putString("ai_gemini_key", key)
                    .putString("ai_model", model)
                    .apply();
            String masked = ApiExplainer.maskForAi(input);
            if (masked.length() > 12000) masked = masked.substring(0, 12000);
            String prompt = "မင်းက စတင်လေ့လာနေတဲ့ developer တစ်ယောက်ကို "
                    + "ကူညီတဲ့ ဆရာတစ်ယောက်ပါ။ အောက်က API request/response/error ကို "
                    + "ရိုးရှင်းတဲ့ မြန်မာဘာသာနဲ့ ရှင်းပြပါ။ "
                    + "၁) ဒီ API/response က ဘာအဓိပ္ပာယ်လဲ ၂) status code ပါရင် "
                    + "အဲဒီ code ရဲ့ အဓိပ္ပာယ် ၃) error ဖြစ်နေရင် ဖြစ်နိုင်တဲ့ အကြောင်းရင်း "
                    + "၄) နောက်တစ်ဆင့် လက်တွေ့ ဘာလုပ်ရမလဲ။ "
                    + "စာသားထဲမှာ မပါတဲ့ field တွေကို မတီထွင်ပါနဲ့။ "
                    + "အရှည်ကြီး မရေးဘဲ ရှင်းရှင်းလင်းလင်း ရေးပါ။\n\n"
                    + "မေးခွန်း: " + (question.isEmpty()
                            ? "ဒီ API က ဘာလုပ်တာလဲ ရှင်းပြပါ" : question)
                    + "\n\n--- API စာသား ---\n" + masked;
            analyzeBtn.setEnabled(false);
            analyzeBtn.setText(s("AI စဉ်းစားနေတယ်… ⏳", "AI is thinking… ⏳"));
            status.setTextColor(MUTED);
            status.setText(s("Gemini ကို မေးနေတယ်… (လျှို့ဝှက်ချက်တွေ ဖုံးထားပြီးသား)",
                    "Asking Gemini… (secrets already masked)"));
            final String fModel = model;
            geminiAnalyze(key, fModel, prompt, (code, body, ms, error) -> {
                analyzeBtn.setEnabled(true);
                analyzeBtn.setText(s("AI နဲ့ ခွဲခြမ်းစိတ်ဖြာမယ်", "Analyze with AI"));
                if (error != null) {
                    status.setTextColor(RED_TXT);
                    status.setText(s("⚠️ Gemini ကို ဆက်သွယ်လို့ မရဘူး — ",
                            "⚠️ Could not reach Gemini — ") + error
                            + s("\nInternet ရှိရဲ့လား စစ်ကြည့်ပါ",
                                    "\nCheck your internet connection"));
                    return;
                }
                if (code >= 200 && code < 300) {
                    String answer = "";
                    try {
                        JSONArray cands = new JSONObject(body)
                                .optJSONArray("candidates");
                        if (cands != null && cands.length() > 0) {
                            JSONArray parts = cands.getJSONObject(0)
                                    .optJSONObject("content")
                                    .optJSONArray("parts");
                            if (parts != null) {
                                StringBuilder sb = new StringBuilder();
                                for (int i = 0; i < parts.length(); i++)
                                    sb.append(parts.getJSONObject(i)
                                            .optString("text", ""));
                                answer = sb.toString().trim();
                            }
                        }
                    } catch (Exception ignored) {}
                    if (answer.isEmpty()) {
                        status.setTextColor(RED_TXT);
                        status.setText(s("⚠️ AI က အဖြေ မပေးဘူး — စာသားကို "
                                        + "ပြောင်းပြီး ပြန်စမ်းကြည့်ပါ",
                                "⚠️ The AI returned no answer — try different text"));
                        output.setTextColor(MUTED);
                        output.setText(prettyJson(body));
                    } else {
                        status.setTextColor(GREEN_TXT);
                        status.setText(s("✅ AI ရှင်းပြပြီးပြီ (" + ms + "ms)",
                                "✅ AI analysis done (" + ms + "ms)"));
                        output.setTextColor(TXT);
                        output.setText(answer);
                    }
                    return;
                }
                String detail = "";
                try {
                    detail = new JSONObject(body).optJSONObject("error")
                            .optString("message", "");
                } catch (Exception ignored) {}
                status.setTextColor(RED_TXT);
                if (code == 400 || code == 401 || code == 403) {
                    status.setText(s("⚠️ API key မှားနေတယ် ဒါမှမဟုတ် model နာမည် "
                                    + "မှားနေတယ် (Status " + code + ") — key ကို "
                                    + "Google AI Studio ကနေ ပြန်ကူးပြီး စစ်ကြည့်ပါ",
                            "⚠️ API key or model name looks wrong (Status " + code
                                    + ") — re-copy the key from Google AI Studio"));
                } else if (code == 429) {
                    status.setText(s("⚠️ အခမဲ့ quota ကုန်သွားပြီ (Status 429) — "
                                    + "ခဏစောင့်ပြီး ပြန်စမ်းပါ",
                            "⚠️ Free quota used up (Status 429) — wait a bit "
                                    + "and try again"));
                } else {
                    status.setText(s("⚠️ Gemini error (Status " + code + ")",
                            "⚠️ Gemini error (Status " + code + ")"));
                }
                output.setTextColor(MUTED);
                output.setText(detail.isEmpty() ? prettyJson(body) : detail);
            });
        });

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        sheet.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.78)));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(sheet).create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(rounded(PANEL, BORDER, 16));
            w.setGravity(Gravity.BOTTOM);
        }
        dialog.show();
    }

    /** Render fetched Gemini models as selectable rows (v1.6.1). */
    private void renderAiModelList(LinearLayout container,
                                   List<String[]> models,
                                   EditText modelField,
                                   TextView modelStatus) {
        container.removeAllViews();
        String current = modelField.getText().toString().trim();
        for (String[] mo : models) {
            final String id = mo[0];
            boolean selected = id.equals(current);
            Button row = new Button(this);
            row.setText((selected ? "✓ " : "") + mo[1] + "\n" + id);
            row.setTextColor(selected ? GREEN_TXT : TXT);
            row.setTextSize(13);
            row.setTypeface(selected ? Typeface.DEFAULT_BOLD
                    : Typeface.DEFAULT);
            row.setAllCaps(false);
            row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            row.setBackground(rounded(selected ? SOFT_GREEN : CARD,
                    selected ? GREEN_TXT : BORDER, 10));
            row.setPadding(dp(12), dp(8), dp(12), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(6), 0, 0);
            row.setOnClickListener(v -> {
                modelField.setText(id);
                prefs.edit().putString("ai_model", id).apply();
                renderAiModelList(container, models, modelField, modelStatus);
                modelStatus.setTextColor(GREEN_TXT);
                modelStatus.setText(s("✅ ရွေးထားတဲ့ model: " + id,
                        "✅ Selected model: " + id));
            });
            container.addView(row, lp);
        }
    }

    private String aiKeyFingerprint(String key) {
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8 && i < hash.length; i++)
                sb.append(String.format(Locale.US, "%02x", hash[i]));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(key.hashCode());
        }
    }

    private void saveCachedAiModels(String key, List<String[]> models) {
        try {
            JSONArray arr = new JSONArray();
            for (String[] mo : models) {
                JSONObject o = new JSONObject();
                o.put("id", mo[0]);
                o.put("display", mo[1]);
                arr.put(o);
            }
            prefs.edit()
                    .putString("ai_models_cache", arr.toString())
                    .putString("ai_models_cache_key", aiKeyFingerprint(key))
                    .apply();
        } catch (Exception ignored) {}
    }

    private List<String[]> loadCachedAiModels(String key) {
        List<String[]> out = new ArrayList<>();
        if (!aiKeyFingerprint(key).equals(
                prefs.getString("ai_models_cache_key", "")))
            return out;
        try {
            JSONArray arr = new JSONArray(
                    prefs.getString("ai_models_cache", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String id = o.optString("id", "");
                if (!id.isEmpty())
                    out.add(new String[]{id,
                            o.optString("display", id)});
            }
        } catch (Exception ignored) {}
        return out;
    }

    /** GET /v1beta/models with the user's own key (v1.6.1). */
    private void geminiFetchModels(String apiKey, OtpCallback cb) {
        new Thread(() -> {
            long t0 = System.currentTimeMillis();
            try {
                HttpURLConnection conn = openConn(
                        "https://generativelanguage.googleapis.com"
                                + "/v1beta/models");
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("x-goog-api-key", apiKey);
                int code = conn.getResponseCode();
                InputStream in = code >= 400 ? conn.getErrorStream()
                        : conn.getInputStream();
                String resp = "";
                if (in != null) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0 && bos.size() < 1_000_000)
                        bos.write(buf, 0, n);
                    in.close();
                    resp = bos.toString("UTF-8");
                }
                conn.disconnect();
                final int fCode = code;
                final String fResp = resp;
                final long fMs = System.currentTimeMillis() - t0;
                runOnUiThread(() -> cb.done(fCode, fResp, fMs, null));
            } catch (Exception e) {
                final String msg = e.getMessage() == null
                        ? e.toString() : e.getMessage();
                final long fMs = System.currentTimeMillis() - t0;
                runOnUiThread(() -> cb.done(0, "", fMs, msg));
            }
        }).start();
    }

    private void geminiAnalyze(String apiKey, String model, String prompt,
                               OtpCallback cb) {
        new Thread(() -> {
            long t0 = System.currentTimeMillis();
            try {
                String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                        + Uri.encode(model) + ":generateContent";
                JSONObject part = new JSONObject();
                part.put("text", prompt);
                JSONArray parts = new JSONArray();
                parts.put(part);
                JSONObject contentObj = new JSONObject();
                contentObj.put("parts", parts);
                JSONArray contents = new JSONArray();
                contents.put(contentObj);
                JSONObject payload = new JSONObject();
                payload.put("contents", contents);

                HttpURLConnection conn = openConn(url);
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(60000);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("x-goog-api-key", apiKey);
                byte[] bytes = payload.toString().getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setFixedLengthStreamingMode(bytes.length);
                try (java.io.OutputStream out = conn.getOutputStream()) {
                    out.write(bytes);
                }
                int code = conn.getResponseCode();
                InputStream in = code >= 400 ? conn.getErrorStream()
                        : conn.getInputStream();
                String resp = "";
                if (in != null) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0 && bos.size() < 500_000)
                        bos.write(buf, 0, n);
                    in.close();
                    resp = bos.toString("UTF-8");
                }
                conn.disconnect();
                final int fCode = code;
                final String fResp = resp;
                final long fMs = System.currentTimeMillis() - t0;
                runOnUiThread(() -> cb.done(fCode, fResp, fMs, null));
            } catch (Exception e) {
                final String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                final long fMs = System.currentTimeMillis() - t0;
                runOnUiThread(() -> cb.done(0, "", fMs, msg));
            }
        }).start();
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

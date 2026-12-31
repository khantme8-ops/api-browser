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
    private static final int BG = Color.parseColor("#0d1117");
    private static final int PANEL = Color.parseColor("#161b22");
    private static final int BORDER = Color.parseColor("#30363d");
    private static final int GREEN = Color.parseColor("#238636");
    private static final int GREEN_TXT = Color.parseColor("#3fb950");
    private static final int BLUE_TXT = Color.parseColor("#58a6ff");
    private static final int RED_TXT = Color.parseColor("#f85149");
    private static final int TXT = Color.parseColor("#e6edf3");
    private static final int MUTED = Color.parseColor("#8b949e");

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
    private TextView apkStatus;
    private LinearLayout apkResults;
    private EditText apkFilter;
    private ApkAnalyzer.Result apkResult;
    private static final int PICK_APK = 42;

    private static final String HOOK_JS =
        "(function(){if(window.__apiHooked)return;window.__apiHooked=true;" +
        "function send(o){try{ApiBridge.report(JSON.stringify(o));}catch(e){}}" +
        "function trunc(s){if(!s)return '';s=String(s);return s.length>2000?s.substring(0,2000):s;}" +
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

    // Burmese purpose classifier — specific rules before generic ones.
    static String purposeLabel(String rawUrl) {
        String u = rawUrl == null ? "" : rawUrl.toLowerCase(Locale.US);
        String path = u;
        try {
            Uri uri = Uri.parse(rawUrl);
            String p = uri.getPath();
            if (p != null) path = p.toLowerCase(Locale.US);
        } catch (Exception ignored) {}
        String host = "";
        try {
            String h = Uri.parse(rawUrl).getHost();
            if (h != null) host = h.toLowerCase(Locale.US);
        } catch (Exception ignored) {}

        if (path.contains("/search") || path.contains("search"))
            return "🔍 ရှာဖွေတဲ့ API";
        if (path.contains("/login") || path.contains("/auth")
                || path.contains("/oauth") || path.contains("/token")
                || path.contains("/signin") || path.contains("/sign_in"))
            return "🔐 အကောင့်ဝင်တဲ့ API";
        if (path.contains("/player") || path.contains("/stream")
                || path.endsWith(".m3u8") || path.endsWith(".mp4")
                || path.endsWith(".mp3") || path.endsWith(".m4a")
                || path.endsWith(".webm") || path.contains("videoplayback"))
            return "▶️ ဖွင့်ဖို့ stream ယူတဲ့ API";
        if (path.contains("/next") || path.contains("/playlist")
                || path.contains("/queue"))
            return "⏭️ နောက်တစ်ခု/playlist ယူတဲ့ API";
        if (path.contains("/comment"))
            return "💬 မှတ်ချက်တွေ ယူတဲ့ API";
        if (path.contains("/like") || path.contains("/favorite")
                || path.contains("/favourite"))
            return "❤️ Like/favorite API";
        if (path.contains("/browse") || path.contains("/home")
                || path.contains("/feed"))
            return "🏠 Home data ယူတဲ့ API";
        if (host.contains("ytimg") || host.contains("ggpht")
                || path.contains("thumbnail")
                || path.endsWith(".jpg") || path.endsWith(".jpeg")
                || path.endsWith(".png") || path.endsWith(".webp")
                || path.endsWith(".gif") || path.endsWith(".svg")
                || path.endsWith(".ico"))
            return "🖼️ ပုံယူတာ";
        if (path.endsWith(".js") || path.endsWith(".css")
                || path.endsWith(".woff") || path.endsWith(".woff2")
                || path.endsWith(".ttf") || path.contains("/font"))
            return "📄 Website ဖိုင်";
        if (path.contains("/api/") || path.contains("youtubei")
                || path.contains("/v1/") || path.contains("/v2/")
                || path.contains("/graphql"))
            return "🔌 API ခေါ်တာ";
        return "❓ အခြား request";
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        websiteScreen = root;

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
        pill.setBackground(rounded(PANEL, BORDER, 999));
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
        go.setBackground(rounded(GREEN, 0, 999));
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
        s.setUserAgentString("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36");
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
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---- Network panel ----
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(BG);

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

        chipApi = chip("API ပဲ", true);
        chipApi.setOnClickListener(v -> setFilter(true));
        head.addView(chipApi);
        chipAll = chip("အားလုံး", false);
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
        list.setBackgroundColor(BG);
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
        int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.36);
        panel.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h));
        root.addView(panel);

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
        row.setBackgroundColor(BG);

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
        label.setText(purposeLabel(r.url));
        label.setTextColor(MUTED);
        label.setTextSize(11.5f);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(label);
        row.addView(texts, tLp);

        if (r.status > 0) {
            TextView st = new TextView(this);
            st.setText(String.valueOf(r.status));
            st.setTextSize(11.5f);
            st.setTypeface(Typeface.DEFAULT_BOLD);
            st.setTextColor(r.status >= 200 && r.status < 300 ? GREEN_TXT : RED_TXT);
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
        try { web.evaluateJavascript(HOOK_JS, null); } catch (Exception ignored) {}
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
                + " — " + purposeLabel(r.url));
        title.setTextColor(TXT);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        sheet.addView(title);

        StringBuilder sb = new StringBuilder();
        if (r.status > 0) sb.append("Status ").append(r.status)
                .append(r.status >= 200 && r.status < 300 ? " OK ✅" : " ⚠️").append("\n\n");
        sb.append("URL\n").append(r.url);
        if (r.payload != null && !r.payload.isEmpty())
            sb.append("\n\nPayload (ပို့တာ)\n").append(r.payload);
        if (r.response != null && !r.response.isEmpty())
            sb.append("\n\nResponse (ပြန်ရတာ)\n").append(r.response);
        if ("resource".equals(r.type))
            sb.append("\n\n(ဒါက page resource — API အစစ်တွေက Network စာရင်းထဲက အရောင်နဲ့ ပြထားတာတွေ)");

        TextView body = new TextView(this);
        body.setText(sb.toString());
        body.setTextColor(TXT);
        body.setTextSize(12);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        body.setBackground(rounded(BG, BORDER, 10));
        body.setPadding(dp(12), dp(12), dp(12), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (getResources().getDisplayMetrics().heightPixels * 0.42));
        sLp.setMargins(0, dp(12), 0, dp(12));
        sheet.addView(scroll, sLp);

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
        if (apkScreen.getVisibility() == View.VISIBLE) showTab(true);
        else if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    // ================= APK tab =================

    private LinearLayout buildBottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(PANEL);
        nav.setPadding(0, dp(4), 0, dp(8));
        navWeb = navTab("🌐\nWebsite", true);
        navWeb.setOnClickListener(v -> showTab(true));
        nav.addView(navWeb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        navApk = navTab("📦\nAPK", false);
        navApk.setOnClickListener(v -> showTab(false));
        nav.addView(navApk, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return nav;
    }

    private Button navTab(String text, boolean on) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setTextColor(on ? GREEN_TXT : MUTED);
        if (on) b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(0, dp(6), 0, dp(6));
        return b;
    }

    private void showTab(boolean website) {
        websiteScreen.setVisibility(website ? View.VISIBLE : View.GONE);
        apkScreen.setVisibility(website ? View.GONE : View.VISIBLE);
        navWeb.setTextColor(website ? GREEN_TXT : MUTED);
        navWeb.setTypeface(website ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        navApk.setTextColor(website ? MUTED : GREEN_TXT);
        navApk.setTypeface(website ? Typeface.DEFAULT : Typeface.DEFAULT_BOLD);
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
        pick.setBackground(rounded(GREEN, 0, 999));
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
        apkFilter.setBackground(rounded(PANEL, BORDER, 999));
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
                        infoText = "📱 " + label + "\n" + info.packageName
                                + "\nversion " + info.versionName
                                + " • permission " + perms + " ခု";
                    }
                } catch (Exception ignored) {}
                final String appInfo = infoText;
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
                    apkResult.hosts, q, false);
        if (!apkResult.paths.isEmpty())
            addSection("Path အပိုင်းများ (" + apkResult.paths.size() + " ခု)",
                    apkResult.paths, q, false);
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
                StringBuilder lt = new StringBuilder(purposeLabel(item));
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
}

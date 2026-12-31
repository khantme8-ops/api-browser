package com.khantme8ops.apibrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    static class Req {
        String method = "?";
        String url = "";
        String type = "api"; // api | resource
        int status = 0;
        String payload = "";
        String response = "";
    }

    private WebView web;
    private EditText address;
    private ListView list;
    private Button toggleBtn;
    private Button filterBtn;
    private final List<Req> all = new ArrayList<>();
    private final List<Req> shown = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private final List<String> labels = new ArrayList<>();
    private boolean panelVisible = true;
    private boolean apiOnly = true;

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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        // Address bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(12, 12, 12, 12);
        address = new EditText(this);
        address.setText("https://music.youtube.com");
        address.setSingleLine(true);
        address.setTextSize(14);
        address.setHint("website လိပ်စာ ရိုက်ပါ");
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        top.addView(address, alp);
        Button go = new Button(this);
        go.setText("သွားမယ်");
        go.setOnClickListener(v -> loadAddress());
        top.addView(go);
        root.addView(top);

        // WebView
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
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(web, wlp);

        // Bottom bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.parseColor("#111827"));
        bar.setPadding(8, 6, 8, 6);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        toggleBtn = barButton("Network (0)");
        toggleBtn.setOnClickListener(v -> {
            panelVisible = !panelVisible;
            list.setVisibility(panelVisible ? View.VISIBLE : View.GONE);
        });
        bar.addView(toggleBtn);
        filterBtn = barButton("API ပဲ");
        filterBtn.setOnClickListener(v -> {
            apiOnly = !apiOnly;
            filterBtn.setText(apiOnly ? "API ပဲ" : "အားလုံး");
            refresh();
        });
        bar.addView(filterBtn);
        Button clear = barButton("ရှင်းမယ်");
        clear.setOnClickListener(v -> { all.clear(); refresh(); });
        bar.addView(clear);
        root.addView(bar);

        // Network list
        list = new ListView(this);
        list.setBackgroundColor(Color.parseColor("#F9FAFB"));
        adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
            @Override
            public View getView(int pos, View convert, ViewGroup parent) {
                TextView tv = (TextView) super.getView(pos, convert, parent);
                tv.setTextSize(12);
                tv.setTypeface(Typeface.MONOSPACE);
                tv.setPadding(16, 14, 16, 14);
                Req r = shown.get(pos);
                tv.setTextColor("api".equals(r.type) ? Color.parseColor("#065F46") : Color.parseColor("#374151"));
                return tv;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, pos, id) -> showDetail(shown.get(pos)));
        int h = (int) (getResources().getDisplayMetrics().heightPixels * 0.34);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));

        setContentView(root);
        loadAddress();
    }

    private Button barButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(13);
        b.setBackgroundColor(Color.parseColor("#1F2937"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(4, 0, 4, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void loadAddress() {
        String url = address.getText().toString().trim();
        if (url.isEmpty()) return;
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            if (url.contains(".") && !url.contains(" ")) url = "https://" + url;
            else url = "https://www.google.com/search?q=" + android.net.Uri.encode(url);
        }
        web.loadUrl(url);
    }

    private void inject() {
        try { web.evaluateJavascript(HOOK_JS, null); } catch (Exception ignored) {}
    }

    private void addReq(Req r) {
        runOnUiThread(() -> {
            // dedupe identical resource GETs in a row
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
        labels.clear();
        for (Req r : all) {
            if (apiOnly && !"api".equals(r.type)) continue;
            shown.add(r);
            String st = r.status > 0 ? " " + r.status : "";
            labels.add(r.method + st + "  " + r.url);
        }
        adapter.notifyDataSetChanged();
        long apiCount = 0;
        for (Req r : all) if ("api".equals(r.type)) apiCount++;
        toggleBtn.setText("Network (" + apiCount + " API)");
        if (panelVisible && !shown.isEmpty()) list.setSelection(shown.size() - 1);
    }

    private void showDetail(Req r) {
        StringBuilder sb = new StringBuilder();
        sb.append(r.method);
        if (r.status > 0) sb.append("  •  Status ").append(r.status);
        sb.append("\n\nURL\n").append(r.url);
        if (r.payload != null && !r.payload.isEmpty()) sb.append("\n\nPayload (ပို့တာ)\n").append(r.payload);
        if (r.response != null && !r.response.isEmpty()) sb.append("\n\nResponse (ပြန်ရတာ)\n").append(r.response);
        if ("resource".equals(r.type)) sb.append("\n\n(ဒါက page resource — API အစစ်က အစိမ်းရောင်နဲ့ ပြထားတာတွေ)");

        TextView tv = new TextView(this);
        tv.setText(sb.toString());
        tv.setTextSize(12);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(36, 24, 36, 24);
        tv.setTextIsSelectable(true);

        new AlertDialog.Builder(this)
                .setTitle("Request အသေးစိတ်")
                .setView(tv)
                .setPositiveButton("URL ကူးမယ်", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("url", r.url));
                    Toast.makeText(this, "URL ကူးပြီးပြီ ✅", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("ပိတ်မယ်", null)
                .show();
    }

    public class Bridge {
        @JavascriptInterface
        public void report(String json) {
            try {
                JSONObject o = new JSONObject(json);
                Req r = new Req();
                r.method = o.optString("method", "GET").toUpperCase();
                r.url = o.optString("url", "");
                // resolve relative URLs against current page
                if (r.url.startsWith("/")) {
                    try {
                        android.net.Uri base = android.net.Uri.parse(web.getUrl());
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
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}

package com.khantme8ops.apibrowser;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detailed Burmese explanation of what a specific API call does.
 * Pure Java (no Android deps) so it can be unit-tested on the JVM.
 * Inspects host, path, query params, payload and status — never returns
 * a generic "API ခေါ်တာ" label.
 */
public final class ApiExplainer {

    private ApiExplainer() {}

    // ---------- public API ----------

    /** Short detailed label for list rows (1–2 lines). */
    public static String shortLabel(String method, String url, String payload) {
        return explain(method, url, payload, 0, false);
    }

    /** Full explanation paragraph for the detail dialog. */
    public static String fullExplanation(String method, String url, String payload, int status) {
        return explain(method, url, payload, status, true);
    }

    public static String statusMeaning(int status) {
        if (status <= 0) return "";
        if (status >= 200 && status < 300)
            return "Status " + status + " — အောင်မြင်တယ် ✅ server က တောင်းတာကို ပေးလိုက်ပြီ";
        switch (status) {
            case 301: case 302: case 307: case 308:
                return "Status " + status + " — တခြားလိပ်စာကို လွှဲပေးလိုက်တာ (redirect)";
            case 400:
                return "Status 400 — ပို့လိုက်တဲ့ အချက်အလက် မှားနေလို့ server က လက်မခံဘူး";
            case 401:
                return "Status 401 — အကောင့်ဝင်ဖို့ လိုတယ်၊ login မဝင်ရသေးဘူး ဒါမှမဟုတ် token သက်တမ်းကုန်သွားပြီ";
            case 403:
                return "Status 403 — server က ပိတ်ထားတယ်၊ ဒီလိပ်စာကို သုံးခွင့် မပေးဘူး";
            case 404:
                return "Status 404 — တောင်းတဲ့ အရာ မတွေ့ဘူး၊ လိပ်စာ မှားနေနိုင်တယ်";
            case 429:
                return "Status 429 — အရမ်းများများ ခေါ်လို့ ခဏပိတ်ထားတယ်၊ နည်းနည်း စောင့်ပြီးမှ ပြန်ခေါ်ရမယ်";
            case 500: case 502: case 503:
                return "Status " + status + " — server ဘက်မှာ အမှားဖြစ်နေတာ၊ ကိုယ့်အမှား မဟုတ်ဘူး";
            default:
                if (status >= 400 && status < 500)
                    return "Status " + status + " — request ဘက်က အမှား၊ server က လက်မခံဘူး";
                if (status >= 500)
                    return "Status " + status + " — server ဘက်က အမှား";
                return "Status " + status;
        }
    }

    /** Mask token/password/key/secret values in any displayed text. */
    public static String maskSecrets(String text) {
        if (text == null || text.isEmpty()) return text == null ? "" : text;
        String out = text;
        // JSON-ish "key": "value"
        out = out.replaceAll(
            "(?i)(\"(?:password|passwd|pwd|token|access_token|refresh_token|api[_-]?key|secret|authorization|auth|session|cookie)\"\\s*:\\s*\")[^\"]*(\")",
            "$1•••$2");
        // form/query key=value
        out = out.replaceAll(
            "(?i)\\b(password|passwd|pwd|token|access_token|refresh_token|api[_-]?key|secret|authorization|session)=[^&\\s\"']+",
            "$1=•••");
        // Bearer tokens
        out = out.replaceAll("(?i)Bearer\\s+[A-Za-z0-9._\\-]+", "Bearer •••");
        return out;
    }

    // ---------- core ----------

    private static String explain(String method, String rawUrl, String payload,
                                  int status, boolean full) {
        String url = rawUrl == null ? "" : rawUrl.trim();
        String m = method == null ? "" : method.toUpperCase(Locale.US);
        Parts p = parse(url);
        Map<String, String> q = p.query;
        String body = payload == null ? "" : payload;

        String searchTerm = firstNonEmpty(
                q.get("term"), q.get("q"), q.get("query"), q.get("keyword"),
                q.get("search"), jsonStr(body, "query"), jsonStr(body, "q"),
                jsonStr(body, "term"), jsonStr(body, "keyword"));
        String browseId = firstNonEmpty(q.get("browseId"), jsonStr(body, "browseId"));
        String videoId = firstNonEmpty(q.get("videoId"), q.get("v"),
                jsonStr(body, "videoId"));
        String playlistId = firstNonEmpty(q.get("playlistId"), q.get("list"),
                jsonStr(body, "playlistId"));
        String continuation = firstNonEmpty(q.get("continuation"),
                jsonStr(body, "continuation"));
        String clientName = jsonStr(body, "clientName");
        String hl = firstNonEmpty(q.get("hl"), jsonStr(body, "hl"));
        String gl = firstNonEmpty(q.get("gl"), jsonStr(body, "gl"));
        String limit = firstNonEmpty(q.get("limit"), q.get("count"),
                q.get("maxResults"), jsonNum(body, "limit"));
        String page = firstNonEmpty(q.get("page"), q.get("offset"),
                q.get("cursor"), q.get("pageToken"));

        String path = p.path.toLowerCase(Locale.US);
        String host = p.host.toLowerCase(Locale.US);
        String main;

        // ---- Known services ----
        if (path.contains("youtubei") || host.contains("youtube")) {
            main = youtube(path, searchTerm, browseId, videoId, playlistId, continuation);
        } else if (host.contains("itunes.apple.com") || host.contains("apple.com")) {
            main = itunes(path, q, searchTerm, limit);
        } else if (host.contains("api.github.com") || host.contains("github")) {
            main = github(p.path);
        } else if (host.contains("googleapis.com") || host.contains("google")) {
            main = "🔎 Google (" + host + ") ဆီက " + actionPhrase(path, m)
                    + paramSuffix(searchTerm, limit, page);
        } else if (isImage(p.path, host)) {
            main = "🖼️ " + serviceName(host) + " ကနေ ပုံ (thumbnail/artwork) ယူတာပါ"
                    + " — သီချင်း/video စာရင်းမှာ ပြဖို့ ပုံဖိုင်ကို download ဆွဲတာ";
        } else if (isStaticFile(p.path)) {
            main = "📄 " + serviceName(host) + " ကနေ website ဖိုင် ("
                    + extOf(p.path) + ") ယူတာပါ — page ကို အလုပ်လုပ်စေဖို့ code/style/font ဖိုင်";
        } else if (isStream(p.path)) {
            main = "▶️ " + serviceName(host) + " ကနေ ဖွင့်ဖို့ stream ယူတာပါ"
                    + (videoId != null ? " (ID: " + videoId + ")" : "")
                    + " — အသံ/video data ကို တိုက်ရိုက် စီးဆင်းလာတာ";
        } else {
            main = generic(m, host, path, p.path, searchTerm, limit, page, q, body);
        }

        StringBuilder sb = new StringBuilder(main);
        if (full) {
            List<String> extra = new ArrayList<>();
            if (clientName != null)
                extra.add("Client: " + clientName + " (ဒီ app/website အနေနဲ့ ဟန်ဆောင်ခေါ်တာ)");
            if (hl != null || gl != null)
                extra.add("ဘာသာစကား/နိုင်ငံ: " + (hl == null ? "-" : hl)
                        + " / " + (gl == null ? "-" : gl));
            if (continuation != null)
                extra.add("Continuation token ပါတယ် — စာရင်းကို နောက်တစ်မျက်နှာ ဆက်တောင်းတာ");
            String email = firstNonEmpty(q.get("email"), jsonStr(body, "email"),
                    q.get("username"), jsonStr(body, "username"));
            if (email != null) extra.add("အကောင့်: " + email);
            if (hasSecret(body) || hasSecret(url))
                extra.add("🔐 password/token ပါတယ် — လုံခြုံရေးအတွက် ဝှက်ပြထားတယ် (•••)");
            if (!m.isEmpty() && !"API".equals(m) && !"?".equals(m))
                extra.add("Method: " + m + " — " + methodMeaning(m));
            for (String e : extra) sb.append("\n• ").append(e);
            String sm = statusMeaning(status);
            if (!sm.isEmpty()) sb.append("\n").append(sm);
        }
        return sb.toString();
    }

    private static String youtube(String path, String searchTerm, String browseId,
                                  String videoId, String playlistId, String continuation) {
        if (path.contains("/search")) {
            return "🔍 YouTube Music မှာ "
                    + (searchTerm != null ? "'" + searchTerm + "' လို့ " : "")
                    + "ရှာဖွေပြီး သီချင်း/artist/playlist ရလဒ်တွေ တောင်းတာပါ";
        }
        if (path.contains("/browse")) {
            if (browseId != null && browseId.contains("FEmusic_home"))
                return "🏠 YouTube Music Home စာမျက်နှာအတွက် သီချင်းစာရင်းတွေ တောင်းတာပါ";
            if (browseId != null && browseId.startsWith("MPRE"))
                return "💿 YouTube Music album စာမျက်နှာ (ID: " + browseId
                        + ") အတွက် သီချင်းစာရင်း တောင်းတာပါ";
            if (browseId != null && (browseId.startsWith("UC") || browseId.contains("artist")))
                return "🎤 YouTube Music artist စာမျက်နှာ (ID: " + browseId
                        + ") အတွက် သီချင်းတွေ တောင်းတာပါ";
            if (browseId != null)
                return "🏠 YouTube Music စာမျက်နှာ (browseId: " + browseId
                        + ") အတွက် အကြောင်းအရာတွေ တောင်းတာပါ";
            return "🏠 YouTube Music စာမျက်နှာအတွက် အကြောင်းအရာတွေ တောင်းတာပါ";
        }
        if (path.contains("/player")) {
            return "▶️ သီချင်း/video"
                    + (videoId != null ? " (ID: " + videoId + ")" : "")
                    + " ဖွင့်ဖို့ stream လိပ်စာနဲ့ အချက်အလက် တောင်းတာပါ";
        }
        if (path.contains("/next")) {
            return "⏭️ နောက်သီချင်း/playlist ဆက်ဖွင့်ဖို့ စာရင်း တောင်းတာပါ"
                    + (playlistId != null ? " (playlist: " + playlistId + ")" : "")
                    + (videoId != null ? " — လက်ရှိ သီချင်း ID: " + videoId : "");
        }
        if (path.contains("/music/get_search_suggestions") || path.contains("suggest"))
            return "💡 YouTube Music ရှာတဲ့နေရာမှာ စာရိုက်ရင်း အကြံပြုချက်တွေ တောင်းတာပါ"
                    + (searchTerm != null ? " ('" + searchTerm + "')" : "");
        if (path.contains("/like") || path.contains("/feedback"))
            return "❤️ YouTube Music မှာ like/feedback ပို့တာပါ";
        if (path.contains("/playlist") || path.contains("/library"))
            return "📚 YouTube Music library/playlist စာရင်း တောင်းတာပါ";
        if (path.contains("videoplayback"))
            return "▶️ YouTube ကနေ အသံ/video stream ကို တိုက်ရိုက် ယူတာပါ";
        return "🎵 YouTube Music (Innertube API) ဆီက " + actionPhrase(path, "")
                + " — " + lastSegment(path);
    }

    private static String itunes(String path, Map<String, String> q,
                                 String searchTerm, String limit) {
        String media = q.get("media");
        String mediaMm = "music".equals(media) ? "သီချင်း"
                : "movie".equals(media) ? "ရုပ်ရှင်"
                : "podcast".equals(media) ? "podcast"
                : "software".equals(media) ? "app"
                : "ebook".equals(media) ? "စာအုပ်"
                : media != null ? media : "အကြောင်းအရာ";
        if (path.contains("/search")) {
            return "🔍 Apple iTunes မှာ "
                    + (searchTerm != null ? "'" + searchTerm + "' " : "")
                    + mediaMm
                    + (limit != null ? " " + limit + " ခု" : "")
                    + " ရှာတာပါ — နာမည်၊ artist၊ cover ပုံနဲ့ preview ရတယ်";
        }
        if (path.contains("/lookup"))
            return "🔍 Apple iTunes မှာ ID နဲ့ " + mediaMm + " အချက်အလက် အသေးစိတ် တောင်းတာပါ";
        return "🍎 Apple iTunes ဆီက " + actionPhrase(path, "");
    }

    private static String github(String rawPath) {
        String[] seg = rawPath.split("/");
        // /repos/{owner}/{repo}/...  /users/{user}/...
        if (seg.length >= 4 && "repos".equals(seg[1])) {
            String repo = seg[2] + "/" + seg[3];
            if (seg.length >= 5 && "releases".equals(seg[4]))
                return "🐙 GitHub repo '" + repo + "' ရဲ့ release (APK version) စာရင်း တောင်းတာပါ — update ရှိမရှိ စစ်တာ";
            if (seg.length >= 5 && "contents".equals(seg[4]))
                return "🐙 GitHub repo '" + repo + "' ထဲက ဖိုင် တောင်းတာပါ";
            if (seg.length >= 5 && "commits".equals(seg[4]))
                return "🐙 GitHub repo '" + repo + "' ရဲ့ commit မှတ်တမ်း တောင်းတာပါ";
            return "🐙 GitHub repo '" + repo + "' အချက်အလက် တောင်းတာပါ";
        }
        if (seg.length >= 3 && "users".equals(seg[1])) {
            if (seg.length >= 4 && "repos".equals(seg[3]))
                return "🐙 GitHub user '" + seg[2] + "' ရဲ့ repo စာရင်း တောင်းတာပါ";
            return "🐙 GitHub user '" + seg[2] + "' အချက်အလက် တောင်းတာပါ";
        }
        if (rawPath.contains("/search"))
            return "🔍 GitHub မှာ ရှာဖွေတာပါ";
        if (rawPath.contains("/rate_limit"))
            return "🐙 GitHub API ခေါ်လို့ရတဲ့ အကြိမ်ရေ ကျန်သေးလား စစ်တာပါ";
        return "🐙 GitHub API ဆီက " + actionPhrase(rawPath.toLowerCase(Locale.US), "");
    }

    private static String generic(String method, String host, String path, String rawPath,
                                  String searchTerm, String limit, String page,
                                  Map<String, String> q, String body) {
        String svc = serviceName(host);
        StringBuilder sb = new StringBuilder();
        sb.append(iconFor(path)).append(" ").append(svc).append(" ဆီ");
        if (searchTerm != null && (path.contains("search") || q.containsKey("q")
                || q.containsKey("query") || q.containsKey("term"))) {
            sb.append("က '").append(searchTerm).append("' လို့ ရှာဖွေပြီး ရလဒ်တွေ တောင်းတာပါ");
        } else {
            sb.append(actionPhrase(path, method));
        }
        sb.append(paramSuffix(null, limit, page));
        String id = firstNonEmpty(q.get("id"), jsonStr(body, "id"), lastIdSegment(rawPath));
        if (id != null && !path.contains("search"))
            sb.append(" (ID: ").append(id).append(")");
        if (!method.isEmpty() && !"API".equals(method) && !"?".equals(method))
            sb.append(" (").append(method).append(")");
        return sb.toString();
    }

    private static String actionPhrase(String path, String method) {
        String[][] rules = {
            {"search", "ရှာဖွေပြီး ရလဒ်တွေ တောင်းတာပါ"},
            {"login", "အကောင့်ဝင်တာပါ — email/password ပို့ပြီး token ပြန်တောင်းတာ"},
            {"signin", "အကောင့်ဝင်တာပါ — email/password ပို့ပြီး token ပြန်တောင်းတာ"},
            {"sign_in", "အကောင့်ဝင်တာပါ — email/password ပို့ပြီး token ပြန်တောင်းတာ"},
            {"auth", "အကောင့်ဝင်တာ/ခွင့်ပြုချက် တောင်းတာပါ"},
            {"oauth", "အကောင့်ဝင်တာ/ခွင့်ပြုချက် တောင်းတာပါ"},
            {"token", "အကောင့်ဝင်ဖို့ token တောင်းတာ/သက်တမ်းတိုးတာပါ"},
            {"register", "အကောင့်အသစ် ဖွင့်တာပါ"},
            {"signup", "အကောင့်အသစ် ဖွင့်တာပါ"},
            {"logout", "အကောင့်က ထွက်တာပါ"},
            {"upload", "ဖိုင် တင်တာပါ"},
            {"download", "ဖိုင် ဒေါင်းလုပ်ဆွဲတာပါ"},
            {"comment", "မှတ်ချက်တွေ တောင်းတာ/ရေးတာပါ"},
            {"like", "like ပေးတာပါ"},
            {"favorite", "favorite ထဲ ထည့်တာ/တောင်းတာပါ"},
            {"follow", "follow လုပ်တာပါ"},
            {"profile", "profile အချက်အလက် ကြည့်တာပါ"},
            {"settings", "ဆက်တင် အချက်အလက် တောင်း/ပြင်တာပါ"},
            {"payment", "ငွေပေးချေမှုနဲ့ ပတ်သက်တာပါ"},
            {"checkout", "ငွေရှင်းဖို့ လုပ်တာပါ"},
            {"order", "မှာယူမှုနဲ့ ပတ်သက်တာပါ"},
            {"message", "စာပို့တာ/စာတွေ တောင်းတာပါ"},
            {"chat", "စာပို့တာ/စာတွေ တောင်းတာပါ"},
            {"notification", "အသိပေးချက်တွေ တောင်းတာပါ"},
            {"update", "update အသစ် ရှိမရှိ စစ်တာပါ"},
            {"version", "version အချက်အလက် စစ်တာပါ"},
            {"config", "ဆက်တင်အချက်အလက် (config) ယူတာပါ — app က ဘယ်လိုအလုပ်လုပ်ရမလဲ server က ပြောပြတာ"},
            {"ads", "ကြော်ငြာ တောင်းတာပါ"},
            {"analytics", "အသုံးပြုမှု မှတ်တမ်း ပို့တာပါ — ဘာနှိပ်လဲ၊ ဘာကြည့်လဲ ဆိုတာ server ကို အစီရင်ခံတာ"},
            {"track", "အသုံးပြုမှု မှတ်တမ်း ပို့တာပါ"},
            {"log", "မှတ်တမ်း (log) ပို့တာပါ"},
            {"lyrics", "သီချင်းစာသား (lyrics) ယူတာပါ"},
            {"subtitle", "စာတန်းထိုး (subtitle) ယူတာပါ"},
            {"stream", "ဖွင့်ဖို့ stream ယူတာပါ"},
            {"video", "video အချက်အလက်/stream ယူတာပါ"},
            {"audio", "အသံဖိုင်/stream ယူတာပါ"},
            {"image", "ပုံယူတာပါ"},
            {"thumbnail", "ပုံအသေး (thumbnail) ယူတာပါ"},
            {"playlist", "playlist စာရင်း တောင်းတာပါ"},
            {"home", "Home စာမျက်နှာအတွက် အကြောင်းအရာတွေ တောင်းတာပါ"},
            {"feed", "feed အကြောင်းအရာတွေ တောင်းတာပါ"},
            {"browse", "စာမျက်နှာအတွက် အကြောင်းအရာတွေ တောင်းတာပါ"},
            {"recommend", "အကြံပြုထားတဲ့ အကြောင်းအရာတွေ တောင်းတာပါ"},
            {"trending", "ခေတ်စားနေတဲ့ အကြောင်းအရာတွေ တောင်းတာပါ"},
            {"chart", "chart စာရင်း တောင်းတာပါ"},
            {"artist", "artist အချက်အလက် တောင်းတာပါ"},
            {"album", "album အချက်အလက် တောင်းတာပါ"},
            {"song", "သီချင်း အချက်အလက် တောင်းတာပါ"},
            {"movie", "ရုပ်ရှင် အချက်အလက် တောင်းတာပါ"},
            {"user", "user အချက်အလက် တောင်းတာပါ"},
            {"graphql", "GraphQL နဲ့ လိုချင်တဲ့ data ကို တိတိကျကျ တောင်းတာပါ"},
        };
        for (String[] r : rules) {
            if (path.contains(r[0])) return "က " + r[1];
        }
        String seg = lastSegment(path);
        if ("DELETE".equals(method))
            return "က '" + seg + "' ကို ဖျက်တာပါ";
        if ("PUT".equals(method) || "PATCH".equals(method))
            return "က '" + seg + "' ကို ပြင်တာပါ";
        if ("POST".equals(method))
            return "ကို '" + seg + "' အတွက် အချက်အလက် ပို့ပြီး အဖြေ တောင်းတာပါ";
        return "က '" + seg + "' အချက်အလက် တောင်းတာပါ";
    }

    private static String iconFor(String path) {
        if (path.contains("search")) return "🔍";
        if (path.contains("login") || path.contains("auth") || path.contains("token")) return "🔐";
        if (path.contains("analytics") || path.contains("track") || path.contains("log")) return "📊";
        if (path.contains("ads")) return "📣";
        if (path.contains("comment")) return "💬";
        if (path.contains("like") || path.contains("favorite")) return "❤️";
        if (path.contains("message") || path.contains("chat")) return "✉️";
        if (path.contains("notification")) return "🔔";
        if (path.contains("payment") || path.contains("order") || path.contains("checkout")) return "💳";
        if (path.contains("upload")) return "⬆️";
        if (path.contains("download")) return "⬇️";
        if (path.contains("update") || path.contains("version")) return "🔄";
        if (path.contains("config") || path.contains("settings")) return "⚙️";
        if (path.contains("lyrics")) return "🎤";
        if (path.contains("subtitle")) return "💬";
        if (path.contains("stream") || path.contains("video") || path.contains("audio")) return "▶️";
        if (path.contains("home") || path.contains("feed") || path.contains("browse")) return "🏠";
        return "🔌";
    }

    private static String methodMeaning(String m) {
        switch (m) {
            case "GET": return "အချက်အလက် တောင်းယူတာ";
            case "POST": return "အချက်အလက် ပို့ပြီး အဖြေ တောင်းတာ";
            case "PUT": case "PATCH": return "ရှိပြီးသား အချက်အလက် ပြင်တာ";
            case "DELETE": return "ဖျက်တာ";
            default: return m;
        }
    }

    private static String paramSuffix(String searchTerm, String limit, String page) {
        StringBuilder sb = new StringBuilder();
        if (limit != null) sb.append(" — တစ်ခါခေါ်ရင် ").append(limit).append(" ခု တောင်းတယ်");
        if (page != null) sb.append(" (စာမျက်နှာ/နေရာ: ").append(page).append(")");
        return sb.toString();
    }

    // ---------- parsing helpers ----------

    private static class Parts {
        String host = "";
        String path = "";
        Map<String, String> query = new LinkedHashMap<>();
    }

    private static Parts parse(String url) {
        Parts p = new Parts();
        String u = url;
        int scheme = u.indexOf("://");
        if (scheme >= 0) u = u.substring(scheme + 3);
        int q = u.indexOf('?');
        String queryStr = "";
        if (q >= 0) { queryStr = u.substring(q + 1); u = u.substring(0, q); }
        int slash = u.indexOf('/');
        if (slash >= 0) { p.host = u.substring(0, slash); p.path = u.substring(slash); }
        else if (u.contains(".") && !u.startsWith("/")) { p.host = u; p.path = ""; }
        else { p.path = u.startsWith("/") ? u : "/" + u; }
        int colon = p.host.indexOf(':');
        if (colon >= 0) p.host = p.host.substring(0, colon);
        for (String pair : queryStr.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) p.query.put(decode(pair.substring(0, eq)), decode(pair.substring(eq + 1)));
        }
        return p;
    }

    private static String decode(String s) {
        try { return URLDecoder.decode(s, "UTF-8"); }
        catch (UnsupportedEncodingException | IllegalArgumentException e) { return s; }
    }

    private static String jsonStr(String body, String key) {
        if (body == null || body.isEmpty()) return null;
        Matcher m = Pattern.compile(
            "\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(body);
        if (m.find() && !m.group(1).isEmpty()) return m.group(1);
        return null;
    }

    private static String jsonNum(String body, String key) {
        if (body == null || body.isEmpty()) return null;
        Matcher m = Pattern.compile(
            "\"" + Pattern.quote(key) + "\"\\s*:\\s*([0-9]+)").matcher(body);
        return m.find() ? m.group(1) : null;
    }

    private static boolean hasSecret(String s) {
        if (s == null) return false;
        String l = s.toLowerCase(Locale.US);
        return l.contains("password") || l.contains("access_token")
                || l.contains("refresh_token") || l.contains("api_key")
                || l.contains("apikey") || l.contains("secret")
                || l.contains("bearer ");
    }

    private static String firstNonEmpty(String... vals) {
        for (String v : vals) if (v != null && !v.trim().isEmpty()) return v.trim();
        return null;
    }

    private static String serviceName(String host) {
        if (host == null || host.isEmpty()) return "server";
        String h = host;
        for (String pre : new String[]{"api.", "www.", "m.", "mobile.", "app."}) {
            if (h.startsWith(pre)) { h = h.substring(pre.length()); break; }
        }
        String[] parts = h.split("\\.");
        String name = parts.length >= 2 ? parts[parts.length - 2] : parts[0];
        if (name.isEmpty()) return host;
        return Character.toUpperCase(name.charAt(0)) + name.substring(1)
                + " (" + host + ")";
    }

    private static String lastSegment(String path) {
        String[] seg = path.split("/");
        for (int i = seg.length - 1; i >= 0; i--) {
            if (!seg[i].isEmpty() && !seg[i].matches("v[0-9]+")) return seg[i];
        }
        return "data";
    }

    private static String lastIdSegment(String rawPath) {
        String[] seg = rawPath.split("/");
        for (int i = seg.length - 1; i >= 0; i--) {
            String s = seg[i];
            if (s.matches("[0-9]{2,}") || s.matches("[A-Za-z0-9_\\-]{11,}")) return s;
        }
        return null;
    }

    private static boolean isImage(String path, String host) {
        String p = path.toLowerCase(Locale.US);
        return host.contains("ytimg") || host.contains("ggpht")
                || p.contains("thumbnail")
                || p.endsWith(".jpg") || p.endsWith(".jpeg") || p.endsWith(".png")
                || p.endsWith(".webp") || p.endsWith(".gif") || p.endsWith(".svg")
                || p.endsWith(".ico");
    }

    private static boolean isStaticFile(String path) {
        String p = path.toLowerCase(Locale.US);
        return p.endsWith(".js") || p.endsWith(".css") || p.endsWith(".woff")
                || p.endsWith(".woff2") || p.endsWith(".ttf") || p.contains("/font");
    }

    private static boolean isStream(String path) {
        String p = path.toLowerCase(Locale.US);
        return p.endsWith(".m3u8") || p.endsWith(".mp4") || p.endsWith(".mp3")
                || p.endsWith(".m4a") || p.endsWith(".webm")
                || p.contains("videoplayback");
    }

    private static String extOf(String path) {
        int dot = path.lastIndexOf('.');
        return dot >= 0 ? path.substring(dot) : "ဖိုင်";
    }
}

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

    /** Set by the app: false = Myanmar, true = English. */
    public static boolean EN = false;

    private static String t(String mm, String en) { return EN ? en : mm; }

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
            return t("Status " + status + " — အောင်မြင်တယ် ✅ server က တောင်းတာကို ပေးလိုက်ပြီ",
                    "Status " + status + " — success ✅ the server gave what was asked");
        switch (status) {
            case 301: case 302: case 307: case 308:
                return t("Status " + status + " — တခြားလိပ်စာကို လွှဲပေးလိုက်တာ (redirect)",
                    "Status " + status + " — redirected to another address");
            case 400:
                return t("Status 400 — ပို့လိုက်တဲ့ အချက်အလက် မှားနေလို့ server က လက်မခံဘူး",
                    "Status 400 — the server rejected the data sent");
            case 401:
                return t("Status 401 — အကောင့်ဝင်ဖို့ လိုတယ်၊ login မဝင်ရသေးဘူး ဒါမှမဟုတ် token သက်တမ်းကုန်သွားပြီ",
                    "Status 401 — login needed, or the token has expired");
            case 403:
                return t("Status 403 — server က ပိတ်ထားတယ်၊ ဒီလိပ်စာကို သုံးခွင့် မပေးဘူး",
                    "Status 403 — forbidden, the server blocks this address");
            case 404:
                return t("Status 404 — တောင်းတဲ့ အရာ မတွေ့ဘူး၊ လိပ်စာ မှားနေနိုင်တယ်",
                    "Status 404 — not found, the address may be wrong");
            case 429:
                return t("Status 429 — အရမ်းများများ ခေါ်လို့ ခဏပိတ်ထားတယ်၊ နည်းနည်း စောင့်ပြီးမှ ပြန်ခေါ်ရမယ်",
                    "Status 429 — too many requests, wait a bit and retry");
            case 500: case 502: case 503:
                return t("Status " + status + " — server ဘက်မှာ အမှားဖြစ်နေတာ၊ ကိုယ့်အမှား မဟုတ်ဘူး",
                    "Status " + status + " — server-side error, not your fault");
            default:
                if (status >= 400 && status < 500)
                    return t("Status " + status + " — request ဘက်က အမှား၊ server က လက်မခံဘူး",
                    "Status " + status + " — request error, the server rejected it");
                if (status >= 500)
                    return t("Status " + status + " — server ဘက်က အမှား",
                    "Status " + status + " — server-side error");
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


    /** Stronger masking before text is sent to an AI service: everything
     *  maskSecrets covers, plus app-key headers and OTP codes. */
    public static String maskForAi(String text) {
        if (text == null || text.isEmpty()) return text == null ? "" : text;
        String out = maskSecrets(text);
        out = out.replaceAll(
            "(?i)\\b(x-app-key|x-goog-api-key|api[_-]?key|app[_-]?key)\\s*[:=]\\s*[^\\s\"&',}]+",
            "$1: ***");
        out = out.replaceAll(
            "(?i)(\"(?:otp|otp_code|code|pin|demo_otp)\"\\s*:\\s*\"?)[0-9]{4,8}",
            "$1***");
        out = out.replaceAll("(?i)\\b(otp|otp_code|pin)=[0-9]{4,8}", "$1=***");
        return out;
    }

    /**
     * Filter + sort Gemini models for the AI Analyst picker (v1.6.1).
     * Input rows: {name, displayName, supportedMethodsCsv} as returned by
     * GET /v1beta/models (name may carry the "models/" prefix).
     * Output rows: {modelId, displayName} — only models supporting
     * generateContent, newest version first, stable text/flash models
     * before preview/image/audio variants. Pure Java for JVM testing.
     */
    public static List<String[]> filterSortGeminiModels(List<String[]> raw) {
        List<String[]> out = new ArrayList<>();
        if (raw == null) return out;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String[] r : raw) {
            if (r == null || r.length < 3 || r[0] == null) continue;
            String id = r[0].trim();
            if (id.startsWith("models/")) id = id.substring("models/".length());
            if (id.isEmpty() || !seen.add(id)) continue;
            boolean canGenerate = false;
            for (String m : r[2].split(",")) {
                if (m.trim().equals("generateContent")) { canGenerate = true; break; }
            }
            if (!canGenerate) continue;
            String display = (r[1] == null || r[1].trim().isEmpty())
                    ? id : r[1].trim();
            out.add(new String[]{id, display});
        }
        out.sort((a, b) -> {
            int sa = geminiModelScore(a[0]), sb = geminiModelScore(b[0]);
            if (sa != sb) return Integer.compare(sb, sa);
            return a[0].compareTo(b[0]);
        });
        return out;
    }

    /** Higher = show earlier. Version number dominates; flash/stable text
     *  models rank above preview/exp/image/audio/live variants. */
    private static int geminiModelScore(String id) {
        String s = id.toLowerCase(Locale.US);
        int score = 0;
        Matcher m = Pattern.compile("gemini-(\\d+)\\.(\\d+)").matcher(s);
        if (m.find()) {
            score += Integer.parseInt(m.group(1)) * 10000
                    + Integer.parseInt(m.group(2)) * 1000;
        } else {
            Matcher m2 = Pattern.compile("gemini-(\\d+)").matcher(s);
            if (m2.find()) score += Integer.parseInt(m2.group(1)) * 10000;
        }
        if (s.contains("flash")) score += 300;
        if (s.contains("pro")) score += 200;
        if (s.contains("preview") || s.contains("-exp")) score -= 400;
        if (s.contains("image") || s.contains("tts") || s.contains("audio")
                || s.contains("live") || s.contains("embedding")) score -= 600;
        if (s.contains("latest")) score += 50;
        return score;
    }

    /** Replace {{phone}} {{id}} {{otp}} {{email}} placeholders. */
    public static String fillPlaceholders(String text, String phone,
                                          String id, String otp, String email) {
        if (text == null) return "";
        return text
                .replace("{{phone}}", phone == null ? "" : phone)
                .replace("{{id}}", id == null ? "" : id)
                .replace("{{otp}}", otp == null ? "" : otp)
                .replace("{{email}}", email == null ? "" : email);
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
            main = "🔎 Google (" + host + ") " + actionPhrase(path, m)
                    + paramSuffix(searchTerm, limit, page);
        } else if (isImage(p.path, host)) {
            main = t("🖼️ " + serviceName(host) + " ကနေ ပုံ (thumbnail/artwork) ယူတာပါ"
                    + " — သီချင်း/video စာရင်းမှာ ပြဖို့ ပုံဖိုင်ကို download ဆွဲတာ",
                    "🖼️ Downloads an image (thumbnail/artwork) from " + serviceName(host)
                    + " — the picture shown in song/video lists");
        } else if (isStaticFile(p.path)) {
            main = t("📄 " + serviceName(host) + " ကနေ website ဖိုင် ("
                    + extOf(p.path) + ") ယူတာပါ — page ကို အလုပ်လုပ်စေဖို့ code/style/font ဖိုင်",
                    "📄 Downloads a website file (" + extOf(p.path) + ") from "
                    + serviceName(host) + " — code/style/font that makes the page work");
        } else if (isStream(p.path)) {
            main = t("▶️ " + serviceName(host) + " ကနေ ဖွင့်ဖို့ stream ယူတာပါ"
                    + (videoId != null ? " (ID: " + videoId + ")" : "")
                    + " — အသံ/video data ကို တိုက်ရိုက် စီးဆင်းလာတာ",
                    "▶️ Streams audio/video from " + serviceName(host)
                    + (videoId != null ? " (ID: " + videoId + ")" : "")
                    + " — the media data flows directly for playback");
        } else {
            main = generic(m, host, path, p.path, searchTerm, limit, page, q, body);
        }

        StringBuilder sb = new StringBuilder(main);
        if (full) {
            List<String> extra = new ArrayList<>();
            if (clientName != null)
                extra.add(t("Client: " + clientName + " (ဒီ app/website အနေနဲ့ ဟန်ဆောင်ခေါ်တာ)",
                        "Client: " + clientName + " (pretending to be this app/website)"));
            if (hl != null || gl != null)
                extra.add(t("ဘာသာစကား/နိုင်ငံ: ", "Language/country: ")
                        + (hl == null ? "-" : hl) + " / " + (gl == null ? "-" : gl));
            if (continuation != null)
                extra.add(t("Continuation token ပါတယ် — စာရင်းကို နောက်တစ်မျက်နှာ ဆက်တောင်းတာ",
                        "Has a continuation token — asking for the next page of the list"));
            String email = firstNonEmpty(q.get("email"), jsonStr(body, "email"),
                    q.get("username"), jsonStr(body, "username"));
            if (email != null) extra.add(t("အကောင့်: ", "Account: ") + email);
            if (hasSecret(body) || hasSecret(url))
                extra.add(t("🔐 password/token ပါတယ် — လုံခြုံရေးအတွက် ဝှက်ပြထားတယ် (•••)",
                        "🔐 Contains a password/token — hidden for safety (•••)"));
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
            return t("🔍 YouTube Music မှာ "
                    + (searchTerm != null ? "'" + searchTerm + "' လို့ " : "")
                    + "ရှာဖွေပြီး သီချင်း/artist/playlist ရလဒ်တွေ တောင်းတာပါ",
                    "🔍 Searches YouTube Music"
                    + (searchTerm != null ? " for '" + searchTerm + "'" : "")
                    + " and asks for song/artist/playlist results");
        }
        if (path.contains("/browse")) {
            if (browseId != null && browseId.contains("FEmusic_home"))
                return t("🏠 YouTube Music Home စာမျက်နှာအတွက် သီချင်းစာရင်းတွေ တောင်းတာပါ",
                        "🏠 Asks for the song lists on the YouTube Music Home page");
            if (browseId != null && browseId.startsWith("MPRE"))
                return t("💿 YouTube Music album စာမျက်နှာ (ID: " + browseId
                        + ") အတွက် သီချင်းစာရင်း တောင်းတာပါ",
                        "💿 Asks for the track list of a YouTube Music album (ID: "
                        + browseId + ")");
            if (browseId != null && (browseId.startsWith("UC") || browseId.contains("artist")))
                return t("🎤 YouTube Music artist စာမျက်နှာ (ID: " + browseId
                        + ") အတွက် သီချင်းတွေ တောင်းတာပါ",
                        "🎤 Asks for songs on a YouTube Music artist page (ID: "
                        + browseId + ")");
            if (browseId != null)
                return t("🏠 YouTube Music စာမျက်နှာ (browseId: " + browseId
                        + ") အတွက် အကြောင်းအရာတွေ တောင်းတာပါ",
                        "🏠 Asks for content for a YouTube Music page (browseId: "
                        + browseId + ")");
            return t("🏠 YouTube Music စာမျက်နှာအတွက် အကြောင်းအရာတွေ တောင်းတာပါ",
                    "🏠 Asks for content for a YouTube Music page");
        }
        if (path.contains("/player")) {
            return t("▶️ သီချင်း/video"
                    + (videoId != null ? " (ID: " + videoId + ")" : "")
                    + " ဖွင့်ဖို့ stream လိပ်စာနဲ့ အချက်အလက် တောင်းတာပါ",
                    "▶️ Asks for the stream address and info to play a song/video"
                    + (videoId != null ? " (ID: " + videoId + ")" : ""));
        }
        if (path.contains("/next")) {
            return t("⏭️ နောက်သီချင်း/playlist ဆက်ဖွင့်ဖို့ စာရင်း တောင်းတာပါ"
                    + (playlistId != null ? " (playlist: " + playlistId + ")" : "")
                    + (videoId != null ? " — လက်ရှိ သီချင်း ID: " + videoId : ""),
                    "⏭️ Asks for the up-next song/playlist queue"
                    + (playlistId != null ? " (playlist: " + playlistId + ")" : "")
                    + (videoId != null ? " — current song ID: " + videoId : ""));
        }
        if (path.contains("/music/get_search_suggestions") || path.contains("suggest"))
            return t("💡 YouTube Music ရှာတဲ့နေရာမှာ စာရိုက်ရင်း အကြံပြုချက်တွေ တောင်းတာပါ"
                    + (searchTerm != null ? " ('" + searchTerm + "')" : ""),
                    "💡 Asks for search suggestions while typing in YouTube Music"
                    + (searchTerm != null ? " ('" + searchTerm + "')" : ""));
        if (path.contains("/like") || path.contains("/feedback"))
            return t("❤️ YouTube Music မှာ like/feedback ပို့တာပါ",
                    "❤️ Sends a like/feedback on YouTube Music");
        if (path.contains("/playlist") || path.contains("/library"))
            return t("📚 YouTube Music library/playlist စာရင်း တောင်းတာပါ",
                    "📚 Asks for the YouTube Music library/playlist list");
        if (path.contains("videoplayback"))
            return t("▶️ YouTube ကနေ အသံ/video stream ကို တိုက်ရိုက် ယူတာပါ",
                    "▶️ Streams audio/video directly from YouTube");
        return "🎵 YouTube Music (Innertube API) " + actionPhrase(path, "")
                + " — " + lastSegment(path);
    }

    private static String itunes(String path, Map<String, String> q,
                                 String searchTerm, String limit) {
        String media = q.get("media");
        String mediaMm = "music".equals(media) ? t("သီချင်း", "songs")
                : "movie".equals(media) ? t("ရုပ်ရှင်", "movies")
                : "podcast".equals(media) ? "podcasts"
                : "software".equals(media) ? "apps"
                : "ebook".equals(media) ? t("စာအုပ်", "ebooks")
                : media != null ? media : t("အကြောင်းအရာ", "items");
        if (path.contains("/search")) {
            return t("🔍 Apple iTunes မှာ "
                    + (searchTerm != null ? "'" + searchTerm + "' " : "")
                    + mediaMm
                    + (limit != null ? " " + limit + " ခု" : "")
                    + " ရှာတာပါ — နာမည်၊ artist၊ cover ပုံနဲ့ preview ရတယ်",
                    "🔍 Searches Apple iTunes"
                    + (searchTerm != null ? " for '" + searchTerm + "'" : "")
                    + " " + mediaMm
                    + (limit != null ? ", " + limit + " results" : "")
                    + " — returns names, artists, cover art and previews");
        }
        if (path.contains("/lookup"))
            return t("🔍 Apple iTunes မှာ ID နဲ့ " + mediaMm + " အချက်အလက် အသေးစိတ် တောင်းတာပါ",
                    "🔍 Asks Apple iTunes for detailed " + mediaMm + " info by ID");
        return "🍎 Apple iTunes " + actionPhrase(path, "");
    }

    private static String github(String rawPath) {
        String[] seg = rawPath.split("/");
        // /repos/{owner}/{repo}/...  /users/{user}/...
        if (seg.length >= 4 && "repos".equals(seg[1])) {
            String repo = seg[2] + "/" + seg[3];
            if (seg.length >= 5 && "releases".equals(seg[4]))
                return t("🐙 GitHub repo '" + repo + "' ရဲ့ release (APK version) စာရင်း တောင်းတာပါ — update ရှိမရှိ စစ်တာ",
                        "🐙 Asks for the release list (APK versions) of GitHub repo '"
                        + repo + "' — checking for updates");
            if (seg.length >= 5 && "contents".equals(seg[4]))
                return t("🐙 GitHub repo '" + repo + "' ထဲက ဖိုင် တောင်းတာပါ",
                        "🐙 Asks for a file inside GitHub repo '" + repo + "'");
            if (seg.length >= 5 && "commits".equals(seg[4]))
                return t("🐙 GitHub repo '" + repo + "' ရဲ့ commit မှတ်တမ်း တောင်းတာပါ",
                        "🐙 Asks for the commit history of GitHub repo '" + repo + "'");
            return t("🐙 GitHub repo '" + repo + "' အချက်အလက် တောင်းတာပါ",
                    "🐙 Asks for info about GitHub repo '" + repo + "'");
        }
        if (seg.length >= 3 && "users".equals(seg[1])) {
            if (seg.length >= 4 && "repos".equals(seg[3]))
                return t("🐙 GitHub user '" + seg[2] + "' ရဲ့ repo စာရင်း တောင်းတာပါ",
                        "🐙 Asks for the repo list of GitHub user '" + seg[2] + "'");
            return t("🐙 GitHub user '" + seg[2] + "' အချက်အလက် တောင်းတာပါ",
                    "🐙 Asks for info about GitHub user '" + seg[2] + "'");
        }
        if (rawPath.contains("/search"))
            return t("🔍 GitHub မှာ ရှာဖွေတာပါ", "🔍 Searches on GitHub");
        if (rawPath.contains("/rate_limit"))
            return t("🐙 GitHub API ခေါ်လို့ရတဲ့ အကြိမ်ရေ ကျန်သေးလား စစ်တာပါ",
                    "🐙 Checks how many GitHub API calls are left");
        return "🐙 GitHub API " + actionPhrase(rawPath.toLowerCase(Locale.US), "");
    }

    private static String generic(String method, String host, String path, String rawPath,
                                  String searchTerm, String limit, String page,
                                  Map<String, String> q, String body) {
        String svc = serviceName(host);
        StringBuilder sb = new StringBuilder();
        sb.append(iconFor(path)).append(" ").append(svc).append(" ");
        if (searchTerm != null && (path.contains("search") || q.containsKey("q")
                || q.containsKey("query") || q.containsKey("term"))) {
            sb.append(t("ဆီက '" + searchTerm + "' လို့ ရှာဖွေပြီး ရလဒ်တွေ တောင်းတာပါ",
                    "— searches for '" + searchTerm + "' and asks for results"));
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
            {"otp", "OTP code ပို့တာ/စစ်တာပါ", "sends or verifies an OTP code"},
            {"health", "server အလုပ်လုပ်နေလား စစ်တာပါ", "checks if the server is alive"},
            {"search", "ရှာဖွေပြီး ရလဒ်တွေ တောင်းတာပါ", "searches and asks for results"},
            {"login", "အကောင့်ဝင်တာပါ — email/password ပို့ပြီး token ပြန်တောင်းတာ", "logs in — sends email/password and asks for a token back"},
            {"signin", "အကောင့်ဝင်တာပါ — email/password ပို့ပြီး token ပြန်တောင်းတာ", "logs in — sends email/password and asks for a token back"},
            {"sign_in", "အကောင့်ဝင်တာပါ — email/password ပို့ပြီး token ပြန်တောင်းတာ", "logs in — sends email/password and asks for a token back"},
            {"auth", "အကောင့်ဝင်တာ/ခွင့်ပြုချက် တောင်းတာပါ", "asks for login/authorization"},
            {"oauth", "အကောင့်ဝင်တာ/ခွင့်ပြုချက် တောင်းတာပါ", "asks for login/authorization"},
            {"token", "အကောင့်ဝင်ဖို့ token တောင်းတာ/သက်တမ်းတိုးတာပါ", "asks for or refreshes a login token"},
            {"register", "အကောင့်အသစ် ဖွင့်တာပါ", "creates a new account"},
            {"signup", "အကောင့်အသစ် ဖွင့်တာပါ", "creates a new account"},
            {"logout", "အကောင့်က ထွက်တာပါ", "logs out of the account"},
            {"upload", "ဖိုင် တင်တာပါ", "uploads a file"},
            {"download", "ဖိုင် ဒေါင်းလုပ်ဆွဲတာပါ", "downloads a file"},
            {"comment", "မှတ်ချက်တွေ တောင်းတာ/ရေးတာပါ", "asks for or writes comments"},
            {"like", "like ပေးတာပါ", "gives a like"},
            {"favorite", "favorite ထဲ ထည့်တာ/တောင်းတာပါ", "adds to or asks for favorites"},
            {"follow", "follow လုပ်တာပါ", "follows"},
            {"profile", "profile အချက်အလက် ကြည့်တာပါ", "asks for profile info"},
            {"settings", "ဆက်တင် အချက်အလက် တောင်း/ပြင်တာပါ", "asks for or changes settings"},
            {"payment", "ငွေပေးချေမှုနဲ့ ပတ်သက်တာပါ", "is about payment"},
            {"checkout", "ငွေရှင်းဖို့ လုပ်တာပါ", "does checkout/payment"},
            {"order", "မှာယူမှုနဲ့ ပတ်သက်တာပါ", "is about an order"},
            {"message", "စာပို့တာ/စာတွေ တောင်းတာပါ", "sends or asks for messages"},
            {"chat", "စာပို့တာ/စာတွေ တောင်းတာပါ", "sends or asks for messages"},
            {"notification", "အသိပေးချက်တွေ တောင်းတာပါ", "asks for notifications"},
            {"update", "update အသစ် ရှိမရှိ စစ်တာပါ", "checks if a new update exists"},
            {"version", "version အချက်အလက် စစ်တာပါ", "checks version info"},
            {"config", "ဆက်တင်အချက်အလက် (config) ယူတာပါ — app က ဘယ်လိုအလုပ်လုပ်ရမလဲ server က ပြောပြတာ", "downloads config — the server tells the app how to behave"},
            {"ads", "ကြော်ငြာ တောင်းတာပါ", "asks for ads"},
            {"analytics", "အသုံးပြုမှု မှတ်တမ်း ပို့တာပါ — ဘာနှိပ်လဲ၊ ဘာကြည့်လဲ ဆိုတာ server ကို အစီရင်ခံတာ", "sends usage analytics — reports what was tapped/watched to the server"},
            {"track", "အသုံးပြုမှု မှတ်တမ်း ပို့တာပါ", "sends usage tracking"},
            {"log", "မှတ်တမ်း (log) ပို့တာပါ", "sends logs"},
            {"lyrics", "သီချင်းစာသား (lyrics) ယူတာပါ", "downloads song lyrics"},
            {"subtitle", "စာတန်းထိုး (subtitle) ယူတာပါ", "downloads subtitles"},
            {"stream", "ဖွင့်ဖို့ stream ယူတာပါ", "gets a stream for playback"},
            {"video", "video အချက်အလက်/stream ယူတာပါ", "gets video info/stream"},
            {"audio", "အသံဖိုင်/stream ယူတာပါ", "gets audio/stream"},
            {"image", "ပုံယူတာပါ", "downloads an image"},
            {"thumbnail", "ပုံအသေး (thumbnail) ယူတာပါ", "downloads a thumbnail image"},
            {"playlist", "playlist စာရင်း တောင်းတာပါ", "asks for a playlist"},
            {"home", "Home စာမျက်နှာအတွက် အကြောင်းအရာတွေ တောင်းတာပါ", "asks for Home page content"},
            {"feed", "feed အကြောင်းအရာတွေ တောင်းတာပါ", "asks for feed content"},
            {"browse", "စာမျက်နှာအတွက် အကြောင်းအရာတွေ တောင်းတာပါ", "asks for page content"},
            {"recommend", "အကြံပြုထားတဲ့ အကြောင်းအရာတွေ တောင်းတာပါ", "asks for recommended content"},
            {"trending", "ခေတ်စားနေတဲ့ အကြောင်းအရာတွေ တောင်းတာပါ", "asks for trending content"},
            {"chart", "chart စာရင်း တောင်းတာပါ", "asks for the chart list"},
            {"artist", "artist အချက်အလက် တောင်းတာပါ", "asks for artist info"},
            {"album", "album အချက်အလက် တောင်းတာပါ", "asks for album info"},
            {"song", "သီချင်း အချက်အလက် တောင်းတာပါ", "asks for song info"},
            {"movie", "ရုပ်ရှင် အချက်အလက် တောင်းတာပါ", "asks for movie info"},
            {"user", "user အချက်အလက် တောင်းတာပါ", "asks for user info"},
            {"graphql", "GraphQL နဲ့ လိုချင်တဲ့ data ကို တိတိကျကျ တောင်းတာပါ", "asks for exact data via GraphQL"},
            {"health", "server အလုပ်လုပ်နေလား စစ်တာပါ", "checks if the server is alive"}
        };
        for (String[] r : rules) {
            if (path.contains(r[0])) return t("ဆီက " + r[1], "— " + r[2]);
        }
        String seg = lastSegment(path);
        if ("DELETE".equals(method))
            return t("ဆီက '" + seg + "' ကို ဖျက်တာပါ", "— deletes '" + seg + "'");
        if ("PUT".equals(method) || "PATCH".equals(method))
            return t("ဆီက '" + seg + "' ကို ပြင်တာပါ", "— updates '" + seg + "'");
        if ("POST".equals(method))
            return t("ဆီကို '" + seg + "' အတွက် အချက်အလက် ပို့ပြီး အဖြေ တောင်းတာပါ",
                    "— sends data for '" + seg + "' and asks for a reply");
        return t("ဆီက '" + seg + "' အချက်အလက် တောင်းတာပါ",
                "— asks for '" + seg + "' info");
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
            case "GET": return t("အချက်အလက် တောင်းယူတာ", "asks for data");
            case "POST": return t("အချက်အလက် ပို့ပြီး အဖြေ တောင်းတာ", "sends data and asks for a reply");
            case "PUT": case "PATCH": return t("ရှိပြီးသား အချက်အလက် ပြင်တာ", "updates existing data");
            case "DELETE": return t("ဖျက်တာ", "deletes");
            default: return m;
        }
    }

    private static String paramSuffix(String searchTerm, String limit, String page) {
        StringBuilder sb = new StringBuilder();
        if (limit != null) sb.append(t(" — တစ်ခါခေါ်ရင် " + limit + " ခု တောင်းတယ်",
                " — asks for " + limit + " at a time"));
        if (page != null) sb.append(t(" (စာမျက်နှာ/နေရာ: " + page + ")",
                " (page/position: " + page + ")"));
        return sb.toString();
    }


    // ---------- human-like usage guide (differentiated per endpoint) ----------

    /** Sections 2–4 for the detail dialog: how to use, what comes back, watch out. */
    public static String usageGuide(String method, String rawUrl, String payload, int status) {
        String url = rawUrl == null ? "" : rawUrl.trim();
        Parts p = parse(url);
        String path = p.path.toLowerCase(Locale.US);
        String host = p.host.toLowerCase(Locale.US);
        String body = payload == null ? "" : payload;
        String m = method == null ? "" : method.toUpperCase(Locale.US);
        boolean inferred = m.isEmpty() || "API".equals(m) || "?".equals(m);
        if (inferred) m = guessMethod(path);
        String cat = category(path, host, p.path);
        String svc = serviceName(host);
        int variant = Math.abs(url.hashCode()) % 3;

        StringBuilder sb = new StringBuilder();
        sb.append(t("ဘယ်လို သုံးရမလဲ", "How to use it")).append("\n");
        sb.append(t("Tester ဖွင့်လိုက်ရင် လိုအပ်တဲ့ field တွေ (context လို ပုံသေဟာတွေပါ) "
                        + "Auto ဖြည့်ထားပြီးသား ဖြစ်မယ် — ✏️ ပြထားတဲ့ အဓိက တန်ဖိုးပဲ ပြင်ပြီး "
                        + "ပို့မယ် နှိပ်ရုံပဲ။ ",
                "When you open the tester, the required fields (including fixed ones "
                        + "like context) are auto-filled — just edit the ✏️ main value "
                        + "and tap Send. "));
        sb.append(howTo(cat, m, inferred, url, p, body, svc, variant));
        sb.append("\n\n").append(t("ပြန်ရမယ့်အရာ", "What you get back")).append("\n");
        sb.append(responseGuide(cat, p, body, svc, status));
        sb.append("\n\n").append(t("သတိထားစရာ", "Watch out")).append("\n");
        sb.append(watchOut(cat, p, body, status));
        return sb.toString();
    }

    private static String guessMethod(String path) {
        if (path.contains("login") || path.contains("otp") || path.contains("search")
                || path.contains("player") || path.contains("browse") || path.contains("next")
                || path.contains("register") || path.contains("signup") || path.contains("auth")
                || path.contains("comment") || path.contains("like") || path.contains("upload")
                || path.contains("graphql") || path.contains("youtubei"))
            return "POST";
        return "GET";
    }

    private static String category(String path, String host, String rawPath) {
        if (path.contains("otp")) return "otp";
        if (path.contains("login") || path.contains("signin") || path.contains("sign_in")) return "login";
        if (path.contains("register") || path.contains("signup")) return "register";
        if (path.contains("search") || path.contains("suggest")) return "search";
        if (path.contains("/player") || path.contains("videoplayback")) return "player";
        if (path.contains("/next")) return "next";
        if (path.contains("/browse") || path.contains("/home") || path.contains("/feed")
                || path.contains("trending") || path.contains("chart")) return "browse";
        if (path.contains("comment")) return "comment";
        if (path.contains("like") || path.contains("favorite") || path.contains("follow")) return "like";
        if (path.contains("upload")) return "upload";
        if (path.contains("download")) return "download";
        if (path.contains("config") || path.contains("settings")) return "config";
        if (path.contains("analytics") || path.contains("track") || path.contains("/log")) return "analytics";
        if (path.contains("version") || path.contains("update") || path.contains("releases")) return "version";
        if (path.contains("lyrics")) return "lyrics";
        if (path.contains("subtitle")) return "subtitle";
        if (path.contains("playlist") || path.contains("library")) return "playlist";
        if (path.contains("profile") || path.contains("/user")) return "profile";
        if (path.contains("payment") || path.contains("checkout") || path.contains("order")) return "payment";
        if (path.contains("message") || path.contains("chat")) return "message";
        if (path.contains("notification")) return "notification";
        if (isImage(rawPath, host)) return "image";
        if (isStaticFile(rawPath)) return "static";
        if (isStream(rawPath)) return "stream";
        if (path.contains("auth") || path.contains("token") || path.contains("oauth")) return "login";
        return "generic";
    }

    private static String howTo(String cat, String m, boolean inferred, String url,
                                Parts p, String body, String svc, int variant) {
        StringBuilder sb = new StringBuilder();
        String[] openMm = {
            "ဒါကို ကိုယ်တိုင် စမ်းချင်ရင် အဆင့်တွေ မများဘူး။ ",
            "စမ်းကြည့်ဖို့ ဒီလိုလေး လုပ်ရုံပဲ။ ",
            "လက်တွေ့ သုံးကြည့်မယ်ဆိုရင် — "};
        String[] openEn = {
            "Trying this yourself takes just a few steps. ",
            "Here is how you would call it in practice. ",
            "If you want to try it hands-on — "};
        sb.append(t(openMm[variant], openEn[variant]));
        sb.append(t("ပထမဆုံး စမ်းသပ်မယ် (tester) ကိုဖွင့်ပြီး method ကို " + m + " ရွေးပါ",
                    "First open the tester and set the method to " + m));
        if (inferred) sb.append(t(" (ဒီ method က လိပ်စာကြည့်ပြီး ခန့်မှန်းထားတာ၊ "
                        + "မရရင် တခြား method ပြောင်းစမ်းကြည့်ပါ)",
                        " (guessed from the address — if it fails, try another method)"));
        sb.append(t("၊ URL နေရာမှာ ဒီလိပ်စာကို အတိအကျ ထည့်ပါ —\n" + url + "\n",
                    ", then paste this exact address into the URL field —\n" + url + "\n"));

        List<String> fields = fieldLines(p, body);
        if (!fields.isEmpty()) {
            sb.append(t("ပို့ရမယ့် အချက်အလက်တွေက ဒါတွေပါ — တစ်ခုချင်းစီ ရှင်းပြပေးမယ်:\n",
                        "The data it expects — let me explain each piece:\n"));
            for (String f : fields) sb.append("• ").append(f).append("\n");
        } else if ("POST".equals(m) || "PUT".equals(m)) {
            sb.append(t(bodyHint(cat) + "\n", bodyHintEn(cat) + "\n"));
        } else {
            sb.append(t("ဒါက " + m + " ဖြစ်လို့ body ဖြည့်စရာ မလိုဘူး — "
                        + "လိပ်စာထဲမှာ လိုတာအကုန် ပါပြီးသား။\n",
                        "Since this is a " + m + ", there is no body to fill — "
                        + "everything needed is already in the address.\n"));
        }

        if ("POST".equals(m) || "PUT".equals(m) || "PATCH".equals(m))
            sb.append(t("Header မှာ Content-Type: application/json ထည့်ဖို့ မမေ့နဲ့၊ "
                        + "ဒါမှ server က ပို့လိုက်တာ JSON လို့ နားလည်မှာ။ ",
                        "Do not forget the header Content-Type: application/json — "
                        + "that tells the server your body is JSON. "));
        if (needsAuth(cat, p, body))
            sb.append(t("ဒီ API က အကောင့်ဝင်ထားမှ ရတာမျိုး ဖြစ်နိုင်တယ် — "
                        + "token/cookie header လိုရင် login အရင် ဝင်ရမယ်။ ",
                        "This one may need a logged-in account — if it wants a "
                        + "token/cookie header, you have to log in first. "));
        sb.append(t("ပြီးရင် ပို့မယ် ခလုတ်ကို နှိပ်လိုက် — response က အောက်မှာ ပေါ်လာလိမ့်မယ်။",
                    "Then tap Send — the response will appear below."));
        return sb.toString();
    }

    private static String bodyHint(String cat) {
        switch (cat) {
            case "otp": return "Body မှာ ဖုန်းနံပါတ် (သို့) email ထည့်ရမယ် — ဥပမာ {\"phone\": \"09xxxxxxxxx\"}။ OTP code က အဲဒီကို ပို့ပေးမှာ။";
            case "login": return "Body မှာ username/email နဲ့ password ထည့်ရမယ် — ဥပမာ {\"username\": \"...\", \"password\": \"...\"}။";
            case "register": return "Body မှာ နာမည်၊ email/ဖုန်း၊ password စတဲ့ အကောင့်အသစ် အချက်အလက်တွေ ထည့်ရမယ်။";
            case "search": return "Body မှာ ရှာချင်တဲ့ စကားလုံး ထည့်ရမယ် — ဥပမာ {\"query\": \"Faded\"}။";
            case "player": return "Body မှာ ဖွင့်ချင်တဲ့ သီချင်း/video ရဲ့ ID ထည့်ရမယ် — ဥပမာ {\"videoId\": \"...\"}။";
            case "browse": return "Body မှာ browseId ထည့်ရမယ် — ဘယ်စာမျက်နှာ (Home/album/artist) ကို တောင်းတာလဲ ဆိုတာ အဲဒါက ပြောပြတာ။";
            case "next": return "Body မှာ လက်ရှိ သီချင်း ID နဲ့ playlist ID ထည့်ရင် နောက်ဆက်ဖွင့်မယ့် စာရင်း ပြန်ပေးမယ်။";
            case "comment": return "Body မှာ ရေးချင်တဲ့ မှတ်ချက်စာသား ထည့်ရမယ်။";
            case "upload": return "ဒါက ဖိုင်တင်တဲ့ API — ဖိုင် data ကို ပို့ရမှာ ဖြစ်လို့ tester နဲ့ စမ်းရတာ ခက်နိုင်တယ်။";
            default: return "Body မှာ လိုတဲ့ အချက်အလက်တွေ JSON ပုံစံနဲ့ ထည့်ရမယ် — tester က ပုံစံအကြမ်း ဆောက်ပေးထားလိမ့်မယ်၊ တန်ဖိုးတွေ ဖြည့်ရုံပဲ။";
        }
    }

    private static String bodyHintEn(String cat) {
        switch (cat) {
            case "otp": return "In the body, put a phone number or email — e.g. {\"phone\": \"09xxxxxxxxx\"}. The OTP code gets sent there.";
            case "login": return "In the body, put username/email and password — e.g. {\"username\": \"...\", \"password\": \"...\"}.";
            case "register": return "In the body, put the new account details — name, email/phone, password.";
            case "search": return "In the body, put what you want to search for — e.g. {\"query\": \"Faded\"}.";
            case "player": return "In the body, put the ID of the song/video to play — e.g. {\"videoId\": \"...\"}.";
            case "browse": return "In the body, put a browseId — that says which page (Home/album/artist) you are asking for.";
            case "next": return "Put the current song ID and playlist ID in the body, and it returns the up-next queue.";
            case "comment": return "In the body, put the comment text you want to post.";
            case "upload": return "This uploads a file, so testing it from the tester can be tricky.";
            default: return "Put the needed data in the body as JSON — the tester builds a template, you just fill in the values.";
        }
    }

    private static boolean needsAuth(String cat, Parts p, String body) {
        return cat.equals("like") || cat.equals("comment") || cat.equals("profile")
                || cat.equals("playlist") || cat.equals("payment") || cat.equals("message")
                || cat.equals("notification") || cat.equals("upload")
                || hasSecret(body) || hasSecret(p.path);
    }

    private static List<String> fieldLines(Parts p, String body) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, String> e : p.query.entrySet())
            out.add(fieldExplain(e.getKey(), e.getValue(), true));
        for (String key : jsonKeys(body)) {
            if (out.size() >= 8) break;
            if ("context".equals(key)) continue;
            String val = jsonStr(body, key);
            if (val == null) val = jsonNum(body, key);
            out.add(fieldExplain(key, val, false));
        }
        return out;
    }

    private static List<String> jsonKeys(String body) {
        List<String> keys = new ArrayList<>();
        if (body == null || body.isEmpty()) return keys;
        Matcher m = Pattern.compile("\"([A-Za-z0-9_]+)\"\\s*:").matcher(body);
        while (m.find()) {
            String k = m.group(1);
            if (!keys.contains(k) && keys.size() < 10) keys.add(k);
        }
        return keys;
    }

    private static String fieldExplain(String key, String value, boolean inUrl) {
        String k = key.toLowerCase(Locale.US);
        String where = inUrl ? t(" (URL ထဲမှာ)", " (in the URL)")
                             : t(" (body ထဲမှာ)", " (in the body)");
        String val = value == null || value.isEmpty() ? ""
                : isSecretKey(k) ? " = •••"
                : " = \"" + (value.length() > 40 ? value.substring(0, 40) + "…" : value) + "\"";
        String meaningMm, meaningEn;
        switch (k) {
            case "query": case "q": case "term": case "keyword": case "search":
                meaningMm = "ရှာချင်တဲ့ စကားလုံး — ဒါကို ပြောင်းရင် ရလဒ် ပြောင်းသွားမယ်";
                meaningEn = "the search words — change this and the results change"; break;
            case "phone": case "msisdn": case "mobile":
                meaningMm = "ဖုန်းနံပါတ် — OTP/login code ပို့ပေးမယ့် နံပါတ်";
                meaningEn = "phone number — where the OTP/login code is sent"; break;
            case "email":
                meaningMm = "email လိပ်စာ — အကောင့် ခွဲခြားဖို့ သုံးတာ";
                meaningEn = "email address — identifies the account"; break;
            case "username": case "user": case "name":
                meaningMm = "အကောင့်နာမည်";
                meaningEn = "the account name"; break;
            case "password": case "passwd": case "pwd":
                meaningMm = "စကားဝှက် — လုံခြုံရေးအတွက် ဝှက်ပြထားတယ်";
                meaningEn = "the password — hidden for safety"; break;
            case "otp": case "code": case "pin":
                meaningMm = "ပို့ပေးလိုက်တဲ့ OTP code — မှန်မှ ဆက်ဝင်လို့ရမယ်";
                meaningEn = "the OTP code that was sent — must match to continue"; break;
            case "videoid": case "v":
                meaningMm = "သီချင်း/video ရဲ့ ID — ဘယ်ဟာကို ဖွင့်မလဲ ဆိုတာ ဒါက ဆုံးဖြတ်တာ";
                meaningEn = "the song/video ID — decides exactly what plays"; break;
            case "browseid":
                meaningMm = "စာမျက်နှာ ID — Home လား၊ album လား၊ artist လား ဆိုတာ ဒါက ပြောပြတာ";
                meaningEn = "page ID — says whether it is Home, an album or an artist"; break;
            case "playlistid": case "list":
                meaningMm = "playlist ရဲ့ ID";
                meaningEn = "the playlist ID"; break;
            case "continuation": case "pagetoken": case "cursor":
                meaningMm = "နောက်တစ်မျက်နှာ ဆက်တောင်းဖို့ token — server က ပေးလိုက်တာကို ပြန်ထည့်ရတာ";
                meaningEn = "token for the next page — copy back what the server gave"; break;
            case "limit": case "count": case "maxresults":
                meaningMm = "တစ်ခါခေါ်ရင် ရလဒ် ဘယ်နှခု ပြန်ပေးမလဲ ဆိုတာ";
                meaningEn = "how many results to return at once"; break;
            case "page": case "offset":
                meaningMm = "စာမျက်နှာ နံပါတ် — စာရင်း အရှည်ကြီးကို အပိုင်းပိုင်း တောင်းတာ";
                meaningEn = "page number — fetching a long list in parts"; break;
            case "hl": case "lang": case "language":
                meaningMm = "ဘာသာစကား — ရလဒ်တွေကို ဘယ်ဘာသာနဲ့ ပြမလဲ";
                meaningEn = "language — which language results come back in"; break;
            case "gl": case "country": case "region":
                meaningMm = "နိုင်ငံ code — နိုင်ငံအလိုက် ရလဒ် ကွာနိုင်တယ်";
                meaningEn = "country code — results can differ by country"; break;
            case "clientname": case "client":
                meaningMm = "ဘယ် app/website အနေနဲ့ ခေါ်တာလဲ ဆိုတာ server ကို ပြောပြတာ";
                meaningEn = "tells the server which app/website is calling"; break;
            case "media": case "type": case "category":
                meaningMm = "အမျိုးအစား — သီချင်းလား၊ ရုပ်ရှင်လား စသဖြင့် ခွဲတာ";
                meaningEn = "the type — songs, movies, etc."; break;
            case "token": case "access_token": case "authorization": case "auth":
                meaningMm = "အကောင့်ဝင်ထားကြောင်း သက်သေ token — ဝှက်ပြထားတယ်";
                meaningEn = "proof-of-login token — hidden for safety"; break;
            case "id": case "userid": case "user_id":
                meaningMm = "ID နံပါတ် — ဘယ်အရာကို ဆိုလိုတာလဲ ခွဲခြားတာ";
                meaningEn = "an ID number — identifies exactly which item"; break;
            case "version": case "v_code": case "appversion":
                meaningMm = "app version — server က version အလိုက် အဖြေ ပြောင်းပေးနိုင်တယ်";
                meaningEn = "app version — the server may answer differently per version"; break;
            default:
                meaningMm = "server က လိုတဲ့ အချက်အလက်တစ်ခု";
                meaningEn = "a piece of data the server needs"; break;
        }
        return key + val + where + " — " + t(meaningMm, meaningEn);
    }

    private static boolean isSecretKey(String k) {
        return k.contains("password") || k.contains("token") || k.contains("secret")
                || k.contains("auth") || k.equals("otp") || k.equals("code");
    }

    private static String responseGuide(String cat, Parts p, String body,
                                        String svc, int status) {
        String term = firstNonEmpty(p.query.get("term"), p.query.get("q"),
                p.query.get("query"), jsonStr(body, "query"));
        String limit = firstNonEmpty(p.query.get("limit"), jsonNum(body, "limit"));
        String media = p.query.get("media");
        StringBuilder sb = new StringBuilder();
        switch (cat) {
            case "search":
                sb.append(t("အောင်မြင်ရင် JSON စာရင်း ပြန်ရမယ် — "
                        + (term != null ? "'" + term + "' နဲ့ ကိုက်တဲ့ " : "")
                        + (media != null ? media + " " : "")
                        + "ရလဒ်တွေ တစ်ခုချင်းစီမှာ နာမည်၊ ID၊ ပုံလိပ်စာ စတာတွေ ပါမယ်"
                        + (limit != null ? "၊ အများဆုံး " + limit + " ခု" : "") + "။ "
                        + "App က အဲဒီစာရင်းကို ယူပြီး screen ပေါ် ပြတာ။",
                        "On success you get a JSON list — "
                        + (term != null ? "results matching '" + term + "', " : "results, ")
                        + "each with a name, ID, image address and so on"
                        + (limit != null ? ", up to " + limit + " of them" : "") + ". "
                        + "The app takes that list and draws it on screen."));
                break;
            case "otp":
                sb.append(t("အောင်မြင်ရင် server က OTP code ကို ဖုန်း/email ဆီ ပို့လိုက်ပြီး "
                        + "response မှာ \"ပို့ပြီးပြီ\" ဆိုတဲ့ အတည်ပြုချက် ပြန်ပေးမယ်။ "
                        + "Code ကိုယ်တိုင်ကတော့ response ထဲ ပါမှာ မဟုတ်ဘူး — SMS/email ထဲမှာပဲ ရောက်လာမှာ။",
                        "On success the server sends an OTP code to the phone/email "
                        + "and replies with a confirmation. The code itself is not "
                        + "in the response — it arrives by SMS/email only."));
                break;
            case "login":
                sb.append(t("အချက်အလက် မှန်ရင် token တစ်ခု ပြန်ရမယ် — အဲဒီ token က "
                        + "\"ငါ login ဝင်ပြီးသား\" ဆိုတဲ့ သက်သေပဲ။ နောက် API ခေါ်တိုင်း "
                        + "header ထဲမှာ အဲဒီ token ထည့်ပို့ရတယ်။ မှားရင် 401 ပြန်လာမယ်။",
                        "If the details are right you get a token back — proof that "
                        + "you are logged in. Later calls carry that token in a header. "
                        + "Wrong details come back as 401."));
                break;
            case "register":
                sb.append(t("အောင်မြင်ရင် အကောင့်အသစ် ဖန်တီးပြီးကြောင်း နဲ့ user ID/token "
                        + "ပြန်ရတတ်တယ်။ Email/ဖုန်း ထပ်နေရင် error ပြန်လာမယ်။",
                        "On success it usually returns the new user ID/token. "
                        + "If the email/phone is already taken, you get an error."));
                break;
            case "player": case "stream":
                sb.append(t("ဒါက အရေးကြီးဆုံး အပိုင်းပဲ — response ထဲမှာ တကယ် ဖွင့်လို့ရတဲ့ "
                        + "stream လိပ်စာ (audio/video URL) ပါလာမယ်။ အဲဒီလိပ်စာက "
                        + "အချိန်ကန့်သတ်ချက် ရှိတတ်တယ်၊ ကြာရင် သက်တမ်းကုန်ပြီး "
                        + "ဒီ API ကို ပြန်ခေါ်ရတယ်။",
                        "This is the important part — the response contains the actual "
                        + "stream address (audio/video URL) to play. That address "
                        + "usually expires after a while, then you call this again."));
                break;
            case "browse":
                sb.append(t("စာမျက်နှာအတွက် အပိုင်းလိုက် စာရင်းတွေ ပြန်ရမယ် — "
                        + "ဥပမာ \"အသစ်ထွက်တာ\"၊ \"ခေတ်စားနေတာ\" ဆိုတဲ့ အတန်းတွေ၊ "
                        + "တစ်ခုချင်းစီမှာ သီချင်း/video တွေ ပါမယ်။",
                        "You get the page back as sections — rows like \"New releases\" "
                        + "and \"Trending\", each holding songs/videos."));
                break;
            case "next": case "playlist":
                sb.append(t("နောက်ဆက်ဖွင့်မယ့် သီချင်းစာရင်း ပြန်ရမယ် — "
                        + "app က အဲဒါကို queue အဖြစ် သုံးပြီး တစ်ခုပြီးတစ်ခု ဖွင့်တာ။",
                        "You get the up-next song list back — the app uses it as "
                        + "the queue and plays one after another."));
                break;
            case "comment":
                sb.append(t("မှတ်ချက်စာရင်း (ရေးတဲ့သူ၊ စာသား၊ အချိန်) ပြန်ရမယ်၊ "
                        + "ဒါမှမဟုတ် ကိုယ်ရေးလိုက်တဲ့ မှတ်ချက် တင်ပြီးကြောင်း အတည်ပြုချက် ရမယ်။",
                        "You get the comment list (author, text, time), or a "
                        + "confirmation that your comment was posted."));
                break;
            case "like":
                sb.append(t("Response က သေးသေးလေးပဲ — like လုပ်ပြီးကြောင်း "
                        + "အတည်ပြုချက် သက်သက်ပဲ ပြန်လာတတ်တယ်။",
                        "The response is tiny — usually just a confirmation "
                        + "that the like was saved."));
                break;
            case "config":
                sb.append(t("App က ဘယ်လိုအလုပ်လုပ်ရမလဲ ဆိုတဲ့ ဆက်တင်တွေ ပြန်ရမယ် — "
                        + "feature ဖွင့်/ပိတ်၊ လိပ်စာအသစ်တွေ စသဖြင့်ပေါ့။ "
                        + "ဒါကြောင့် app update မလုပ်ဘဲနဲ့တောင် အပြုအမူ ပြောင်းနိုင်တာ။",
                        "You get settings that tell the app how to behave — feature "
                        + "switches, new addresses and so on. That is how apps change "
                        + "behavior without an update."));
                break;
            case "analytics":
                sb.append(t("ဘာမှ အရေးကြီးတာ ပြန်မရဘူး — \"လက်ခံပြီးပြီ\" ဆိုတဲ့ "
                        + "အတည်ပြုချက်လောက်ပဲ။ ဒါက app က server ကို အစီရင်ခံတာ သက်သက်ပဲ။",
                        "Nothing important comes back — just an \"accepted\" "
                        + "confirmation. The app is only reporting to the server."));
                break;
            case "version":
                sb.append(t("နောက်ဆုံး version နံပါတ်နဲ့ download လိပ်စာ ပြန်ရတတ်တယ် — "
                        + "app က ကိုယ့် version နဲ့ ယှဉ်ပြီး update ရှိမရှိ ဆုံးဖြတ်တာ။",
                        "Usually the latest version number and a download address — "
                        + "the app compares it with its own version to decide on updates."));
                break;
            case "image":
                sb.append(t("JSON မဟုတ်ဘူး — ပုံဖိုင် ကိုယ်တိုင် ပြန်ရမှာ။ "
                        + "Tester မှာ စာသားအဖြစ် မြင်ရရင် အဲဒါ ပုံ data ပဲ။",
                        "Not JSON — the image file itself comes back. If the tester "
                        + "shows gibberish text, that is the image data."));
                break;
            case "static":
                sb.append(t("Website ဖိုင် (code/style/font) ပြန်ရမယ် — page ကို "
                        + "အလုပ်လုပ်စေဖို့ browser က ယူသုံးတာ။",
                        "A website file (code/style/font) comes back — the browser "
                        + "uses it to make the page work."));
                break;
            case "lyrics": case "subtitle":
                sb.append(t("စာသားတွေ အချိန်နဲ့အတူ ပြန်ရမယ် — ဘယ်စာကြောင်းကို "
                        + "ဘယ်အချိန်မှာ ပြရမလဲ ဆိုတာပါ ပါတတ်တယ်။",
                        "The text comes back with timing — which line to show "
                        + "at which moment."));
                break;
            case "download":
                sb.append(t("ဖိုင်ကိုယ်တိုင် ဒါမှမဟုတ် download လုပ်လို့ရတဲ့ လိပ်စာ ပြန်ရမယ်။",
                        "The file itself, or an address to download it from."));
                break;
            case "upload":
                sb.append(t("တင်ပြီးကြောင်း အတည်ပြုချက်နဲ့ ဖိုင်ရဲ့ ID/လိပ်စာ ပြန်ရတတ်တယ်။",
                        "Usually a confirmation plus the file's ID/address."));
                break;
            case "profile":
                sb.append(t("User ရဲ့ နာမည်၊ ပုံ၊ အချက်အလက်တွေ JSON အဖြစ် ပြန်ရမယ်။",
                        "The user's name, picture and details as JSON."));
                break;
            case "payment":
                sb.append(t("ငွေပေးချေမှု အခြေအနေ (အောင်မြင်/စောင့်နေ/မအောင်မြင်) ပြန်ရမယ်။",
                        "The payment status — success, pending or failed."));
                break;
            case "message":
                sb.append(t("စာစာရင်း ဒါမှမဟုတ် စာပို့ပြီးကြောင်း အတည်ပြုချက် ပြန်ရမယ်။",
                        "The message list, or a confirmation your message was sent."));
                break;
            case "notification":
                sb.append(t("အသိပေးချက် စာရင်း ပြန်ရမယ် — ခေါင်းစဉ်၊ စာသား၊ အချိန်တွေနဲ့။",
                        "The notification list — titles, text and times."));
                break;
            default:
                sb.append(t(svc + " က JSON အချက်အလက် ပြန်ပေးမယ် — "
                        + "field နာမည်တွေ ကြည့်ရင် ဘာတွေ ပါလဲ ခန့်မှန်းလို့ရတယ်။ "
                        + "Status 200 ဆိုရင် အောင်မြင်တာပဲ။",
                        svc + " replies with JSON data — the field names tell you "
                        + "what is inside. Status 200 means it worked."));
                break;
        }
        if (status > 0) sb.append("\n").append(statusMeaning(status));
        return sb.toString();
    }

    private static String watchOut(String cat, Parts p, String body, int status) {
        StringBuilder sb = new StringBuilder();
        switch (cat) {
            case "otp":
                sb.append(t("OTP ကို ခဏခဏ တောင်းရင် server က ခဏ ပိတ်ထားတတ်တယ် (429)။ "
                        + "Code က သက်တမ်း တိုတယ် — ရရချင်း သုံးရတယ်။",
                        "Asking for OTPs too often gets you temporarily blocked (429). "
                        + "Codes expire quickly — use them right away."));
                break;
            case "login":
                sb.append(t("Password မှားတာ များရင် အကောင့် ခဏ ပိတ်ခံရနိုင်တယ်။ "
                        + "ပြန်ရတဲ့ token ကို သူများကို မပြနဲ့ — အဲဒါ ရှိရင် အကောင့်ထဲ ဝင်လို့ရတယ်။",
                        "Too many wrong passwords can lock the account for a while. "
                        + "Never share the token you get back — it opens the account."));
                break;
            case "search":
                sb.append(t("ရှာတဲ့ စကားလုံး အလွတ်ထားရင် error ဒါမှမဟုတ် ရလဒ် အလွတ် ပြန်လာတတ်တယ်။ "
                        + "ဘာသာစကား/နိုင်ငံ param တွေ ပြောင်းရင် ရလဒ် အများကြီး ကွာသွားနိုင်တယ်။",
                        "An empty search term usually returns an error or no results. "
                        + "Language/country params can change results a lot."));
                break;
            case "player": case "stream":
                sb.append(t("Stream လိပ်စာကို သိမ်းထားပြီး နောက်မှ သုံးလို့ မရတတ်ဘူး — "
                        + "သက်တမ်းကုန်သွားရင် 403 ပြန်လာမယ်၊ ဒီ API ကို ပြန်ခေါ်ရတယ်။",
                        "You usually cannot save the stream address for later — "
                        + "once it expires you get 403 and must call this again."));
                break;
            case "like": case "comment": case "profile": case "playlist":
            case "message": case "notification": case "upload":
                sb.append(t("Login မဝင်ထားရင် 401 ပြန်လာတတ်တယ် — ဒါက ကိုယ့်အမှား မဟုတ်ဘူး၊ "
                        + "အကောင့် လိုနေတာ။",
                        "Without login this often returns 401 — that is not your "
                        + "mistake, it just needs an account."));
                break;
            case "payment":
                sb.append(t("ဒါက ငွေနဲ့ ပတ်သက်တာမို့ စမ်းသပ်တာ သတိထားပါ — "
                        + "တကယ် ငွေထွက်သွားနိုင်တယ်။",
                        "This touches money, so test carefully — a real charge "
                        + "could go through."));
                break;
            case "analytics":
                sb.append(t("ဒါကို ကိုယ်တိုင် ခေါ်စရာ မလိုဘူး — app က သူ့ဘာသာ ပို့နေတာ။ "
                        + "ပိတ်ထားလည်း app အလုပ်လုပ်တာ မပျက်တတ်ဘူး။",
                        "You never need to call this yourself — the app sends it "
                        + "on its own. Blocking it usually does not break the app."));
                break;
            default:
                sb.append(t("Param တစ်ခု အလွတ်ကျန်ရင် ဒါမှမဟုတ် မှားရင် server က "
                        + "400/404 ပြန်ပေးတတ်တယ် — အဲဒါဆိုရင် ဖြည့်ထားတာတွေ ပြန်စစ်ကြည့်ပါ။",
                        "If a param is empty or wrong, the server often replies "
                        + "400/404 — then re-check what you filled in."));
                break;
        }
        if (hasSecret(body) || hasSecret(p.path))
            sb.append(t(" Password/token ပါတာမို့ ဒီမှာ ••• နဲ့ ဝှက်ပြထားတယ် — "
                    + "မျက်လုံး ခလုတ်နဲ့ ဖော်ကြည့်လို့ရတယ်။",
                    " It contains a password/token, shown as ••• here — "
                    + "tap the eye to reveal it."));
        sb.append(t(" အရမ်းများများ ဆက်တိုက် ခေါ်ရင် 429 နဲ့ ခဏ ပိတ်ခံရနိုင်တယ်။",
                    " Calling it too many times in a row can get you a 429 pause."));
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
            if (s.matches("[0-9]{2,}") || (s.matches("[A-Za-z0-9_\\-]{11,}") && s.matches(".*[0-9].*"))) return s;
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
        return dot >= 0 ? path.substring(dot) : t("ဖိုင်", "file");
    }
}

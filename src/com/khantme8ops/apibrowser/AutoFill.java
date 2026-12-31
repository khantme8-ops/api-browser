package com.khantme8ops.apibrowser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Auto-fill engine for the API tester: builds the full required request
 *  (method, URL, headers, body) for a known endpoint so the user only
 *  edits the meaningful value and taps Send. Pure Java, JVM-testable. */
public final class AutoFill {
    private AutoFill() {}

    public static final class Field {
        public final String name;      // e.g. "query", "context.client.clientName"
        public final String meaningMm;
        public final String meaningEn;
        public final boolean editable; // true = user should edit, false = fixed
        Field(String n, String mm, String en, boolean e) {
            name = n; meaningMm = mm; meaningEn = en; editable = e;
        }
    }

    public static final class Result {
        public String method = "GET";
        public String url = "";
        public String body = "";
        public final List<String[]> headers = new ArrayList<>();
        public final List<Field> fields = new ArrayList<>();
        public boolean templated = false; // a known template was applied
    }

    private static final String CLIENT_VERSION = "1.20250101.00.00";

    public static Result build(String rawUrl, String capturedMethod, String capturedPayload) {
        Result r = new Result();
        String url = rawUrl == null ? "" : rawUrl.trim();
        r.url = url;
        String u = url.toLowerCase(Locale.US);
        String host = hostOf(u);
        String path = pathOf(u);

        boolean hasPayload = capturedPayload != null && !capturedPayload.trim().isEmpty();
        r.method = guessMethod(u, capturedMethod);

        // ---------- YouTube / YouTube Music Innertube ----------
        if (u.contains("youtubei/v1/") || host.contains("youtube.com")
                || host.contains("youtubei.googleapis.com")) {
            r.templated = true;
            r.method = "POST";
            boolean music = host.contains("music.youtube");
            String client = music ? "WEB_REMIX" : "WEB";
            String ep = path.substring(path.lastIndexOf('/') + 1);
            StringBuilder body = new StringBuilder();
            body.append("{\n  \"context\": {\n    \"client\": {\n");
            body.append("      \"clientName\": \"").append(client).append("\",\n");
            body.append("      \"clientVersion\": \"").append(CLIENT_VERSION).append("\",\n");
            body.append("      \"hl\": \"en\",\n      \"gl\": \"US\"\n    }\n  }");
            r.fields.add(new Field("context",
                    "YouTube ကို ဘယ် app/ဘာသာ/နိုင်ငံက လာတယ်လို့ ပြောတာ — ပုံသေ ဖြည့်ထားပြီးသား",
                    "Tells YouTube which app/language/country this is — pre-filled for you", false));
            if (ep.contains("get_search_suggestions")) {
                body.append(",\n  \"input\": \"\"\n}");
                r.fields.add(new Field("input", "ရှာချင်တဲ့ စာလုံး ရိုက်ထည့်ပါ",
                        "Type what you want to search", true));
            } else if (ep.equals("search")) {
                body.append(",\n  \"query\": \"\"\n}");
                r.fields.add(new Field("query", "ရှာချင်တဲ့ သီချင်း/artist နာမည် ထည့်ပါ",
                        "Song or artist name to search", true));
            } else if (ep.equals("player")) {
                body.append(",\n  \"videoId\": \"\"\n}");
                r.fields.add(new Field("videoId", "ဖွင့်ချင်တဲ့ video/song ရဲ့ ID ထည့်ပါ",
                        "ID of the video/song to play", true));
            } else if (ep.equals("next")) {
                body.append(",\n  \"videoId\": \"\",\n  \"playlistId\": \"\"\n}");
                r.fields.add(new Field("videoId", "အခုဖွင့်နေတဲ့ သီချင်း ID",
                        "Currently playing song ID", true));
                r.fields.add(new Field("playlistId", "Playlist ID (မရှိရင် အလွတ်ထား)",
                        "Playlist ID (leave empty if none)", true));
            } else if (ep.equals("browse")) {
                body.append(",\n  \"browseId\": \"\"\n}");
                r.fields.add(new Field("browseId", "ဖွင့်ချင်တဲ့ စာမျက်နှာ/artist ရဲ့ ID",
                        "ID of the page/artist to open", true));
            } else {
                body.append("\n}");
            }
            r.body = body.toString();
            r.headers.add(new String[]{"Content-Type", "application/json"});
            r.headers.add(new String[]{"Accept", "application/json"});
            r.headers.add(new String[]{"X-YouTube-Client-Name", music ? "67" : "1"});
            r.headers.add(new String[]{"X-YouTube-Client-Version", CLIENT_VERSION});
            if (hasPayload) r.body = capturedPayload;
            return r;
        }

        // ---------- iTunes Search ----------
        if (host.contains("itunes.apple.com") || host.contains("itunes.com")) {
            r.templated = true;
            r.method = "GET";
            if (!u.contains("term=")) {
                r.url = url + (url.contains("?") ? "&" : "?")
                        + "term=&media=music&limit=10";
            }
            r.body = "";
            r.headers.add(new String[]{"Accept", "application/json"});
            r.fields.add(new Field("term", "URL ထဲက term= နောက်မှာ ရှာချင်တဲ့ သီချင်း ထည့်ပါ",
                    "Put the song name after term= in the URL", true));
            r.fields.add(new Field("media", "music = သီချင်းပဲ ရှာမယ် — ပုံသေ",
                    "music = songs only — fixed", false));
            r.fields.add(new Field("limit", "ရလဒ် ဘယ်နှခု လိုချင်လဲ — ပုံသေ 10",
                    "How many results — fixed at 10", false));
            return r;
        }

        // ---------- GitHub API ----------
        if (host.equals("api.github.com") || host.endsWith(".github.com")
                && path.contains("/repos/")) {
            r.templated = true;
            if (capturedMethod == null || capturedMethod.isEmpty()) r.method = "GET";
            r.body = hasPayload ? capturedPayload : "";
            r.headers.add(new String[]{"Accept", "application/vnd.github+json"});
            r.fields.add(new Field("Accept header",
                    "GitHub ကို JSON ပြန်ပေးဖို့ ပြောတာ — ပုံသေ ဖြည့်ထားပြီးသား",
                    "Asks GitHub for JSON — pre-filled for you", false));
            return r;
        }

        // ---------- Generic templates ----------
        List<String> bodyFields = new ArrayList<>();
        if (path.contains("otp") || path.contains("phone")) {
            bodyFields.add("\"phone\": \"\"");
            r.fields.add(new Field("phone", "ဖုန်းနံပါတ် ထည့်ပါ", "Your phone number", true));
            r.templated = true;
        }
        if (path.contains("email")) {
            bodyFields.add("\"email\": \"\"");
            r.fields.add(new Field("email", "Email လိပ်စာ ထည့်ပါ", "Your email address", true));
            r.templated = true;
        }
        if ((path.contains("login") || path.contains("signin") || path.contains("register")
                || path.contains("signup")) && !path.contains("otp")) {
            if (bodyFields.isEmpty()) {
                bodyFields.add("\"username\": \"\"");
                r.fields.add(new Field("username", "Username ထည့်ပါ", "Your username", true));
            }
            bodyFields.add("\"password\": \"\"");
            r.fields.add(new Field("password", "Password ထည့်ပါ", "Your password", true));
            r.templated = true;
        }
        if (path.contains("search")) {
            bodyFields.add("\"query\": \"\"");
            r.fields.add(new Field("query", "ရှာချင်တာ ရိုက်ထည့်ပါ", "What to search", true));
            r.templated = true;
        }
        if (path.contains("player") || path.contains("video")) {
            bodyFields.add("\"videoId\": \"\"");
            r.fields.add(new Field("videoId", "Video/song ID ထည့်ပါ", "Video/song ID", true));
            r.templated = true;
        }
        if (path.contains("comment")) {
            bodyFields.add("\"text\": \"\"");
            r.fields.add(new Field("text", "Comment စာသား ရေးပါ", "Your comment text", true));
            r.templated = true;
        }
        if (path.contains("like") || path.contains("favorite")) {
            bodyFields.add("\"id\": \"\"");
            r.fields.add(new Field("id", "Like လုပ်ချင်တဲ့ item ရဲ့ ID", "ID of the item to like", true));
            r.templated = true;
        }
        if (bodyFields.isEmpty()) {
            if ("POST".equals(r.method) || "PUT".equals(r.method)) {
                bodyFields.add("\"id\": \"\"");
                r.fields.add(new Field("id", "Item ရဲ့ ID (လိုရင် ပြင်ပါ)",
                        "Item ID (edit if needed)", true));
            }
        }
        if (hasPayload) {
            r.body = capturedPayload;
            r.templated = true;
            if (r.fields.isEmpty())
                r.fields.add(new Field("body",
                        "App က တကယ် ပို့ခဲ့တဲ့ data — တန်ဖိုးတွေပဲ ပြင်ပါ",
                        "The real data the app sent — just edit the values", true));
        } else if (!bodyFields.isEmpty()) {
            StringBuilder sb = new StringBuilder("{\n");
            for (int i = 0; i < bodyFields.size(); i++) {
                sb.append("  ").append(bodyFields.get(i));
                if (i < bodyFields.size() - 1) sb.append(",");
                sb.append("\n");
            }
            sb.append("}");
            r.body = sb.toString();
        }
        if ("POST".equals(r.method) || "PUT".equals(r.method) || hasPayload) {
            r.headers.add(new String[]{"Content-Type", "application/json"});
            r.headers.add(new String[]{"Accept", "application/json"});
        } else {
            r.headers.add(new String[]{"Accept", "application/json"});
        }
        return r;
    }

    public static String guessMethod(String lowerUrl, String capturedMethod) {
        String m = capturedMethod == null ? "" : capturedMethod.toUpperCase(Locale.US);
        if (m.equals("GET") || m.equals("POST") || m.equals("PUT") || m.equals("DELETE"))
            return m;
        String u = lowerUrl == null ? "" : lowerUrl;
        if (u.contains("youtubei") || u.contains("login") || u.contains("otp")
                || u.contains("search") || u.contains("player") || u.contains("browse")
                || u.contains("next") || u.contains("register") || u.contains("signup")
                || u.contains("auth") || u.contains("comment") || u.contains("like"))
            return "POST";
        return "GET";
    }

    private static String hostOf(String lowerUrl) {
        try {
            String s = lowerUrl;
            int i = s.indexOf("://");
            if (i >= 0) s = s.substring(i + 3);
            int j = s.indexOf('/');
            if (j >= 0) s = s.substring(0, j);
            int q = s.indexOf('?');
            if (q >= 0) s = s.substring(0, q);
            return s;
        } catch (Exception e) { return ""; }
    }

    private static String pathOf(String lowerUrl) {
        try {
            String s = lowerUrl;
            int i = s.indexOf("://");
            if (i >= 0) s = s.substring(i + 3);
            int j = s.indexOf('/');
            if (j < 0) return "/";
            s = s.substring(j);
            int q = s.indexOf('?');
            if (q >= 0) s = s.substring(0, q);
            return s;
        } catch (Exception e) { return "/"; }
    }
}

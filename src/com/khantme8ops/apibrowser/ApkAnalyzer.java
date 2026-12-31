package com.khantme8ops.apibrowser;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.io.ByteArrayInputStream;

/**
 * On-device APK endpoint extractor. Pure Java (no Android APIs) so the same
 * code can be unit-tested on a JVM against real APK files.
 *
 * Techniques, so endpoints are hard to hide:
 *  1. Proper DEX parsing: header -> string_ids table -> MUTF-8 strings.
 *  2. Raw printable-string scan (ASCII + UTF-16LE) of resources.arsc,
 *     AndroidManifest.xml and any other binary entry as a fallback.
 *  3. Text scan of assets/ and .json/.properties/.xml/.txt/.js entries.
 *  4. Full URL extraction, plus host-only and path-only fragments so
 *     split endpoints (host in one string, path in another) still surface,
 *     with reconstructed host+path pairs reported separately.
 *  5. Decoding of obvious encodings: base64 blobs that decode to URLs and
 *     URL-encoded (%2F etc.) strings.
 */
public class ApkAnalyzer {

    /** Set by the app: false = Myanmar, true = English. */
    public static boolean EN = false;

    private static String t(String mm, String en) { return EN ? en : mm; }

    public interface Progress {
        void onProgress(String message);
    }

    public static class Result {
        public final List<String> endpoints = new ArrayList<>();
        public final List<String> reconstructed = new ArrayList<>();
        public final List<String> hosts = new ArrayList<>();
        public final List<String> paths = new ArrayList<>();
        public int stringsScanned = 0;
        public final Map<String, String> sourceOf = new HashMap<>();
        public final Set<String> recovered = new HashSet<>();
        public int dexFiles = 0;
        public String error = null;
    }

    private static final int MAX_STRINGS = 600_000;
    private static final int MAX_ENTRY_BYTES = 96 * 1024 * 1024;
    private static final int MAX_TEXT_ENTRY_BYTES = 8 * 1024 * 1024;
    private static final int MAX_BASE64_TRIES = 20_000;

    private static final Pattern URL_RE = Pattern.compile(
            "https?://[^\\s\"'<>\\\\\\u0000-\\u001f]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern HOST_RE = Pattern.compile(
            "(?i)\\b((?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+"
            + "(?:com|net|org|io|co|dev|app|me|tv|xyz|info|biz|gov|edu|mm|in|uk|de|jp|kr|cn|ru|br|id|th|vn|ph|my|sg|au|ca|fr|es|it|nl|se|no|fi|dk|pl|tr|mx|ar|cl|pe|za|ng|ke|eg|sa|ae|qa|kw|pk|bd|lk|np|kh|la|hk|tw|nz|ie|ch|at|be|pt|gr|cz|hu|ro|bg|hr|sk|si|lt|lv|ee|is|lu|mt|cy|online|site|tech|cloud|live|stream|music|video|api))\\b");
    private static final Pattern PATH_RE = Pattern.compile(
            "^/(?:v\\d+|api|search|browse|player|stream|login|auth|oauth|token|next|playlist|queue|comment|like|favorite|favourite|home|feed|graphql|youtubei|watch|video|music|song|songs|artist|album|user|users|account|profile|upload|download|media|content|config|settings|register|signup|signin)"
            + "(?:$|[/\\-][\\w\\-.~%?=&#+/]*$)", Pattern.CASE_INSENSITIVE);
    private static final Pattern BASE64_RE = Pattern.compile(
            "[A-Za-z0-9+/=_-]{28,}");

    private static final String[] JUNK_HOSTS = {
            "schemas.android.com", "www.w3.org", "w3.org",
            "example.com", "example.org", "example.net",
            "localhost", "127.0.0.1", "0.0.0.0",
            "ns.adobe.com", "purl.org", "xmlpull.org",
            "apache.org", "www.apache.org", "developer.android.com",
            "schemas.microsoft.com", "www.google.com", "google.com"
    };

    private final Set<String> endpoints = new LinkedHashSet<>();
    private final Set<String> hosts = new LinkedHashSet<>();
    private final Set<String> paths = new LinkedHashSet<>();
    private int base64Tries = 0;
    private final Map<String, String> sourceOf = new HashMap<>();
    private final Set<String> recovered = new HashSet<>();
    private String currentSource = "";
    private int dexCount = 0;
    private boolean currentRecovered = false;
    private int stringsScanned = 0;

    public Result analyze(File apk, Progress progress) {
        Result result = new Result();
        try (ZipFile zip = new ZipFile(apk)) {
            List<ZipEntry> entries = new ArrayList<>();
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (!e.isDirectory()) entries.add(e);
            }
            boolean looksLikeApk = false;
            for (ZipEntry e : entries) {
                String n = e.getName();
                if (n.equals("AndroidManifest.xml") || n.matches("classes\\d*\\.dex")) {
                    looksLikeApk = true;
                    break;
                }
            }
            if (!looksLikeApk) {
                result.error = t("APK ဖိုင် မဟုတ်ဘူး ထင်တယ် — AndroidManifest.xml / classes.dex မတွေ့ဘူး",
                        "This does not look like an APK — no AndroidManifest.xml / classes.dex found");
                return result;
            }
            int done = 0;
            for (ZipEntry e : entries) {
                done++;
                String name = e.getName();
                if (progress != null && (done % 25 == 0 || name.toLowerCase(Locale.US).endsWith(".dex"))) {
                    progress.onProgress(t("ခွဲဖတ်နေတယ်… ", "Analyzing… ") + name + " (" + done + "/" + entries.size() + ")");
                }
                if (stringsScanned >= MAX_STRINGS) break;
                try {
                    byte[] data = readEntry(zip, e, MAX_ENTRY_BYTES);
                    if (data != null) scanEntry(name, data, 0);
                } catch (Exception ignored) {
                    // One bad entry must not kill the whole analysis.
                }
            }
        } catch (Exception ex) {
            result.error = t("ဖိုင်ဖတ်လို့ မရဘူး — APK ဖိုင် မှန်ရဲ့လား စစ်ကြည့်ပါ",
                    "Could not read the file — check it is a real APK");
            return result;
        }

        result.stringsScanned = stringsScanned;
        result.dexFiles = dexCount;
        result.sourceOf.putAll(sourceOf);
        result.recovered.addAll(recovered);
        result.endpoints.addAll(endpoints);
        sortEndpoints(result.endpoints);
        result.hosts.addAll(hosts);
        Collections.sort(result.hosts);
        result.paths.addAll(paths);
        Collections.sort(result.paths);
        result.reconstructed.addAll(reconstruct());
        return result;
    }

    // ---------------- entry scanning (every entry, decoys included) ----------------

    private void scanEntry(String name, byte[] data, int depth) {
        if (stringsScanned >= MAX_STRINGS || data.length == 0) return;
        String lower = name.toLowerCase(Locale.US);
        currentSource = name;
        currentRecovered = false;
        // Nested archive disguised as any file type (magic PK).
        if (depth < 3 && data.length > 4 && data[0] == 'P' && data[1] == 'K'
                && (data[2] == 3 || data[2] == 5 || data[2] == 7)) {
            try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(data))) {
                ZipEntry inner;
                boolean any = false;
                while ((inner = zin.getNextEntry()) != null) {
                    if (inner.isDirectory()) continue;
                    any = true;
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = zin.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        if (out.size() > MAX_ENTRY_BYTES) break;
                    }
                    if (out.size() <= MAX_ENTRY_BYTES) {
                        scanEntry(name + "!" + inner.getName(), out.toByteArray(), depth + 1);
                    }
                    if (stringsScanned >= MAX_STRINGS) return;
                }
                if (any) return;
            } catch (Exception ignored) {}
            currentSource = name;
            currentRecovered = false;
        }
        boolean isDex = lower.matches(".*classes\\d*\\.dex") || isDexMagic(data);
        if (isDex) dexCount++;
        boolean hadPlaintextUrl = containsHttp(data);
        if (isDex) {
            List<String> strings = parseDexStrings(data);
            if (strings.isEmpty()) strings = rawStrings(data);
            for (String str : strings) process(str);
        } else if (isTextEntry(lower)) {
            String text = new String(data, StandardCharsets.UTF_8);
            for (String str : text.split("[\\s\"'<>]+")) process(str);
            process(text);
            for (String str : rawStrings(data)) process(str);
        } else {
            // Every other entry too: decoy .png/.jpg/.dat, native .so, anything.
            for (String str : rawStrings(data)) process(str);
        }
        // XOR-hidden endpoints: only when no plaintext URL was present.
        if (!hadPlaintextUrl && data.length <= 32 * 1024 * 1024) {
            xorScan(name, data);
        }
        currentSource = name;
        currentRecovered = false;
    }

    private boolean isDexMagic(byte[] d) {
        return d.length > 4 && d[0] == 'd' && d[1] == 'e' && d[2] == 'x' && d[3] == '\n';
    }

    private boolean isTextEntry(String lower) {
        return lower.startsWith("assets/") || lower.endsWith(".json")
                || lower.endsWith(".properties") || lower.endsWith(".xml")
                || lower.endsWith(".txt") || lower.endsWith(".js")
                || lower.endsWith(".html") || lower.endsWith(".cfg")
                || lower.endsWith(".ini");
    }

    private boolean containsHttp(byte[] d) {
        for (int i = 0; i + 4 < d.length; i++) {
            if ((d[i] == 'h' || d[i] == 'H') && (d[i + 1] == 't' || d[i + 1] == 'T')
                    && (d[i + 2] == 't' || d[i + 2] == 'T') && (d[i + 3] == 'p' || d[i + 3] == 'P')) {
                return true;
            }
        }
        return false;
    }

    /** Single-byte XOR brute force: find "http" under any key 1-255. */
    private void xorScan(String name, byte[] d) {
        int found = 0;
        for (int i = 0; i + 4 < d.length && found < 20; i++) {
            int key = (d[i] & 0xff) ^ 'h';
            if (key == 0) continue;
            if (((d[i + 1] & 0xff) ^ key) != 't') continue;
            if (((d[i + 2] & 0xff) ^ key) != 't') continue;
            if (((d[i + 3] & 0xff) ^ key) != 'p') continue;
            // Decode the printable run around the hit.
            int start = i;
            while (start > 0 && isPrintable((d[start - 1] & 0xff) ^ key) && i - start < 512) start--;
            int end = i;
            while (end < d.length && isPrintable((d[end] & 0xff) ^ key) && end - i < 2048) end++;
            StringBuilder sb = new StringBuilder();
            for (int j = start; j < end; j++) sb.append((char) ((d[j] & 0xff) ^ key));
            String decoded = sb.toString();
            if (decoded.contains("http://") || decoded.contains("https://")) {
                found++;
                currentSource = name;
                currentRecovered = true;
                for (String str : decoded.split("[\\s\"'<>]+")) process(str);
                process(decoded);
                currentRecovered = false;
            }
        }
    }

    private boolean isPrintable(int c) {
        return c >= 0x20 && c < 0x7f;
    }

    // ---------------- string processing ----------------

    private void process(String s) {
        if (s == null || stringsScanned >= MAX_STRINGS) return;
        stringsScanned++;
        if (s.length() < 4 || s.length() > 4096) return;
        extract(s);
        // Reversed strings, e.g. "hcraes/1v/moc.elpmaxe.ipa//:sptth"
        if (s.contains("ptth")) {
            boolean prev = currentRecovered;
            currentRecovered = true;
            extract(new StringBuilder(s).reverse().toString());
            currentRecovered = prev;
        }
        // Separator-inserted strings, e.g. "h.t.t.p.s://api . example . com/v1"
        if (s.contains(" . ") || s.matches(".*\\b\\w\\.\\w\\.\\w.*")) {
            String cleaned = s.replace(" ", "")
                    .replaceAll("(?<=\\b\\w)\\.(?=\\w\\b)", "");
            if (!cleaned.equals(s)) {
                boolean prev = currentRecovered;
                currentRecovered = true;
                extract(cleaned);
                currentRecovered = prev;
            }
        }
        // URL-encoded strings, e.g. https%3A%2F%2Fapi.example.com%2Fv1%2Fsearch
        if (s.contains("%2") || s.contains("%3")) {
            try {
                String decoded = java.net.URLDecoder.decode(s, "UTF-8");
                if (!decoded.equals(s)) {
                    boolean prev = currentRecovered;
                    currentRecovered = true;
                    extract(decoded);
                    currentRecovered = prev;
                }
            } catch (Exception ignored) {}
        }
        // Base64 blobs that decode to something URL-like.
        if (base64Tries < MAX_BASE64_TRIES && s.length() >= 28
                && (s.contains("aHR0c") || s.length() % 4 == 0)) {
            Matcher m = BASE64_RE.matcher(s);
            while (m.find() && base64Tries < MAX_BASE64_TRIES) {
                String blob = m.group();
                if (blob.length() < 28) continue;
                base64Tries++;
                try {
                    String norm = blob.replace('-', '+').replace('_', '/');
                    while (norm.length() % 4 != 0) norm += "=";
                    byte[] dec = Base64.getDecoder().decode(norm);
                    String text = new String(dec, StandardCharsets.UTF_8);
                    if (text.contains("http") || HOST_RE.matcher(text).find()) {
                        boolean prev = currentRecovered;
                        currentRecovered = true;
                        extract(text);
                        currentRecovered = prev;
                    }
                } catch (Exception ignored) {}
            }
        }
    }

    private void extract(String s) {
        Matcher um = URL_RE.matcher(s);
        while (um.find()) {
            String url = trimUrl(um.group());
            if (url == null) continue;
            String host = hostOf(url);
            if (host == null || isJunkHost(host) || isBuildJunk(url)) continue;
            if (endpoints.add(url)) {
                sourceOf.put(url, currentSource);
                if (currentRecovered) recovered.add(url);
            }
            hosts.add(host);
        }
        String trimmed = s.trim();
        // Host-only strings, e.g. "api.example.com" or "https://api.example.com"
        Matcher hm = HOST_RE.matcher(trimmed);
        while (hm.find()) {
            String host = hm.group(1).toLowerCase(Locale.US);
            if (!isJunkHost(host) && looksLikeServiceHost(host)) hosts.add(host);
        }
        // Path-only fragments, e.g. "/v1/search" or "youtubei/v1/browse"
        String candidate = trimmed;
        if (!candidate.startsWith("/") && candidate.contains("/")) {
            candidate = "/" + candidate;
        }
        if (candidate.startsWith("/") && candidate.length() <= 200
                && !isBuildJunk(candidate)
                && PATH_RE.matcher(candidate).matches()) {
            paths.add(candidate);
        }
    }

    private List<String> reconstruct() {
        List<String> out = new ArrayList<>();
        List<String> apiHosts = new ArrayList<>();
        for (String h : hosts) {
            if (h.startsWith("api.") || h.contains(".api.") || h.startsWith("music.")
                    || h.startsWith("www.") || h.startsWith("m.")) {
                apiHosts.add(h);
            }
        }
        List<String> apiPaths = new ArrayList<>();
        for (String p : paths) if (isApiLooking(p)) apiPaths.add(p);
        for (String h : apiHosts) {
            for (String p : apiPaths) {
                String url = "https://" + h + p;
                if (!endpoints.contains(url)) out.add(url);
                if (out.size() >= 60) return out;
            }
        }
        return out;
    }

    static boolean isApiLooking(String s) {
        String u = s.toLowerCase(Locale.US);
        return u.contains("/api") || u.contains("/v1") || u.contains("/v2")
                || u.contains("/search") || u.contains("/browse")
                || u.contains("/player") || u.contains("/stream")
                || u.contains("/login") || u.contains("/auth")
                || u.contains("/graphql") || u.contains("youtubei")
                || u.contains("/next") || u.contains("/playlist")
                || u.contains("/feed") || u.contains("/home");
    }

    private void sortEndpoints(List<String> list) {
        Collections.sort(list, new Comparator<String>() {
            @Override public int compare(String a, String b) {
                boolean aa = isApiLooking(a), bb = isApiLooking(b);
                if (aa != bb) return aa ? -1 : 1;
                return a.compareToIgnoreCase(b);
            }
        });
    }

    private boolean looksLikeServiceHost(String host) {
        // Avoid collecting every package/class name that ends in a TLD-ish word.
        if (host.startsWith("com.") || host.startsWith("org.") || host.startsWith("net.")
                || host.startsWith("io.") || host.startsWith("android.")
                || host.startsWith("java.") || host.startsWith("kotlin.")
                || host.startsWith("androidx.")) {
            return false;
        }
        for (String label : host.split("\\.")) {
            if (label.length() < 2) return false;
        }
        return host.contains(".");
    }

    /** Build-machine paths baked into native libs — not real endpoints. */
    static boolean isBuildJunk(String s) {
        String u = s.toLowerCase(Locale.US);
        return u.contains("/home/") || u.contains("studioprojects")
                || u.contains(".cxx/") || u.contains("native-lib")
                || u.contains("relwithdebinfo") || u.contains("arm64-v8a")
                || u.contains("armeabi") || u.contains("/users/")
                || u.contains("android-studio") || u.contains("/build/intermediates")
                || u.contains(".cpp") || u.contains("/root/")
                || u.contains("cmake") || u.contains("/.gradle/");
    }

    private boolean isJunkHost(String host) {
        String h = host.toLowerCase(Locale.US);
        for (String j : JUNK_HOSTS) if (h.equals(j) || h.endsWith("." + j)) return true;
        return false;
    }

    private String trimUrl(String url) {
        while (!url.isEmpty()) {
            char c = url.charAt(url.length() - 1);
            if (")]}>,.;^_`~".indexOf(c) >= 0) url = url.substring(0, url.length() - 1);
            else break;
        }
        if (url.length() < 12) return null;
        return url;
    }

    private String hostOf(String url) {
        try {
            String rest = url.substring(url.indexOf("://") + 3);
            int slash = rest.indexOf('/');
            String hostPort = slash >= 0 ? rest.substring(0, slash) : rest;
            int colon = hostPort.indexOf(':');
            String host = (colon >= 0 ? hostPort.substring(0, colon) : hostPort)
                    .toLowerCase(Locale.US);
            return host.contains(".") ? host : null;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------------- DEX parsing ----------------

    static List<String> parseDexStrings(byte[] dex) {
        List<String> out = new ArrayList<>();
        try {
            if (dex.length < 0x70) return out;
            if (dex[0] != 'd' || dex[1] != 'e' || dex[2] != 'x' || dex[3] != '\n') return out;
            int stringIdsSize = readIntLE(dex, 0x38);
            int stringIdsOff = readIntLE(dex, 0x3C);
            if (stringIdsSize <= 0 || stringIdsOff <= 0
                    || stringIdsOff + stringIdsSize * 4 > dex.length) return out;
            int cap = Math.min(stringIdsSize, MAX_STRINGS);
            for (int i = 0; i < cap; i++) {
                int off = readIntLE(dex, stringIdsOff + i * 4);
                if (off < 0 || off >= dex.length) continue;
                int[] pos = {off};
                readUleb128(dex, pos); // utf16 length, not needed further
                String s = readMutf8(dex, pos[0]);
                if (s != null && s.length() >= 4) out.add(s);
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        return out;
    }

    private static int readIntLE(byte[] b, int off) {
        return (b[off] & 0xff) | ((b[off + 1] & 0xff) << 8)
                | ((b[off + 2] & 0xff) << 16) | ((b[off + 3] & 0xff) << 24);
    }

    private static int readUleb128(byte[] b, int[] pos) {
        int result = 0, shift = 0;
        while (pos[0] < b.length) {
            int cur = b[pos[0]++] & 0xff;
            result |= (cur & 0x7f) << shift;
            if ((cur & 0x80) == 0) break;
            shift += 7;
            if (shift > 28) break;
        }
        return result;
    }

    private static String readMutf8(byte[] b, int pos) {
        StringBuilder sb = new StringBuilder();
        int i = pos;
        while (i < b.length) {
            int c = b[i] & 0xff;
            if (c == 0) break;
            if (c < 0x80) {
                sb.append((char) c);
                i += 1;
            } else if ((c & 0xe0) == 0xc0 && i + 1 < b.length) {
                sb.append((char) (((c & 0x1f) << 6) | (b[i + 1] & 0x3f)));
                i += 2;
            } else if ((c & 0xf0) == 0xe0 && i + 2 < b.length) {
                sb.append((char) (((c & 0x0f) << 12)
                        | ((b[i + 1] & 0x3f) << 6) | (b[i + 2] & 0x3f)));
                i += 3;
            } else {
                break;
            }
            if (sb.length() > 8192) break;
        }
        return sb.toString();
    }

    // ---------------- raw string scan ----------------

    static List<String> rawStrings(byte[] data) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (byte value : data) {
            int c = value & 0xff;
            if (c >= 0x20 && c < 0x7f) {
                cur.append((char) c);
            } else {
                if (cur.length() >= 4) out.add(cur.toString());
                cur.setLength(0);
                if (out.size() >= MAX_STRINGS) return out;
            }
        }
        if (cur.length() >= 4) out.add(cur.toString());
        // UTF-16LE runs (common in resources.arsc / binary XML)
        cur.setLength(0);
        for (int i = 0; i + 1 < data.length; i += 2) {
            int c = data[i] & 0xff;
            int hi = data[i + 1] & 0xff;
            if (hi == 0 && c >= 0x20 && c < 0x7f) {
                cur.append((char) c);
            } else {
                if (cur.length() >= 4) out.add(cur.toString());
                cur.setLength(0);
                if (out.size() >= MAX_STRINGS) return out;
            }
        }
        if (cur.length() >= 4) out.add(cur.toString());
        return out;
    }

    private byte[] readEntry(ZipFile zip, ZipEntry entry, int cap) throws Exception {
        if (entry.getSize() > cap) return null;
        try (InputStream in = zip.getInputStream(entry)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > cap) return null;
            }
            return out.toByteArray();
        }
    }
}

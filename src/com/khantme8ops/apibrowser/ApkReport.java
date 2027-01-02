package com.khantme8ops.apibrowser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Generates a compact, AI-readable Markdown report of an APK analysis.
 * Pure Java (no Android APIs) so it can be unit-tested on a JVM.
 * Secrets are always masked; no binary content is included.
 */
public class ApkReport {

    public static class Info {
        public String label = "", fileName = "";
    }

    private static final int MAX_LIST = 2000;
    private static final int MAX_ASSETS = 500;
    private static final int MAX_SECRETS = 200;
    private static final int MAX_STRINGS = 400;

    // ---------------- public entry ----------------

    public static String generate(File apk, ApkAnalyzer.Result r, Info info) {
        StringBuilder md = new StringBuilder();
        Manifest mf = new Manifest();
        List<String[]> files = new ArrayList<>(); // name, size
        List<String> assets = new ArrayList<>();
        Map<String, List<String>> nativeLibs = new TreeMap<>();
        Map<String, Integer> resSummary = new TreeMap<>();
        List<String> dexList = new ArrayList<>();
        List<String> certs = new ArrayList<>();
        String netConfig = null;
        Map<String, Integer> packages = new HashMap<>();
        int classCount = 0;
        Set<String> secrets = new LinkedHashSet<>();
        List<String> highlights = new ArrayList<>();
        long totalUncompressed = 0;

        try (ZipFile zip = new ZipFile(apk)) {
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                String name = e.getName();
                long size = Math.max(0, e.getSize());
                totalUncompressed += size;
                files.add(new String[]{name, String.valueOf(size)});
                String lower = name.toLowerCase(Locale.US);
                if (lower.matches("classes\\d*\\.dex")) dexList.add(name + " (" + human(size) + ")");
                if (name.startsWith("assets/")) assets.add(name + " (" + human(size) + ")");
                if (name.startsWith("lib/")) {
                    String[] parts = name.split("/");
                    if (parts.length >= 3)
                        nativeLibs.computeIfAbsent(parts[1], k -> new ArrayList<>())
                                .add(parts[parts.length - 1] + " (" + human(size) + ")");
                }
                if (name.startsWith("res/")) {
                    String[] parts = name.split("/");
                    if (parts.length >= 2) {
                        String kind = parts[1].replaceAll("-.*$", "");
                        resSummary.merge(kind, 1, Integer::sum);
                    }
                }
                try {
                    if (name.equals("AndroidManifest.xml") && size < 8 * 1024 * 1024) {
                        mf = parseManifest(readAll(zip, e));
                    } else if (lower.contains("network_security") || lower.contains("network-security")) {
                        byte[] d = readAll(zip, e);
                        netConfig = name + ": " + String.join(", ",
                                new LinkedHashSet<>(ApkAnalyzer.rawStrings(d)));
                        if (netConfig.length() > 2000) netConfig = netConfig.substring(0, 2000) + "…";
                    } else if (lower.matches("meta-inf/.*\\.(rsa|dsa|ec)")) {
                        certs.addAll(certsFromPkcs7(readAll(zip, e)));
                    } else if (lower.matches("classes\\d*\\.dex") && size < 128L * 1024 * 1024) {
                        byte[] dex = readAll(zip, e);
                        classCount += countDexClasses(dex, packages);
                        scanSecrets(ApkAnalyzer.parseDexStrings(dex), secrets, highlights);
                    } else if ((name.startsWith("assets/") || lower.endsWith(".json")
                            || lower.endsWith(".properties")) && size < 2 * 1024 * 1024) {
                        String text = new String(readAll(zip, e), StandardCharsets.UTF_8);
                        List<String> parts = new ArrayList<>();
                        for (String s : text.split("[\\s\"'<>]+")) parts.add(s);
                        scanSecrets(parts, secrets, highlights);
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        if (certs.isEmpty()) {
            try { certs.addAll(certsFromV2Block(apk)); } catch (Exception ignored) {}
        }
        Collections.sort(assets);
        Collections.sort(dexList);
        files.sort((a, b) -> Long.compare(Long.parseLong(b[1]), Long.parseLong(a[1])));

        String appName = !info.label.isEmpty() ? info.label
                : (!mf.label.isEmpty() && !mf.label.startsWith("@") ? mf.label
                : (!mf.pkg.isEmpty() ? mf.pkg : info.fileName));
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));

        md.append("# APK Analysis Report — ").append(appName).append("\n\n");
        md.append("> Generated by **API Browser** (on-device APK analyzer) on ")
          .append(fmt.format(new Date())).append(".\n")
          .append("> This file is a complete static analysis of an Android APK, exported so an AI assistant (Muse) can understand the app **without the APK file itself**. ")
          .append("It contains the manifest summary, permissions, components, signing certificate, file structure, every API endpoint/host/path found in code and assets (with the file each was found in), class package summary, and masked possible secrets. ")
          .append("No binary content and no full secrets are included. Endpoints marked *recovered* were hidden (encoded/obfuscated) in the APK. ")
          .append("Reconstructed endpoints are host+path pairs joined by the analyzer and may not all be real. ")
          .append("Please analyze: what this app does, which servers/APIs it talks to, how its API likely works, and anything notable or risky.\n\n");

        md.append("## 1. App identity\n\n");
        kv(md, "App label", appName);
        kv(md, "Package", mf.pkg);
        kv(md, "Version", mf.versionName + (mf.versionCode >= 0 ? " (versionCode " + mf.versionCode + ")" : ""));
        kv(md, "Min SDK", mf.minSdk >= 0 ? String.valueOf(mf.minSdk) : "");
        kv(md, "Target SDK", mf.targetSdk >= 0 ? String.valueOf(mf.targetSdk) : "");
        kv(md, "APK file", info.fileName);
        kv(md, "APK size", human(apk.length()) + " (" + apk.length() + " bytes)");
        kv(md, "Uncompressed size", human(totalUncompressed));
        kv(md, "Files inside", String.valueOf(files.size()));
        kv(md, "DEX files", dexList.isEmpty() ? "0" : dexList.size() + ": " + String.join(", ", dexList));
        kv(md, "Classes (dex types)", classCount > 0 ? String.valueOf(classCount) : "");
        kv(md, "Strings scanned", r == null ? "" : String.valueOf(r.stringsScanned));
        kv(md, "Application class", mf.applicationClass);
        kv(md, "Debuggable", mf.debuggable);
        kv(md, "Uses cleartext traffic", mf.cleartext);
        kv(md, "Allow backup", mf.allowBackup);
        md.append("\n");

        md.append("## 2. Signing certificate\n\n");
        if (certs.isEmpty()) md.append("- (could not read certificate)\n");
        else for (String c : certs) md.append("- ").append(c).append("\n");
        md.append("\n");

        section(md, "3. Permissions (" + mf.permissions.size() + ")", mf.permissions);
        section(md, "4. Activities (" + mf.activities.size() + ")", mf.activities);
        section(md, "5. Services (" + mf.services.size() + ")", mf.services);
        section(md, "6. Broadcast receivers (" + mf.receivers.size() + ")", mf.receivers);
        section(md, "7. Content providers (" + mf.providers.size() + ")", mf.providers);
        section(md, "8. Meta-data (" + mf.metaData.size() + ")", mf.metaData);
        section(md, "9. Intent actions / deep links (" + mf.actions.size() + ")", mf.actions);

        md.append("## 10. Network security config\n\n");
        md.append(netConfig == null ? "- (none found)\n" : "- " + netConfig + "\n");
        md.append("\n");

        // Endpoints grouped by domain
        List<String> endpoints = r == null ? new ArrayList<>() : r.endpoints;
        Map<String, List<String>> byDomain = new TreeMap<>();
        for (String ep : endpoints) {
            String host = hostOf(ep);
            byDomain.computeIfAbsent(host.isEmpty() ? "(unknown)" : host,
                    k -> new ArrayList<>()).add(ep);
        }
        md.append("## 11. API endpoints found (").append(endpoints.size())
          .append(") — grouped by domain\n\n");
        int shown = 0;
        for (Map.Entry<String, List<String>> g : byDomain.entrySet()) {
            md.append("### ").append(g.getKey()).append(" (").append(g.getValue().size()).append(")\n\n");
            for (String ep : g.getValue()) {
                if (shown++ >= MAX_LIST) break;
                md.append("- `").append(maskUrl(ep)).append("`");
                if (r != null) {
                    String src = r.sourceOf.get(ep);
                    if (src != null && !src.isEmpty()) md.append("  ← ").append(src);
                    if (r.recovered.contains(ep)) md.append("  *(recovered from hiding)*");
                }
                md.append("\n");
            }
            md.append("\n");
            if (shown >= MAX_LIST) break;
        }
        if (endpoints.size() > MAX_LIST)
            md.append("_…and ").append(endpoints.size() - MAX_LIST).append(" more endpoints (truncated)._\n\n");

        if (r != null) {
            section(md, "12. Reconstructed endpoints — host+path joined, may not all be real ("
                    + r.reconstructed.size() + ")", maskAll(r.reconstructed));
            section(md, "13. Hosts (" + r.hosts.size() + ")", r.hosts);
            section(md, "14. API path fragments (" + r.paths.size() + ")", r.paths);
        }

        md.append("## 15. Possible keys / tokens (masked)\n\n");
        if (secrets.isEmpty()) md.append("- (none found)\n");
        else {
            int n = 0;
            for (String s : secrets) {
                if (n++ >= MAX_SECRETS) break;
                md.append("- `").append(s).append("`\n");
            }
            if (secrets.size() > MAX_SECRETS)
                md.append("- _…and ").append(secrets.size() - MAX_SECRETS).append(" more (truncated)_\n");
        }
        md.append("\n");

        md.append("## 16. Class packages (top by class count)\n\n");
        List<Map.Entry<String, Integer>> pkgs = new ArrayList<>(packages.entrySet());
        pkgs.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        if (pkgs.isEmpty()) md.append("- (none)\n");
        for (int i = 0; i < Math.min(pkgs.size(), 120); i++)
            md.append("- `").append(pkgs.get(i).getKey()).append("` — ")
              .append(pkgs.get(i).getValue()).append(" classes\n");
        md.append("\n");

        section(md, "17. API-related string highlights (" + highlights.size() + ")",
                highlights.subList(0, Math.min(highlights.size(), MAX_STRINGS)));

        md.append("## 18. Native libraries\n\n");
        if (nativeLibs.isEmpty()) md.append("- (none)\n");
        for (Map.Entry<String, List<String>> e : nativeLibs.entrySet())
            md.append("- **").append(e.getKey()).append("**: ")
              .append(String.join(", ", e.getValue())).append("\n");
        md.append("\n");

        section(md, "19. Assets (" + assets.size() + ")",
                assets.subList(0, Math.min(assets.size(), MAX_ASSETS)));

        md.append("## 20. Resources summary\n\n");
        if (resSummary.isEmpty()) md.append("- (none)\n");
        for (Map.Entry<String, Integer> e : resSummary.entrySet())
            md.append("- res/").append(e.getKey()).append(": ").append(e.getValue()).append(" files\n");
        md.append("\n");

        md.append("## 21. Largest files inside APK (top 60)\n\n");
        for (int i = 0; i < Math.min(files.size(), 60); i++)
            md.append("- `").append(files.get(i)[0]).append("` — ")
              .append(human(Long.parseLong(files.get(i)[1]))).append("\n");
        md.append("\n");

        // Machine-readable JSON summary
        md.append("## 22. Machine-readable summary (JSON)\n\n```json\n");
        md.append(jsonSummary(appName, mf, apk, endpoints.size(),
                r == null ? 0 : r.hosts.size(), r == null ? 0 : r.paths.size(),
                dexList.size(), classCount, byDomain.keySet()));
        md.append("\n```\n\n");
        md.append("---\n*End of report. Generated by API Browser v1.6.2 — send this file to Muse instead of the APK.*\n");
        return md.toString();
    }

    /** Report from a saved History entry (endpoints only — APK no longer available). */
    public static String generateFromHistory(String label, String pkg, String ver,
                                             List<String[]> endpoints) {
        StringBuilder md = new StringBuilder();
        md.append("# APK Analysis Report — ").append(label).append("\n\n");
        md.append("> Generated by **API Browser** from a saved History record (the APK file itself was not re-analyzed, so this report contains the endpoints found earlier). ")
          .append("Please analyze which servers/APIs this app talks to and how its API likely works.\n\n");
        md.append("## App identity\n\n");
        kv(md, "App label", label);
        kv(md, "Package", pkg);
        kv(md, "Version", ver);
        md.append("\n## API endpoints found (").append(endpoints.size()).append(")\n\n");
        for (String[] e : endpoints) {
            md.append("- `").append(maskUrl(e[0])).append("`");
            if (e.length > 1 && !e[1].isEmpty()) md.append("  ← ").append(e[1]);
            md.append("\n");
        }
        md.append("\n---\n*End of report. Generated by API Browser v1.6.2.*\n");
        return md.toString();
    }

    public static String fileNameFor(String appName) {
        String base = appName == null ? "app" : appName.trim()
                .replaceAll("[^A-Za-z0-9._-]+", "-").replaceAll("^-+|-+$", "");
        if (base.isEmpty()) base = "app";
        if (base.length() > 60) base = base.substring(0, 60);
        return base + "-analysis-report.md";
    }

    // ---------------- masking / secrets ----------------

    static String mask(String v) {
        if (v == null) return "";
        if (v.length() <= 8) return v.substring(0, Math.min(2, v.length())) + "•••";
        return v.substring(0, 4) + "•••" + v.substring(v.length() - 4)
                + " (len " + v.length() + ")";
    }

    static String maskUrl(String url) {
        if (url == null) return "";
        return url.replaceAll("(?i)(key|token|secret|password|passwd|auth|api[-_]?key|access[-_]?token)=([^&#\\s]+)",
                "$1=•••");
    }

    private static List<String> maskAll(List<String> in) {
        List<String> out = new ArrayList<>();
        for (String s : in) out.add(maskUrl(s));
        return out;
    }

    private static final Pattern[] SECRET_RES = {
            Pattern.compile("AIza[0-9A-Za-z_\\-]{20,}"),
            Pattern.compile("sk-[A-Za-z0-9_\\-]{16,}"),
            Pattern.compile("gh[pousr]_[A-Za-z0-9]{20,}"),
            Pattern.compile("AKIA[0-9A-Z]{16}"),
            Pattern.compile("xox[baprs]-[A-Za-z0-9\\-]{10,}"),
            Pattern.compile("(?i)(api[_-]?key|apikey|secret|token|client[_-]?secret|access[_-]?key)\\s*[:=]\\s*[\"']?([A-Za-z0-9_\\-./+=]{12,})"),
            Pattern.compile("(?i)bearer\\s+([A-Za-z0-9_\\-.=]{16,})"),
    };
    private static final Pattern HIGHLIGHT_RE = Pattern.compile(
            "(?i)(authorization|content-type|application/json|user-agent|x-api|x-auth|graphql|websocket|wss://|socket\\.io|firebase|supabase|sentry|amplitude|mixpanel|onesignal|retrofit|okhttp|volley|grpc|protobuf)");

    private static void scanSecrets(List<String> strings, Set<String> secrets,
                                    List<String> highlights) {
        for (String s : strings) {
            if (s == null || s.length() < 6 || s.length() > 2048) continue;
            for (Pattern p : SECRET_RES) {
                Matcher m = p.matcher(s);
                while (m.find()) {
                    String val = m.groupCount() >= 2 && m.group(2) != null ? m.group(2)
                            : m.groupCount() >= 1 && m.group(1) != null
                            && p.pattern().contains("bearer") ? m.group(1) : m.group();
                    String kind = m.group().length() > val.length()
                            ? m.group().substring(0, m.group().indexOf(val)).trim() : "";
                    secrets.add((kind.isEmpty() ? "" : kind + " ") + mask(val));
                    if (secrets.size() >= MAX_SECRETS * 2) break;
                }
            }
            if (highlights.size() < MAX_STRINGS && s.length() <= 160
                    && HIGHLIGHT_RE.matcher(s).find()
                    && !highlights.contains(s)) {
                highlights.add(maskUrl(s));
            }
        }
    }

    // ---------------- dex classes ----------------

    private static int countDexClasses(byte[] dex, Map<String, Integer> packages) {
        try {
            if (dex.length < 0x70 || dex[0] != 'd') return 0;
            int typeSize = readIntLE(dex, 0x40);
            int typeOff = readIntLE(dex, 0x44);
            List<String> strings = ApkAnalyzer.parseDexStrings(dex);
            // parseDexStrings skips short strings, so index mapping is unreliable;
            // instead resolve descriptor strings directly.
            int strSize = readIntLE(dex, 0x38);
            int strOff = readIntLE(dex, 0x3C);
            if (typeSize <= 0 || typeOff <= 0 || typeOff + typeSize * 4 > dex.length) return 0;
            int count = 0;
            for (int i = 0; i < typeSize; i++) {
                int descIdx = readIntLE(dex, typeOff + i * 4);
                if (descIdx < 0 || descIdx >= strSize) continue;
                int off = readIntLE(dex, strOff + descIdx * 4);
                if (off < 0 || off >= dex.length) continue;
                int[] pos = {off};
                readUleb(dex, pos);
                String desc = readMutf8(dex, pos[0]);
                if (desc == null || !desc.startsWith("L") || !desc.endsWith(";")) continue;
                count++;
                String cls = desc.substring(1, desc.length() - 1).replace('/', '.');
                int dot = cls.lastIndexOf('.');
                String pkg = dot > 0 ? cls.substring(0, dot) : "(default)";
                // Roll up deep packages to first 3 segments for a compact summary.
                String[] seg = pkg.split("\\.");
                if (seg.length > 3) pkg = seg[0] + "." + seg[1] + "." + seg[2] + ".*";
                packages.merge(pkg, 1, Integer::sum);
            }
            return count;
        } catch (Exception e) {
            return 0;
        }
    }

    // ---------------- certificates ----------------

    private static List<String> certsFromPkcs7(byte[] data) {
        List<String> out = new ArrayList<>();
        try {
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            for (Certificate c : cf.generateCertificates(new ByteArrayInputStream(data)))
                if (c instanceof X509Certificate) out.add(describe((X509Certificate) c));
        } catch (Exception ignored) {}
        return out;
    }

    /** Parse APK Signature Scheme v2 block to extract signer certificates. */
    private static List<String> certsFromV2Block(File apk) throws Exception {
        List<String> out = new ArrayList<>();
        try (RandomAccessFile raf = new RandomAccessFile(apk, "r")) {
            long len = raf.length();
            // Find EOCD
            int tail = (int) Math.min(len, 65557);
            byte[] buf = new byte[tail];
            raf.seek(len - tail);
            raf.readFully(buf);
            int eocd = -1;
            for (int i = tail - 22; i >= 0; i--) {
                if (buf[i] == 0x50 && buf[i + 1] == 0x4b && buf[i + 2] == 0x05 && buf[i + 3] == 0x06) {
                    eocd = i; break;
                }
            }
            if (eocd < 0) return out;
            long cdOff = readIntLE(buf, eocd + 16) & 0xffffffffL;
            // Signing block footer: 8-byte size + magic "APK Sig Block 42"
            if (cdOff < 24) return out;
            byte[] footer = new byte[24];
            raf.seek(cdOff - 24);
            raf.readFully(footer);
            String magic = new String(footer, 8, 16, StandardCharsets.US_ASCII);
            if (!magic.equals("APK Sig Block 42")) return out;
            long blockSize = readLongLE(footer, 0);
            long blockStart = cdOff - blockSize - 8;
            if (blockStart < 0 || blockSize > 64 * 1024 * 1024) return out;
            byte[] block = new byte[(int) blockSize + 8];
            raf.seek(blockStart);
            raf.readFully(block);
            int pos = 8; // skip leading size
            int end = block.length - 24;
            while (pos + 12 <= end) {
                long pairLen = readLongLE(block, pos);
                if (pairLen < 4 || pos + 8 + pairLen > block.length) break;
                int id = readIntLE(block, pos + 8);
                if (id == 0x7109871a) { // v2
                    parseV2Signers(block, pos + 12, (int) (pos + 8 + pairLen), out);
                }
                pos += 8 + (int) pairLen;
            }
        }
        return out;
    }

    private static void parseV2Signers(byte[] b, int start, int end, List<String> out) {
        int[] p = {start};
        // Whole signer sequence may itself be length-prefixed.
        if (p[0] + 4 <= end && readIntLE(b, p[0]) == end - p[0] - 4) p[0] += 4;
        while (p[0] + 4 <= end) {
            int signerLen = readIntLE(b, p[0]); p[0] += 4;
            int signerEnd = Math.min(end, p[0] + signerLen);
            int[] q = {p[0]};
            // signed data (length-prefixed)
            if (q[0] + 4 > signerEnd) break;
            int sdLen = readIntLE(b, q[0]); q[0] += 4;
            int sdEnd = Math.min(signerEnd, q[0] + sdLen);
            // digests sequence
            skipLenPrefixed(b, q, sdEnd);
            // certificates sequence
            if (q[0] + 4 <= sdEnd) {
                int certsLen = readIntLE(b, q[0]); q[0] += 4;
                int certsEnd = Math.min(sdEnd, q[0] + certsLen);
                while (q[0] + 4 <= certsEnd) {
                    int cl = readIntLE(b, q[0]); q[0] += 4;
                    if (cl <= 0 || q[0] + cl > certsEnd) break;
                    try {
                        CertificateFactory cf = CertificateFactory.getInstance("X.509");
                        Certificate c = cf.generateCertificate(
                                new ByteArrayInputStream(b, q[0], cl));
                        if (c instanceof X509Certificate)
                            out.add(describe((X509Certificate) c));
                    } catch (Exception ignored) {}
                    q[0] += cl;
                }
            }
            p[0] = signerEnd;
        }
    }

    private static void skipLenPrefixed(byte[] b, int[] p, int end) {
        if (p[0] + 4 > end) return;
        int l = readIntLE(b, p[0]);
        p[0] += 4 + Math.max(0, l);
    }

    private static String describe(X509Certificate c) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] fp = md.digest(c.getEncoded());
        StringBuilder hex = new StringBuilder();
        for (int i = 0; i < fp.length; i++) {
            if (i > 0) hex.append(':');
            hex.append(String.format(Locale.US, "%02X", fp[i]));
        }
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        return "Subject: " + c.getSubjectX500Principal().getName()
                + " | Issuer: " + c.getIssuerX500Principal().getName()
                + " | Serial: " + c.getSerialNumber().toString(16)
                + " | Valid: " + f.format(c.getNotBefore()) + " → " + f.format(c.getNotAfter())
                + " | SHA-256: " + hex;
    }

    // ---------------- binary AndroidManifest.xml (AXML) ----------------

    static class Manifest {
        String pkg = "", versionName = "", label = "", applicationClass = "";
        String debuggable = "", cleartext = "", allowBackup = "";
        long versionCode = -1;
        int minSdk = -1, targetSdk = -1;
        final List<String> permissions = new ArrayList<>();
        final List<String> activities = new ArrayList<>();
        final List<String> services = new ArrayList<>();
        final List<String> receivers = new ArrayList<>();
        final List<String> providers = new ArrayList<>();
        final List<String> metaData = new ArrayList<>();
        final List<String> actions = new ArrayList<>();
    }

    static Manifest parseManifest(byte[] data) {
        Manifest mf = new Manifest();
        try {
            if (data.length < 8 || readShortLE(data, 0) != 0x0003) return mf;
            List<String> pool = new ArrayList<>();
            int pos = 8;
            String currentComponent = null;
            List<String> currentList = null;
            while (pos + 8 <= data.length) {
                int type = readShortLE(data, pos);
                int headerSize = readShortLE(data, pos + 2);
                int size = readIntLE(data, pos + 4);
                if (size < 8 || pos + size > data.length + 8) break;
                if (type == 0x0001) { // string pool
                    pool = parseStringPool(data, pos, headerSize);
                } else if (type == 0x0102) { // start element
                    int nameIdx = readIntLE(data, pos + 20);
                    String el = str(pool, nameIdx);
                    int attrStart = readShortLE(data, pos + 24);
                    int attrSize = readShortLE(data, pos + 26);
                    int attrCount = readShortLE(data, pos + 28);
                    Map<String, String> attrs = new LinkedHashMap<>();
                    for (int i = 0; i < attrCount; i++) {
                        int a = pos + 16 + attrStart + i * attrSize;
                        if (a + 20 > data.length) break;
                        String an = str(pool, readIntLE(data, a + 4));
                        int rawIdx = readIntLE(data, a + 8);
                        int dataType = data[a + 15] & 0xff;
                        int val = readIntLE(data, a + 16);
                        String av;
                        if (rawIdx >= 0) av = str(pool, rawIdx);
                        else if (dataType == 0x03) av = str(pool, val);
                        else if (dataType == 0x12) av = val != 0 ? "true" : "false";
                        else if (dataType == 0x10) av = String.valueOf(val);
                        else if (dataType == 0x01) av = "@" + Integer.toHexString(val);
                        else av = String.valueOf(val);
                        if (!an.isEmpty()) attrs.put(an, av);
                    }
                    switch (el) {
                        case "manifest":
                            mf.pkg = get(attrs, "package");
                            mf.versionName = get(attrs, "versionName");
                            mf.versionCode = parseLong(get(attrs, "versionCode"), -1);
                            break;
                        case "uses-sdk":
                            mf.minSdk = (int) parseLong(get(attrs, "minSdkVersion"), -1);
                            mf.targetSdk = (int) parseLong(get(attrs, "targetSdkVersion"), -1);
                            break;
                        case "uses-permission":
                        case "uses-permission-sdk-23":
                            addUnique(mf.permissions, get(attrs, "name"));
                            break;
                        case "application":
                            mf.label = get(attrs, "label");
                            mf.applicationClass = get(attrs, "name");
                            mf.debuggable = get(attrs, "debuggable");
                            mf.cleartext = get(attrs, "usesCleartextTraffic");
                            mf.allowBackup = get(attrs, "allowBackup");
                            break;
                        case "activity":
                        case "activity-alias":
                            currentList = mf.activities;
                            currentComponent = compLine(attrs);
                            mf.activities.add(currentComponent);
                            break;
                        case "service":
                            currentList = mf.services;
                            currentComponent = compLine(attrs);
                            mf.services.add(currentComponent);
                            break;
                        case "receiver":
                            currentList = mf.receivers;
                            currentComponent = compLine(attrs);
                            mf.receivers.add(currentComponent);
                            break;
                        case "provider":
                            currentList = mf.providers;
                            String auth = get(attrs, "authorities");
                            currentComponent = compLine(attrs)
                                    + (auth.isEmpty() ? "" : " authorities=" + auth);
                            mf.providers.add(currentComponent);
                            break;
                        case "meta-data": {
                            String n = get(attrs, "name");
                            String v = get(attrs, "value");
                            if (v.isEmpty()) v = get(attrs, "resource");
                            if (!n.isEmpty())
                                mf.metaData.add(n + " = " + maskMetaValue(n, v));
                            break;
                        }
                        case "action":
                            addUnique(mf.actions, get(attrs, "name"));
                            break;
                        case "data": {
                            String scheme = get(attrs, "scheme");
                            String host = get(attrs, "host");
                            String path = get(attrs, "pathPrefix");
                            if (path.isEmpty()) path = get(attrs, "path");
                            if (!scheme.isEmpty() || !host.isEmpty())
                                addUnique(mf.actions, "deep-link: " + scheme + "://"
                                        + host + path);
                            break;
                        }
                        default:
                            break;
                    }
                } else if (type == 0x0103) { // end element
                    String el = str(pool, readIntLE(data, pos + 20));
                    if (el.equals("activity") || el.equals("service")
                            || el.equals("receiver") || el.equals("provider")
                            || el.equals("activity-alias")) {
                        currentComponent = null;
                        currentList = null;
                    }
                }
                pos += size;
            }
        } catch (Exception ignored) {}
        return mf;
    }

    private static String compLine(Map<String, String> attrs) {
        String name = get(attrs, "name");
        String exported = get(attrs, "exported");
        String perm = get(attrs, "permission");
        StringBuilder sb = new StringBuilder(name);
        if (!exported.isEmpty()) sb.append(" exported=").append(exported);
        if (!perm.isEmpty()) sb.append(" permission=").append(perm);
        return sb.toString();
    }

    private static String maskMetaValue(String name, String value) {
        String n = name.toLowerCase(Locale.US);
        if ((n.contains("key") || n.contains("secret") || n.contains("token"))
                && value.length() > 12) return mask(value);
        return value;
    }

    private static List<String> parseStringPool(byte[] data, int pos, int headerSize) {
        List<String> out = new ArrayList<>();
        try {
            int count = readIntLE(data, pos + 8);
            int flags = readIntLE(data, pos + 16);
            int stringsStart = readIntLE(data, pos + 20);
            boolean utf8 = (flags & 0x100) != 0;
            for (int i = 0; i < count; i++) {
                int off = readIntLE(data, pos + headerSize + i * 4);
                int p = pos + stringsStart + off;
                if (p < 0 || p >= data.length) { out.add(""); continue; }
                if (utf8) {
                    int[] q = {p};
                    readLen8(data, q); // utf16 length
                    int len = readLen8(data, q);
                    int start = q[0];
                    int end = Math.min(data.length, start + len);
                    out.add(new String(data, start, Math.max(0, end - start),
                            StandardCharsets.UTF_8));
                } else {
                    int len = readShortLE(data, p);
                    int start = p + 2;
                    if ((len & 0x8000) != 0) {
                        len = ((len & 0x7fff) << 16) | readShortLE(data, p + 2);
                        start = p + 4;
                    }
                    int bytes = Math.min(len * 2, Math.max(0, data.length - start));
                    out.add(new String(data, start, bytes, StandardCharsets.UTF_16LE));
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static int readLen8(byte[] d, int[] p) {
        int v = d[p[0]++] & 0xff;
        if ((v & 0x80) != 0) v = ((v & 0x7f) << 8) | (d[p[0]++] & 0xff);
        return v;
    }

    // ---------------- helpers ----------------

    private static String jsonSummary(String app, Manifest mf, File apk, int endpoints,
                                      int hosts, int paths, int dex, int classes,
                                      Set<String> domains) {
        StringBuilder j = new StringBuilder();
        j.append("{\n");
        j.append("  \"app\": \"").append(esc(app)).append("\",\n");
        j.append("  \"package\": \"").append(esc(mf.pkg)).append("\",\n");
        j.append("  \"versionName\": \"").append(esc(mf.versionName)).append("\",\n");
        j.append("  \"versionCode\": ").append(mf.versionCode).append(",\n");
        j.append("  \"minSdk\": ").append(mf.minSdk).append(",\n");
        j.append("  \"targetSdk\": ").append(mf.targetSdk).append(",\n");
        j.append("  \"apkSizeBytes\": ").append(apk.length()).append(",\n");
        j.append("  \"dexFiles\": ").append(dex).append(",\n");
        j.append("  \"classes\": ").append(classes).append(",\n");
        j.append("  \"permissions\": ").append(mf.permissions.size()).append(",\n");
        j.append("  \"activities\": ").append(mf.activities.size()).append(",\n");
        j.append("  \"services\": ").append(mf.services.size()).append(",\n");
        j.append("  \"receivers\": ").append(mf.receivers.size()).append(",\n");
        j.append("  \"providers\": ").append(mf.providers.size()).append(",\n");
        j.append("  \"endpoints\": ").append(endpoints).append(",\n");
        j.append("  \"hosts\": ").append(hosts).append(",\n");
        j.append("  \"pathFragments\": ").append(paths).append(",\n");
        j.append("  \"domains\": [");
        int i = 0;
        for (String d : domains) {
            if (i++ > 0) j.append(", ");
            j.append("\"").append(esc(d)).append("\"");
            if (i >= 200) break;
        }
        j.append("]\n}");
        return j.toString();
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "");
    }

    private static void kv(StringBuilder md, String k, String v) {
        if (v != null && !v.isEmpty())
            md.append("- **").append(k).append(":** ").append(v).append("\n");
    }

    private static void section(StringBuilder md, String title, List<String> items) {
        md.append("## ").append(title).append("\n\n");
        if (items.isEmpty()) md.append("- (none)\n");
        else for (String s : items) md.append("- `").append(s).append("`\n");
        md.append("\n");
    }

    private static String hostOf(String url) {
        try {
            int i = url.indexOf("://");
            if (i < 0) return "";
            String rest = url.substring(i + 3);
            int slash = rest.length();
            for (char c : new char[]{'/', '?', '#'}) {
                int idx = rest.indexOf(c);
                if (idx >= 0) slash = Math.min(slash, idx);
            }
            String h = rest.substring(0, slash);
            int colon = h.indexOf(':');
            return (colon >= 0 ? h.substring(0, colon) : h).toLowerCase(Locale.US);
        } catch (Exception e) { return ""; }
    }

    static String human(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024)
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        if (bytes < 1024L * 1024 * 1024)
            return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024));
        return String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024));
    }

    private static byte[] readAll(ZipFile zip, ZipEntry e) throws Exception {
        try (InputStream in = zip.getInputStream(e)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static String get(Map<String, String> m, String k) {
        String v = m.get(k);
        return v == null ? "" : v;
    }

    private static void addUnique(List<String> list, String v) {
        if (v != null && !v.isEmpty() && !list.contains(v)) list.add(v);
    }

    private static long parseLong(String s, long def) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return def; }
    }

    private static String str(List<String> pool, int idx) {
        return idx >= 0 && idx < pool.size() ? pool.get(idx) : "";
    }

    private static int readShortLE(byte[] b, int off) {
        return (b[off] & 0xff) | ((b[off + 1] & 0xff) << 8);
    }

    private static int readIntLE(byte[] b, int off) {
        return (b[off] & 0xff) | ((b[off + 1] & 0xff) << 8)
                | ((b[off + 2] & 0xff) << 16) | ((b[off + 3] & 0xff) << 24);
    }

    private static long readLongLE(byte[] b, int off) {
        long v = 0;
        for (int i = 7; i >= 0; i--) v = (v << 8) | (b[off + i] & 0xffL);
        return v;
    }

    private static void readUleb(byte[] b, int[] pos) {
        int shift = 0;
        while (pos[0] < b.length) {
            int cur = b[pos[0]++] & 0xff;
            if ((cur & 0x80) == 0) break;
            shift += 7;
            if (shift > 28) break;
        }
    }

    private static String readMutf8(byte[] b, int pos) {
        StringBuilder sb = new StringBuilder();
        int i = pos;
        while (i < b.length) {
            int c = b[i] & 0xff;
            if (c == 0) break;
            if (c < 0x80) { sb.append((char) c); i += 1; }
            else if ((c & 0xe0) == 0xc0 && i + 1 < b.length) {
                sb.append((char) (((c & 0x1f) << 6) | (b[i + 1] & 0x3f))); i += 2;
            } else if ((c & 0xf0) == 0xe0 && i + 2 < b.length) {
                sb.append((char) (((c & 0x0f) << 12)
                        | ((b[i + 1] & 0x3f) << 6) | (b[i + 2] & 0x3f))); i += 3;
            } else break;
            if (sb.length() > 8192) break;
        }
        return sb.toString();
    }
}

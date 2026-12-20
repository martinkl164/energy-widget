package cz.hdo.widget;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Odkazy na projekt a zjištění, jestli na GitHubu nevyšla novější verze. */
public final class UpdateCheck {

    public static final String PROJECT_URL = "https://martinkl164.github.io/energy-widget/";
    public static final String LATEST_URL = "https://github.com/martinkl164/energy-widget/releases/latest";
    public static final String APK_URL = LATEST_URL + "/download/hdo-widget.apk";

    /** Kontrolovat nejvýš jednou za den. */
    static final long CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000;

    /** Verze X.Y.Z, každá část 0–99, stejně jako v app/build.gradle. */
    private static final String VERSION_PATTERN = "(0|[1-9]\\d?)\\.(0|[1-9]\\d?)\\.(0|[1-9]\\d?)";
    private static final Pattern VERSION_EXACT = Pattern.compile("^" + VERSION_PATTERN + "$");
    private static final Pattern TAG_IN_LOCATION = Pattern.compile("/releases/tag/v(" + VERSION_PATTERN + ")$");

    private static final int TIMEOUT_MS = 10_000;

    private UpdateCheck() {}

    /** Z adresy „…/releases/tag/v1.3.0“ vrátí „1.3.0“; jinak (bez tagu, s příponou) null. */
    static String tagFromLocation(String location) {
        if (location == null) return null;
        Matcher m = TAG_IN_LOCATION.matcher(location.trim());
        return m.find() ? m.group(1) : null;
    }

    /** True, jen když jsou obě verze přesně X.Y.Z a latest je vyšší (1.10.0 > 1.9.0). */
    static boolean isNewer(String latest, String current) {
        long latestCode = versionCode(latest), currentCode = versionCode(current);
        return latestCode >= 0 && currentCode >= 0 && latestCode > currentCode;
    }

    /** X*10000 + Y*100 + Z jako versionCode v build.gradle; -1 pro cokoli jiného (např. 0.0.0-dev). */
    private static long versionCode(String version) {
        if (version == null) return -1;
        Matcher m = VERSION_EXACT.matcher(version);
        if (!m.matches()) return -1;
        return Integer.parseInt(m.group(1)) * 10000L
                + Integer.parseInt(m.group(2)) * 100L
                + Integer.parseInt(m.group(3));
    }

    /** Kontrolovat, když se ještě nekontrolovalo, uplynulo 24 h, nebo se hodiny posunuly zpět. */
    static boolean shouldCheck(long lastCheckedMs, long nowMs) {
        return lastCheckedMs <= 0
                || lastCheckedMs > nowMs
                || nowMs - lastCheckedMs >= CHECK_INTERVAL_MS;
    }

    /**
     * Nejnovější vydaná verze podle přesměrování stránky „releases/latest“ na její tag.
     * Vrátí null, když tag nejde přečíst; IOException při chybě sítě nebo jiné odpovědi.
     */
    static String fetchLatestVersion() throws IOException {
        HttpURLConnection conn = (HttpURLConnection) URI.create(LATEST_URL).toURL().openConnection();
        try {
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "hdo-widget");
            int status = conn.getResponseCode();
            if (status < 300 || status >= 400) {
                throw new IOException("HTTP " + status);
            }
            return tagFromLocation(conn.getHeaderField("Location"));
        } finally {
            conn.disconnect();
        }
    }
}

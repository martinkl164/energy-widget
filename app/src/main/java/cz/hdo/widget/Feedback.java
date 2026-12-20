package cz.hdo.widget;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * E-mail se zpětnou vazbou, předvyplněný verzí aplikace, Androidu a telefonem.
 * Nikdy se do něj nedává EAN ani nic z ČEZ; co napíše uživatel, je jeho věc.
 */
public final class Feedback {

    static final String EMAIL = "support@hopsell.app";

    private Feedback() {}

    /** Předmět, např. „HDO widget 1.3.0: chyba nebo nápad“; bez verze jen „HDO widget: …“. */
    static String subject(String appVersion) {
        String version = isBlank(appVersion) ? "" : " " + appVersion.trim();
        return "HDO widget" + version + ": chyba nebo nápad";
    }

    /** Prázdné místo na zprávu a pod ním údaje o telefonu; prázdné hodnoty vynechá. */
    static String body(String appVersion, String android, String device) {
        StringBuilder body = new StringBuilder("\n\n\n-- Údaje pro autora, můžete je nechat --\n");
        appendLine(body, "Verze aplikace", appVersion);
        appendLine(body, "Android", android);
        appendLine(body, "Telefon", device);
        return body.toString();
    }

    /** Adresa mailto: s předmětem a textem, pro e-mailové aplikace, které čtou jen ji. */
    static String mailto(String subject, String body) {
        return "mailto:" + EMAIL + "?subject=" + encode(subject) + "&body=" + encode(body);
    }

    private static void appendLine(StringBuilder body, String label, String value) {
        if (isBlank(value)) return;
        body.append(label).append(": ").append(value.trim()).append('\n');
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /** Mezera jako %20, ne „+“, které by e-mailová aplikace nechala v textu. */
    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e); // UTF-8 je vždy k dispozici
        }
    }
}

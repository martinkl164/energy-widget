package cz.hdo.widget;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.CookieManager;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Veřejné „Časy spínání HDO“ ČEZ Distribuce (to samé, co web
 * dip.cezdistribuce.cz). ČEZ vyžaduje u každého dotazu opsat CAPTCHA,
 * proto jedna instance = jedna relace (cookies): nejdřív {@link #fetchCaptcha()},
 * pak {@link #fetchRows}. Volat mimo hlavní vlákno.
 */
public final class CezApi {

    private static final String BASE = "https://dip.cezdistribuce.cz/irj/portal/anonymous/";
    private static final String CAPTCHA_URL = BASE + "captcha";
    private static final String SIGNALS_URL = BASE + "casy-spinani?path=switch-times/signals";
    // Portál bez prohlížečového User-Agentu odpoví HTML „iView is not compatible with your browser“.
    private static final String BROWSER_USER_AGENT = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36";

    private static final String MSG_BAD_CAPTCHA = "Kód z obrázku nesouhlasí. Opište prosím nový.";
    private static final String MSG_BAD_REQUEST = "ČEZ dotaz odmítl. Zkontrolujte EAN a opište nový kód.";

    /** Chyba, kterou hlásí ČEZ (text je určený uživateli). */
    public static final class CezException extends Exception {
        CezException(String message) {
            super(message);
        }
    }

    private final CookieManager cookies = new CookieManager();

    public Bitmap fetchCaptcha() throws IOException {
        URL url = new URL(CAPTCHA_URL + "?t=" + System.currentTimeMillis());
        HttpURLConnection c = open(url);
        c.setRequestProperty("Accept", "image/png,image/*,*/*");
        try {
            int code = c.getResponseCode();
            cookies.put(toUri(url), c.getHeaderFields());
            byte[] body = readAll(c.getInputStream());
            Bitmap bmp = BitmapFactory.decodeByteArray(body, 0, body.length);
            if (code != 200 || bmp == null) {
                throw new IOException("ČEZ nevrátil obrázek s kódem (HTTP " + code + ").");
            }
            return bmp;
        } finally {
            c.disconnect();
        }
    }

    /** Časy NT pro EAN na zhruba týden dopředu, pro všechny signály odběrného místa. */
    public List<SignalRow> fetchRows(String ean, String captcha) throws IOException, CezException {
        URL url = new URL(SIGNALS_URL);
        HttpURLConnection c = open(url);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Accept", "application/json, text/plain, */*");
        c.setRequestProperty("Content-Type", "application/json");
        List<String> cookie = cookies.get(toUri(url), Collections.emptyMap()).get("Cookie");
        if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", String.join("; ", cookie));

        try {
            JSONObject req = new JSONObject().put("ean", ean).put("captcha", captcha);
            try (OutputStream os = c.getOutputStream()) {
                os.write(req.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = in == null ? "" : new String(readAll(in), StandardCharsets.UTF_8);

            JSONObject json;
            try {
                json = new JSONObject(text);
            } catch (JSONException e) {
                throw new CezException("ČEZ vrátil nečekanou odpověď (HTTP " + code + ").");
            }

            String errorText = null;
            JSONArray flash = json.optJSONArray("flashMessages");
            if (flash != null) {
                for (int i = 0; i < flash.length(); i++) {
                    JSONObject m = flash.optJSONObject(i);
                    if (m == null) continue;
                    if (m.optString("key").startsWith("CPT")) throw new CezException(MSG_BAD_CAPTCHA);
                    if ("ERROR".equals(m.optString("type")) && errorText == null) {
                        errorText = m.optString("text", null);
                    }
                }
            }
            if (code != 200) {
                if (errorText != null) throw new CezException(errorText);
                // 400 bez vysvětlení: ČEZ tak odmítá špatný kód i nesmyslný EAN, nedá se rozlišit.
                throw new CezException(code == 400 ? MSG_BAD_REQUEST : "ČEZ vrátil chybu HTTP " + code + ".");
            }

            List<SignalRow> rows = parseRows(signalsArray(json));
            if (rows.isEmpty()) {
                throw new CezException(errorText != null ? errorText
                        : "Pro tento EAN ČEZ nevrátil žádné časy HDO. Zkontrolujte EAN.");
            }
            return rows;
        } catch (JSONException e) {
            throw new IOException(e);
        } finally {
            c.disconnect();
        }
    }

    /** Pole "signals" z odpovědi: {"data":{"signals":[…]}} nebo {"data":{"data":{"signals":[…]}}}. */
    private static JSONArray signalsArray(JSONObject response) {
        JSONObject data = response.optJSONObject("data");
        if (data == null) return null;
        JSONArray signals = data.optJSONArray("signals");
        if (signals != null) return signals;
        JSONObject inner = data.optJSONObject("data");
        return inner == null ? null : inner.optJSONArray("signals");
    }

    /** Řádky {signal, datum, casy}; řádky s nečitelným datem přeskočí. */
    static List<SignalRow> parseRows(JSONArray signals) {
        List<SignalRow> rows = new ArrayList<>();
        if (signals == null) return rows;
        for (int i = 0; i < signals.length(); i++) {
            JSONObject o = signals.optJSONObject(i);
            if (o == null) continue;
            try {
                rows.add(new SignalRow(o.optString("signal", ""),
                        HdoSchedule.parseDate(o.optString("datum", "")),
                        o.optString("casy", "")));
            } catch (RuntimeException ignored) {
                // nečitelné datum
            }
        }
        return rows;
    }

    private static HttpURLConnection open(URL url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", BROWSER_USER_AGENT);
        return c;
    }

    private static URI toUri(URL url) throws IOException {
        try {
            return url.toURI();
        } catch (java.net.URISyntaxException e) {
            throw new IOException(e);
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
}

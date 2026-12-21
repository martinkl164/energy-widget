package cz.hdo.widget;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/**
 * Přečtená odpověď ČEZ na dotaz na časy HDO: buď řádky signálů, nebo typovaná chyba
 * s českým textem, který aplikace ukáže uživateli. Čistá logika bez sítě a bez Androidu
 * ({@link CezApi} jen stáhne kód a tělo a předá je sem).
 */
final class CezResponse {

    /** Druh chyby; text je vždy v {@link #errorMessage}. */
    enum ErrorKind {
        /** Špatně opsaný kód z obrázku. */
        BAD_CAPTCHA,
        /** ČEZ vrátil chybový stav se svou vlastní hláškou. */
        CEZ_MESSAGE,
        /** Stav 400 bez vysvětlení. */
        BAD_REQUEST,
        /** Jiný chybový stav bez vysvětlení. */
        HTTP_ERROR,
        /** Tělo není JSON (např. HTML stránka portálu). */
        UNEXPECTED_BODY,
        /** Odpověď bez použitelných řádků. */
        NO_ROWS
    }

    static final String MSG_BAD_CAPTCHA = "Kód z obrázku nesouhlasí. Opište prosím nový.";
    static final String MSG_BAD_REQUEST = "ČEZ dotaz odmítl. Zkontrolujte EAN a opište nový kód.";
    static final String MSG_NO_ROWS = "Pro tento EAN ČEZ nevrátil žádné časy HDO. Zkontrolujte EAN.";

    /** Řádky při úspěchu, jinak null. */
    final List<SignalRow> rows;
    /** Druh chyby, při úspěchu null. */
    final ErrorKind errorKind;
    /** Text chyby pro uživatele, při úspěchu null. */
    final String errorMessage;

    private CezResponse(List<SignalRow> rows, ErrorKind errorKind, String errorMessage) {
        this.rows = rows;
        this.errorKind = errorKind;
        this.errorMessage = errorMessage;
    }

    boolean isOk() {
        return rows != null;
    }

    private static CezResponse error(ErrorKind kind, String message) {
        return new CezResponse(null, kind, message);
    }

    /** Přečte odpověď podle stavového kódu HTTP a těla (null se bere jako prázdné tělo). */
    static CezResponse parse(int httpCode, String body) {
        JSONObject json;
        try {
            json = new JSONObject(body == null ? "" : body);
        } catch (JSONException e) {
            return error(ErrorKind.UNEXPECTED_BODY, "ČEZ vrátil nečekanou odpověď (HTTP " + httpCode + ").");
        }

        String errorText = null;
        JSONArray flash = json.optJSONArray("flashMessages");
        if (flash != null) {
            for (int i = 0; i < flash.length(); i++) {
                JSONObject m = flash.optJSONObject(i);
                if (m == null) continue;
                if (m.optString("key").startsWith("CPT")) return error(ErrorKind.BAD_CAPTCHA, MSG_BAD_CAPTCHA);
                if ("ERROR".equals(m.optString("type")) && errorText == null) {
                    errorText = m.optString("text", null);
                }
            }
        }
        if (httpCode != 200) {
            if (errorText != null) return error(ErrorKind.CEZ_MESSAGE, errorText);
            // 400 bez vysvětlení: ČEZ tak odmítá špatný kód i nesmyslný EAN, nedá se rozlišit.
            return httpCode == 400
                    ? error(ErrorKind.BAD_REQUEST, MSG_BAD_REQUEST)
                    : error(ErrorKind.HTTP_ERROR, "ČEZ vrátil chybu HTTP " + httpCode + ".");
        }

        List<SignalRow> rows = SignalRow.listFromJson(signalsArray(json));
        if (rows.isEmpty()) {
            return error(ErrorKind.NO_ROWS, errorText != null ? errorText : MSG_NO_ROWS);
        }
        return new CezResponse(rows, null, null);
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
}

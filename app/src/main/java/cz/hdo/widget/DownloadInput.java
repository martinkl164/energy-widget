package cz.hdo.widget;

/**
 * Kontrola vstupu před stažením časů: EAN (18 číslic) a opsaný kód z obrázku.
 * Čistá funkce, kterou volá obrazovka; chybu vrací jako hotový český text.
 */
final class DownloadInput {
    static final String MSG_BAD_EAN = "EAN má 18 číslic a začíná 8591824… Najdete ho na faktuře nebo ve smlouvě.";
    static final String MSG_NO_CODE = "Opište kód z obrázku.";

    /** Upravený EAN (bez mezer) a kód; při chybě null. */
    final String ean;
    final String captcha;
    /** Text chyby pro uživatele; při platném vstupu null. */
    final String error;

    private DownloadInput(String ean, String captcha, String error) {
        this.ean = ean;
        this.captcha = captcha;
        this.error = error;
    }

    boolean isValid() {
        return error == null;
    }

    /** Nejdřív se kontroluje EAN, potom kód. */
    static DownloadInput check(String rawEan, String rawCode) {
        String ean = (rawEan == null ? "" : rawEan).replaceAll("\\s", "");
        String code = (rawCode == null ? "" : rawCode).trim();
        if (!ean.matches("\\d{18}")) return new DownloadInput(null, null, MSG_BAD_EAN);
        if (code.isEmpty()) return new DownloadInput(null, null, MSG_NO_CODE);
        return new DownloadInput(ean, code, null);
    }
}

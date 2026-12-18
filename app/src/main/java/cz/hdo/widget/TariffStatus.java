package cz.hdo.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Stav tarifu v jednom okamžiku. Počítá se na jednom místě pro widget i aplikaci. */
final class TariffStatus {

    enum Kind { NO_DATA, EXPIRED, LOW, HIGH }

    final Kind kind;
    /** "do 15:00", "NT od 13:00", "do půlnoci (dál chybí data)"; prázdné pro NO_DATA a EXPIRED. */
    final String detail;
    /** Kdy widget překreslit: přepnutí tarifu nebo nejbližší půlnoc, co nastane dřív. null pro NO_DATA a EXPIRED. */
    final LocalDateTime nextRedraw;
    /** Data končí dnes nebo zítra – je čas je obnovit. */
    final boolean expiringSoon;
    /** Poslední den stažených dat; null pro NO_DATA. */
    final LocalDate lastDate;

    private TariffStatus(Kind kind, String detail, LocalDateTime nextRedraw, boolean expiringSoon, LocalDate lastDate) {
        this.kind = kind;
        this.detail = detail;
        this.nextRedraw = nextRedraw;
        this.expiringSoon = expiringSoon;
        this.lastDate = lastDate;
    }

    static TariffStatus of(HdoSchedule s, LocalDateTime now) {
        if (s == null) return new TariffStatus(Kind.NO_DATA, "", null, false, null);
        LocalDate today = now.toLocalDate();
        if (!s.hasData(today)) return new TariffStatus(Kind.EXPIRED, "", null, true, s.lastDate());

        boolean low = s.isLow(now);
        LocalDateTime next = s.nextSwitch(now);
        String detail;
        LocalDateTime changeAt;
        if (next != null) {
            detail = (low ? "do " : "NT od ") + HdoFormat.when(now, next);
            changeAt = next;
        } else {
            LocalDateTime end = s.dataEnd(now);
            detail = (low ? "do " : "bez NT do ") + HdoFormat.when(now, end) + " (dál chybí data)";
            changeAt = end;
        }
        LocalDateTime midnight = today.plusDays(1).atStartOfDay();
        LocalDateTime redraw = changeAt.isBefore(midnight) ? changeAt : midnight;
        boolean expiring = !s.lastDate().isAfter(today.plusDays(1));
        return new TariffStatus(low ? Kind.LOW : Kind.HIGH, detail, redraw, expiring, s.lastDate());
    }

    boolean hasToday() {
        return kind == Kind.LOW || kind == Kind.HIGH;
    }
}

package cz.hdo.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Stav tarifu v jednom okamžiku. Počítá se na jednom místě pro widget i aplikaci. */
final class TariffStatus {

    /** MISSING_TODAY: pro dnešek ČEZ časy nedal, ale pro některý další den ano. */
    enum Kind { NO_DATA, EXPIRED, MISSING_TODAY, LOW, HIGH }

    final Kind kind;
    /** "do 15:00", "NT od 13:00", "do půlnoci (dál chybí data)"; prázdné bez dnešních dat. */
    final String detail;
    /**
     * Kdy widget překreslit: přepnutí tarifu nebo nejbližší půlnoc, co nastane dřív.
     * Pro MISSING_TODAY nejbližší půlnoc; null pro NO_DATA a EXPIRED.
     */
    final LocalDateTime nextRedraw;
    /** Na zítřek data nejsou (konec stažených dat nebo chybějící den) – je čas je obnovit. */
    final boolean expiringSoon;
    /** LOW/HIGH: kdy se tarif přepne, nebo kdy dojdou data (viz {@link #switches}); jinak null. */
    final LocalDateTime changeAt;
    /** changeAt je přepnutí tarifu (false: konec dat, tarif se do té doby nemění). */
    final boolean switches;

    private TariffStatus(Kind kind, String detail, LocalDateTime nextRedraw, boolean expiringSoon,
                         LocalDateTime changeAt, boolean switches) {
        this.kind = kind;
        this.detail = detail;
        this.nextRedraw = nextRedraw;
        this.expiringSoon = expiringSoon;
        this.changeAt = changeAt;
        this.switches = switches;
    }

    static TariffStatus of(HdoSchedule s, LocalDateTime now) {
        if (s == null) return new TariffStatus(Kind.NO_DATA, "", null, false, null, false);
        LocalDate today = now.toLocalDate();
        LocalDateTime midnight = today.plusDays(1).atStartOfDay();
        if (!s.hasData(today)) {
            return s.lastDate().isAfter(today)
                    ? new TariffStatus(Kind.MISSING_TODAY, "", midnight, true, null, false)
                    : new TariffStatus(Kind.EXPIRED, "", null, true, null, false);
        }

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
        LocalDateTime redraw = changeAt.isBefore(midnight) ? changeAt : midnight;
        boolean expiring = !s.hasData(today.plusDays(1));
        return new TariffStatus(low ? Kind.LOW : Kind.HIGH, detail, redraw, expiring, changeAt, next != null);
    }

    boolean hasToday() {
        return kind == Kind.LOW || kind == Kind.HIGH;
    }
}

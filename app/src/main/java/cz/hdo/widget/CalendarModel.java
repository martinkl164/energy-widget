package cz.hdo.widget;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Co ukáže hlavní obrazovka aplikace pro rozvrh a okamžik: karta stavu, formulář nahoře, řádek pro každý den
 * a patička. Obrazovka (HdoCalendar, MainActivity) jen kreslí; stejný model má demo/index.html.
 */
final class CalendarModel {

    /** Barva karty stavu. EXPIRED je i „dnes chybí časy“. */
    enum StatusTone { LOW, HIGH, EXPIRED }

    /** NONE: den bez NT („žádný NT“), MISSING: pro den chybí data, CHANGED: ČEZ dni změnil časy („nové časy“). */
    enum ChipState { PAST, ACTIVE, FUTURE, NONE, MISSING, CHANGED }

    static final class Chip {
        final String label;
        final ChipState state;

        Chip(String label, ChipState state) {
            this.label = label;
            this.state = state;
        }
    }

    static final class Day {
        /** "Dnes" nebo "pondělí" (velkými písmeny to udělá vykreslení). */
        final String name;
        /** "20." */
        final String dayOfMonth;
        /** "pro" */
        final String month;
        final boolean today;
        final boolean weekend;
        /** Součet hodin NT: "10 h"; null, když pro den chybí data (chip MISSING). */
        final String total;
        /** Úseky NT do pruhu; prázdné bez dat. */
        final List<Segment> segments;
        /** Minuta „teď“ pro čáru v pruhu: jen dnes a jen s daty, jinak null. */
        final Integer nowMinute;
        /** Index běžícího úseku v segments (stejný jako chip ACTIVE): jen dnes, jinak null. */
        final Integer activeSegment;
        final List<Chip> chips;

        Day(String name, String dayOfMonth, String month, boolean today, boolean weekend,
            String total, List<Segment> segments, Integer nowMinute, Integer activeSegment, List<Chip> chips) {
            this.name = name;
            this.dayOfMonth = dayOfMonth;
            this.month = month;
            this.today = today;
            this.weekend = weekend;
            this.total = total;
            this.segments = segments;
            this.nowMinute = nowMinute;
            this.activeSegment = activeSegment;
            this.chips = chips;
        }
    }

    /** Jsou stažená data: karta stavu, osa hodin, dny a patička se ukazují; jinak je nahoře jen formulář. */
    final boolean hasData;
    /** Pole bez hodnoty jsou null (v celém modelu); karta stavu: null bez dat. */
    final StatusTone tone;
    final String statusTitle;
    /** null bez dat. */
    final String statusDetail;
    /** Varování „data docházejí“; null když není. */
    final String statusWarning;
    /** „ČEZ změnil vaše časy…“, dokud první změněný den nenastane; null bez změny. */
    final String statusNotice;
    /** Formulář pro stažení patří nad kalendář: dnešní časy chybí, nebo brzy dojdou. */
    final boolean downloadOnTop;
    final String downloadTitle;
    final List<Day> days;
    /** null bez dat. */
    final String footText;
    /** Kdy se stahovalo a že jde o plán ČEZ (tarif přepíná signál HDO); null bez dat. */
    final String sourceText;

    private CalendarModel(boolean hasData, StatusTone tone, String statusTitle, String statusDetail, String statusWarning,
                          String statusNotice, boolean downloadOnTop, String downloadTitle, List<Day> days,
                          String footText, String sourceText) {
        this.hasData = hasData;
        this.tone = tone;
        this.statusTitle = statusTitle;
        this.statusDetail = statusDetail;
        this.statusWarning = statusWarning;
        this.statusNotice = statusNotice;
        this.downloadOnTop = downloadOnTop;
        this.downloadTitle = downloadTitle;
        this.days = days;
        this.footText = footText;
        this.sourceText = sourceText;
    }

    /** Bez dne stažení a bez změn (data starší verze aplikace). */
    static CalendarModel of(HdoSchedule s, LocalDateTime now) {
        return of(s, now, null, Collections.emptySet());
    }

    /**
     * s = null: nic nestaženo. downloadedOn: den posledního stažení, null neznámý; changed: dny, kterým
     * poslední stažení změnilo časy, vzestupně ({@link ScheduleSource#changedDays}).
     */
    static CalendarModel of(HdoSchedule s, LocalDateTime now, LocalDate downloadedOn, Set<LocalDate> changed) {
        TariffStatus status = TariffStatus.of(s, now);
        String downloadTitle = s == null ? "Stáhnout časy od ČEZ" : "Obnovit časy od ČEZ";
        if (status.kind == TariffStatus.Kind.NO_DATA) {
            return new CalendarModel(false, null, null, null, null, null, true, downloadTitle, Collections.emptyList(),
                    null, null);
        }

        LocalDate today = now.toLocalDate();
        StatusTone tone;
        String title, detail;
        switch (status.kind) {
            case LOW:
                tone = StatusTone.LOW; title = "Teď běží nízký tarif"; detail = status.detail;
                break;
            case HIGH:
                tone = StatusTone.HIGH; title = "Teď běží vysoký tarif"; detail = status.detail;
                break;
            default: // EXPIRED, MISSING_TODAY: stejná slova jako ve widgetu
                tone = StatusTone.EXPIRED; title = TariffStatus.NoToday.title(status.kind); detail = "stáhněte nové časy níže";
        }
        String warning = status.expiringWarning ? HdoFormat.dataOnlyUntil(today, "obnovte je níže") : null;
        LocalDate firstChange = changed.isEmpty() ? null : changed.iterator().next();
        String notice = firstChange == null || firstChange.isBefore(today) ? null
                : "ČEZ změnil vaše časy – nové platí " + (firstChange.equals(today) ? "už dnes" : "od " + HdoFormat.dayMonth(firstChange));

        int nowMinute = HdoFormat.minuteOfDay(now);
        List<Day> days = new ArrayList<>();
        for (LocalDate d = today; !d.isAfter(s.lastDate()); d = d.plusDays(1)) {
            days.add(day(d, s.segments(d), d.equals(today), nowMinute, changed.contains(d)));
        }

        String lastText = HdoFormat.weekdayLong(s.lastDate()) + " " + HdoFormat.dayMonth(s.lastDate());
        String footText = status.kind == TariffStatus.Kind.EXPIRED
                ? "Data platila do " + lastText + " Opište nový kód a stáhněte aktuální časy."
                : "Platí do " + lastText + " Pak sem znovu opište kód.";
        return new CalendarModel(true, tone, title, detail, warning, notice, status.needsFreshData(), downloadTitle,
                days, footText, sourceText(today, downloadedOn));
    }

    /** "Staženo dnes. Časy jsou plán ČEZ…"; bez dne stažení jen ta druhá věta. */
    private static String sourceText(LocalDate today, LocalDate downloadedOn) {
        String when = downloadedOn == null ? ""
                : downloadedOn.equals(today) ? "Staženo dnes. "
                : downloadedOn.equals(today.minusDays(1)) ? "Staženo včera. "
                : "Staženo " + HdoFormat.dayMonth(downloadedOn) + " ";
        return when + "Časy jsou plán ČEZ, tarif ve skutečnosti přepíná signál HDO v elektroměru.";
    }

    /** segments null = pro den chybí data */
    private static Day day(LocalDate d, List<Segment> segments, boolean isToday, int nowMinute, boolean changed) {
        boolean weekend = d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
        String name = isToday ? "Dnes" : HdoFormat.weekdayLong(d);
        String month = HdoFormat.MONTH_ABBR[d.getMonthValue() - 1];
        List<Chip> chips = new ArrayList<>();
        if (segments == null) {
            chips.add(new Chip("chybí data", ChipState.MISSING));
            return new Day(name, d.getDayOfMonth() + ".", month, isToday, weekend, null,
                    Collections.emptyList(), null, null, chips);
        }
        if (segments.isEmpty()) chips.add(new Chip("žádný NT", ChipState.NONE));
        int total = 0;
        Integer active = null;
        for (int i = 0; i < segments.size(); i++) {
            Segment g = segments.get(i);
            total += g.length();
            if (isToday && g.contains(nowMinute)) active = i;
            ChipState state = isToday && g.contains(nowMinute) ? ChipState.ACTIVE
                    : isToday && g.isOverAt(nowMinute) ? ChipState.PAST : ChipState.FUTURE;
            chips.add(new Chip(g.label(), state));
        }
        if (changed) chips.add(new Chip("nové časy", ChipState.CHANGED));
        return new Day(name, d.getDayOfMonth() + ".", month, isToday, weekend, HdoFormat.hours(total),
                segments, isToday ? nowMinute : null, active, chips);
    }
}

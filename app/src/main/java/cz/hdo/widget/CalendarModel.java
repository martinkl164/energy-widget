package cz.hdo.widget;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Co ukáže hlavní obrazovka aplikace pro rozvrh a okamžik: karta stavu, formulář nahoře, řádek pro každý den
 * a patička. Obrazovka (HdoCalendar, MainActivity) jen kreslí; stejný model má demo/index.html.
 */
final class CalendarModel {

    /** Barva karty stavu. EXPIRED je i „dnes chybí časy“. */
    enum Tone { LOW, HIGH, EXPIRED }

    /** NONE: den bez NT („žádný NT“), MISSING: pro den chybí data. */
    enum ChipState { PAST, ACTIVE, FUTURE, NONE, MISSING }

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
        /** Pro den chybí data. */
        final boolean noData;
        /** Součet hodin NT: "10 h"; "" bez dat. */
        final String total;
        /** Úseky NT do pruhu; prázdné bez dat. */
        final List<Segment> segments;
        /** Minuta „teď“ pro čáru v pruhu: jen dnes a jen s daty, jinak null. */
        final Integer nowMinute;
        final List<Chip> chips;

        Day(String name, String dayOfMonth, String month, boolean today, boolean weekend, boolean noData,
            String total, List<Segment> segments, Integer nowMinute, List<Chip> chips) {
            this.name = name;
            this.dayOfMonth = dayOfMonth;
            this.month = month;
            this.today = today;
            this.weekend = weekend;
            this.noData = noData;
            this.total = total;
            this.segments = segments;
            this.nowMinute = nowMinute;
            this.chips = chips;
        }
    }

    /** Karta „teď běží…“ nahoře; bez stažených dat se neukazuje. */
    final boolean statusShown;
    /** null bez dat. */
    final Tone tone;
    /** null bez dat. */
    final String statusTitle;
    final String statusDetail;
    /** Varování „data docházejí“; "" když není. */
    final String statusWarning;
    /** Formulář pro stažení patří nad kalendář: dnešní časy chybí, nebo brzy dojdou. */
    final boolean downloadOnTop;
    final String downloadTitle;
    /** Osa hodin, dny a patička; bez dat se neukazují. */
    final boolean calendarShown;
    final List<Day> days;
    /** null bez dat. */
    final String foot;

    private CalendarModel(boolean statusShown, Tone tone, String statusTitle, String statusDetail, String statusWarning,
                          boolean downloadOnTop, String downloadTitle, boolean calendarShown, List<Day> days, String foot) {
        this.statusShown = statusShown;
        this.tone = tone;
        this.statusTitle = statusTitle;
        this.statusDetail = statusDetail;
        this.statusWarning = statusWarning;
        this.downloadOnTop = downloadOnTop;
        this.downloadTitle = downloadTitle;
        this.calendarShown = calendarShown;
        this.days = days;
        this.foot = foot;
    }

    /** s = null: nic nestaženo. */
    static CalendarModel of(HdoSchedule s, LocalDateTime now) {
        TariffStatus status = TariffStatus.of(s, now);
        String downloadTitle = s == null ? "Stáhnout časy od ČEZ" : "Obnovit časy od ČEZ";
        if (status.kind == TariffStatus.Kind.NO_DATA) {
            return new CalendarModel(false, null, null, "", "", true, downloadTitle, false, Collections.emptyList(), null);
        }

        LocalDate today = now.toLocalDate();
        Tone tone;
        String title, detail;
        switch (status.kind) {
            case LOW:
                tone = Tone.LOW; title = "Teď běží nízký tarif"; detail = status.detail;
                break;
            case HIGH:
                tone = Tone.HIGH; title = "Teď běží vysoký tarif"; detail = status.detail;
                break;
            default: // EXPIRED, MISSING_TODAY: stejná slova jako ve widgetu
                tone = Tone.EXPIRED; title = WidgetModel.NoToday.title(status.kind); detail = "stáhněte nové časy níže";
        }
        String warning = status.expiringWarning ? HdoFormat.dataOnlyUntil(today, "obnovte je níže") : "";

        int nowMinute = HdoFormat.minuteOfDay(now);
        List<Day> days = new ArrayList<>();
        for (LocalDate d = today; !d.isAfter(s.lastDate()); d = d.plusDays(1)) {
            days.add(day(d, s.segments(d), d.equals(today), nowMinute));
        }

        String lastText = HdoFormat.weekdayLong(s.lastDate()) + " " + HdoFormat.dayMonth(s.lastDate());
        String foot = status.kind == TariffStatus.Kind.EXPIRED
                ? "Data platila do " + lastText + " Opište nový kód a stáhněte aktuální časy."
                : "Platí do " + lastText + " Pak sem znovu opište kód.";
        return new CalendarModel(true, tone, title, detail, warning, status.needsFreshData(), downloadTitle,
                true, days, foot);
    }

    /** segments null = pro den chybí data */
    private static Day day(LocalDate d, List<Segment> segments, boolean isToday, int nowMinute) {
        boolean weekend = d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
        String name = isToday ? "Dnes" : HdoFormat.weekdayLong(d);
        String month = HdoFormat.MONTH_ABBR[d.getMonthValue() - 1];
        List<Chip> chips = new ArrayList<>();
        if (segments == null) {
            chips.add(new Chip("chybí data", ChipState.MISSING));
            return new Day(name, d.getDayOfMonth() + ".", month, isToday, weekend, true, "",
                    Collections.emptyList(), null, chips);
        }
        if (segments.isEmpty()) chips.add(new Chip("žádný NT", ChipState.NONE));
        int total = 0;
        for (Segment g : segments) {
            total += g.length();
            ChipState state = isToday && g.contains(nowMinute) ? ChipState.ACTIVE
                    : isToday && g.isOverAt(nowMinute) ? ChipState.PAST : ChipState.FUTURE;
            chips.add(new Chip(g.label(), state));
        }
        return new Day(name, d.getDayOfMonth() + ".", month, isToday, weekend, false, HdoFormat.hours(total),
                segments, isToday ? nowMinute : null, chips);
    }
}

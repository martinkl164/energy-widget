package cz.hdo.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Co widget ukáže, nezávisle na Androidu: rozložení podle šířky, texty, viditelnost a velikosti písma.
 * {@link HdoWidget} jen přenese výsledek do RemoteViews; demo/index.html počítá totéž.
 *
 * <p>Pole čte jen vykreslení; null znamená „skryté“.
 */
final class WidgetModel {

    /** Rozložení widgetu: 2×2, 3×2 a širší (4×2). */
    enum Arrangement { SMALL, MEDIUM, WIDE }

    /** Barva stavu: pozadí Barevného, štítek Ciferníku a Odpočtu. */
    enum Tone { LOW, HIGH, WARNING, NEUTRAL }

    final WidgetStyle look;
    final Arrangement arrangement;
    Tone tone;
    /** Barevný: nadpis; Ciferník (kromě 2×2) a Odpočet: štítek. */
    String title;
    /** Odpočet: „ještě “ před velkým časem, menší a šedé. */
    String headlinePrefix;
    float headlinePrefixSp;
    /** Barevný: řádek pod nadpisem; Ciferník: text u kruhu; Odpočet: velký zbývající čas. */
    String headline;
    float headlineSp;
    /** Polotučně (čas přepnutí v Barevném). */
    boolean headlineStrong;
    /** Oranžově (varování místo zbývajícího času u Ciferníku 2×2). */
    boolean headlineWarning;
    /** Ciferník: popisek a čas uprostřed kruhu. */
    String ringLabel, ringTime;
    float ringLabelSp;
    /** Odpočet: čas přepnutí pod velkým odpočtem. */
    String sub;
    float subSp;
    /** Odpočet: další úsek NT vpravo nahoře. */
    String corner;
    /** Ciferník: popisek nad úseky („další“, „zítra“). */
    String listHeading;
    /** Barevný: řádek pod pruhem; Ciferník: úseky pod sebou; Odpočet: kontext bez dat. */
    String list;
    float listSp;
    /** „⚠ Data jen do …“; u Barevného místo řádku s úseky. */
    String warning;
    /** Barevný bez dat: kontext s odstupem pod výzvou. */
    boolean gapAboveList;
    /** Úseky dne: pruh (Barevný, Odpočet) nebo kruh (Ciferník); jinak prázdný kruh, pruh skrytý. */
    boolean dayBar;
    /** Osa hodin pod pruhem (Odpočet). */
    boolean axis;

    private WidgetModel(WidgetStyle look, Arrangement arrangement) {
        this.look = look;
        this.arrangement = arrangement;
    }

    /**
     * Rozložení pro šířku od spouštěče (dp; 0 = neznámá, pak běžné 3×2). Meze jsou šířky, od kterých
     * se rozložení vzhledu vejde bez ořezu (změřeno v demu); užší widget dostane menší rozložení.
     */
    static Arrangement arrangement(WidgetStyle look, int widthDp) {
        if (widthDp <= 0) return Arrangement.MEDIUM;
        if (widthDp >= minWidthDp(look, Arrangement.WIDE)) return Arrangement.WIDE;
        if (widthDp >= minWidthDp(look, Arrangement.MEDIUM)) return Arrangement.MEDIUM;
        return Arrangement.SMALL;
    }

    /** Nejmenší šířka (dp), od které se rozložení vzhledu vejde; vzhled bez širšího rozložení ho nikdy nedostane. */
    static int minWidthDp(WidgetStyle look, Arrangement a) {
        switch (a) {
            case SMALL:
                return 0;
            case MEDIUM:
                return look == WidgetStyle.CLASSIC ? 210 : look == WidgetStyle.DIAL ? 270 : 265;
            default:
                return look == WidgetStyle.DIAL ? 315 : Integer.MAX_VALUE;
        }
    }

    /** Co ukázat ve vzhledu look a rozložení a; s = null, když nic stažené není. */
    static WidgetModel of(WidgetStyle look, Arrangement a, HdoSchedule s, LocalDateTime now) {
        WidgetModel m = new WidgetModel(look, a);
        TariffStatus status = TariffStatus.of(s, now);
        switch (look) {
            case DIAL: m.dial(s, status, now); break;
            case COUNTDOWN: m.countdown(s, status, now); break;
            default: m.classic(s, status, now);
        }
        return m;
    }

    // ------------------------------------------------------------------ Barevný

    private void classic(HdoSchedule s, TariffStatus status, LocalDateTime now) {
        boolean small = arrangement == Arrangement.SMALL;
        LocalDate today = now.toLocalDate();
        if (!status.hasToday()) {
            // nadpis říká, co se stalo, pod ním co udělat, pod tím kontext
            tone = noTodayTone(status.kind);
            title = NoToday.title(status.kind);
            headline = NoToday.action(status.kind);
            headlineSp = 16;
            list = emptyToNull(NoToday.context(status.kind, s, today));
            gapAboveList = true;
            return;
        }
        boolean low = status.kind == TariffStatus.Kind.LOW;
        UpcomingPeriods next = UpcomingPeriods.of(s, now);
        tone = low ? Tone.LOW : Tone.HIGH;
        title = low ? "NÍZKÝ TARIF" : "Vysoký tarif";
        headline = status.detail;
        headlineSp = 19; // čas přepnutí je půlka odpovědi: větší a polotučně
        headlineStrong = true;
        dayBar = true;
        if (status.expiringSoon) {
            // varování nahradí řádek s úseky (celý den je vidět v pruhu); „(dál chybí data)“ už říká ono
            warning = HdoFormat.dataOnlyUntil(today, "klepněte a obnovte");
            if (!status.switches) headline = "do " + HdoFormat.when(now, status.changeAt);
        } else if (!low && !next.isEmpty()) {
            // ve VT říká nejbližší NT řádek pod nadpisem, dole jsou jen úseky po něm
            headline = classicNextNt(next, small);
            list = classicAfterNext(next, small);
        } else {
            list = classicUpcoming(next, small);
        }
    }

    /** "Další NT: 11:30–12:30, 14:00–14:35, 15:30–16:15, +4 další"; 2×2 jen dva úseky, ať se „+N“ vejde do 2 řádků. */
    private static String classicUpcoming(UpcomingPeriods next, boolean small) {
        if (next.isEmpty()) return "Dnes už žádný NT";
        return (next.tomorrow ? "Zítra NT: " : "Další NT: ") + next.text(small ? 2 : 3, ", ");
    }

    /** Ve VT pod nadpisem: "NT 20:00–22:00"; na 2×2 se „NT zítra 06:00–08:00“ při 19sp nevejde: jen "NT zítra". */
    private static String classicNextNt(UpcomingPeriods next, boolean small) {
        if (small && next.tomorrow) return "NT zítra";
        return "NT " + (next.tomorrow ? "zítra " : "") + HdoFormat.unbreakableRanges(next.first().label());
    }

    /** Ve VT dole jen úseky po tom nejbližším: "Pak NT: 14:00–14:35, 15:30–16:15, +4 další"; 2×2 zítra všechny. */
    private static String classicAfterNext(UpcomingPeriods next, boolean small) {
        if (small && next.tomorrow) return next.text(2, ", ");
        UpcomingPeriods rest = next.rest();
        if (rest.isEmpty()) return next.tomorrow ? "Zítra už žádný další NT" : "Pak už dnes žádný NT";
        return "Pak NT: " + rest.text(small ? 1 : 2, ", ");
    }

    // ------------------------------------------------------------------ Ciferník

    private void dial(HdoSchedule s, TariffStatus status, LocalDateTime now) {
        boolean small = arrangement == Arrangement.SMALL, wide = arrangement == Arrangement.WIDE;
        LocalDate today = now.toLocalDate();
        ringLabelSp = small ? 11 : 10;
        headlineSp = small ? 13 : wide ? 20 : 15; // 4×2: větší text vyplní místo vedle kruhu
        listSp = wide ? 13 : 12;
        if (!status.hasToday()) {
            ringLabel = "HDO";
            ringTime = "–";
            tone = Tone.WARNING;
            if (small) {
                // 2×2 nemá štítek: co se stalo i co udělat v jedné větě
                headline = NoToday.title(status.kind) + " – " + lowerFirst(NoToday.action(status.kind));
            } else {
                title = NoToday.chipTitle(status.kind);
                headline = NoToday.action(status.kind);
                list = emptyToNull(NoToday.context(status.kind, s, today));
            }
            return;
        }
        boolean low = status.kind == TariffStatus.Kind.LOW;
        tone = low ? Tone.LOW : Tone.HIGH;
        dayBar = true;
        ringTime = dialTime(status, now);
        headline = "ještě " + HdoFormat.remaining(minutesLeft(status, now));
        if (small) {
            // 2×2 nemá štítek: tarif říká popisek v kruhu, varování nahradí zbývající čas (čas je v kruhu)
            ringLabel = (low ? "NT " : "VT ") + (status.switches ? dialLabel(status, now) : "do");
            if (ringLabel.length() > 6) ringLabelSp = 9;
            if (status.expiringSoon) {
                headline = dataOnlyUntil(today);
                headlineWarning = true;
            }
            return;
        }
        // Stav říká jen štítek; kruh a text jsou pro oba tarify stejné: „do 22:00“, „ještě 18 min“.
        // Po posledním přepnutí v datech kruh ukáže konec dat jako „do 24:00“ a varování to vysvětlí.
        title = low ? "Nízký tarif" : "Vysoký tarif";
        ringLabel = status.switches ? dialLabel(status, now) : "do";
        UpcomingPeriods next = UpcomingPeriods.of(s, now);
        if (!next.isEmpty()) {
            listHeading = next.tomorrow ? "zítra" : "další";
            list = next.text(status.expiringSoon ? 1 : 2, "\n"); // ani den s mnoha úseky se nedotkne okrajů
        }
        if (status.expiringSoon) warning = dataOnlyUntil(today);
    }

    /** Nad časem v kruhu: "do", "do zítra", "do so". */
    private static String dialLabel(TariffStatus status, LocalDateTime now) {
        LocalDate day = status.changeAt.toLocalDate(), today = now.toLocalDate();
        if (day.equals(today) || isMidnightAfter(status.changeAt, today)) return "do";
        if (day.equals(today.plusDays(1))) return "do zítra";
        return "do " + HdoFormat.WEEKDAY_SHORT[day.getDayOfWeek().getValue() - 1];
    }

    /** Čas v kruhu; dnešní půlnoc jako "24:00". */
    private static String dialTime(TariffStatus status, LocalDateTime now) {
        return isMidnightAfter(status.changeAt, now.toLocalDate())
                ? "24:00" : HdoFormat.time(HdoFormat.minuteOfDay(status.changeAt));
    }

    private static boolean isMidnightAfter(LocalDateTime t, LocalDate today) {
        return t.equals(today.plusDays(1).atStartOfDay());
    }

    // ------------------------------------------------------------------ Odpočet

    private void countdown(HdoSchedule s, TariffStatus status, LocalDateTime now) {
        boolean small = arrangement == Arrangement.SMALL;
        LocalDate today = now.toLocalDate();
        headlineSp = small ? 22 : 30;
        subSp = small ? 12 : 13;
        if (!status.hasToday()) {
            // štítek říká, co se stalo; velký text co udělat
            tone = Tone.WARNING;
            title = NoToday.chipTitle(status.kind);
            headline = status.kind == TariffStatus.Kind.NO_DATA ? "Stáhněte časy" : "Obnovte časy";
            list = emptyToNull(NoToday.context(status.kind, s, today));
            return;
        }
        boolean low = status.kind == TariffStatus.Kind.LOW;
        // Stav říká jen štítek; zbytek je pro oba tarify stejný: „ještě 2 h“ a pod tím „do 13:00“.
        tone = low ? Tone.LOW : Tone.HIGH;
        title = low ? "Nízký tarif" : "Vysoký tarif";
        headlinePrefix = "ještě ";
        headlinePrefixSp = small ? 13 : 15;
        headline = HdoFormat.remaining(minutesLeft(status, now));
        // bez dalšího přepnutí řekne konec dat varování; „dál chybí data“ by ho opakovalo
        if (status.switches) sub = "do " + HdoFormat.when(now, status.changeAt);
        dayBar = true;
        axis = !small && !status.expiringSoon;
        if (status.expiringSoon) warning = HdoFormat.dataOnlyUntil(today, "klepněte a obnovte");
        // Roh jen při NT (ve VT míří odpočet právě na další NT), ne při docházejících datech
        // (přednost má varování) a ne na 2×2 (není místo).
        UpcomingPeriods next = UpcomingPeriods.of(s, now);
        if (low && !small && !status.expiringSoon && !next.isEmpty()) {
            corner = (next.tomorrow ? "zítra NT " : "další NT ") + HdoFormat.unbreakableRanges(next.first().label());
        }
    }

    // ------------------------------------------------------------------ společné

    /** Celé minuty do přepnutí, zaokrouhleno dolů (hodiny ukazují celé minuty). */
    private static long minutesLeft(TariffStatus status, LocalDateTime now) {
        return java.time.temporal.ChronoUnit.MINUTES.between(
                now.truncatedTo(java.time.temporal.ChronoUnit.MINUTES), status.changeAt);
    }

    /** "⚠ Data jen do 21. 12." bez výzvy (Ciferník; výzvu říká klepnutí na kartu). */
    private static String dataOnlyUntil(LocalDate last) {
        return "⚠ Data jen do " + HdoFormat.unbreakableDate(last);
    }

    private static String lowerFirst(String s) {
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    /** Nic stažené není: neutrálně (ještě se nic nepokazilo); vypršelo nebo chybí dnešek: varování. */
    private static Tone noTodayTone(TariffStatus.Kind kind) {
        return kind == TariffStatus.Kind.NO_DATA ? Tone.NEUTRAL : Tone.WARNING;
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    /** Texty bez dnešních časů, společné všem vzhledům: co se stalo, co udělat a kontext. */
    static final class NoToday {
        private NoToday() {}

        static String title(TariffStatus.Kind kind) {
            switch (kind) {
                case NO_DATA: return "Bez časů NT";
                case EXPIRED: return "Časy vypršely";
                default: return "Dnes chybí časy";
            }
        }

        /** Do štítku: „Dnes chybí časy“ se do štítku 3×2 nevejde. */
        static String chipTitle(TariffStatus.Kind kind) {
            return kind == TariffStatus.Kind.MISSING_TODAY ? "Chybí časy" : title(kind);
        }

        static String action(TariffStatus.Kind kind) {
            return kind == TariffStatus.Kind.NO_DATA ? "Klepněte a stáhněte je" : "Klepněte a\u00A0obnovte";
        }

        /** "Platily do 16. 12.", "Další jsou až od 21. 12.", "Stačí EAN z vyúčtování"; "" když není co říct. */
        static String context(TariffStatus.Kind kind, HdoSchedule s, LocalDate today) {
            switch (kind) {
                case NO_DATA:
                    return "Stačí EAN z vyúčtování";
                case EXPIRED:
                    return "Platily do " + HdoFormat.unbreakableDate(s.lastDate());
                default:
                    for (LocalDate d = today.plusDays(1); !d.isAfter(today.plusDays(30)); d = d.plusDays(1)) {
                        if (s.hasData(d)) return "Další jsou až od " + HdoFormat.unbreakableDate(d);
                    }
                    return "";
            }
        }
    }
}

package cz.hdo.widget;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Co widget ukáže, nezávisle na Androidu: tvar podle šířky a výšky, texty, viditelnost a velikosti.
 * {@link HdoWidget} jen přenese výsledek do RemoteViews; demo/index.html počítá totéž.
 *
 * <p>Tvar je třída šířky (2×2, 3×2, 4×2) a třída výšky (nízký, vysoký). Velikosti písma, pruhu a kruhu
 * pro každý tvar jsou v jedné tabulce na vzhled ({@link Sizes}); nízké tvary mají velikosti z 1.4.0,
 * vysoké (třeba 4×2 na Samsungu s One UI) větší písmo, aby obsah vyplnil kartu.
 *
 * <p>Pole čte jen vykreslení; null znamená „skryté“.
 */
final class WidgetModel {

    /** Třída šířky: 2×2, 3×2 a širší (4×2). */
    enum Width { SMALL, MEDIUM, WIDE }

    /** Třída výšky: nízká (buňky Pixel launcheru, 1.4.0) a vysoká (One UI a od 4×3). */
    enum Height { COMPACT, TALL }

    /** Tvar widgetu: šířka × výška. */
    enum Form {
        SMALL_COMPACT(Width.SMALL, Height.COMPACT), MEDIUM_COMPACT(Width.MEDIUM, Height.COMPACT),
        WIDE_COMPACT(Width.WIDE, Height.COMPACT), SMALL_TALL(Width.SMALL, Height.TALL),
        MEDIUM_TALL(Width.MEDIUM, Height.TALL), WIDE_TALL(Width.WIDE, Height.TALL);

        final Width width;
        final Height height;

        Form(Width width, Height height) {
            this.width = width;
            this.height = height;
        }

        boolean tall() {
            return height == Height.TALL;
        }

        static Form of(Width width, Height height) {
            for (Form f : values()) {
                if (f.width == width && f.height == height) return f;
            }
            throw new IllegalArgumentException(width + " " + height);
        }
    }

    /** Barva stavu: pozadí Barevného, štítek Ciferníku a Odpočtu. */
    enum Tone { LOW, HIGH, WARNING, NEUTRAL }

    /**
     * Výška (dp), od které se vysoký tvar každého vzhledu vejde bez ořezu (změřeno v demu přes všechny
     * scénáře a hodiny). One UI hlásí u 2 řad asi 183 dp, Pixel launcher méně.
     */
    static final int TALL_MIN_HEIGHT_DP = 165;

    final WidgetStyle look;
    final Form form;
    Tone tone;
    /** Barevný: nadpis; Ciferník (kromě 2×2) a Odpočet: štítek. */
    String title;
    float titleSp;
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
    float ringLabelSp, ringTimeSp;
    /** Ciferník: průměr kruhu (dp; stejný má rozložení tvaru). */
    int ringDp;
    /** Odpočet: čas přepnutí pod velkým odpočtem. */
    String sub;
    float subSp;
    /** Odpočet: další úsek NT vpravo nahoře. */
    String corner;
    float cornerSp;
    /** Ciferník: popisek nad úseky („další“, „zítra“). */
    String listHeading;
    /** Barevný: řádek pod pruhem; Ciferník: úseky pod sebou; Odpočet: kontext bez dat. */
    String list;
    /** Velikost řádku s úseky, varování a kontextu bez dat. */
    float listSp;
    /** Kolik úseků NT vypsat, než zbytek řekne „+N další“ (Barevný v NT, Ciferník; Barevný ve VT viz Sizes.laterPeriods). */
    int periods;
    /** „⚠ Data jen do …“; u Barevného místo řádku s úseky. */
    String warning;
    /** Barevný bez dat: kontext s odstupem pod výzvou. */
    boolean gapAboveList;
    /** Úseky dne: pruh (Barevný, Odpočet) nebo kruh (Ciferník); jinak prázdný kruh, pruh skrytý. */
    boolean dayBar;
    /** Výška pruhu dne (dp; stejnou má rozložení tvaru). */
    int barDp;
    /** Osa hodin pod pruhem (Odpočet). */
    boolean axis;
    float axisSp;

    private WidgetModel(WidgetStyle look, Form form) {
        this.look = look;
        this.form = form;
    }

    Width width() {
        return form.width;
    }

    /** Tvar pro rozměry od spouštěče při běžném písmu; viz {@link #form(WidgetStyle, int, int, float)}. */
    static Form form(WidgetStyle look, int widthDp, int heightDp) {
        return form(look, widthDp, heightDp, 1f);
    }

    /**
     * Tvar pro rozměry od spouštěče (dp; 0 = neznámé, pak 3×2 a nízký). Meze jsou rozměry, od kterých se tvar
     * vzhledu vejde bez ořezu (změřeno v demu); menší widget dostane menší tvar.
     *
     * <p>Velké písmo v systému (fontScale nad 1) rozměry zmenší: text roste s písmem, kruh a pruh ne, tak při
     * 130 % dostane 4×2 nízký tvar, který se vejde, místo vysokého, který by se zalomil. Menší písmo tvar nezvětší.
     */
    static Form form(WidgetStyle look, int widthDp, int heightDp, float fontScale) {
        float scale = Math.max(1f, fontScale);
        Width w;
        if (widthDp <= 0) w = Width.MEDIUM;
        else if (widthDp / scale >= minWidthDp(look, Width.WIDE)) w = Width.WIDE;
        else if (widthDp / scale >= minWidthDp(look, Width.MEDIUM)) w = Width.MEDIUM;
        else w = Width.SMALL;
        Height h = heightDp > 0 && heightDp / scale >= TALL_MIN_HEIGHT_DP ? Height.TALL : Height.COMPACT;
        return Form.of(w, h);
    }

    /** Nejmenší šířka (dp), od které se šířka tvaru vzhledu vejde. */
    static int minWidthDp(WidgetStyle look, Width w) {
        switch (w) {
            case SMALL:
                return 0;
            case MEDIUM:
                return look == WidgetStyle.CLASSIC ? 210 : look == WidgetStyle.DIAL ? 270 : 265;
            default:
                return look == WidgetStyle.DIAL ? 315 : 300;
        }
    }

    /** Nejmenší výška (dp), od které se výška tvaru vejde. */
    static int minHeightDp(Height h) {
        return h == Height.TALL ? TALL_MIN_HEIGHT_DP : 0;
    }

    /** Co ukázat ve vzhledu look a tvaru f; s = null, když nic stažené není. */
    static WidgetModel of(WidgetStyle look, Form f, HdoSchedule s, LocalDateTime now) {
        WidgetModel m = new WidgetModel(look, f);
        TariffStatus status = TariffStatus.of(s, now);
        Sizes z = Sizes.of(look, f);
        switch (look) {
            case DIAL: m.dial(s, status, now, z); break;
            case COUNTDOWN: m.countdown(s, status, now, z); break;
            default: m.classic(s, status, now, z);
        }
        return m;
    }

    /**
     * Velikosti pro každý tvar, jedna tabulka na vzhled (stejná je v demu). Nízké tvary mají velikosti z 1.4.0;
     * vysoké mají časy, úseky a data aspoň 14 sp a osu aspoň 12 sp. Rozměry v dp (pruh, kruh) mají stejné
     * i rozložení tvaru; pruh je ve všech vysokých tvarech vzhledu stejný, výšku pohledu před Androidem 12
     * nastaví jen rozložení.
     */
    static final class Sizes {
        float titleSp, headlineSp, noTodaySp, headlinePrefixSp, subSp, cornerSp, listSp, axisSp;
        float ringLabelSp, ringLabelLongSp, ringTimeSp;
        int barDp, ringDp, periods, laterPeriods;

        private static final java.util.Map<WidgetStyle, java.util.Map<Form, Sizes>> TABLE =
                new java.util.EnumMap<>(WidgetStyle.class);

        static {
            // Barevný: nadpis, čas přepnutí, výzva bez dat, řádek pod pruhem, pruh (dp),
            // úseků v NT, úseků po nejbližším ve VT
            classic(Form.SMALL_COMPACT, 20, 19, 16, 12, 20, 2, 1);
            classic(Form.MEDIUM_COMPACT, 20, 19, 16, 12, 20, 3, 2);
            classic(Form.WIDE_COMPACT, 20, 19, 16, 12, 20, 4, 3);
            classic(Form.SMALL_TALL, 20, 20, 17, 14, 26, 2, 1);
            classic(Form.MEDIUM_TALL, 22, 24, 18, 14, 26, 2, 1); // 3 úseky by se při 210 dp nevešly do 2 řádků
            classic(Form.WIDE_TALL, 22, 28, 20, 16, 26, 4, 3);

            // Ciferník: kruh (dp), popisek v kruhu (delší popisek na 2×2), čas v kruhu, štítek, zbývající čas,
            // úseky, úseků
            dial(Form.SMALL_COMPACT, 96, 11, 9, 18, 11, 13, 12, 2);
            dial(Form.MEDIUM_COMPACT, 104, 10, 10, 20, 11, 15, 12, 2);
            dial(Form.WIDE_COMPACT, 104, 10, 10, 20, 11, 18, 12, 2); // 1.4.0: 20 a 13 sp přetekly při 150 dp
            dial(Form.SMALL_TALL, 100, 12, 10, 22, 11, 15, 14, 2);
            dial(Form.MEDIUM_TALL, 104, 11, 11, 22, 12, 16, 14, 2);
            dial(Form.WIDE_TALL, 120, 12, 12, 26, 13, 18, 14, 2);

            // Odpočet: štítek, roh, „ještě“, odpočet, „do …“, pruh (dp), osa, varování a kontext bez dat
            countdown(Form.SMALL_COMPACT, 11, 12, 13, 22, 12, 14, 10, 12);
            countdown(Form.MEDIUM_COMPACT, 11, 12, 15, 30, 13, 14, 10, 12);
            countdown(Form.WIDE_COMPACT, 11, 12, 15, 30, 13, 14, 10, 12);
            countdown(Form.SMALL_TALL, 12, 14, 14, 24, 14, 20, 12, 14);
            countdown(Form.MEDIUM_TALL, 11, 14, 17, 34, 16, 20, 12, 14); // štítek 11 sp: jinak se roh při 265 dp nevejde
            countdown(Form.WIDE_TALL, 12, 14, 20, 40, 18, 20, 13, 15);
        }

        static Sizes of(WidgetStyle look, Form f) {
            return TABLE.get(look).get(f);
        }

        private static void put(WidgetStyle look, Form f, Sizes z) {
            TABLE.computeIfAbsent(look, k -> new java.util.EnumMap<>(Form.class)).put(f, z);
        }

        private static void classic(Form f, float title, float headline, float noToday, float list, int bar,
                                    int periods, int laterPeriods) {
            Sizes z = new Sizes();
            z.titleSp = title;
            z.headlineSp = headline;
            z.noTodaySp = noToday;
            z.listSp = list;
            z.barDp = bar;
            z.periods = periods;
            z.laterPeriods = laterPeriods;
            put(WidgetStyle.CLASSIC, f, z);
        }

        private static void dial(Form f, int ring, float label, float labelLong, float time, float title,
                                 float headline, float list, int periods) {
            Sizes z = new Sizes();
            z.ringDp = ring;
            z.ringLabelSp = label;
            z.ringLabelLongSp = labelLong;
            z.ringTimeSp = time;
            z.titleSp = title;
            z.headlineSp = headline;
            z.listSp = list;
            z.periods = periods;
            put(WidgetStyle.DIAL, f, z);
        }

        private static void countdown(Form f, float title, float corner, float prefix, float headline, float sub,
                                      int bar, float axis, float list) {
            Sizes z = new Sizes();
            z.titleSp = title;
            z.cornerSp = corner;
            z.headlinePrefixSp = prefix;
            z.headlineSp = headline;
            z.subSp = sub;
            z.barDp = bar;
            z.axisSp = axis;
            z.listSp = list;
            put(WidgetStyle.COUNTDOWN, f, z);
        }
    }

    // ------------------------------------------------------------------ Barevný

    private void classic(HdoSchedule s, TariffStatus status, LocalDateTime now, Sizes z) {
        boolean small = form.width == Width.SMALL;
        LocalDate today = now.toLocalDate();
        titleSp = z.titleSp;
        listSp = z.listSp;
        barDp = z.barDp;
        periods = z.periods;
        if (!status.hasToday()) {
            // nadpis říká, co se stalo, pod ním co udělat, pod tím kontext
            tone = noTodayTone(status.kind);
            title = NoToday.title(status.kind);
            headline = NoToday.action(status.kind);
            headlineSp = z.noTodaySp;
            list = emptyToNull(NoToday.context(status.kind, s, today));
            gapAboveList = true;
            return;
        }
        boolean low = status.kind == TariffStatus.Kind.LOW;
        UpcomingPeriods next = UpcomingPeriods.of(s, now);
        tone = low ? Tone.LOW : Tone.HIGH;
        title = low ? "NÍZKÝ TARIF" : "Vysoký tarif";
        headline = status.detail;
        headlineSp = z.headlineSp; // čas přepnutí je půlka odpovědi: větší a polotučně
        headlineStrong = true;
        dayBar = true;
        if (status.expiringSoon) {
            // varování nahradí řádek s úseky (celý den je vidět v pruhu); „(dál chybí data)“ už říká ono
            warning = HdoFormat.dataOnlyUntil(today, "klepněte a obnovte");
            if (!status.switches) headline = "do " + HdoFormat.when(now, status.changeAt);
        } else if (!low && !next.isEmpty()) {
            // ve VT říká nejbližší NT řádek pod nadpisem, dole jsou jen úseky po něm
            headline = classicNextNt(next, small);
            list = classicAfterNext(next, small, z.laterPeriods);
        } else {
            list = classicUpcoming(next, z.periods);
        }
    }

    /** "Další NT: 11:30–12:30, 14:00–14:35, 15:30–16:15, +4 další"; max úseků podle tvaru, ať se „+N“ vejde do 2 řádků. */
    private static String classicUpcoming(UpcomingPeriods next, int max) {
        if (next.isEmpty()) return "Dnes už žádný NT";
        return (next.tomorrow ? "Zítra NT: " : "Další NT: ") + next.text(max, ", ");
    }

    /** Ve VT pod nadpisem: "NT 20:00–22:00"; na 2×2 se „NT zítra 06:00–08:00“ při 19sp nevejde: jen "NT zítra". */
    private static String classicNextNt(UpcomingPeriods next, boolean small) {
        if (small && next.tomorrow) return "NT zítra";
        return "NT " + (next.tomorrow ? "zítra " : "") + HdoFormat.unbreakableRanges(next.first().label());
    }

    /**
     * Ve VT dole jen úseky po tom nejbližším (max podle tvaru): "Pak NT: 14:00–14:35, 15:30–16:15, +4 další";
     * 2×2 zítra všechny (nadpis říká jen „NT zítra“).
     */
    private static String classicAfterNext(UpcomingPeriods next, boolean small, int max) {
        if (small && next.tomorrow) return next.text(max + 1, ", ");
        UpcomingPeriods rest = next.rest();
        if (rest.isEmpty()) return next.tomorrow ? "Zítra už žádný další NT" : "Pak už dnes žádný NT";
        return "Pak NT: " + rest.text(max, ", ");
    }

    // ------------------------------------------------------------------ Ciferník

    private void dial(HdoSchedule s, TariffStatus status, LocalDateTime now, Sizes z) {
        boolean small = form.width == Width.SMALL;
        LocalDate today = now.toLocalDate();
        ringDp = z.ringDp;
        ringLabelSp = z.ringLabelSp;
        ringTimeSp = z.ringTimeSp;
        titleSp = z.titleSp;
        headlineSp = z.headlineSp;
        listSp = z.listSp;
        periods = z.periods;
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
        // „ještě“ se smí zalomit, zbývající čas ne
        headline = "ještě " + HdoFormat.remaining(minutesLeft(status, now)).replace(' ', '\u00A0');
        if (small) {
            // 2×2 nemá štítek: tarif říká popisek v kruhu, varování nahradí zbývající čas (čas je v kruhu)
            ringLabel = (low ? "NT " : "VT ") + (status.switches ? dialLabel(status, now) : "do");
            if (ringLabel.length() > 6) ringLabelSp = z.ringLabelLongSp;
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
            // při docházejících datech jsou úseky vždy dnešní: vysoký tvar vynechá „další“, ať se varování vejde
            // i na dva řádky
            if (!(status.expiringSoon && form.tall())) listHeading = next.tomorrow ? "zítra" : "další";
            list = next.text(status.expiringSoon ? 1 : z.periods, "\n"); // ani den s mnoha úseky se nedotkne okrajů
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

    private void countdown(HdoSchedule s, TariffStatus status, LocalDateTime now, Sizes z) {
        boolean small = form.width == Width.SMALL;
        LocalDate today = now.toLocalDate();
        titleSp = z.titleSp;
        cornerSp = z.cornerSp;
        headlineSp = z.headlineSp;
        subSp = z.subSp;
        barDp = z.barDp;
        axisSp = z.axisSp;
        listSp = z.listSp;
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
        headlinePrefixSp = z.headlinePrefixSp;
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

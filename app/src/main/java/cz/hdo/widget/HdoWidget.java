package cz.hdo.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Widget na plochu: jen vykreslení stavu ve zvoleném vzhledu ({@link WidgetStyle}).
 * Výpočet je v {@link TariffStatus}, plánování ve {@link WidgetAlarms}.
 */
public class HdoWidget extends AppWidgetProvider {

    private static final int BAR_W = 720, BAR_H = 48;
    private static final int COUNTDOWN_BAR_H = 42;
    private static final int DIAL_PX = 360;
    /** Šířka widgetu v dp, pod kterou je to 2×2. */
    private static final int NARROW_DP = 200;
    /** Od této šířky (4×2) má Ciferník vedle kruhu místo na větší text. */
    private static final int WIDE_DP = 300;

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        updateAll(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        updateAll(context); // změna velikosti: jiné rozložení
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String a = intent.getAction();
        if (WidgetAlarms.ACTION_TICK.equals(a)
                || Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_TIME_CHANGED.equals(a)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            updateAll(context);
        }
    }

    @Override
    public void onDisabled(Context context) {
        WidgetAlarms.cancel(context);
    }

    /** Překreslí všechny widgety a naplánuje další překreslení. */
    public static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, HdoWidget.class));
        if (ids.length == 0) return;

        HdoSchedule schedule = HdoStore.load(context);
        WidgetStyle style = HdoStore.widgetStyle(context);
        LocalDateTime now = LocalDateTime.now();
        TariffStatus status = TariffStatus.of(schedule, now);
        for (int id : ids) {
            int widthDp = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            manager.updateAppWidget(id, render(context, style, widthDp, schedule, status, now));
        }
        WidgetAlarms.schedule(context, status.nextRedraw, style.showsCountdown()
                ? WidgetAlarms.COUNTDOWN_REFRESH_MS : WidgetAlarms.MARKER_REFRESH_MS);
    }

    private static RemoteViews render(Context context, WidgetStyle style, int widthDp,
                                      HdoSchedule s, TariffStatus status, LocalDateTime now) {
        // 0 = spouštěč velikost neřekl: běžný 3×2
        boolean narrow = widthDp > 0 && widthDp < NARROW_DP;
        RemoteViews v;
        switch (style) {
            case DIAL:
                v = new RemoteViews(context.getPackageName(), narrow ? R.layout.widget_dial_small : R.layout.widget_dial);
                renderDial(context, v, narrow, s, status, now);
                if (widthDp >= WIDE_DP) {
                    // 4×2: větší text vyplní místo vedle kruhu
                    v.setTextViewTextSize(R.id.detail, TypedValue.COMPLEX_UNIT_SP, 20);
                    v.setTextViewTextSize(R.id.ranges, TypedValue.COMPLEX_UNIT_SP, 13);
                }
                break;
            case COUNTDOWN:
                v = new RemoteViews(context.getPackageName(), R.layout.widget_countdown);
                renderCountdown(context, v, narrow, s, status, now);
                break;
            default:
                v = new RemoteViews(context.getPackageName(), R.layout.widget);
                renderClassic(context, v, narrow, s, status, now);
        }
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0,
                new Intent(context, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }

    // ------------------------------------------------------------------ Barevný (původní)

    private static void renderClassic(Context context, RemoteViews v, boolean narrow,
                                      HdoSchedule s, TariffStatus status, LocalDateTime now) {
        boolean low = status.kind == TariffStatus.Kind.LOW;
        if (!status.hasToday()) {
            // nadpis říká, co se stalo, řádek pod ním, co udělat
            v.setInt(R.id.root, "setBackgroundResource",
                    status.kind == TariffStatus.Kind.NO_DATA ? R.drawable.bg_high : R.drawable.bg_expired);
            v.setTextViewText(R.id.status, classicNoTodayTitle(status.kind));
            v.setTextViewText(R.id.detail, classicNoTodayAction(status.kind));
            v.setViewVisibility(R.id.bar, View.GONE);
            // pod tím kontext: do kdy časy platily, odkdy zase jsou, co ke stažení stačí
            String hint = classicNoTodayContext(status.kind, s, now.toLocalDate());
            v.setViewVisibility(R.id.today, hint.isEmpty() ? View.GONE : View.VISIBLE);
            v.setTextViewText(R.id.today, hint);
            v.setViewPadding(R.id.today, 0, dp(context, 6), 0, 0);
            return;
        }

        LocalDate today = now.toLocalDate();
        v.setViewPadding(R.id.today, 0, 0, 0, 0);
        UpcomingPeriods next = UpcomingPeriods.of(s, now);
        v.setInt(R.id.root, "setBackgroundResource", low ? R.drawable.bg_low : R.drawable.bg_high);
        v.setTextViewText(R.id.status, low ? "NÍZKÝ TARIF" : "Vysoký tarif");

        String detail = status.detail, line;
        if (status.expiringSoon) {
            // varování nahradí řádek s dalšími úseky (celý den je vidět v pruhu)
            line = HdoFormat.dataOnlyUntil(today, "klepněte a obnovte");
            // „(dál chybí data)“ říká varování a tarif nadpis; s větším písmem by se delší text na 2×2 nevešel
            if (!status.switches) detail = "do " + HdoFormat.when(now, status.changeAt);
        } else if (!low && !next.isEmpty()) {
            // ve VT říká nejbližší NT řádek pod nadpisem, dole jsou jen úseky po něm
            detail = classicNextNt(next, narrow);
            line = classicAfterNext(next, narrow);
        } else {
            line = classicUpcoming(next, narrow);
        }
        // čas přepnutí je půlka odpovědi: větší a polotučně
        SpannableStringBuilder d = new SpannableStringBuilder();
        append(d, detail, new TypefaceSpan("sans-serif-medium"));
        v.setTextViewText(R.id.detail, d);
        v.setTextViewTextSize(R.id.detail, TypedValue.COMPLEX_UNIT_SP, 19);

        v.setViewVisibility(R.id.bar, View.VISIBLE);
        v.setViewVisibility(R.id.today, View.VISIBLE);
        Bitmap bar = Bitmap.createBitmap(BAR_W, BAR_H, Bitmap.Config.ARGB_8888);
        TariffBar.draw(new Canvas(bar), BAR_W, BAR_H, s.segments(today), HdoFormat.minuteOfDay(now),
                classicBarStyle(context, low));
        v.setImageViewBitmap(R.id.bar, bar);
        v.setContentDescription(R.id.bar, "Dnes nízký tarif: " + s.describeDay(today));
        v.setTextViewText(R.id.today, line);
    }

    /** "Další NT: 11:30–12:30, 14:00–14:35, 15:30–16:15, +4 další"; 2×2 jen dva úseky, ať se „+N“ vejde do 2 řádků. */
    static String classicUpcoming(UpcomingPeriods next, boolean narrow) {
        if (next.isEmpty()) return "Dnes už žádný NT";
        return (next.tomorrow ? "Zítra NT: " : "Další NT: ") + next.text(narrow ? 2 : 3, ", ");
    }

    /**
     * Ve VT pod nadpisem: "NT 20:00–22:00", "NT zítra 06:00–08:00".
     * Na 2×2 se „NT zítra 06:00–08:00“ při 19sp nevejde na řádek: tam jen "NT zítra" a časy dole.
     */
    static String classicNextNt(UpcomingPeriods next, boolean narrow) {
        if (narrow && next.tomorrow) return "NT zítra";
        return "NT " + (next.tomorrow ? "zítra " : "") + HdoFormat.unbreakable(next.first().label());
    }

    /** Ve VT dole jen úseky po tom nejbližším: "Pak NT: 14:00–14:35, 15:30–16:15, +4 další"; 2×2 zítra všechny. */
    static String classicAfterNext(UpcomingPeriods next, boolean narrow) {
        if (narrow && next.tomorrow) return next.text(2, ", ");
        UpcomingPeriods rest = next.rest();
        if (rest.isEmpty()) return next.tomorrow ? "Zítra už žádný další NT" : "Pak už dnes žádný NT";
        return "Pak NT: " + rest.text(narrow ? 1 : 2, ", ");
    }

    static String classicNoTodayTitle(TariffStatus.Kind kind) {
        switch (kind) {
            case NO_DATA: return "Bez časů NT";
            case EXPIRED: return "Časy vypršely";
            default: return "Dnes chybí časy";
        }
    }

    static String classicNoTodayAction(TariffStatus.Kind kind) {
        return kind == TariffStatus.Kind.NO_DATA ? "Klepněte a stáhněte je" : "Klepněte a\u00A0obnovte";
    }

    /** Třetí řádek bez dat: "Platily do 16. 12.", "Další jsou až od 21. 12.", "Stačí EAN z vyúčtování". */
    static String classicNoTodayContext(TariffStatus.Kind kind, HdoSchedule s, LocalDate today) {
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

    private static int dp(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    private static TariffBar.Style classicBarStyle(Context context, boolean low) {
        TariffBar.Style st = new TariffBar.Style();
        int segment = low ? 0xFFFFFFFF : context.getColor(R.color.tariff_low_light);
        st.trackColor = 0x40FFFFFF;
        st.segmentColor = segment;
        st.activeSegmentColor = segment;
        st.tickColor = 0x60000000;
        st.markerColor = 0xFFFFFFFF;
        st.markerOutlineColor = 0xFF000000;
        st.trackHeight = 28;
        st.tickWidth = 2;
        st.tickInset = 6;
        st.markerWidth = 4;
        st.markerOutline = 2;
        st.markerRadius = 2;
        st.pastFade = 0.55f;
        st.minSegmentWidth = 6;
        return st;
    }

    // ------------------------------------------------------------------ Ciferník

    private static void renderDial(Context context, RemoteViews v, boolean narrow,
                                   HdoSchedule s, TariffStatus status, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        Bitmap dial = Bitmap.createBitmap(DIAL_PX, DIAL_PX, Bitmap.Config.ARGB_8888);
        if (!status.hasToday()) {
            TariffDial.draw(new Canvas(dial), DIAL_PX, null, null);
            v.setImageViewBitmap(R.id.dial, dial);
            v.setTextViewText(R.id.dial_label, "HDO");
            v.setTextViewText(R.id.dial_time, "–");
            if (narrow) {
                v.setTextViewText(R.id.detail, noTodayText(status.kind));
                return;
            }
            // co se stalo, říká štítek; text jen co udělat
            v.setTextViewText(R.id.detail, dialNoTodayAction(status.kind));
            v.setInt(R.id.chip, "setBackgroundResource", R.drawable.chip_expired);
            v.setTextViewText(R.id.chip, noTodayTitle(status.kind));
            v.setViewVisibility(R.id.ranges, View.GONE);
            return;
        }

        boolean low = status.kind == TariffStatus.Kind.LOW;
        TariffDial.draw(new Canvas(dial), DIAL_PX, s.segments(today), HdoFormat.minuteOfDay(now));
        v.setImageViewBitmap(R.id.dial, dial);
        v.setContentDescription(R.id.dial, "Dnes nízký tarif: " + s.describeDay(today));
        v.setTextViewText(R.id.dial_time, dialTime(status, now));
        if (narrow) {
            // 2×2 nemá štítek: tarif říká popisek v kruhu, varování nahradí zbývající čas (čas je v kruhu)
            String label = dialNarrowLabel(status, now);
            v.setTextViewText(R.id.dial_label, label);
            v.setTextColor(R.id.dial_label, context.getColor(low ? R.color.dial_low : R.color.dial_high_label));
            if (label.length() > 6) v.setTextViewTextSize(R.id.dial_label, TypedValue.COMPLEX_UNIT_SP, 9);
            if (status.expiringSoon) {
                v.setTextViewText(R.id.detail, "⚠ Data jen do " + HdoFormat.dayMonth(today));
                v.setTextColor(R.id.detail, context.getColor(R.color.dial_warn));
            } else {
                v.setTextViewText(R.id.detail, "ještě " + HdoFormat.remaining(minutesLeft(status, now)));
            }
            return;
        }

        // Stav říká jen štítek; kruh a text jsou pro oba tarify stejné: „do 22:00“, „ještě 18 min“.
        v.setTextViewText(R.id.dial_label, dialLabel(status, now));
        v.setTextViewText(R.id.detail, "ještě " + HdoFormat.remaining(minutesLeft(status, now)));
        v.setInt(R.id.chip, "setBackgroundResource", low ? R.drawable.chip_low : R.drawable.chip_high);
        v.setTextViewText(R.id.chip, low ? "Nízký tarif" : "Vysoký tarif");
        v.setTextViewText(R.id.ranges, dialRanges(UpcomingPeriods.of(s, now), status, today));
    }

    /** Popisek v kruhu 2×2, kde chybí štítek: "NT do", "VT do zítra". */
    static String dialNarrowLabel(TariffStatus status, LocalDateTime now) {
        return (status.kind == TariffStatus.Kind.LOW ? "NT " : "VT ") + (status.switches ? dialLabel(status, now) : "do");
    }

    static String dialNoTodayAction(TariffStatus.Kind kind) {
        return kind == TariffStatus.Kind.NO_DATA ? "Klepněte a stáhněte časy" : "Klepněte a\u00A0obnovte";
    }

    /** Nad časem v kruhu: "do", "do zítra", "do so"; bez dalšího přepnutí "data do". */
    static String dialLabel(TariffStatus status, LocalDateTime now) {
        if (!status.switches) return "data do";
        LocalDate day = status.changeAt.toLocalDate(), today = now.toLocalDate();
        if (day.equals(today) || isMidnightAfter(status.changeAt, today)) return "do";
        if (day.equals(today.plusDays(1))) return "do zítra";
        return "do " + HdoFormat.WEEKDAY_SHORT[day.getDayOfWeek().getValue() - 1];
    }

    /** Čas v kruhu; dnešní půlnoc jako "24:00". */
    static String dialTime(TariffStatus status, LocalDateTime now) {
        return isMidnightAfter(status.changeAt, now.toLocalDate())
                ? "24:00" : HdoFormat.time(HdoFormat.minuteOfDay(status.changeAt));
    }

    private static boolean isMidnightAfter(LocalDateTime t, LocalDate today) {
        return t.equals(today.plusDays(1).atStartOfDay());
    }

    /** Další úseky pod sebou s popiskem „další“ / „zítra“; při docházejících datech jen první a varování. */
    private static CharSequence dialRanges(UpcomingPeriods next, TariffStatus status, LocalDate today) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        int max = status.expiringSoon ? 1 : 2; // ani den s mnoha úseky se nedotkne okrajů
        if (!next.isEmpty()) {
            append(b, next.tomorrow ? "zítra" : "další", new RelativeSizeSpan(0.9f), new ForegroundColorSpan(0xFF80868B));
            b.append('\n').append(next.text(max, "\n"));
        }
        if (status.expiringSoon) {
            if (b.length() > 0) b.append('\n');
            append(b, "⚠ Data jen do " + HdoFormat.dayMonth(today), new ForegroundColorSpan(0xFFF5A962));
        }
        return b;
    }

    // ------------------------------------------------------------------ Odpočet

    private static void renderCountdown(Context context, RemoteViews v, boolean narrow,
                                        HdoSchedule s, TariffStatus status, LocalDateTime now) {
        if (narrow) {
            v.setTextViewTextSize(R.id.big, TypedValue.COMPLEX_UNIT_SP, 22);
            v.setTextViewTextSize(R.id.at, TypedValue.COMPLEX_UNIT_SP, 12);
        }
        if (!status.hasToday()) {
            setCountdownChip(context, v, R.drawable.chip_expired_light, R.color.countdown_warn, noTodayTitle(status.kind));
            v.setViewVisibility(R.id.at, View.GONE);
            v.setTextViewText(R.id.big, status.kind == TariffStatus.Kind.NO_DATA ? "Stáhněte časy" : "Obnovte časy");
            v.setTextViewText(R.id.warn, "Klepněte a opište kód z obrázku");
            v.setTextColor(R.id.warn, context.getColor(R.color.text_secondary));
            v.setViewVisibility(R.id.bar, View.GONE);
            v.setViewVisibility(R.id.axis, View.GONE);
            return;
        }

        boolean low = status.kind == TariffStatus.Kind.LOW;
        LocalDate today = now.toLocalDate();
        setCountdownChip(context, v, low ? R.drawable.chip_low_light : R.drawable.chip_high_light,
                low ? R.color.text_ok : R.color.text, low ? "Nízký tarif" : "Vysoký tarif");
        // Stav říká jen štítek; zbytek je pro oba tarify stejný: „ještě 2 h“ a pod tím „do 13:00“.
        SpannableStringBuilder big = new SpannableStringBuilder();
        append(big, "ještě ", new RelativeSizeSpan(0.5f), new ForegroundColorSpan(context.getColor(R.color.text_secondary)));
        big.append(HdoFormat.remaining(minutesLeft(status, now)));
        v.setTextViewText(R.id.big, big);
        v.setTextViewText(R.id.at, status.switches ? "do " + HdoFormat.when(now, status.changeAt) : "dál chybí data");

        // vpravo nahoře při NT další úsek (ve VT míří odpočet právě na něj); na 2×2 se nevejde
        UpcomingPeriods next = UpcomingPeriods.of(s, now);
        boolean showNext = !narrow && low && !status.expiringSoon && !next.isEmpty();
        v.setViewVisibility(R.id.next, showNext ? View.VISIBLE : View.GONE);
        if (showNext) v.setTextViewText(R.id.next, countdownNext(next));

        Bitmap bar = Bitmap.createBitmap(BAR_W, COUNTDOWN_BAR_H, Bitmap.Config.ARGB_8888);
        TariffBar.draw(new Canvas(bar), BAR_W, COUNTDOWN_BAR_H, s.segments(today), HdoFormat.minuteOfDay(now),
                countdownBarStyle(context));
        v.setImageViewBitmap(R.id.bar, bar);
        v.setContentDescription(R.id.bar, "Dnes nízký tarif: " + s.describeDay(today));

        v.setViewVisibility(R.id.axis, status.expiringSoon || narrow ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.warn, status.expiringSoon ? View.VISIBLE : View.GONE);
        if (status.expiringSoon) v.setTextViewText(R.id.warn, HdoFormat.dataOnlyUntil(today, "klepněte a obnovte"));
    }

    /** Vpravo nahoře při NT: "další NT 20:00–22:00", "zítra NT 00:00–06:00". */
    static String countdownNext(UpcomingPeriods next) {
        return (next.tomorrow ? "zítra NT " : "další NT ") + HdoFormat.unbreakable(next.first().label());
    }

    private static void setCountdownChip(Context context, RemoteViews v, int background, int textColor, String text) {
        v.setInt(R.id.chip, "setBackgroundResource", background);
        v.setTextColor(R.id.chip, context.getColor(textColor));
        v.setTextViewText(R.id.chip, "● " + text);
    }

    private static TariffBar.Style countdownBarStyle(Context context) {
        TariffBar.Style st = new TariffBar.Style();
        st.trackColor = 0xFFE8EAED;
        st.segmentColor = context.getColor(R.color.tariff_low);
        st.activeSegmentColor = st.segmentColor;
        st.tickColor = 0xFFFFFFFF; // rysky po 6 h jako úzké mezery v pruhu
        st.trackHeight = COUNTDOWN_BAR_H;
        st.tickWidth = 3;
        st.tickInset = 0;
        st.markerColor = 0xFF202124;
        st.markerOutlineColor = 0xFFFFFFFF;
        st.markerWidth = 5;
        st.markerOutline = 3;
        st.markerRadius = 1;
        st.pastFade = 0.6f;
        st.minSegmentWidth = 4; // i 15 min úsek je vidět
        return st;
    }

    // ------------------------------------------------------------------ společné

    private static long minutesLeft(TariffStatus status, LocalDateTime now) {
        return ChronoUnit.MINUTES.between(now.truncatedTo(ChronoUnit.MINUTES), status.changeAt);
    }

    private static String noTodayText(TariffStatus.Kind kind) {
        switch (kind) {
            case NO_DATA: return "Klepněte a stáhněte časy NT";
            case EXPIRED: return "Časy vypršely – klepněte a obnovte";
            default: return "Dnes chybí časy – klepněte a obnovte";
        }
    }

    private static String noTodayTitle(TariffStatus.Kind kind) {
        switch (kind) {
            case NO_DATA: return "Bez dat";
            case EXPIRED: return "Data vypršela";
            default: return "Chybí data"; // „Dnes chybí data“ se do štítku 3×2 nevejde
        }
    }

    private static void append(SpannableStringBuilder b, String text, Object... spans) {
        int start = b.length();
        b.append(text);
        for (Object span : spans) b.setSpan(span, start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}

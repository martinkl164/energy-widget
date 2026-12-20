package cz.hdo.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.TypefaceSpan;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Widget na plochu: jen přenese {@link WidgetModel} do RemoteViews ve zvoleném vzhledu ({@link WidgetStyle}).
 * Co se ukáže, rozhoduje model; stav počítá {@link TariffStatus}, překreslení plánuje {@link WidgetAlarms}.
 */
public class HdoWidget extends AppWidgetProvider {

    private static final int BAR_W = 720, BAR_H = 48;
    private static final int COUNTDOWN_BAR_H = 42;
    private static final int DIAL_PX = 360;

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        updateAll(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        updateAll(context); // změna velikosti: před Androidem 12 jiné rozložení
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
        WidgetStyle look = HdoStore.widgetStyle(context);
        LocalDateTime now = LocalDateTime.now();
        TariffStatus status = TariffStatus.of(schedule, now);
        // pruh a kruh jsou pro všechny velikosti stejné: jeden obrázek pro všechna rozložení i widgety
        Pictures pictures = new Pictures(context, look, schedule, status, now);
        for (int id : ids) {
            manager.updateAppWidget(id, views(context, look, manager.getAppWidgetOptions(id), schedule, now, pictures));
        }
        WidgetAlarms.schedule(context, status.nextRedraw, look.showsCountdown()
                ? WidgetAlarms.COUNTDOWN_REFRESH_MS : WidgetAlarms.MARKER_REFRESH_MS);
    }

    /**
     * Android 12+: všechna rozložení vzhledu, spouštěč ukáže to, které se vejde (i po změně velikosti a otočení).
     * Starší: rozložení podle šířky, kterou spouštěč hlásí na výšku.
     */
    private static RemoteViews views(Context context, WidgetStyle look, Bundle options,
                                     HdoSchedule s, LocalDateTime now, Pictures pictures) {
        if (Build.VERSION.SDK_INT >= 31) {
            // spouštěč vybere rozložení s největší šířkou, která se do widgetu vejde (výška 0 = libovolná)
            Map<SizeF, RemoteViews> bySize = new LinkedHashMap<>();
            for (WidgetModel.Arrangement a : WidgetModel.Arrangement.values()) {
                int minWidth = WidgetModel.minWidthDp(look, a);
                if (minWidth == Integer.MAX_VALUE) continue; // vzhled toto rozložení nemá
                bySize.put(new SizeF(minWidth, 0), render(context, WidgetModel.of(look, a, s, now), pictures));
            }
            return new RemoteViews(bySize);
        }
        int widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        return render(context, WidgetModel.of(look, WidgetModel.arrangement(look, widthDp), s, now), pictures);
    }

    private static RemoteViews render(Context context, WidgetModel m, Pictures pictures) {
        RemoteViews v;
        switch (m.look) {
            case DIAL:
                v = new RemoteViews(context.getPackageName(),
                        m.arrangement == WidgetModel.Arrangement.SMALL ? R.layout.widget_dial_small : R.layout.widget_dial);
                renderDial(context, v, m, pictures);
                break;
            case COUNTDOWN:
                v = new RemoteViews(context.getPackageName(), R.layout.widget_countdown);
                renderCountdown(context, v, m, pictures);
                break;
            default:
                v = new RemoteViews(context.getPackageName(), R.layout.widget);
                renderClassic(context, v, m, pictures);
        }
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0,
                new Intent(context, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }

    // ------------------------------------------------------------------ Barevný

    private static void renderClassic(Context context, RemoteViews v, WidgetModel m, Pictures pictures) {
        v.setInt(R.id.root, "setBackgroundResource", m.tone == WidgetModel.Tone.LOW ? R.drawable.bg_low
                : m.tone == WidgetModel.Tone.WARNING ? R.drawable.bg_expired : R.drawable.bg_high);
        v.setTextViewText(R.id.status, m.title);
        CharSequence detail = m.headline;
        if (m.headlineStrong) {
            SpannableStringBuilder d = new SpannableStringBuilder();
            append(d, m.headline, new TypefaceSpan("sans-serif-medium"));
            detail = d;
        }
        v.setTextViewText(R.id.detail, detail);
        v.setTextViewTextSize(R.id.detail, TypedValue.COMPLEX_UNIT_SP, m.headlineSp);
        setPicture(v, R.id.bar, m.dayBar ? pictures.bar : null, pictures.description);
        // varování nahradí řádek s úseky; kontext bez dat má odstup od výzvy
        setText(v, R.id.today, m.warning != null ? m.warning : m.list);
        v.setViewPadding(R.id.today, 0, m.gapAboveList ? dp(context, 6) : 0, 0, 0);
    }

    // ------------------------------------------------------------------ Ciferník

    private static void renderDial(Context context, RemoteViews v, WidgetModel m, Pictures pictures) {
        // launcher znovu použije tytéž views (stejný layout): každou hodnotu nastavit vždy
        v.setImageViewBitmap(R.id.dial, m.dayBar ? pictures.dial : pictures.emptyDial);
        v.setContentDescription(R.id.dial, m.dayBar ? pictures.description : null);
        v.setTextViewText(R.id.dial_label, m.ringLabel);
        v.setTextViewTextSize(R.id.dial_label, TypedValue.COMPLEX_UNIT_SP, m.ringLabelSp);
        v.setTextViewText(R.id.dial_time, m.ringTime);
        v.setTextViewText(R.id.detail, m.headline);
        v.setTextViewTextSize(R.id.detail, TypedValue.COMPLEX_UNIT_SP, m.headlineSp);
        v.setTextColor(R.id.detail, context.getColor(m.headlineWarning ? R.color.dial_warn : R.color.dial_text));

        if (m.arrangement == WidgetModel.Arrangement.SMALL) {
            // 2×2 nemá štítek: tarif říká barva popisku v kruhu
            v.setTextColor(R.id.dial_label, context.getColor(m.tone == WidgetModel.Tone.LOW ? R.color.dial_low
                    : m.tone == WidgetModel.Tone.HIGH ? R.color.dial_high_label : R.color.dial_muted));
            return;
        }
        v.setInt(R.id.chip, "setBackgroundResource", m.tone == WidgetModel.Tone.LOW ? R.drawable.chip_low
                : m.tone == WidgetModel.Tone.HIGH ? R.drawable.chip_high : R.drawable.chip_expired);
        v.setTextViewText(R.id.chip, m.title);

        // pod sebou: „další“ / „zítra“, úseky, varování
        SpannableStringBuilder b = new SpannableStringBuilder();
        if (m.listHeading != null) {
            append(b, m.listHeading, new RelativeSizeSpan(0.9f),
                    new ForegroundColorSpan(context.getColor(R.color.dial_list_heading)));
            b.append('\n');
        }
        if (m.list != null) b.append(m.list);
        if (m.warning != null) {
            if (b.length() > 0) b.append('\n');
            append(b, m.warning, new ForegroundColorSpan(context.getColor(R.color.dial_warn)));
        }
        setText(v, R.id.ranges, b.length() == 0 ? null : b);
        v.setTextViewTextSize(R.id.ranges, TypedValue.COMPLEX_UNIT_SP, m.listSp);
    }

    // ------------------------------------------------------------------ Odpočet

    private static void renderCountdown(Context context, RemoteViews v, WidgetModel m, Pictures pictures) {
        // 2×2 a 3×2 sdílí layout: po změně velikosti musí odsazení vrátit zpět
        int side = dp(context, m.arrangement == WidgetModel.Arrangement.SMALL ? 12 : 16), top = dp(context, 12);
        v.setViewPadding(R.id.root, side, top, side, top);
        int chipBackground, chipText;
        switch (m.tone) {
            case LOW: chipBackground = R.drawable.chip_low_light; chipText = R.color.text_ok; break;
            case HIGH: chipBackground = R.drawable.chip_high_light; chipText = R.color.text; break;
            default: chipBackground = R.drawable.chip_expired_light; chipText = R.color.countdown_warn;
        }
        v.setInt(R.id.chip, "setBackgroundResource", chipBackground);
        v.setTextColor(R.id.chip, context.getColor(chipText));
        v.setTextViewText(R.id.chip, "● " + m.title);
        setText(v, R.id.next, m.corner);

        SpannableStringBuilder big = new SpannableStringBuilder();
        if (m.headlinePrefix != null) {
            append(big, m.headlinePrefix, new RelativeSizeSpan(m.headlinePrefixSp / m.headlineSp),
                    new ForegroundColorSpan(context.getColor(R.color.text_secondary)));
        }
        big.append(m.headline);
        v.setTextViewText(R.id.big, big);
        v.setTextViewTextSize(R.id.big, TypedValue.COMPLEX_UNIT_SP, m.headlineSp);
        setText(v, R.id.at, m.sub);
        v.setTextViewTextSize(R.id.at, TypedValue.COMPLEX_UNIT_SP, m.subSp);
        // bez řádku „do …“ drží odstup nad pruhem velký čas
        v.setViewPadding(R.id.big, 0, 0, 0, m.sub == null && m.dayBar ? dp(context, 8) : 0);

        setPicture(v, R.id.bar, m.dayBar ? pictures.bar : null, pictures.description);
        v.setViewVisibility(R.id.axis, m.axis ? View.VISIBLE : View.GONE);
        // varování oranžově, kontext bez dat šedě
        setText(v, R.id.warn, m.warning != null ? m.warning : m.list);
        v.setTextColor(R.id.warn, context.getColor(m.warning != null ? R.color.countdown_warn : R.color.text_secondary));
    }

    // ------------------------------------------------------------------ obrázky

    /** Pruh dne a kruh, nakreslené jednou pro všechna rozložení a widgety. */
    private static final class Pictures {
        Bitmap bar, dial, emptyDial;
        String description;

        Pictures(Context context, WidgetStyle look, HdoSchedule s, TariffStatus status, LocalDateTime now) {
            if (!status.hasToday()) {
                if (look == WidgetStyle.DIAL) emptyDial = dial(context, null, null);
                return;
            }
            LocalDate today = now.toLocalDate();
            int minute = HdoFormat.minuteOfDay(now);
            description = "Dnes nízký tarif: " + s.describeDay(today);
            switch (look) {
                case DIAL:
                    dial = dial(context, s.segments(today), minute);
                    break;
                case COUNTDOWN:
                    bar = Bitmap.createBitmap(BAR_W, COUNTDOWN_BAR_H, Bitmap.Config.ARGB_8888);
                    TariffBar.draw(new Canvas(bar), BAR_W, COUNTDOWN_BAR_H, s.segments(today), minute,
                            countdownBarStyle(context));
                    break;
                default:
                    bar = Bitmap.createBitmap(BAR_W, BAR_H, Bitmap.Config.ARGB_8888);
                    TariffBar.draw(new Canvas(bar), BAR_W, BAR_H, s.segments(today), minute,
                            classicBarStyle(context, status.kind == TariffStatus.Kind.LOW));
            }
        }

        private static Bitmap dial(Context context, List<Segment> segments, Integer minute) {
            TariffDial.Colors c = new TariffDial.Colors();
            c.track = context.getColor(R.color.dial_track);
            c.segment = context.getColor(R.color.dial_segment);
            c.dot = context.getColor(R.color.dial_dot);
            c.dotOutline = context.getColor(R.color.dial_dot_outline);
            Bitmap b = Bitmap.createBitmap(DIAL_PX, DIAL_PX, Bitmap.Config.ARGB_8888);
            TariffDial.draw(new Canvas(b), DIAL_PX, segments, minute, c);
            return b;
        }
    }

    private static TariffBar.Style classicBarStyle(Context context, boolean low) {
        TariffBar.Style st = new TariffBar.Style();
        int segment = context.getColor(low ? R.color.classic_bar_segment_low : R.color.tariff_low_light);
        st.trackColor = context.getColor(R.color.classic_bar_track);
        st.segmentColor = segment;
        st.activeSegmentColor = segment;
        st.tickColor = context.getColor(R.color.classic_bar_tick);
        st.markerColor = context.getColor(R.color.classic_bar_marker);
        st.markerOutlineColor = context.getColor(R.color.classic_bar_marker_outline);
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

    private static TariffBar.Style countdownBarStyle(Context context) {
        TariffBar.Style st = new TariffBar.Style();
        st.trackColor = context.getColor(R.color.countdown_bar_track);
        st.segmentColor = context.getColor(R.color.tariff_low);
        st.activeSegmentColor = st.segmentColor;
        st.tickColor = context.getColor(R.color.countdown_bar_tick); // rysky po 6 h jako úzké mezery v pruhu
        st.trackHeight = COUNTDOWN_BAR_H;
        st.tickWidth = 3;
        st.tickInset = 0;
        st.markerColor = context.getColor(R.color.countdown_bar_marker);
        st.markerOutlineColor = context.getColor(R.color.countdown_bar_marker_outline);
        st.markerWidth = 5;
        st.markerOutline = 3;
        st.markerRadius = 1;
        st.pastFade = 0.6f;
        st.minSegmentWidth = 4; // i 15 min úsek je vidět
        return st;
    }

    // ------------------------------------------------------------------ společné

    /** Text, nebo skrýt (null). */
    private static void setText(RemoteViews v, int id, CharSequence text) {
        v.setViewVisibility(id, text == null ? View.GONE : View.VISIBLE);
        if (text != null) v.setTextViewText(id, text);
    }

    /** Obrázek, nebo skrýt (null). */
    private static void setPicture(RemoteViews v, int id, Bitmap picture, String description) {
        v.setViewVisibility(id, picture == null ? View.GONE : View.VISIBLE);
        if (picture == null) return;
        v.setImageViewBitmap(id, picture);
        v.setContentDescription(id, description);
    }

    private static int dp(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    private static void append(SpannableStringBuilder b, String text, Object... spans) {
        int start = b.length();
        b.append(text);
        for (Object span : spans) b.setSpan(span, start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}

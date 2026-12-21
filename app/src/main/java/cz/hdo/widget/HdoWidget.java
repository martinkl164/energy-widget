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
    /**
     * Pruh je navržený v BAR_W × BAR_H px pro 20 dp vysoký a asi 300 dp široký pohled (2,4 px na dp), kruh v DIAL_PX.
     * Na hustší obrazovce (S25 Ultra QHD+: 3,5 px na dp) se oba nakreslí úměrně větší, ať zůstanou ostré
     * i v největším tvaru. Výška pruhu v obrázku na 1 dp (obrázek se roztáhne na výšku pohledu z rozložení):
     */
    private static final float BAR_PX_PER_DP = BAR_H / 20f, COUNTDOWN_BAR_PX_PER_DP = COUNTDOWN_BAR_H / 14f;
    private static final int[] AXIS = {R.id.axis0, R.id.axis6, R.id.axis12, R.id.axis18, R.id.axis24};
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
     * Android 12+: všechny tvary vzhledu, spouštěč ukáže ten, který se vejde (i po změně velikosti a otočení).
     * Starší: jedno rozložení pro obě otočení, tak tvar podle nejmenších rozměrů (šířka na výšku, výška na šířku);
     * vysoký tvar by se při otočení na šířku ořízl.
     *
     * <p>Meze tvarů jsou pro běžné písmo; s větším písmem v systému roste text, ne widget, tak se meze
     * zvětší ve stejném poměru (viz {@link WidgetModel#form(WidgetStyle, int, int, float)}).
     */
    private static RemoteViews views(Context context, WidgetStyle look, Bundle options,
                                     HdoSchedule s, LocalDateTime now, Pictures pictures) {
        float fontScale = context.getResources().getConfiguration().fontScale;
        if (Build.VERSION.SDK_INT >= 31) {
            // spouštěč vybere tvar, jehož nejmenší rozměry se do widgetu vejdou a jsou mu nejblíž
            float scale = Math.max(1f, fontScale);
            Map<SizeF, RemoteViews> bySize = new LinkedHashMap<>();
            for (WidgetModel.Form f : WidgetModel.Form.values()) {
                SizeF min = new SizeF(WidgetModel.minWidthDp(look, f.width) * scale,
                        WidgetModel.minHeightDp(f.height) * scale);
                bySize.put(min, render(context, WidgetModel.of(look, f, s, now), pictures));
            }
            return new RemoteViews(bySize);
        }
        int widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        int heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
        return render(context, WidgetModel.of(look, WidgetModel.form(look, widthDp, heightDp, fontScale), s, now),
                pictures);
    }

    /** Rozložení tvaru: vysoké tvary mají vlastní (výšku pohledů před Androidem 12 nastaví jen rozložení). */
    private static int layout(WidgetModel m) {
        boolean tall = m.form.tall();
        switch (m.look) {
            case DIAL:
                if (m.width() == WidgetModel.Width.SMALL) {
                    return tall ? R.layout.widget_dial_small_tall : R.layout.widget_dial_small;
                }
                if (!tall) return R.layout.widget_dial;
                return m.width() == WidgetModel.Width.WIDE ? R.layout.widget_dial_wide_tall : R.layout.widget_dial_tall;
            case COUNTDOWN:
                return tall ? R.layout.widget_countdown_tall : R.layout.widget_countdown;
            default:
                return tall ? R.layout.widget_tall : R.layout.widget;
        }
    }

    private static RemoteViews render(Context context, WidgetModel m, Pictures pictures) {
        RemoteViews v = new RemoteViews(context.getPackageName(), layout(m));
        switch (m.look) {
            case DIAL:
                renderDial(context, v, m, pictures);
                break;
            case COUNTDOWN:
                renderCountdown(context, v, m, pictures);
                break;
            default:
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
        v.setTextViewTextSize(R.id.status, TypedValue.COMPLEX_UNIT_SP, m.titleSp);
        CharSequence detail = m.headline;
        if (m.headlineStrong) {
            SpannableStringBuilder d = new SpannableStringBuilder();
            append(d, m.headline, new TypefaceSpan("sans-serif-medium"));
            detail = d;
        }
        v.setTextViewText(R.id.detail, detail);
        v.setTextViewTextSize(R.id.detail, TypedValue.COMPLEX_UNIT_SP, m.headlineSp);
        setPicture(v, R.id.bar, m.dayBar ? pictures.bar(m.form) : null, pictures.description);
        // varování nahradí řádek s úseky; kontext bez dat má odstup od výzvy
        setText(v, R.id.today, m.warning != null ? m.warning : m.list);
        v.setTextViewTextSize(R.id.today, TypedValue.COMPLEX_UNIT_SP, m.listSp);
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
        v.setTextViewTextSize(R.id.dial_time, TypedValue.COMPLEX_UNIT_SP, m.ringTimeSp);
        v.setTextViewText(R.id.detail, m.headline);
        v.setTextViewTextSize(R.id.detail, TypedValue.COMPLEX_UNIT_SP, m.headlineSp);
        v.setTextColor(R.id.detail, context.getColor(m.headlineWarning ? R.color.dial_warn : R.color.dial_text));

        if (m.width() == WidgetModel.Width.SMALL) {
            // 2×2 nemá štítek: tarif říká barva popisku v kruhu
            v.setTextColor(R.id.dial_label, context.getColor(m.tone == WidgetModel.Tone.LOW ? R.color.dial_low
                    : m.tone == WidgetModel.Tone.HIGH ? R.color.dial_high_label : R.color.dial_muted));
            return;
        }
        v.setInt(R.id.chip, "setBackgroundResource", m.tone == WidgetModel.Tone.LOW ? R.drawable.chip_low
                : m.tone == WidgetModel.Tone.HIGH ? R.drawable.chip_high : R.drawable.chip_expired);
        v.setTextViewText(R.id.chip, m.title);
        v.setTextViewTextSize(R.id.chip, TypedValue.COMPLEX_UNIT_SP, m.titleSp);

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
        // 2×2 a širší sdílí layout: po změně velikosti musí odsazení vrátit zpět
        boolean small = m.width() == WidgetModel.Width.SMALL, tall = m.form.tall();
        int side = dp(context, small ? 12 : tall ? 14 : 16), top = dp(context, tall ? 14 : 12);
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
        v.setTextViewTextSize(R.id.chip, TypedValue.COMPLEX_UNIT_SP, m.titleSp);
        setText(v, R.id.next, m.corner);
        v.setTextViewTextSize(R.id.next, TypedValue.COMPLEX_UNIT_SP, m.cornerSp);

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
        // bez řádku „do …“ drží odstup nad pruhem velký čas (vysoký tvar má nad pruhem volné místo)
        v.setViewPadding(R.id.big, 0, 0, 0, m.sub == null && m.dayBar && !tall ? dp(context, 8) : 0);

        setPicture(v, R.id.bar, m.dayBar ? pictures.bar(m.form) : null, pictures.description);
        v.setViewVisibility(R.id.axis, m.axis ? View.VISIBLE : View.GONE);
        for (int id : AXIS) v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, m.axisSp);
        // varování oranžově, kontext bez dat šedě
        setText(v, R.id.warn, m.warning != null ? m.warning : m.list);
        v.setTextViewTextSize(R.id.warn, TypedValue.COMPLEX_UNIT_SP, m.listSp);
        v.setTextColor(R.id.warn, context.getColor(m.warning != null ? R.color.countdown_warn : R.color.text_secondary));
    }

    // ------------------------------------------------------------------ obrázky

    /**
     * Pruh dne a kruh, nakreslené jednou pro všechna rozložení a widgety. Pruh je ve dvou výškách (nízké
     * a vysoké tvary), ať se roztažením na výšku pohledu nezdeformuje ryska „teď“.
     */
    private static final class Pictures {
        Bitmap compactBar, tallBar, dial, emptyDial;
        String description;
        /** Kolikrát větší než návrh: hustota obrazovky proti 2,4 px na dp, nikdy menší než návrh. */
        final float scale;

        Bitmap bar(WidgetModel.Form f) {
            return f.tall() ? tallBar : compactBar;
        }

        Pictures(Context context, WidgetStyle look, HdoSchedule s, TariffStatus status, LocalDateTime now) {
            scale = Math.max(1f, context.getResources().getDisplayMetrics().density / BAR_PX_PER_DP);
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
                default: {
                    // výška pruhu v dp je stejná ve všech nízkých a ve všech vysokých tvarech vzhledu
                    boolean countdown = look == WidgetStyle.COUNTDOWN, low = status.kind == TariffStatus.Kind.LOW;
                    for (WidgetModel.Form f : new WidgetModel.Form[] {
                            WidgetModel.Form.MEDIUM_COMPACT, WidgetModel.Form.MEDIUM_TALL}) {
                        int barDp = WidgetModel.Sizes.of(look, f).barDp;
                        int w = Math.round(BAR_W * scale);
                        int h = Math.round(barDp * (countdown ? COUNTDOWN_BAR_PX_PER_DP : BAR_PX_PER_DP) * scale);
                        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                        TariffBar.draw(new Canvas(b), w, h, s.segments(today), minute,
                                countdown ? countdownBarStyle(context, h, scale) : classicBarStyle(context, low, h, scale));
                        if (f.tall()) tallBar = b;
                        else compactBar = b;
                    }
                }
            }
        }

        private static Bitmap dial(Context context, List<Segment> segments, Integer minute) {
            TariffDial.Colors c = new TariffDial.Colors();
            c.track = context.getColor(R.color.dial_track);
            c.segment = context.getColor(R.color.dial_segment);
            c.dot = context.getColor(R.color.dial_dot);
            c.dotOutline = context.getColor(R.color.dial_dot_outline);
            // největší kruh ze všech tvarů v px obrazovky, aspoň návrh
            int px = Math.max(DIAL_PX, Math.round(maxRingDp() * context.getResources().getDisplayMetrics().density));
            Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            TariffDial.draw(new Canvas(b), px, segments, minute, c);
            return b;
        }
    }

    private static int maxRingDp() {
        int max = 0;
        for (WidgetModel.Form f : WidgetModel.Form.values()) max = Math.max(max, WidgetModel.Sizes.of(WidgetStyle.DIAL, f).ringDp);
        return max;
    }

    /** Pruh Barevného; heightPx výška obrázku, k zvětšení návrhu (rysky a čára „teď“ v px návrhu × k). */
    private static TariffBar.Style classicBarStyle(Context context, boolean low, int heightPx, float k) {
        TariffBar.Style st = new TariffBar.Style();
        int segment = context.getColor(low ? R.color.classic_bar_segment_low : R.color.tariff_low_light);
        st.trackColor = context.getColor(R.color.classic_bar_track);
        st.segmentColor = segment;
        st.activeSegmentColor = segment;
        st.tickColor = context.getColor(R.color.classic_bar_tick);
        st.markerColor = context.getColor(R.color.classic_bar_marker);
        st.markerOutlineColor = context.getColor(R.color.classic_bar_marker_outline);
        st.trackHeight = heightPx * 28f / BAR_H; // stopa 28 ze 48 px, zbytek je pro čáru „teď“
        st.tickWidth = 2 * k;
        st.tickInset = 6 * k;
        st.markerWidth = 4 * k;
        st.markerOutline = 2 * k;
        st.markerRadius = 2 * k;
        st.pastFade = 0.55f;
        st.minSegmentWidth = 6 * k;
        return st;
    }

    /** Pruh Odpočtu; heightPx výška obrázku, k zvětšení návrhu. */
    private static TariffBar.Style countdownBarStyle(Context context, int heightPx, float k) {
        TariffBar.Style st = new TariffBar.Style();
        st.trackColor = context.getColor(R.color.countdown_bar_track);
        st.segmentColor = context.getColor(R.color.tariff_low);
        st.activeSegmentColor = st.segmentColor;
        st.tickColor = context.getColor(R.color.countdown_bar_tick); // rysky po 6 h jako úzké mezery v pruhu
        st.trackHeight = heightPx;
        st.tickWidth = 3 * k;
        st.tickInset = 0;
        st.markerColor = context.getColor(R.color.countdown_bar_marker);
        st.markerOutlineColor = context.getColor(R.color.countdown_bar_marker_outline);
        st.markerWidth = 5 * k;
        st.markerOutline = 3 * k;
        st.markerRadius = 1 * k;
        st.pastFade = 0.6f;
        st.minSegmentWidth = 4 * k; // i 15 min úsek je vidět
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

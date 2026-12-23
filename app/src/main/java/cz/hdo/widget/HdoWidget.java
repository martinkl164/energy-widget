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

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Widget na plochu: jen přenese {@link WidgetModel} do RemoteViews ve zvoleném vzhledu ({@link WidgetStyle}).
 * Co se ukáže, rozhoduje model; stav počítá {@link TariffStatus}, překreslení plánuje {@link WidgetAlarms}.
 */
public class HdoWidget extends AppWidgetProvider {

    /**
     * Obrázek pruhu má šířku pro asi 300 dp široký pohled (na skutečnou se roztáhne) a výšku z modelu. Kreslí se
     * v hustotě obrazovky (S25 Ultra QHD+: 3,5 px na dp), ať zůstane ostrý, nejméně v MIN_PX_PER_DP; kruh aspoň v DIAL_PX.
     */
    private static final int BAR_WIDTH_DP = 300;
    private static final float MIN_PX_PER_DP = 2.4f;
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

        HdoSchedule schedule = HdoStore.scheduleSource(context).schedule();
        WidgetStyle look = HdoStore.widgetStyle(context);
        LocalDateTime now = TariffClock.SYSTEM.now();
        TariffStatus status = TariffStatus.of(schedule, now);
        // obraz dne je pro všechny velikosti stejný: jeden obrázek pro všechna rozložení i widgety
        Pictures pictures = new Pictures(context);
        for (int id : ids) {
            manager.updateAppWidget(id, views(context, look, manager.getAppWidgetOptions(id), schedule, status, now, pictures));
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
                                     HdoSchedule s, TariffStatus status, LocalDateTime now, Pictures pictures) {
        float fontScale = context.getResources().getConfiguration().fontScale;
        if (Build.VERSION.SDK_INT >= 31) {
            // spouštěč vybere tvar, jehož nejmenší rozměry se do widgetu vejdou a jsou mu nejblíž
            float scale = Math.max(1f, fontScale);
            Map<SizeF, RemoteViews> bySize = new LinkedHashMap<>();
            for (WidgetModel.Form f : WidgetModel.Form.values()) {
                SizeF min = new SizeF(WidgetModel.minWidthDp(look, f.width) * scale,
                        WidgetModel.minHeightDp(f.height) * scale);
                bySize.put(min, render(context, WidgetModel.of(look, f, s, status, now), pictures));
            }
            return new RemoteViews(bySize);
        }
        int widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        int heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
        return render(context, WidgetModel.of(look, WidgetModel.form(look, widthDp, heightDp, fontScale), s, status, now),
                pictures);
    }

    /** Rozložení tvaru (výběr viz {@link WidgetLayout}); nová hodnota bez rozložení se nepřeloží. */
    private static int layout(WidgetModel m) {
        return switch (WidgetLayout.of(m.look, m.form)) {
            case CLASSIC -> R.layout.widget;
            case CLASSIC_TALL -> R.layout.widget_tall;
            case DIAL -> R.layout.widget_dial;
            case DIAL_TALL -> R.layout.widget_dial_tall;
            case DIAL_WIDE_TALL -> R.layout.widget_dial_wide_tall;
            case DIAL_SMALL -> R.layout.widget_dial_small;
            case DIAL_SMALL_TALL -> R.layout.widget_dial_small_tall;
            case COUNTDOWN -> R.layout.widget_countdown;
            case COUNTDOWN_TALL -> R.layout.widget_countdown_tall;
        };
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
        setBar(v, m, pictures);
        // varování nahradí řádek s úseky; kontext bez dat má odstup od výzvy
        setText(v, R.id.today, m.warning != null ? m.warning : m.list);
        v.setTextViewTextSize(R.id.today, TypedValue.COMPLEX_UNIT_SP, m.listSp);
        v.setViewPadding(R.id.today, 0, m.gapAboveList ? dp(context, 6) : 0, 0, 0);
    }

    // ------------------------------------------------------------------ Ciferník

    private static void renderDial(Context context, RemoteViews v, WidgetModel m, Pictures pictures) {
        // launcher znovu použije tytéž views (stejný layout): každou hodnotu nastavit vždy
        v.setImageViewBitmap(R.id.dial, pictures.dial(m));
        v.setContentDescription(R.id.dial, m.day == null ? null : m.day.spoken);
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

        setBar(v, m, pictures);
        v.setViewVisibility(R.id.axis, m.axis ? View.VISIBLE : View.GONE);
        for (int id : AXIS) v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, m.axisSp);
        // varování oranžově, kontext bez dat šedě
        setText(v, R.id.warn, m.warning != null ? m.warning : m.list);
        v.setTextViewTextSize(R.id.warn, TypedValue.COMPLEX_UNIT_SP, m.listSp);
        v.setTextColor(R.id.warn, context.getColor(m.warning != null ? R.color.countdown_warn : R.color.text_secondary));
    }

    // ------------------------------------------------------------------ obrázky

    /**
     * Pruh dne nebo kruh pro jedno překreslení: každý se nakreslí při prvním použití a sdílí ho všechna rozložení
     * i widgety. Pruh má pro každou výšku z modelu vlastní obrázek, ať se roztažením nezdeformuje čára „teď“.
     */
    private static final class Pictures {
        private final Context context;
        private final float density;
        /** Výška pruhu v dp → obrázek. */
        private final Map<Integer, Bitmap> bars = new HashMap<>();
        private Bitmap dial;

        Pictures(Context context) {
            this.context = context;
            density = context.getResources().getDisplayMetrics().density;
        }

        Bitmap bar(WidgetModel m) {
            return bars.computeIfAbsent(m.barDp, heightDp -> {
                TariffBar.Look look = m.look == WidgetStyle.COUNTDOWN ? TariffBar.Look.COUNTDOWN
                        : m.tone == WidgetModel.Tone.LOW ? TariffBar.Look.CLASSIC_LOW : TariffBar.Look.CLASSIC_HIGH;
                float pxPerDp = Math.max(MIN_PX_PER_DP, density);
                int w = Math.round(BAR_WIDTH_DP * pxPerDp), h = Math.round(heightDp * pxPerDp);
                Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                new TariffBar(context, look, pxPerDp).draw(new Canvas(b), w, h, m.day.segments, m.day.nowMinute, null);
                return b;
            });
        }

        Bitmap dial(WidgetModel m) {
            if (dial != null) return dial;
            TariffDial.Colors c = new TariffDial.Colors();
            c.track = context.getColor(R.color.dial_track);
            c.segment = context.getColor(R.color.dial_segment);
            c.dot = context.getColor(R.color.dial_dot);
            c.dotOutline = context.getColor(R.color.dial_dot_outline);
            // největší kruh ze všech tvarů v px obrazovky, aspoň DIAL_PX
            int px = Math.max(DIAL_PX, Math.round(maxRingDp() * density));
            dial = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            TariffDial.draw(new Canvas(dial), px, m.day, c);
            return dial;
        }
    }

    private static int maxRingDp() {
        int max = 0;
        for (WidgetModel.Form f : WidgetModel.Form.values()) max = Math.max(max, WidgetModel.Sizes.of(WidgetStyle.DIAL, f).ringDp);
        return max;
    }

    // ------------------------------------------------------------------ společné

    /** Text, nebo skrýt (null). */
    private static void setText(RemoteViews v, int id, CharSequence text) {
        v.setViewVisibility(id, text == null ? View.GONE : View.VISIBLE);
        if (text != null) v.setTextViewText(id, text);
    }

    /** Pruh dne, nebo skrýt (bez dnešních dat). */
    private static void setBar(RemoteViews v, WidgetModel m, Pictures pictures) {
        v.setViewVisibility(R.id.bar, m.dayBar ? View.VISIBLE : View.GONE);
        if (!m.dayBar) return;
        v.setImageViewBitmap(R.id.bar, pictures.bar(m));
        v.setContentDescription(R.id.bar, m.day.spoken);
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

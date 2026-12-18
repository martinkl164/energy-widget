package cz.hdo.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.ScaleAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Kalendář časů NT v aplikaci: stav teď, osa hodin a karta pro každý den (stejně jako demo/index.html). */
final class HdoCalendar {

    private static final int TRACK = 0xFFE8EAED, CARD_LINE = 0xFFE3E6E8, GRAY_BG = 0xFFF1F3F4, WEEKEND_BG = 0xFFFDF3E6;
    private static final int MUTED = 0xFF80868B, SECONDARY = 0xFF5F6368, TEXT = 0xFF202124;
    private static final int CHIP_BG = 0xFFE6F4EA, CHIP_TEXT = 0xFF137333, CHIP_PAST = 0xFF9AA0A6;
    private static final int DATE_COL_DP = 58, MAIN_PAD_LEFT_DP = 10, MAIN_PAD_RIGHT_DP = 8, BORDER_DP = 1;
    /** Sloupec se součtem hodin NT vpravo od pruhu. */
    private static final int SUM_COL_DP = 44;
    private static final Locale CS = Locale.forLanguageTag("cs");

    private HdoCalendar() {}

    /** Karta „teď běží…“ nahoře v aplikaci; bez stažených dat se skryje. */
    static void renderStatus(LinearLayout box, TariffStatus status, LocalDate today) {
        box.removeAllViews();
        box.setVisibility(status.kind == TariffStatus.Kind.NO_DATA ? View.GONE : View.VISIBLE);
        if (status.kind != TariffStatus.Kind.NO_DATA) box.addView(statusCard(box.getContext(), status, today));
    }

    /** @param status stav pro {@code now}, jak ho spočítal volající (počítá se jednou pro kartu stavu i kalendář) */
    static void render(LinearLayout root, HdoSchedule s, TariffStatus status, LocalDateTime now) {
        Context ctx = root.getContext();
        root.removeAllViews();

        // bez dat je nahoře jen formulář pro stažení; prázdný kalendář by nic neřekl
        if (status.kind == TariffStatus.Kind.NO_DATA) return;

        root.addView(new AxisView(ctx), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 16)));

        LocalDate today = now.toLocalDate();
        int nowMinute = HdoFormat.minuteOfDay(now);
        for (LocalDate d = today; !d.isAfter(s.lastDate()); d = d.plusDays(1)) {
            root.addView(dayCard(ctx, s.segments(d), d, d.equals(today) ? nowMinute : null));
        }

        String lastText = HdoFormat.weekdayLong(s.lastDate()) + " " + HdoFormat.dayMonth(s.lastDate());
        String footText = status.kind == TariffStatus.Kind.EXPIRED
                ? "Data platila do " + lastText + " Opište nový kód a stáhněte aktuální časy."
                : "Platí do " + lastText + " Pak sem znovu opište kód.";
        TextView foot = text(ctx, footText, 12, SECONDARY, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(ctx, 6), 0, dp(ctx, 4));
        root.addView(foot);
    }

    // ------------------------------------------------------------------ stav

    private static View statusCard(Context ctx, TariffStatus status, LocalDate today) {
        String title, sub;
        int color;
        switch (status.kind) {
            case LOW:
                title = "Teď běží nízký tarif"; sub = status.detail; color = ctx.getColor(R.color.tariff_low);
                break;
            case HIGH:
                title = "Teď běží vysoký tarif"; sub = status.detail; color = ctx.getColor(R.color.tariff_high);
                break;
            default: // EXPIRED, MISSING_TODAY
                title = status.kind == TariffStatus.Kind.MISSING_TODAY ? "Dnes chybí data" : "Data vypršela";
                sub = "stáhněte nové časy níže";
                color = ctx.getColor(R.color.tariff_expired);
        }

        String warning = status.hasToday() && status.expiringSoon ? HdoFormat.dataOnlyUntil(today, "obnovte je níže") : "";

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.TOP); // tečka u nadpisu, i když je pod ním varování
        card.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        card.setBackground(rounded(color, dp(ctx, 14)));

        // tečka 12dp s kroužkem 4dp; u nízkého tarifu kroužek pulzuje (jako box-shadow v HTML)
        FrameLayout dot = new FrameLayout(ctx);
        View ring = new View(ctx);
        ring.setBackground(oval(0x40FFFFFF));
        dot.addView(ring, new FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20), Gravity.CENTER));
        View core = new View(ctx);
        core.setBackground(oval(Color.WHITE));
        dot.addView(core, new FrameLayout.LayoutParams(dp(ctx, 12), dp(ctx, 12), Gravity.CENTER));
        if (status.kind == TariffStatus.Kind.LOW) ring.startAnimation(pulse());
        card.addView(dot, new LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26)));

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(ctx, 9), dp(ctx, 4), 0, 0); // 12dp od tečky: 3dp z rezervy pro pulz + 9dp; nadpis na střed tečky
        texts.addView(text(ctx, title, 15, Color.WHITE, true));
        if (!sub.isEmpty()) texts.addView(text(ctx, sub, 13, 0xE6FFFFFF, false));
        if (!warning.isEmpty()) {
            TextView warningText = text(ctx, warning, 13, Color.WHITE, true);
            warningText.setPadding(0, dp(ctx, 6), 0, 0);
            texts.addView(warningText);
        }
        card.addView(texts);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 16);
        card.setLayoutParams(lp);
        return card;
    }

    private static Animation pulse() {
        AnimationSet set = new AnimationSet(true);
        ScaleAnimation grow = new ScaleAnimation(1f, 1.3f, 1f, 1.3f,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        AlphaAnimation fade = new AlphaAnimation(1f, 0.2f);
        for (Animation a : new Animation[]{grow, fade}) {
            a.setDuration(800);
            a.setRepeatMode(Animation.REVERSE);
            a.setRepeatCount(Animation.INFINITE);
            set.addAnimation(a);
        }
        return set;
    }

    // ------------------------------------------------------------------ den

    /** @param nowMinute minuta „teď“ pro dnešek, jinak null; segments null = pro den chybí data */
    private static View dayCard(Context ctx, List<Segment> segments, LocalDate d, Integer nowMinute) {
        boolean isToday = nowMinute != null;
        boolean weekend = d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
        int green = ctx.getColor(R.color.tariff_low);

        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable bg = rounded(Color.WHITE, dp(ctx, 12));
        bg.setStroke(dp(ctx, isToday ? 2 : BORDER_DP), isToday ? green : CARD_LINE);
        card.setBackground(bg);
        card.setClipToOutline(true);
        int border = dp(ctx, isToday ? 2 : BORDER_DP);
        card.setPadding(border, border, border, border);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(ctx, 8);
        card.setLayoutParams(cardLp);

        // sloupec s datem
        LinearLayout date = new LinearLayout(ctx);
        date.setOrientation(LinearLayout.VERTICAL);
        date.setGravity(Gravity.CENTER);
        date.setPadding(dp(ctx, 2), dp(ctx, 8), dp(ctx, 2), dp(ctx, 8));
        date.setBackgroundColor(isToday ? green : weekend ? WEEKEND_BG : GRAY_BG);
        int dateText = isToday ? Color.WHITE : TEXT;
        TextView dayName = text(ctx, (isToday ? "Dnes" : HdoFormat.weekdayLong(d)).toUpperCase(CS), 10, dateText, false);
        dayName.setLetterSpacing(0.03f);
        date.addView(dayName);
        date.addView(text(ctx, d.getDayOfMonth() + ".", 22, dateText, true));
        TextView month = text(ctx, HdoFormat.MONTH_ABBR[d.getMonthValue() - 1], 9, dateText, false);
        month.setAlpha(0.7f);
        date.addView(month);
        card.addView(date, new LinearLayout.LayoutParams(dp(ctx, DATE_COL_DP), ViewGroup.LayoutParams.MATCH_PARENT));

        // hlavní část: pruh + časy. Pruh je 12dp vysoký uprostřed 20dp view (rezerva pro čáru „teď“),
        // takže horní padding 5dp dá stejných 9dp nad pruhem jako v HTML.
        LinearLayout main = new LinearLayout(ctx);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(ctx, MAIN_PAD_LEFT_DP), dp(ctx, 5), dp(ctx, MAIN_PAD_RIGHT_DP), dp(ctx, 8));

        // řádek pruhu: pruh + součet hodin NT vpravo (bez dat pro den prázdný pruh bez čáry „teď“)
        LinearLayout barRow = new LinearLayout(ctx);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        barRow.setGravity(Gravity.CENTER_VERTICAL);
        barRow.addView(segments == null
                        ? new DayBarView(ctx, Collections.emptyList(), null)
                        : new DayBarView(ctx, segments, nowMinute),
                new LinearLayout.LayoutParams(0, dp(ctx, 20), 1f));
        TextView sum = text(ctx, segments == null ? "" : HdoFormat.hours(total(segments)), 11, MUTED, false);
        sum.setGravity(Gravity.END);
        sum.setSingleLine(true); // při velkém písmu se zkrátí, nezalomí
        sum.setFontFeatureSettings("tnum");
        barRow.addView(sum, new LinearLayout.LayoutParams(dp(ctx, SUM_COL_DP), ViewGroup.LayoutParams.WRAP_CONTENT));
        main.addView(barRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FlowLayout chips = new FlowLayout(ctx, dp(ctx, 4));
        if (segments == null) {
            chips.addView(chip(ctx, "chybí data", GRAY_BG, SECONDARY, false));
        } else {
            if (segments.isEmpty()) chips.addView(chip(ctx, "žádný NT", GRAY_BG, SECONDARY, false));
            for (Segment seg : segments) {
                if (isToday && seg.contains(nowMinute)) chips.addView(chip(ctx, seg.label(), green, Color.WHITE, false));
                else if (isToday && seg.isOverAt(nowMinute)) chips.addView(chip(ctx, seg.label(), GRAY_BG, CHIP_PAST, true));
                else chips.addView(chip(ctx, seg.label(), CHIP_BG, CHIP_TEXT, false));
            }
        }
        LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipsLp.topMargin = dp(ctx, 3); // + 4dp rezerva pod pruhem = 7dp mezera pod pruhem (v HTML 4px + 3px)
        main.addView(chips, chipsLp);

        card.addView(main, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return card;
    }

    private static int total(List<Segment> segments) {
        int total = 0;
        for (Segment seg : segments) total += seg.length();
        return total;
    }

    private static TextView chip(Context ctx, String label, int bg, int fg, boolean strike) {
        TextView t = text(ctx, label, 11, fg, true);
        t.setFontFeatureSettings("tnum");
        t.setPadding(dp(ctx, 7), dp(ctx, 4), dp(ctx, 7), dp(ctx, 4));
        t.setBackground(rounded(bg, dp(ctx, 10)));
        if (strike) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        return t;
    }

    // ------------------------------------------------------------------ pomocné

    private static TextView text(Context ctx, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private static GradientDrawable rounded(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private static GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    static int dp(Context ctx, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    // ------------------------------------------------------------------ vlastní view

    /** Popisky 0 6 12 18 24 zarovnané přesně nad pruhy v kartách. */
    private static final class AxisView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        AxisView(Context ctx) {
            super(ctx);
            paint.setColor(MUTED);
            paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10, ctx.getResources().getDisplayMetrics()));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            Context ctx = getContext();
            float left = dp(ctx, BORDER_DP + DATE_COL_DP + MAIN_PAD_LEFT_DP);
            float right = getWidth() - dp(ctx, BORDER_DP + MAIN_PAD_RIGHT_DP + SUM_COL_DP);
            float baseline = getHeight() - dp(ctx, 4);
            for (int hour = 0; hour <= 24; hour += 6) {
                String label = String.valueOf(hour);
                float w = paint.measureText(label);
                float x = left + (right - left) * hour / 24f;
                float textX = hour == 0 ? x : hour == 24 ? x - w : x - w / 2;
                canvas.drawText(label, textX, baseline, paint);
            }
        }
    }

    private static final class DayBarView extends View {
        private final List<Segment> segments;
        private final Integer nowMinute;
        private final TariffBar.Style style = new TariffBar.Style();

        DayBarView(Context ctx, List<Segment> segments, Integer nowMinute) {
            super(ctx);
            this.segments = segments;
            this.nowMinute = nowMinute;
            style.trackColor = TRACK;
            style.segmentColor = ctx.getColor(R.color.tariff_low_light);
            style.activeSegmentColor = ctx.getColor(R.color.tariff_low);
            style.tickColor = 0x2E000000;
            style.markerColor = TEXT;
            style.markerOutlineColor = Color.WHITE;
            style.trackHeight = dp(ctx, 12);
            style.tickWidth = Math.max(1, dp(ctx, 1));
            style.tickInset = dp(ctx, 3);
            style.markerWidth = dp(ctx, 3);
            style.markerOutline = dp(ctx, 1.5f);
            style.markerRadius = dp(ctx, 2);
            style.pastFade = 0.55f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            TariffBar.draw(canvas, getWidth(), getHeight(), segments, nowMinute, style);
        }
    }

    /** Zalamování čipů do řádků. */
    private static final class FlowLayout extends ViewGroup {
        private final int gap;

        FlowLayout(Context ctx, int gap) {
            super(ctx);
            this.gap = gap;
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int maxW = MeasureSpec.getSize(widthSpec);
            int x = 0, y = 0, lineH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                measureChild(ch, MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), heightSpec);
                int cw = ch.getMeasuredWidth();
                if (x > 0 && x + cw > maxW) { x = 0; y += lineH + gap; lineH = 0; }
                x += cw + gap;
                lineH = Math.max(lineH, ch.getMeasuredHeight());
            }
            setMeasuredDimension(maxW, y + lineH);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int maxW = r - l;
            int x = 0, y = 0, lineH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                int cw = ch.getMeasuredWidth(), chh = ch.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) { x = 0; y += lineH + gap; lineH = 0; }
                lineH = Math.max(lineH, chh);
                ch.layout(x, y, x + cw, y + chh);
                x += cw + gap;
            }
        }
    }
}

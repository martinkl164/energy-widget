package cz.hdo.widget;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BulletSpan;
import android.text.style.LeadingMarginSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

/** „Co je nového“: české odrážky všech vydání z CHANGELOG.md, který nese APK. */
public class ChangelogActivity extends Activity {

    static final String RELEASES_URL = "https://github.com/martinkl164/energy-widget/releases";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(20), dp(20), dp(20));

        TextView title = text("Co je nového", 24, R.color.text);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, dp(16));
        content.addView(title);

        String installed = installedVersion();
        List<Changelog.Release> releases = load();
        if (releases.isEmpty()) {
            content.addView(text("Poznámky k verzím se nepodařilo načíst. Najdete je na GitHubu.",
                    14, R.color.text_secondary));
        }
        for (Changelog.Release release : releases) {
            content.addView(card(release, release.version.equals(installed)));
        }

        TextView all = text("Všechny verze na GitHubu", 14, R.color.text_ok);
        all.setGravity(Gravity.CENTER);
        all.setMinHeight(dp(48));
        all.setBackgroundResource(resolve(android.R.attr.selectableItemBackground));
        all.setOnClickListener(v -> openLink(RELEASES_URL));
        content.addView(all);

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(content);
        setContentView(scroll);
    }

    /** Karta jednoho vydání: „Verze 1.3.0“, datum, u nainstalované „vaše verze“, pak odrážky. */
    private View card(Changelog.Release release, boolean isInstalled) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView heading = text("Verze " + release.version, 18, R.color.text);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(heading);

        TextView date = text(release.date + (isInstalled ? " · vaše verze" : ""), 13,
                isInstalled ? R.color.text_ok : R.color.text_secondary);
        date.setPadding(0, dp(2), 0, dp(8));
        card.addView(date);

        TextView items = text("", 14, R.color.text);
        items.setLineSpacing(dp(3), 1f);
        items.setText(bullets(release.items));
        card.addView(items);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);
        return card;
    }

    /**
     * Odrážky s tečkou v barvě aplikace; vnořené jsou odsazené. Tučné úseky z **…**.
     *
     * <p>Odstavcové spany až po složení celého textu: SPAN_PARAGRAPH, který končí na konci
     * SpannableStringBuilderu, se při dalším append() natáhne přes další odrážky a jejich
     * odsazení se pak sčítá (každá odrážka o krok víc vpravo).
     */
    private CharSequence bullets(List<Changelog.Item> items) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int[] starts = new int[items.size() + 1];
        for (int i = 0; i < items.size(); i++) {
            Changelog.Item item = items.get(i);
            starts[i] = sb.length();
            sb.append(item.text);
            for (int[] r : item.bold) {
                sb.setSpan(new StyleSpan(Typeface.BOLD), starts[i] + r[0], starts[i] + r[1],
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (i < items.size() - 1) sb.append('\n');
        }
        starts[items.size()] = sb.length();

        int color = getColor(R.color.tariff_low);
        for (int i = 0; i < items.size(); i++) {
            Changelog.Item item = items.get(i);
            int start = starts[i], end = starts[i + 1];
            if (item.level > 0) {
                sb.setSpan(new LeadingMarginSpan.Standard(dp(16)), start, end, Spanned.SPAN_PARAGRAPH);
            }
            BulletSpan bullet = Build.VERSION.SDK_INT >= 28
                    ? new BulletSpan(dp(10), color, dp(item.level > 0 ? 2 : 3))
                    : new BulletSpan(dp(10), color);
            sb.setSpan(bullet, start, end, Spanned.SPAN_PARAGRAPH);
        }
        return sb;
    }

    private List<Changelog.Release> load() {
        try (InputStream in = getAssets().open(Changelog.ASSET)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) bytes.write(buf, 0, n);
            return Changelog.parse(new String(bytes.toByteArray(), StandardCharsets.UTF_8), false);
        } catch (IOException e) {
            return Collections.emptyList();
        }
    }

    private String installedVersion() {
        try {
            String name = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return name == null ? "" : name;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private void openLink(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Odkaz nejde otevřít, chybí prohlížeč.", Toast.LENGTH_SHORT).show();
        }
    }

    private TextView text(CharSequence value, int sp, int colorRes) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(getColor(colorRes));
        return t;
    }

    private int resolve(int attr) {
        TypedValue v = new TypedValue();
        getTheme().resolveAttribute(attr, v, true);
        return v.resourceId;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}

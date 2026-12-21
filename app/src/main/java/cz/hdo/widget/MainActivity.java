package cz.hdo.widget;

import android.app.Activity;
import android.app.AlarmManager;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

public class MainActivity extends Activity {

    private static final long CALENDAR_REFRESH_MS = 30_000;

    /** Síťové dotazy (ČEZ, kontrola verze), jeden po druhém mimo hlavní vlákno. */
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    /** Relace s ČEZ k právě zobrazenému obrázku s kódem (kód platí jen v ní). */
    private CezApi cezSession;
    /** Stažené časy a zvolený signál; jedna instance pro celý proces, sdílená s widgetem. */
    private ScheduleSource scheduleSource;

    private final Handler calendarTicker = new Handler(Looper.getMainLooper());
    private final Runnable calendarTick = new Runnable() {
        @Override
        public void run() {
            showCalendar();
            calendarTicker.postDelayed(this, CALENDAR_REFRESH_MS);
        }
    };

    private EditText ean;
    private ImageView captchaImage;
    private EditText captchaCode;
    private Button download;
    private TextView message;
    private View signalBox;
    private Spinner signalSpinner;
    private LinearLayout calendar;
    private LinearLayout statusBox;
    private Button exactButton;
    private Button pinButton;
    private ScrollView scroll;
    private LinearLayout content;
    private View dataSection;
    private View setup;
    private TextView setupTitle;
    private View updateBanner;
    /** Kontrola verze právě běží (jen na hlavním vlákně), ať se po rychlém návratu nespustí dvakrát. */
    private boolean updateCheckRunning;

    /** Barva zprávy pod tlačítkem „Stáhnout“. */
    private enum Tone { INFO, OK, ERROR }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        scheduleSource = HdoStore.scheduleSource(this);

        ean = findViewById(R.id.ean);
        captchaImage = findViewById(R.id.captcha_image);
        captchaCode = findViewById(R.id.captcha_code);
        download = findViewById(R.id.download);
        message = findViewById(R.id.message);
        signalBox = findViewById(R.id.signal_box);
        signalSpinner = findViewById(R.id.signal);
        calendar = findViewById(R.id.calendar);
        statusBox = findViewById(R.id.status);
        exactButton = findViewById(R.id.exact);
        pinButton = findViewById(R.id.pin);
        scroll = findViewById(R.id.scroll);
        content = findViewById(R.id.content);
        dataSection = findViewById(R.id.data);
        setup = findViewById(R.id.setup);
        setupTitle = findViewById(R.id.setup_title);
        updateBanner = findViewById(R.id.update_banner);

        ean.setText(scheduleSource.ean());
        showVersion();
        showUpdateBanner(); // z uložené kontroly, tedy hned a i bez internetu

        findViewById(R.id.project_link).setOnClickListener(v -> openLink(UpdateCheck.PROJECT_URL));
        findViewById(R.id.feedback_link).setOnClickListener(v -> sendFeedback());
        findViewById(R.id.changes_link).setOnClickListener(v -> showChanges());
        findViewById(R.id.update_download).setOnClickListener(v -> openLink(UpdateCheck.APK_URL));
        findViewById(R.id.update_notes).setOnClickListener(v -> openLink(UpdateCheck.LATEST_URL));

        findViewById(R.id.new_captcha).setOnClickListener(v -> loadCaptcha());
        captchaImage.setOnClickListener(v -> loadCaptcha());
        captchaImage.setClipToOutline(true); // zaoblené rohy obrázku; XML atribut funguje až od Androidu 12
        download.setOnClickListener(v -> downloadTimes());
        captchaCode.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) { downloadTimes(); return true; }
            return false;
        });
        exactButton.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 31) {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())));
            }
        });
        pinButton.setOnClickListener(v -> AppWidgetManager.getInstance(this)
                .requestPinAppWidget(new ComponentName(this, HdoWidget.class), null, null));
        findViewById(R.id.menu).setOnClickListener(this::showMenu);

        refreshSignalPicker();
        showCalendar();
        loadCaptcha();
    }

    /** Nainstalovaná verze (např. „1.3.0“, místní sestavení „0.0.0-dev“); "" pokud nejde zjistit. */
    private String versionName() {
        try {
            String name = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return name == null ? "" : name;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /** Verze aplikace dole na obrazovce, ať jde porovnat s posledním vydáním. */
    private void showVersion() {
        String name = versionName();
        if (name.isEmpty()) return;
        ((TextView) findViewById(R.id.version)).setText("Verze " + name);
    }

    /** Otevře odkaz v prohlížeči; když žádný není, jen to krátce oznámí. */
    private void openLink(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Odkaz nejde otevřít, chybí prohlížeč.", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Otevře e-mail autorovi s předmětem a údaji o telefonu. Adresa je v mailto: i v extras,
     * protože některé e-mailové aplikace čtou jen jedno z toho.
     */
    private void sendFeedback() {
        String subject = Feedback.subject(versionName());
        String body = Feedback.body(versionName(),
                Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")",
                Build.MANUFACTURER + " " + Build.MODEL);
        Intent mail = new Intent(Intent.ACTION_SENDTO, Uri.parse(Feedback.mailto(subject, body)))
                .putExtra(Intent.EXTRA_EMAIL, new String[] {Feedback.EMAIL})
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .putExtra(Intent.EXTRA_TEXT, body);
        try {
            startActivity(mail);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Chybí e-mailová aplikace. Napište na " + Feedback.EMAIL,
                    Toast.LENGTH_LONG).show();
        }
    }

    /** Karta „Je tu nová verze“, jen když je uložená poslední verze novější než nainstalovaná. */
    private void showUpdateBanner() {
        String latest = HdoStore.latestVersion(this);
        String current = versionName();
        if (!UpdateCheck.isNewer(latest, current)) {
            updateBanner.setVisibility(View.GONE);
            return;
        }
        ((TextView) findViewById(R.id.update_title)).setText("Je tu nová verze " + latest);
        ((TextView) findViewById(R.id.update_text)).setText("Máte verzi " + current
                + ". Stáhněte novou a otevřete soubor. Aplikace se aktualizuje"
                + " a nastavení i stažené časy zůstanou.");
        updateBanner.setVisibility(View.VISIBLE);
    }

    /**
     * Nejvýš jednou za den se zeptá GitHubu na poslední vydání. Uloží jen úspěšný výsledek,
     * takže po chybě to zkusí při dalším otevření. Chybu nikdy neukazuje.
     */
    private void checkForUpdate() {
        long now = System.currentTimeMillis();
        if (updateCheckRunning || !UpdateCheck.shouldCheck(HdoStore.updateCheckedAt(this), now)) return;
        updateCheckRunning = true;
        runInBackground(() -> {
            String latest;
            try {
                latest = UpdateCheck.fetchLatestVersion();
            } catch (IOException | RuntimeException e) {
                latest = null; // bez internetu nebo GitHub nedostupný: nic neukazovat
            }
            if (latest != null) HdoStore.saveLatestVersion(this, latest, now);
            onUi(() -> {
                updateCheckRunning = false;
                showUpdateBanner();
            });
        });
    }

    /** „Co je nového“ ze CHANGELOG.md v APK, bez internetu. */
    private void showChanges() {
        startActivity(new Intent(this, ChangelogActivity.class));
    }

    /** Nabídka ⋮: volba vzhledu widgetu a „Co je nového“. Změna se projeví hned na všech widgetech. */
    private void showMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        Menu menu = popup.getMenu();
        menu.add(Menu.NONE, Menu.NONE, 0, "Vzhled widgetu").setEnabled(false);
        WidgetStyle current = HdoStore.widgetStyle(this);
        int order = 1;
        for (WidgetStyle look : WidgetStyle.values()) {
            MenuItem item = menu.add(R.id.menu_looks, look.menuId, order++, look.title + " – " + look.description);
            item.setChecked(look == current);
        }
        menu.setGroupCheckable(R.id.menu_looks, true, true);
        menu.add(Menu.NONE, R.id.menu_changes, order, "Co je nového");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_changes) {
                showChanges();
                return true;
            }
            WidgetStyle chosen = WidgetStyle.fromMenuId(item.getItemId());
            if (chosen == null) return false;
            HdoStore.saveWidgetStyle(this, chosen);
            HdoWidget.updateAll(this);
            return true;
        });
        popup.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean needExact = Build.VERSION.SDK_INT >= 31
                && !getSystemService(AlarmManager.class).canScheduleExactAlarms();
        exactButton.setVisibility(needExact ? View.VISIBLE : View.GONE);

        AppWidgetManager awm = AppWidgetManager.getInstance(this);
        boolean hasWidget = awm.getAppWidgetIds(new ComponentName(this, HdoWidget.class)).length > 0;
        pinButton.setVisibility(!hasWidget && awm.isRequestPinAppWidgetSupported()
                ? View.VISIBLE : View.GONE);

        HdoWidget.updateAll(this); // např. po udělení oprávnění k přesným alarmům
        calendarTicker.post(calendarTick); // posouvat čáru „teď“ v kalendáři
        checkForUpdate();
    }

    @Override
    protected void onPause() {
        calendarTicker.removeCallbacks(calendarTick);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        network.shutdownNow();
        super.onDestroy();
    }

    /** Spustí práci na síťovém vlákně; po zavření obrazovky už nic nespouští. */
    private void runInBackground(Runnable work) {
        if (network.isShutdown()) return;
        try {
            network.execute(work);
        } catch (RejectedExecutionException ignored) {
            // obrazovka se mezitím zavřela
        }
    }

    /** Vrátí výsledek na hlavní vlákno, jen pokud obrazovka ještě existuje. */
    private void onUi(Runnable update) {
        runOnUiThread(() -> {
            if (!isDestroyed()) update.run();
        });
    }

    private void loadCaptcha() {
        captchaCode.setText("");
        captchaImage.setImageDrawable(null);
        CezApi session = new CezApi();
        cezSession = session;
        runInBackground(() -> {
            try {
                Bitmap bmp = session.fetchCaptcha();
                onUi(() -> { if (cezSession == session) captchaImage.setImageBitmap(bmp); });
            } catch (Exception e) {
                onUi(() -> setMessage("Nepodařilo se načíst obrázek s kódem: "
                        + e.getMessage() + "\nZkontrolujte internet a klepněte na „Nový kód“.", Tone.ERROR));
            }
        });
    }

    private void downloadTimes() {
        DownloadInput input = DownloadInput.check(ean.getText().toString(), captchaCode.getText().toString());
        if (!input.isValid()) {
            setMessage(input.error, Tone.ERROR);
            return;
        }
        String eanText = input.ean;
        String code = input.captcha;
        CezApi session = cezSession;
        download.setEnabled(false);
        setMessage("Stahuji časy od ČEZ…", Tone.INFO);
        runInBackground(() -> {
            String result;
            boolean ok = false;
            try {
                List<SignalRow> rows = session.fetchRows(eanText, code);
                scheduleSource.saveDownload(eanText, rows, LocalDate.now());
                result = "Staženo.";
                ok = true;
            } catch (CezApi.CezException e) {
                result = e.getMessage();
            } catch (Exception e) {
                result = "Stažení selhalo: " + e.getMessage();
            }
            String text = result;
            boolean success = ok;
            onUi(() -> {
                download.setEnabled(true);
                setMessage(text, success ? Tone.OK : Tone.ERROR);
                if (success) {
                    refreshSignalPicker();
                    onDataChanged();
                    hideKeyboard();
                    scroll.smoothScrollTo(0, 0); // nový stav a kalendář jsou nahoře
                }
                loadCaptcha(); // kód platí jen jednou
            });
        });
    }

    private void refreshSignalPicker() {
        List<String> names = scheduleSource.signals();
        signalBox.setVisibility(names.size() > 1 ? View.VISIBLE : View.GONE);
        if (names.size() < 2) return;

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        signalSpinner.setOnItemSelectedListener(null);
        signalSpinner.setAdapter(adapter);
        signalSpinner.setSelection(Math.max(names.indexOf(scheduleSource.selectedSignal()), 0), false);
        signalSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                scheduleSource.selectSignal(names.get(pos));
                onDataChanged();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    /** Po stažení nebo změně signálu: překreslit kalendář i widget. */
    private void onDataChanged() {
        showCalendar();
        HdoWidget.updateAll(this);
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus == null) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(), 0);
        focus.clearFocus();
    }

    private void setMessage(String text, Tone tone) {
        message.setText(text);
        message.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        message.setTextColor(getColor(tone == Tone.ERROR ? R.color.error
                : tone == Tone.OK ? R.color.text_ok : R.color.text_secondary));
    }

    private void showCalendar() {
        HdoSchedule s = scheduleSource.schedule();
        LocalDateTime now = LocalDateTime.now();
        CalendarModel model = CalendarModel.of(s, now, scheduleSource.downloadedOn(), scheduleSource.changedDays());
        HdoCalendar.renderStatus(statusBox, model);
        HdoCalendar.render(calendar, model);
        dataSection.setVisibility(model.hasData ? View.VISIBLE : View.GONE);

        // Formulář patří nahoru, jen když je potřeba stahovat; jinak je hlavní kalendář.
        boolean needDownload = model.downloadOnTop;
        setupTitle.setText(model.downloadTitle);
        int setupIndex = content.indexOfChild(setup), dataIndex = content.indexOfChild(dataSection);
        if (needDownload != setupIndex < dataIndex) {
            content.removeView(setup);
            content.addView(setup, content.indexOfChild(dataSection) + (needDownload ? 0 : 1));
        }
    }
}

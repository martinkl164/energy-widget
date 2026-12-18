package cz.hdo.widget;

import android.app.Activity;
import android.app.AlarmManager;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

public class MainActivity extends Activity {

    private static final long CALENDAR_REFRESH_MS = 30_000;

    /** Síťové dotazy na ČEZ, jeden po druhém mimo hlavní vlákno. */
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    /** Relace s ČEZ k právě zobrazenému obrázku s kódem (kód platí jen v ní). */
    private CezApi cezSession;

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
    private Button exactButton;
    private Button pinButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ean = findViewById(R.id.ean);
        captchaImage = findViewById(R.id.captcha_image);
        captchaCode = findViewById(R.id.captcha_code);
        download = findViewById(R.id.download);
        message = findViewById(R.id.message);
        signalBox = findViewById(R.id.signal_box);
        signalSpinner = findViewById(R.id.signal);
        calendar = findViewById(R.id.calendar);
        exactButton = findViewById(R.id.exact);
        pinButton = findViewById(R.id.pin);

        ean.setText(HdoStore.ean(this));
        showVersion();

        findViewById(R.id.new_captcha).setOnClickListener(v -> loadCaptcha());
        captchaImage.setOnClickListener(v -> loadCaptcha());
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

        refreshSignalPicker();
        showCalendar();
        loadCaptcha();
    }

    /** Verze aplikace dole na obrazovce, ať jde porovnat s posledním vydáním. */
    private void showVersion() {
        String name;
        try {
            name = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return;
        }
        ((TextView) findViewById(R.id.version)).setText("Verze " + name);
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
                onUi(() -> message.setText("Nepodařilo se načíst obrázek s kódem: "
                        + e.getMessage() + "\nZkontrolujte internet a klepněte na „Nový kód“."));
            }
        });
    }

    private void downloadTimes() {
        String eanText = ean.getText().toString().replaceAll("\\s", "");
        String code = captchaCode.getText().toString().trim();
        if (!eanText.matches("\\d{18}")) {
            message.setText("EAN má 18 číslic a začíná 8591824… Najdete ho na faktuře nebo ve smlouvě.");
            return;
        }
        if (code.isEmpty()) {
            message.setText("Opište kód z obrázku.");
            return;
        }
        CezApi session = cezSession;
        download.setEnabled(false);
        message.setText("Stahuji časy od ČEZ…");
        runInBackground(() -> {
            String result;
            boolean ok = false;
            try {
                List<SignalRow> rows = session.fetchRows(eanText, code);
                HdoStore.saveDownload(this, eanText, rows);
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
                message.setText(text);
                if (success) {
                    refreshSignalPicker();
                    onDataChanged();
                }
                loadCaptcha(); // kód platí jen jednou
            });
        });
    }

    private void refreshSignalPicker() {
        List<String> names = SignalRow.signalNames(HdoStore.rows(this));
        signalBox.setVisibility(names.size() > 1 ? View.VISIBLE : View.GONE);
        if (names.size() < 2) return;

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        signalSpinner.setOnItemSelectedListener(null);
        signalSpinner.setAdapter(adapter);
        signalSpinner.setSelection(Math.max(names.indexOf(HdoStore.selectedSignal(this)), 0), false);
        signalSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                HdoStore.saveSelectedSignal(MainActivity.this, names.get(pos));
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

    private void showCalendar() {
        HdoCalendar.render(calendar, HdoStore.load(this), LocalDateTime.now());
    }
}

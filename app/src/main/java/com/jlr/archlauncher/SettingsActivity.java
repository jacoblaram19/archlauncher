package com.jlr.archlauncher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {

    private static final int REQ_IMAGE = 41;

    private Prefs prefs;
    private LinearLayout swatches;
    private TextView notifState, shadeState;

    private static final String ASCII =
            "        /\\\n" +
            "       /  \\\n" +
            "      /\\   \\\n" +
            "     /      \\\n" +
            "    /   ,,   \\\n" +
            "   /   |  |   \\\n" +
            "  /_-''    ''-_\\\n";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        setContentView(R.layout.activity_settings);

        ((TextView) findViewById(R.id.ascii)).setText(ASCII);
        buildFetch();
        buildSwatches();
        wireSliders();
        wireChecks();
        wireRows();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshPermissionStates();
    }

    // ---- neofetch ---------------------------------------------------------

    private void buildFetch() {
        AppRepository repo = AppRepository.get(this);
        DisplayMetrics dm = getResources().getDisplayMetrics();

        long up = SystemClock.elapsedRealtime() / 1000;
        String uptime = (up / 3600) + " saat, " + ((up % 3600) / 60) + " dakika";

        String kernel = System.getProperty("os.version");
        if (kernel == null) kernel = "?";

        SpannableStringBuilder sb = new SpannableStringBuilder();
        String user = getString(R.string.username) + "@" + getString(R.string.hostname);
        append(sb, user, 0xFF1793D1, true);
        sb.append("\n");
        append(sb, repeat('-', user.length()), 0xFF7A8899, false);
        sb.append("\n");

        row(sb, "OS", "Arch Launcher 1.0 (Android " + Build.VERSION.RELEASE + ")");
        row(sb, "Host", Build.MANUFACTURER + " " + Build.MODEL);
        row(sb, "Kernel", kernel);
        row(sb, "Uptime", uptime);
        row(sb, "Packages", repo.isLoaded() ? (repo.all().size() + " (pm)") : "…");
        row(sb, "Shell", "arch-launcher");
        row(sb, "Resolution", dm.widthPixels + "x" + dm.heightPixels);
        row(sb, "DE", "AlphaScrub");
        row(sb, "Theme", prefs.bgIndex() < 0
                ? "custom-image" : Backgrounds.themeAt(prefs.bgIndex()).name);
        row(sb, "Terminal", "monospace");

        TextView fetch = findViewById(R.id.fetch);
        fetch.setText(sb);
        
    }

    private void row(SpannableStringBuilder sb, String k, String v) {
        append(sb, k + ": ", 0xFF1793D1, true);
        append(sb, v, 0xFFE6EDF3, false);
        sb.append("\n");
    }

    private void append(SpannableStringBuilder sb, String s, int color, boolean bold) {
        int start = sb.length();
        sb.append(s);
        sb.setSpan(new ForegroundColorSpan(color), start, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static String repeat(char c, int n) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < n; i++) s.append(c);
        return s.toString();
    }

    // ---- gradyanlar -------------------------------------------------------

    private void buildSwatches() {
        swatches = findViewById(R.id.swatches);
        swatches.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int perRow = 5;

        LinearLayout row = null;
        for (int i = 0; i < Backgrounds.THEMES.length; i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                swatches.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            final int index = i;
            Backgrounds.Theme t = Backgrounds.THEMES[i];

            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding((int) (4 * d), (int) (6 * d), (int) (4 * d), (int) (6 * d));

            View chip = new View(this);
            GradientDrawable g = Backgrounds.drawableFor(i);
            g.setCornerRadius(10 * d);
            if (prefs.bgIndex() == i) g.setStroke((int) (2.5f * d), t.accent);
            else g.setStroke((int) (1 * d), 0x33FFFFFF);
            chip.setBackground(g);
            cell.addView(chip, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) (54 * d)));

            TextView name = new TextView(this);
            name.setText(t.name);
            name.setTypeface(Fonts.regular(this));
            name.setTextSize(8.5f);
            name.setGravity(Gravity.CENTER);
            name.setPadding(0, (int) (3 * d), 0, 0);
            name.setTextColor(prefs.bgIndex() == i ? t.accent : 0xFF7A8899);
            cell.addView(name);

            cell.setOnClickListener(v -> {
                prefs.setBgIndex(index);
                buildSwatches();
                buildFetch();
                Anim.tap(v);
            });

            row.addView(cell, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    // ---- sliderlar / anahtarlar -------------------------------------------

    private void wireSliders() {
        SeekBar blur = findViewById(R.id.blur);
        blur.setProgress(prefs.blur());
        blur.setOnSeekBarChangeListener(new Simple() {
            @Override public void onStopTrackingTouch(SeekBar s) { prefs.setBlur(s.getProgress()); }
        });

        SeekBar dim = findViewById(R.id.dim);
        dim.setProgress(prefs.dim());
        dim.setOnSeekBarChangeListener(new Simple() {
            @Override public void onStopTrackingTouch(SeekBar s) { prefs.setDim(s.getProgress()); }
        });
    }

    private void wireChecks() {
        CheckBox labels = findViewById(R.id.cb_labels);
        labels.setChecked(prefs.showLabels());
        labels.setOnCheckedChangeListener((v, c) -> prefs.setShowLabels(c));

        CheckBox hap = findViewById(R.id.cb_haptics);
        hap.setChecked(prefs.haptics());
        hap.setOnCheckedChangeListener((v, c) -> prefs.setHaptics(c));

        CheckBox sec = findViewById(R.id.cb_seconds);
        sec.setChecked(prefs.seconds());
        sec.setOnCheckedChangeListener((v, c) -> prefs.setSeconds(c));
    }

    private void wireRows() {
        notifState = findViewById(R.id.row_notif_state);
        shadeState = findViewById(R.id.row_shade_state);

        findViewById(R.id.pick_image).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("image/*")
                    .addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                            | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, REQ_IMAGE);
        });

        findViewById(R.id.row_notif).setOnClickListener(v ->
                safeStart(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

        findViewById(R.id.row_shade).setOnClickListener(v ->
                safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        findViewById(R.id.row_default).setOnClickListener(v ->
                safeStart(new Intent(Settings.ACTION_HOME_SETTINGS)));
    }

    private void safeStart(Intent i) {
        try { startActivity(i); }
        catch (Exception e) { Toast.makeText(this, "açılamadı", Toast.LENGTH_SHORT).show(); }
    }

    private void refreshPermissionStates() {
        boolean n = BadgeService.isEnabled(this);
        notifState.setText(n ? "[ açık ] rozetler + medya çalışıyor"
                : "[ kapalı ] " + getString(R.string.set_notif_desc));
        notifState.setTextColor(n ? 0xFF56D364 : 0xFFE5534B);

        boolean s = ShadeService.isEnabled(this);
        shadeState.setText(s ? "[ açık ] aşağı çekince panel açılır"
                : "[ kapalı ] " + getString(R.string.set_shade_desc));
        shadeState.setTextColor(s ? 0xFF56D364 : 0xFFE5534B);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_IMAGE && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) { }
            prefs.setBgImageUri(uri.toString());
            prefs.setBgIndex(-1);   // -1 => özel resim
            buildSwatches();
            buildFetch();
            Toast.makeText(this, "arka plan ayarlandı (bulanık)", Toast.LENGTH_SHORT).show();
        }
    }

    private abstract static class Simple implements SeekBar.OnSeekBarChangeListener {
        @Override public void onProgressChanged(SeekBar s, int p, boolean u) { }
        @Override public void onStartTrackingTouch(SeekBar s) { }
    }
}

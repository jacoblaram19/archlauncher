package com.jlr.archlauncher;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends Activity
        implements AppRepository.Callback, AppAdapter.Handler, AlphabetBar.Listener,
        BadgeService.Listener, MediaManager.Listener {

    private static final Locale TR = new Locale("tr", "TR");

    private enum Mode { FAVORITES, LETTER, SEARCH }

    private Prefs prefs;
    private AppRepository repo;
    private MediaManager media;
    private AppAdapter adapter;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private View root, bgGradient, bgScrim, topPanel, headerRow;
    private ImageView bgImage;
    private TextView clock, date, topPrompt, prompt, headerCmd, emptyNote, mediaText, sysline;
    private EditText search;
    private RecyclerView grid;
    private LinearLayout dock;
    private AlphabetBar alphabet;
    private ImageButton kbButton, mediaPlay;
    private BootOverlay boot;
    private ArchLogoView logo;
    private BroadcastReceiver pkgReceiver;
    private final java.util.concurrent.ExecutorService statsIo =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    private Mode mode = Mode.FAVORITES;
    private char currentLetter = AlphabetBar.HOME;
    private int rowHeight = 0;

    private final SimpleDateFormat fmtDate = new SimpleDateFormat("EEE d MMM yyyy", TR);
    private final SimpleDateFormat fmtClockSec = new SimpleDateFormat("HH:mm:ss", TR);
    private final SimpleDateFormat fmtClockMin = new SimpleDateFormat("HH:mm", TR);

    /** fastfetch satırının tazelenme aralığı. */
    private static final long STATS_MS = 3000L;
    private String lastClock = "", lastDate = "";
    private long lastStatsAt = 0L;
    /** Kesintisiz harf listesi adaptöre yüklü mü. */
    private boolean letterListLoaded = false;

    /** Açılış animasyonunun süresi ve uygulamanın ateşlendiği an. */
    private static final long ZOOM_MS = 240L;
    private static final long ZOOM_LAUNCH_AT = 120L;
    private View launchOverlay;

    // ---- yaşam döngüsü ----------------------------------------------------

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        repo = AppRepository.get(this);

        getWindow().setDecorFitsSystemWindows(false);
        setContentView(R.layout.activity_home);
        bindViews();
        applyInsets();
        applyBackground();

        adapter = new AppAdapter(repo, prefs, this);
        GridLayoutManager glm = new GridLayoutManager(this, 3);
        glm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int pos) {
                return adapter.isHeader(pos) ? 3 : 1;   // ayraç tam satır
            }
        });
        grid.setLayoutManager(glm);
        grid.setAdapter(adapter);
        grid.setItemAnimator(null);
        grid.setHasFixedSize(false);

        alphabet.bind(repo, prefs, this);
        media = new MediaManager(this, this);
        BadgeService.setListener(this);

        wireHeader();
        wireMediaButtons();
        wireGestures();

        wireLetterScroll();
        grid.post(this::computeRowHeight);
        repo.load(this);
        registerPackageReceiver();
        maybeShowBoot();
    }

    /**
     * Uygulama kurulduğunda/kaldırıldığında listeyi yeniden yükler. Bu olmadan kaldırılan
     * uygulamanın simgesi launcher yeniden başlayana kadar ekranda kalıyordu.
     */
    private void registerPackageReceiver() {
        pkgReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                repo.load(HomeActivity.this);
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        // Korumalı sistem yayınları; RECEIVER_* bayrağı gerekmiyor.
        registerReceiver(pkgReceiver, f);
    }

    private void bindViews() {
        root = findViewById(R.id.root);
        bgImage = findViewById(R.id.bg_image);
        bgGradient = findViewById(R.id.bg_gradient);
        bgScrim = findViewById(R.id.bg_scrim);
        topPanel = findViewById(R.id.top_panel);
        headerRow = findViewById(R.id.header_row);
        clock = findViewById(R.id.clock);
        date = findViewById(R.id.date);
        sysline = findViewById(R.id.sysline);
        topPrompt = findViewById(R.id.top_prompt);
        prompt = findViewById(R.id.prompt);
        headerCmd = findViewById(R.id.header_cmd);
        emptyNote = findViewById(R.id.empty_note);
        mediaText = findViewById(R.id.media_text);
        mediaPlay = findViewById(R.id.media_play);
        search = findViewById(R.id.search);
        grid = findViewById(R.id.grid);
        dock = findViewById(R.id.dock);
        alphabet = findViewById(R.id.alphabet);
        kbButton = findViewById(R.id.kb_button);
        boot = findViewById(R.id.boot);
        logo = findViewById(R.id.logo);

        topPrompt.setText("[" + getString(R.string.username) + "@"
                + getString(R.string.hostname) + " ~]$ date");
    }

    private void applyInsets() {
        findViewById(R.id.content).setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets i = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(0, i.top, 0, i.bottom);
            boot.setTopInset(i.top);
            return insets;
        });
    }

    @Override protected void onResume() {
        super.onResume();
        clearZoom();
        startClock();
        media.start();
        applyBackground();
        if (repo.isLoaded()) refreshCurrentView();
        alphabet.invalidate();
    }

    @Override protected void onPause() {
        super.onPause();
        ui.removeCallbacks(tick);
        media.stop();
    }

    @Override protected void onDestroy() {
        BadgeService.setListener(null);
        if (pkgReceiver != null) {
            try { unregisterReceiver(pkgReceiver); } catch (Exception ignored) { }
            pkgReceiver = null;
        }
        statsIo.shutdownNow();
        super.onDestroy();
    }

    /** HOME tuşuna basılınca favorilere dön. */
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (mode != Mode.FAVORITES) {
            closeSearch();
            showFavorites(true);
        }
    }

    @Override public void onBackPressed() {
        if (mode != Mode.FAVORITES) {
            closeSearch();
            showFavorites(true);
        }
        // favori ekranındayken back hiçbir şey yapmaz (launcher davranışı)
    }

    // ---- boot log ---------------------------------------------------------

    private void maybeShowBoot() {
        long bootId = System.currentTimeMillis() - SystemClock.elapsedRealtime();
        if (prefs.bootShownFor(bootId)) return;
        prefs.markBootShown(bootId);
        boot.setVisibility(View.VISIBLE);
        boot.run(() -> { });
    }

    // ---- saat -------------------------------------------------------------

    private void requestStats() {
        statsIo.execute(() -> {
            final SysStats.Snapshot s = SysStats.read(HomeActivity.this);
            ui.post(() -> applyStats(s));
        });
    }

    private void applyStats(SysStats.Snapshot s) {
        int accent = prefs.bgIndex() < 0
                ? 0xFF1793D1
                : Backgrounds.themeAt(prefs.bgIndex()).accent;
        SpannableStringBuilder sb = new SpannableStringBuilder();
        span(sb, "mem ", accent);
        span(sb, SysStats.formatGb(s.memUsedKb) + "/" + SysStats.formatGb(s.memTotalKb), 0xFFC9D1D9);
        if (s.cpuMhz > 0) {
            span(sb, "  cpu ", accent);
            span(sb, String.format(Locale.US, "%.2fGHz", s.cpuMhz / 1000f), 0xFFC9D1D9);
            span(sb, "×" + s.cores, 0xFF7A8899);
        }
        if (s.tempC != Integer.MIN_VALUE) {
            span(sb, "  ", accent);
            span(sb, s.tempC + "°C", s.tempC >= 60 ? 0xFFE3B341 : 0xFFC9D1D9);
        }
        sysline.setText(sb);
    }

    private void span(SpannableStringBuilder sb, String text, int color) {
        int at = sb.length();
        sb.append(text);
        sb.setSpan(new ForegroundColorSpan(color), at, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    /**
     * Saat, tarih ve fastfetch satırı tek zamanlayıcıda. Ayrı bir istatistik
     * zamanlayıcısı tutmak ekran açıkken gereksiz ikinci bir uyanma demekti.
     * Yalnızca onResume ↔ onPause arasında çalışır.
     */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long ms = System.currentTimeMillis();
            Date now = new Date(ms);

            String c = (prefs.seconds() ? fmtClockSec : fmtClockMin).format(now);
            if (!c.equals(lastClock)) { lastClock = c; clock.setText(c); }
            String d = fmtDate.format(now).toLowerCase(TR);
            if (!d.equals(lastDate)) { lastDate = d; date.setText(d); }

            if (ms - lastStatsAt >= STATS_MS) { lastStatsAt = ms; requestStats(); }

            long delay = prefs.seconds() ? (1000 - ms % 1000) : STATS_MS;
            ui.postDelayed(this, delay);
        }
    };

    private void startClock() {
        ui.removeCallbacks(tick);
        ui.post(tick);
    }

    // ---- arka plan --------------------------------------------------------

    private void applyBackground() {
        int idx = prefs.bgIndex();
        int accent = Backgrounds.themeAt(Math.max(idx, 0)).accent;
        logo.setLogoColor(accent);

        String uri = prefs.bgImageUri();
        if (idx < 0 && uri != null) {
            // bg_gradient, bg_image'in ÜSTÜNDE duruyor; burada opak bir renk verirsek
            // duvar kağıdını tamamen örter. Taban rengi root'a, gradyan katmanı şeffaf.
            root.setBackground(new ColorDrawable(0xFF04070C));
            bgGradient.setBackground(null);
            loadWallpaper(Uri.parse(uri));
            logo.setLogoColor(0xFF1793D1);
        } else {
            bgImage.setVisibility(View.GONE);
            bgImage.setImageDrawable(null);
            root.setBackground(null);
            bgGradient.setBackground(Backgrounds.drawableFor(idx));
        }
        bgScrim.setBackgroundColor(Color.argb(prefs.dim() * 255 / 100, 0, 0, 0));
    }

    private void loadWallpaper(final Uri uri) {
        new Thread(() -> {
            Bitmap bm = null;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(getContentResolver().openInputStream(uri), null, o);
                int target = Math.max(getResources().getDisplayMetrics().widthPixels, 1);
                int sample = 1;
                while (o.outWidth / (sample * 2) >= target) sample *= 2;
                BitmapFactory.Options d = new BitmapFactory.Options();
                d.inSampleSize = sample;
                bm = BitmapFactory.decodeStream(getContentResolver().openInputStream(uri), null, d);
            } catch (Exception ignored) { }
            final Bitmap out = bm;
            ui.post(() -> {
                if (out == null) {
                    bgImage.setVisibility(View.GONE);
                    bgGradient.setBackground(Backgrounds.drawableFor(0));
                    return;
                }
                bgImage.setImageBitmap(out);
                bgImage.setVisibility(View.VISIBLE);
                float r = prefs.blur();
                bgImage.setRenderEffect(r > 0.5f
                        ? RenderEffect.createBlurEffect(r, r, Shader.TileMode.MIRROR)
                        : null);
            });
        }).start();
    }

    // ---- uygulama listesi -------------------------------------------------

    @Override public void onAppsLoaded() {
        seedDefaultsIfNeeded();
        letterListLoaded = false;
        buildDock();
        // Paket değişikliğinden sonra kullanıcıyı bulunduğu görünümde tut.
        refreshCurrentView();
        alphabet.invalidate();
    }

    /**
     * İlk kurulumda dock'u cihazın kendi varsayılanlarıyla doldurur; favori ızgarası boş
     * başlar. Paket adı gömmüyoruz — hangi telefonda hangi uygulama varsayılansa o gelir.
     */
    private void seedDefaultsIfNeeded() {
        if (prefs.isSeeded()) return;
        String[] dockCategories = {
                Intent.CATEGORY_APP_CONTACTS,
                Intent.CATEGORY_APP_MESSAGING,
                Intent.CATEGORY_APP_BROWSER,
                Intent.CATEGORY_APP_EMAIL
        };
        List<String> dock = new ArrayList<>();
        for (String cat : dockCategories) {
            if (dock.size() >= Prefs.DOCK_SLOTS) break;
            dock.add(defaultAppKey(cat));
        }
        while (dock.size() < Prefs.DOCK_SLOTS) dock.add("");

        List<String> fav = new ArrayList<>();
        while (fav.size() < Prefs.FAV_SLOTS) fav.add("");

        prefs.setFavorites(fav);
        prefs.setDock(dock);
        prefs.markSeeded();
    }

    /** Verilen kategori için cihazın varsayılan uygulaması; yoksa boş slot. */
    private String defaultAppKey(String category) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(category);
        ResolveInfo ri = getPackageManager().resolveActivity(i, 0);
        if (ri == null || ri.activityInfo == null) return "";
        AppEntry e = repo.byPackage(ri.activityInfo.packageName);
        return e == null ? "" : e.key();
    }

    private void computeRowHeight() {
        int h = grid.getHeight();
        if (h <= 0) return;
        float d = getResources().getDisplayMetrics().density;
        rowHeight = (int) Math.max(88 * d, Math.min(h / 4f, 124 * d));
        refreshCurrentView();
    }

    private void refreshCurrentView() {
        switch (mode) {
            case FAVORITES: showFavorites(false); break;
            case LETTER:    showLetter(currentLetter, false); break;
            case SEARCH:    runSearch(search.getText().toString()); break;
        }
    }

    private void showFavorites(boolean animate) {
        mode = Mode.FAVORITES;
        letterListLoaded = false;
        currentLetter = AlphabetBar.HOME;
        alphabet.setSelectedLetter(AlphabetBar.HOME);
        headerCmd.setText("ls " + getString(R.string.fav_path));
        emptyNote.setVisibility(View.GONE);

        List<AppEntry> list = new ArrayList<>();
        for (String key : prefs.favorites()) {
            list.add(key.isEmpty() ? null : repo.byKey(key));
        }
        applyPadding(true);
        adapter.submit(list, true);
        if (animate) grid.post(() -> Anim.stagger(grid));
    }

    /**
     * Harf görünümü tek harfi izole etmez: tüm uygulamalar harf sırasında tek listedir
     * ve seçilen harfin başına kaydırılır. Böylece H'den yukarı kaydırınca G, aşağı
     * kaydırınca I görünür. Şeritte sürüklerken liste yeniden gönderilmez, sadece kayar.
     */
    private void showLetter(char c, boolean animate) {
        if (c == AlphabetBar.HOME) { showFavorites(animate); return; }
        boolean entering = (mode != Mode.LETTER) || !letterListLoaded;
        mode = Mode.LETTER;
        currentLetter = c;
        headerCmd.setText("ls ~/apps/" + c);

        applyPadding(false);
        if (entering) {
            adapter.submitRows(new ArrayList<>(repo.letterRows()));
            letterListLoaded = true;
        }

        boolean empty = repo.letterRows().isEmpty();
        emptyNote.setText(empty ? "  " + getString(R.string.no_match) : "");
        emptyNote.setVisibility(empty ? View.VISIBLE : View.GONE);

        RecyclerView.LayoutManager lm = grid.getLayoutManager();
        if (lm instanceof GridLayoutManager) {
            ((GridLayoutManager) lm).scrollToPositionWithOffset(repo.rowStart(c), 0);
        }
        if (animate && entering) grid.post(() -> Anim.stagger(grid));
    }

    /** Kaydırdıkça başlık ve şeritteki seçili harf, en üstteki uygulamayı takip eder. */
    private void wireLetterScroll() {
        grid.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView rv, int dx, int dy) {
                if (mode != Mode.LETTER) return;
                RecyclerView.LayoutManager lm = rv.getLayoutManager();
                if (!(lm instanceof GridLayoutManager)) return;
                GridLayoutManager g = (GridLayoutManager) lm;
                // Kısmen görünen satır değil, tam görünen ilk satır başlığı belirlesin;
                // yoksa başlık ekranda görünenden bir harf geride kalıyor.
                int pos = g.findFirstCompletelyVisibleItemPosition();
                if (pos == RecyclerView.NO_POSITION) pos = g.findFirstVisibleItemPosition();
                char c = adapter.bucketAt(pos);
                if (c == 0 || c == currentLetter) return;
                currentLetter = c;
                headerCmd.setText("ls ~/apps/" + c);
                alphabet.setSelectedLetter(c);
            }
        });
    }

    private void applyPadding(boolean favorites) {
        if (rowHeight <= 0) return;
        adapter.setRowHeight(rowHeight);
        int extra = favorites ? Math.max(0, (grid.getHeight() - rowHeight * 4) / 2) : 0;
        grid.setPadding(0, extra, 0, 0);
    }

    // ---- alfabe -----------------------------------------------------------

    @Override public void onScrubStart() {
        closeSearch();
    }

    @Override public void onLetter(char c) {
        if (c == AlphabetBar.HOME) showFavorites(false);
        else showLetter(c, false);
    }

    @Override public void onScrubEnd(char c) {
        // sonuçlar ekranda kalır; sadece kısa bir yerleşme animasyonu
        grid.post(() -> Anim.stagger(grid));
    }

    // ---- arama ------------------------------------------------------------

    private void wireHeader() {
        kbButton.setOnClickListener(v -> { Anim.tap(v); toggleSearch(); });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                runSearch(s.toString());
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        search.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                AppEntry first = adapter.itemAt(0);
                if (first != null) {
                    RecyclerView.LayoutManager lm = grid.getLayoutManager();
                    launch(first, lm == null ? null : lm.findViewByPosition(0));
                    closeSearch();
                }
                return true;
            }
            return false;
        });

        headerRow.setOnClickListener(v -> { if (mode != Mode.FAVORITES) showFavorites(true); });
    }

    private void toggleSearch() {
        if (mode == Mode.SEARCH) { closeSearch(); showFavorites(true); return; }
        mode = Mode.SEARCH;
        letterListLoaded = false;
        headerCmd.setVisibility(View.GONE);
        search.setVisibility(View.VISIBLE);
        search.setText("");
        search.requestFocus();
        alphabet.setSelectedLetter('\0');
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
        applyPadding(false);
        adapter.submit(new ArrayList<>(), false);
        emptyNote.setVisibility(View.GONE);
    }

    private void closeSearch() {
        if (search.getVisibility() != View.VISIBLE) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.setText("");
        search.clearFocus();
        search.setVisibility(View.GONE);
        headerCmd.setVisibility(View.VISIBLE);
    }

    /** Önce baştan eşleşenler, sonra içinde geçenler. */
    private void runSearch(String raw) {
        mode = Mode.SEARCH;
        letterListLoaded = false;
        String q = Text.foldToAscii(raw).toLowerCase(Locale.ROOT).trim();
        if (q.isEmpty()) {
            adapter.submit(new ArrayList<>(), false);
            emptyNote.setVisibility(View.GONE);
            return;
        }
        List<AppEntry> starts = new ArrayList<>();
        List<AppEntry> contains = new ArrayList<>();
        for (AppEntry e : repo.all()) {
            if (e.searchKey.startsWith(q)) starts.add(e);
            else if (e.searchKey.contains(q)) contains.add(e);
        }
        starts.addAll(contains);
        adapter.submit(starts, false);
        grid.scrollToPosition(0);
        emptyNote.setText(starts.isEmpty() ? "  " + getString(R.string.no_match) : "");
        emptyNote.setVisibility(starts.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ---- dock -------------------------------------------------------------

    private void buildDock() {
        dock.removeAllViews();
        List<String> keys = prefs.dock();
        LayoutInflater inf = LayoutInflater.from(this);
        for (int i = 0; i < keys.size(); i++) {
            final int slot = i;
            View v = inf.inflate(R.layout.item_app, dock, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            v.setLayoutParams(lp);

            ImageView icon = v.findViewById(R.id.icon);
            TextView label = v.findViewById(R.id.label);
            TextView badge = v.findViewById(R.id.badge);
            label.setVisibility(View.GONE);

            // dock "ufak bir şerit" — simgeler ızgaradakinden küçük
            int px = (int) (46 * getResources().getDisplayMetrics().density);
            ViewGroup.LayoutParams ilp = icon.getLayoutParams();
            ilp.width = px; ilp.height = px;
            icon.setLayoutParams(ilp);

            final AppEntry e = keys.get(i).isEmpty() ? null : repo.byKey(keys.get(i));
            if (e == null) {
                icon.setBackgroundResource(R.drawable.slot_empty);
                badge.setVisibility(View.GONE);
            } else {
                icon.setBackground(null);
                repo.loadIcon(e, (entry, d) -> icon.setImageDrawable(d));
                int n = BadgeService.countFor(e.pkg);
                badge.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
                badge.setText(n > 99 ? "99+" : String.valueOf(n));
            }

            v.setOnClickListener(x -> {
                Anim.tap(x);
                if (e == null) pickApp(app -> setDockSlot(slot, app));
                else launch(e, x);
            });
            v.setOnLongClickListener(x -> { dockMenu(slot, e); return true; });
            dock.addView(v);
        }
    }

    private void setDockSlot(int slot, AppEntry app) {
        List<String> d = prefs.dock();
        d.set(slot, app == null ? "" : app.key());
        prefs.setDock(d);
        buildDock();
    }

    private void dockMenu(final int slot, final AppEntry e) {
        List<String> opts = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();
        opts.add("$ " + getString(e == null ? R.string.menu_add_fav : R.string.menu_replace));
        acts.add(() -> pickApp(app -> setDockSlot(slot, app)));
        if (e != null) {
            opts.add("$ " + getString(R.string.menu_remove_fav));
            acts.add(() -> setDockSlot(slot, null));
            opts.add("$ " + getString(R.string.menu_app_info));
            acts.add(() -> appInfo(e));
        }
        opts.add("$ " + getString(R.string.menu_settings));
        acts.add(this::openSettings);
        showMenu(e == null ? "dock[" + slot + "]" : e.label, opts, acts);
    }

    // ---- ızgara tıklamaları -----------------------------------------------

    @Override public void onClick(AppEntry e, int position, View v) {
        if (e == null) {
            pickApp(app -> {
                List<String> f = prefs.favorites();
                if (position >= 0 && position < f.size()) {
                    f.set(position, app.key());
                    prefs.setFavorites(f);
                    showFavorites(true);
                }
            });
        } else {
            launch(e, v);
            if (mode == Mode.SEARCH) closeSearch();
        }
    }

    @Override public void onLongClick(final AppEntry e, final int position, View v) {
        List<String> opts = new ArrayList<>();
        List<Runnable> acts = new ArrayList<>();

        if (mode == Mode.FAVORITES) {
            opts.add("$ " + getString(e == null ? R.string.menu_add_fav : R.string.menu_replace));
            acts.add(() -> pickApp(app -> {
                List<String> f = prefs.favorites();
                f.set(position, app.key());
                prefs.setFavorites(f);
                showFavorites(true);
            }));
            if (e != null) {
                opts.add("$ " + getString(R.string.menu_remove_fav));
                acts.add(() -> {
                    List<String> f = prefs.favorites();
                    f.set(position, "");
                    prefs.setFavorites(f);
                    showFavorites(true);
                });
            }
        } else if (e != null) {
            opts.add("$ " + getString(R.string.menu_add_fav));
            acts.add(() -> {
                if (prefs.addFavorite(e.key())) toast(e.label + " → ~/fav");
                else toast("~/fav dolu");
            });
        }

        if (e != null) {
            opts.add("$ " + getString(R.string.menu_app_info));
            acts.add(() -> appInfo(e));
            opts.add("$ " + getString(R.string.menu_uninstall));
            acts.add(() -> uninstall(e));
        }
        opts.add("$ " + getString(R.string.menu_settings));
        acts.add(this::openSettings);

        showMenu(e == null ? "slot[" + position + "]" : e.label, opts, acts);
    }

    // ---- menü / seçici ----------------------------------------------------

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    /** Terminal görünümlü menü — sistem dialog'unun sans-serif listesi yerine kendi satırlarımız. */
    private void showMenu(String title, List<String> opts, final List<Runnable> acts) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(10));

        TextView head = new TextView(this);
        head.setText("~/" + title);
        head.setTypeface(Fonts.bold(this));
        head.setTextSize(13f);
        head.setTextColor(0xFF1793D1);
        head.setSingleLine(true);
        head.setEllipsize(android.text.TextUtils.TruncateAt.END);
        box.addView(head);

        View sep = new View(this);
        sep.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        slp.topMargin = dp(10);
        slp.bottomMargin = dp(4);
        box.addView(sep, slp);

        final AlertDialog dlg = new AlertDialog.Builder(this, R.style.Theme_ArchDialog)
                .setView(box).create();

        for (int i = 0; i < opts.size(); i++) {
            final Runnable action = acts.get(i);
            TextView tv = new TextView(this);
            tv.setText(opts.get(i));
            tv.setTypeface(Fonts.regular(this));
            tv.setTextSize(13.5f);
            tv.setTextColor(0xFFE6EDF3);
            tv.setPadding(dp(2), dp(14), dp(2), dp(14));
            tv.setBackgroundResource(
                    android.R.drawable.list_selector_background);
            tv.setOnClickListener(v -> { dlg.dismiss(); action.run(); });
            box.addView(tv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        dlg.show();
    }

    interface Pick { void picked(AppEntry e); }

    private void pickApp(final Pick cb) {
        final List<AppEntry> all = new ArrayList<>(repo.all());
        final List<AppEntry> shown = new ArrayList<>(all);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        final EditText filter = new EditText(this);
        filter.setHint(getString(R.string.search_hint));
        filter.setSingleLine(true);
        filter.setTypeface(Fonts.regular(this));
        box.addView(filter);

        final ListView list = new ListView(this);
        final ArrayAdapter<String> la = new ArrayAdapter<String>(this,
                android.R.layout.simple_list_item_1, new ArrayList<>()) {
            @Override public View getView(int p, View cv, ViewGroup parent) {
                TextView tv = (TextView) super.getView(p, cv, parent);
                tv.setTypeface(Fonts.regular(HomeActivity.this));
                tv.setTextSize(14f);
                return tv;
            }
        };
        list.setAdapter(la);
        box.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (360 * getResources().getDisplayMetrics().density)));

        Runnable rebuild = () -> {
            String q = Text.foldToAscii(filter.getText().toString()).toLowerCase(Locale.ROOT).trim();
            shown.clear();
            for (AppEntry e : all) if (q.isEmpty() || e.searchKey.contains(q)) shown.add(e);
            la.clear();
            for (AppEntry e : shown) la.add(e.label);
            la.notifyDataSetChanged();
        };
        rebuild.run();

        filter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { rebuild.run(); }
            @Override public void afterTextChanged(Editable s) { }
        });

        final AlertDialog dlg = new AlertDialog.Builder(this, R.style.Theme_ArchDialog)
                .setTitle(getString(R.string.pick_app))
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .create();

        list.setOnItemClickListener((p, v, pos, id) -> {
            if (pos >= 0 && pos < shown.size()) cb.picked(shown.get(pos));
            dlg.dismiss();
        });
        dlg.show();
    }

    // ---- uygulama başlatma ------------------------------------------------

    private void launch(AppEntry e) { launch(e, null); }

    /**
     * Uygulamayı, dokunulan simgenin bulunduğu yerden büyüyerek açar.
     *
     * Pencere geçişini sistem yürütüyor ({@link ActivityOptions#makeScaleUpAnimation}):
     * animasyon uygulamanın penceresi hazır olduğunda başlıyor, yani açılışın üzerine
     * biniyor. Bu yüzden kendimiz bir bekleme koymuyoruz — yavaş açılan bir uygulamada
     * gecikme uygulamanın kendi açılış süresi kadar oluyor, hızlı açılanda anında.
     */
    private void launch(AppEntry e, View source) {
        try {
            final Intent i = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(e.component())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);

            if (startZoom(iconViewOf(source))) {
                // ROM pencereyi hemen kaydırıp götürdüğü için animasyonu önce oynatıp
                // uygulamayı kart ekranı kaplamaya yaklaşırken ateşliyoruz.
                ui.postDelayed(() -> {
                    try {
                        startActivity(i);
                        overridePendingTransition(0, 0);
                    } catch (ActivityNotFoundException ex) {
                        clearZoom();
                        toast("başlatılamadı: " + e.pkg);
                    }
                }, zoomLaunchDelay());
            } else {
                startActivity(i);
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            }
        } catch (ActivityNotFoundException ex) {
            clearZoom();
            toast("başlatılamadı: " + e.pkg);
        }
    }

    /**
     * Kart ekranı kapladıktan hemen sonra ateşle. Geliştirici seçeneklerindeki
     * "animatör süresi" ölçeği bizim animasyonumuzu da kısaltıyor (bu cihazda 0.5x),
     * o yüzden gecikmeyi sabit tutmak yerine ölçeğe göre hesaplıyoruz.
     */
    private long zoomLaunchDelay() {
        float scale = Settings.Global.getFloat(getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        if (scale <= 0f) return 0L;          // animasyonlar kapalıysa bekleme
        return (long) (ZOOM_MS * scale) + 25L;
    }

    private View iconViewOf(View source) {
        if (source == null) return null;
        View icon = source.findViewById(R.id.icon);
        if (icon == null) icon = source;
        return (icon.getWidth() > 0 && icon.getHeight() > 0
                && icon.isAttachedToWindow()) ? icon : null;
    }

    /**
     * Dokunulan simgenin bulunduğu yerden büyüyüp ekranı kaplayan kart.
     *
     * Bunu kendimiz çiziyoruz çünkü {@code ActivityOptions.makeScaleUpAnimation} ve
     * {@code makeClipRevealAnimation} bu cihazda yok sayılıyor — ROM uygulama açılışına
     * kendi "sağdan kaydır" geçişini uyguluyor. Gerçek ikon→uygulama morph'u ise
     * CONTROL_REMOTE_APP_TRANSITION_ANIMATIONS izni istiyor; o izin signature|privileged,
     * yani üçüncü parti launcher'lara verilmiyor.
     *
     * Uygulama animasyonla aynı anda başlatılıyor, yani araya bekleme koymuyoruz:
     * kart büyürken uygulama arka planda açılıyor ve hazır olunca ekranı devralıyor.
     */
    private boolean startZoom(View icon) {
        clearZoom();
        if (icon == null || !(root instanceof ViewGroup)) return false;
        int sw = root.getWidth(), sh = root.getHeight();
        if (sw <= 0 || sh <= 0) return false;

        int[] loc = new int[2];
        icon.getLocationInWindow(loc);
        int w = icon.getWidth(), h = icon.getHeight();

        FrameLayout card = new FrameLayout(this);
        card.setBackgroundResource(R.drawable.launch_card);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.leftMargin = loc[0];
        lp.topMargin = loc[1];

        if (icon instanceof ImageView && ((ImageView) icon).getDrawable() != null) {
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(((ImageView) icon).getDrawable());
            card.addView(iv, new FrameLayout.LayoutParams(w, h));
            iv.animate().alpha(0f).setStartDelay(ZOOM_MS / 2).setDuration(ZOOM_MS / 2).start();
        }

        ((ViewGroup) root).addView(card, lp);
        launchOverlay = card;

        float scale = Math.max(sw / (float) w, sh / (float) h) * 1.12f;
        card.setPivotX(w / 2f);
        card.setPivotY(h / 2f);
        card.animate()
                .scaleX(scale).scaleY(scale)
                .translationX(sw / 2f - (loc[0] + w / 2f))
                .translationY(sh / 2f - (loc[1] + h / 2f))
                .setDuration(ZOOM_MS)
                .setInterpolator(new android.view.animation.AccelerateInterpolator(1.3f))
                .start();

        // Uygulama hiç açılmazsa ekran koyu kalmasın.
        ui.postDelayed(clearZoom, 1500);
        return true;
    }

    private final Runnable clearZoom = this::clearZoom;

    private void clearZoom() {
        ui.removeCallbacks(clearZoom);
        if (launchOverlay == null) return;
        launchOverlay.animate().cancel();
        if (root instanceof ViewGroup) ((ViewGroup) root).removeView(launchOverlay);
        launchOverlay = null;
    }

    private void appInfo(AppEntry e) {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + e.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void uninstall(AppEntry e) {
        try {
            startActivity(new Intent(Intent.ACTION_UNINSTALL_PACKAGE,
                    Uri.parse("package:" + e.pkg))
                    .putExtra(Intent.EXTRA_RETURN_RESULT, false)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException ex) {
            // Sistem uygulamaları kaldırılamaz, sadece devre dışı bırakılabilir.
            toast("kaldırılamıyor: " + e.pkg);
            appInfo(e);
        }
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void safeStart(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Exception e) { toast("açılamadı"); }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ---- rozetler & medya -------------------------------------------------

    @Override public void onBadgesChanged() {
        ui.post(() -> {
            adapter.notifyDataSetChanged();
            buildDock();
        });
    }

    @Override public void onMediaChanged(String title, String artist, boolean playing,
                                         boolean hasSession) {
        View row = findViewById(R.id.media_row);
        TextView hint = findViewById(R.id.perm_hint);

        if (!BadgeService.isEnabled(this)) {
            hint.setText("$ playerctl: bildirim erişimi kapalı — dokun");
            hint.setOnClickListener(v -> safeStart(
                    new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            Anim.fadeIn(hint, 160);
        } else {
            Anim.fadeOut(hint, 120);
        }

        if (!hasSession) { Anim.fadeOut(row, 140); return; }
        String t = (artist == null || artist.trim().isEmpty()) ? title : title + " — " + artist;
        mediaText.setText("♪ " + t);
        mediaText.setSelected(true);
        mediaPlay.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
        Anim.fadeIn(row, 160);
    }

    private void wireMediaButtons() {
        findViewById(R.id.media_prev).setOnClickListener(v -> { Anim.tap(v); media.prev(); });
        findViewById(R.id.media_next).setOnClickListener(v -> { Anim.tap(v); media.next(); });
        mediaPlay.setOnClickListener(v -> { Anim.tap(v); media.playPause(); });
    }

    // ---- jestler ----------------------------------------------------------

    private float downY, downX;
    private long downTime;
    private boolean shadeFired;

    private void wireGestures() {
        clock.setOnClickListener(v -> {
            try {
                startActivity(new Intent(AlarmClock.ACTION_SHOW_ALARMS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) { }
        });
        topPanel.setOnLongClickListener(v -> { openSettings(); return true; });
        logo.setOnClickListener(v -> openSettings());
    }

    /** Aşağı çekme => bildirim paneli. Izgara zaten yukarı kayamıyorsa devreye girer. */
    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downY = ev.getY(); downX = ev.getX();
                downTime = SystemClock.uptimeMillis();
                shadeFired = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!shadeFired && mode != Mode.SEARCH) {
                    float dy = ev.getY() - downY;
                    float dx = Math.abs(ev.getX() - downX);
                    float threshold = 70 * getResources().getDisplayMetrics().density;
                    boolean gridBusy = grid.canScrollVertically(-1);
                    int[] loc = new int[2];
                    alphabet.getLocationOnScreen(loc);
                    boolean overAlphabet = ev.getRawX() >= loc[0];
                    if (dy > threshold && dx < dy * 0.6f && !gridBusy && !overAlphabet
                            && SystemClock.uptimeMillis() - downTime < 700) {
                        shadeFired = true;
                        if (!ShadeService.openShade(this)) {
                            toast("Ayarlar → erişilebilirlik izni gerekiyor");
                            openSettings();
                        }
                        MotionEvent cancel = MotionEvent.obtain(ev);
                        cancel.setAction(MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        return true;
                    }
                }
                break;
        }
        if (shadeFired) return true;
        return super.dispatchTouchEvent(ev);
    }
}

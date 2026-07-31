package com.jlr.archlauncher;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Hem 12'lik favori ızgarasını hem harf/arama sonuçlarını çizer.
 * Favori modunda boş slotlar da birer öğe (kesikli çerçeveli "+").
 */
public class AppAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public static final int TYPE_APP = 0;
    public static final int TYPE_HEADER = 1;

    public interface Handler {
        void onClick(AppEntry e, int position, View v);
        void onLongClick(AppEntry e, int position, View v);
    }

    /** Character = harf ayracı, AppEntry = uygulama, null = boş favori slotu. */
    private final List<Object> items = new ArrayList<>();
    private final AppRepository repo;
    private final Prefs prefs;
    private final Handler handler;
    private boolean favoriteMode = true;
    private int rowHeight = 0;

    public void setRowHeight(int px) { this.rowHeight = px; }

    public AppAdapter(AppRepository repo, Prefs prefs, Handler h) {
        this.repo = repo; this.prefs = prefs; this.handler = h;
        setHasStableIds(false);
    }

    public void submit(List<AppEntry> list, boolean favoriteMode) {
        this.favoriteMode = favoriteMode;
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    /** Harf ayraçlarıyla karışık liste (harf görünümü). */
    public void submitRows(List<Object> rows) {
        this.favoriteMode = false;
        items.clear();
        items.addAll(rows);
        notifyDataSetChanged();
    }

    public AppEntry itemAt(int i) {
        if (i < 0 || i >= items.size()) return null;
        Object o = items.get(i);
        return (o instanceof AppEntry) ? (AppEntry) o : null;
    }

    /** Satırın ait olduğu harf; ayraç satırı da uygulama satırı da cevap verir. */
    public char bucketAt(int i) {
        if (i < 0 || i >= items.size()) return 0;
        Object o = items.get(i);
        if (o instanceof Character) return (Character) o;
        if (o instanceof AppEntry) return ((AppEntry) o).bucket;
        return 0;
    }

    /** Satır bir harf ayracı mı; ızgara span hesabı bunu kullanıyor. */
    public boolean isHeader(int i) {
        return i >= 0 && i < items.size() && items.get(i) instanceof Character;
    }

    @Override public int getItemViewType(int pos) {
        return isHeader(pos) ? TYPE_HEADER : TYPE_APP;
    }

    @Override public int getItemCount() { return items.size(); }

    @NonNull @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater li = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderVH(li.inflate(R.layout.item_letter_header, parent, false));
        }
        return new VH(li.inflate(R.layout.item_app, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder vh, int pos) {
        if (vh instanceof HeaderVH) {
            char c = (Character) items.get(pos);
            int accent = prefs.bgIndex() < 0
                    ? 0xFF1793D1
                    : Backgrounds.themeAt(prefs.bgIndex()).accent;
            HeaderVH hh = (HeaderVH) vh;
            hh.letter.setText(String.valueOf(c));
            hh.letter.setTextColor(accent);
            hh.rule.setBackgroundColor(accent);
            return;
        }

        VH h = (VH) vh;
        final AppEntry e = (AppEntry) items.get(pos);

        if (rowHeight > 0) {
            ViewGroup.LayoutParams lp = h.itemView.getLayoutParams();
            if (lp.height != rowHeight) { lp.height = rowHeight; h.itemView.setLayoutParams(lp); }
            ((android.widget.LinearLayout) h.itemView).setGravity(
                    android.view.Gravity.CENTER);
        }

        if (e == null) {
            h.icon.setImageDrawable(null);
            h.icon.setBackgroundResource(R.drawable.slot_empty);
            h.label.setText("+");
            h.label.setAlpha(0.45f);
            h.badge.setVisibility(View.GONE);
        } else {
            h.icon.setBackground(null);
            h.label.setAlpha(1f);
            h.label.setText(e.label);
            h.label.setVisibility(prefs.showLabels() ? View.VISIBLE : View.GONE);

            h.icon.setImageDrawable(e.icon);
            if (e.icon == null) {
                final String want = e.key();
                h.pending = want;
                repo.loadIcon(e, (entry, d) -> {
                    if (want.equals(h.pending)) h.icon.setImageDrawable(d);
                });
            }

            int n = BadgeService.countFor(e.pkg);
            if (n > 0) {
                h.badge.setVisibility(View.VISIBLE);
                h.badge.setText(n > 99 ? "99+" : String.valueOf(n));
            } else {
                h.badge.setVisibility(View.GONE);
            }
        }

        h.itemView.setOnClickListener(v -> {
            Anim.tap(v);
            handler.onClick(e, h.getBindingAdapterPosition(), v);
        });
        h.itemView.setOnLongClickListener(v -> {
            handler.onLongClick(e, h.getBindingAdapterPosition(), v);
            return true;
        });
    }

    static class HeaderVH extends RecyclerView.ViewHolder {
        final TextView letter;
        final View rule;
        HeaderVH(View v) {
            super(v);
            letter = v.findViewById(R.id.letter);
            rule = v.findViewById(R.id.rule);
        }
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView label, badge;
        String pending;
        VH(View v) {
            super(v);
            icon = v.findViewById(R.id.icon);
            label = v.findViewById(R.id.label);
            badge = v.findViewById(R.id.badge);
        }
    }
}

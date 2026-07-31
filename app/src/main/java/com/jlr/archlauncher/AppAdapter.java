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
public class AppAdapter extends RecyclerView.Adapter<AppAdapter.VH> {

    public interface Handler {
        void onClick(AppEntry e, int position, View v);
        void onLongClick(AppEntry e, int position, View v);
    }

    /** null eleman = boş favori slotu. */
    private final List<AppEntry> items = new ArrayList<>();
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

    public AppEntry itemAt(int i) {
        return (i >= 0 && i < items.size()) ? items.get(i) : null;
    }

    @Override public int getItemCount() { return items.size(); }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_app, parent, false);
        return new VH(v);
    }

    @Override public void onBindViewHolder(@NonNull VH h, int pos) {
        final AppEntry e = items.get(pos);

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

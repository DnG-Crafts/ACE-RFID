package dngsoftware.acerfid.ui;

import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import dngsoftware.acerfid.R;
import dngsoftware.acerfid.data.Settings;
import dngsoftware.acerfid.data.SpoolmanClient;
import dngsoftware.acerfid.data.SpoolmanClient.Spool;
import dngsoftware.acerfid.databinding.ItemSpoolmanBinding;
import dngsoftware.acerfid.databinding.SpoolmanDialogBinding;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Fetches spools from Spoolman and writes them to NTAG215/Ultralight tags in one tap. */
public final class SpoolmanDialog {
    private final AppCompatActivity activity;
    private final TagActions actions;
    private final CustomTagDialog.ColorChooser colorChooser;
    private final SpoolmanDialogBinding views;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<Spool> allSpools = new ArrayList<>();
    private final List<Spool> filteredSpools = new ArrayList<>();
    private final SpoolAdapter adapter = new SpoolAdapter();
    private Spool selected;

    public static void show(AppCompatActivity activity, TagActions actions,
                            CustomTagDialog.ColorChooser colorChooser) {
        new SpoolmanDialog(activity, actions, colorChooser);
    }

    private SpoolmanDialog(AppCompatActivity activity, TagActions actions,
                           CustomTagDialog.ColorChooser colorChooser) {
        this.activity = activity;
        this.actions = actions;
        this.colorChooser = colorChooser;
        views = SpoolmanDialogBinding.inflate(activity.getLayoutInflater());
        Dialog dialog = Dialogs.fullScreen(activity, views.getRoot());
        dialog.setOnDismissListener(d -> executor.shutdownNow());

        views.spoolList.setLayoutManager(new LinearLayoutManager(activity));
        views.spoolList.setAdapter(adapter);

        String savedUrl = Settings.getSpoolmanUrl(activity);
        if (!savedUrl.isEmpty()) views.txturl.setText(savedUrl);

        views.btnfetch.setOnClickListener(v -> fetch());
        views.btnclose.setOnClickListener(v -> dialog.dismiss());
        views.btnedit.setOnClickListener(v -> {
            if (selected != null) {
                CustomTagDialog.show(activity, actions, colorChooser, selected.toTagData());
            }
        });
        views.btnwrite.setOnClickListener(v -> {
            if (selected != null) actions.writeTag(selected.toTagData());
        });

        views.txtsearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter(s == null ? "" : s.toString());
            }
        });

        Dialogs.show(activity, dialog);
        if (!savedUrl.isEmpty()) fetch();
    }

    private void fetch() {
        String url = views.txturl.getText() == null ? "" : views.txturl.getText().toString().trim();
        if (url.isEmpty()) {
            actions.toast(R.string.spoolman_url_required);
            return;
        }
        Settings.setSpoolmanUrl(activity, url);
        views.btnfetch.setEnabled(false);

        executor.execute(() -> {
            try {
                List<Spool> spools = SpoolmanClient.fetchSpools(url);
                mainHandler.post(() -> {
                    views.btnfetch.setEnabled(true);
                    allSpools.clear();
                    allSpools.addAll(spools);
                    applyFilter(views.txtsearch.getText() == null ? "" : views.txtsearch.getText().toString());
                });
            } catch (IOException e) {
                mainHandler.post(() -> {
                    views.btnfetch.setEnabled(true);
                    Toast.makeText(activity,
                            activity.getString(R.string.spoolman_fetch_failed) + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void applyFilter(String query) {
        filteredSpools.clear();
        for (Spool s : allSpools) {
            if (s.matches(query)) filteredSpools.add(s);
        }
        adapter.notifyDataSetChanged();
    }

    private void select(Spool spool) {
        selected = spool;
        views.btnedit.setEnabled(true);
        views.btnwrite.setEnabled(true);
        views.selectedSwatch.setVisibility(View.VISIBLE);
        setSwatchColor(views.selectedSwatch, spool.color);
        String title = spool.vendor.isEmpty() ? spool.name : spool.vendor + " " + spool.name;
        views.selectedSummary.setText(String.format(Locale.ROOT,
                "SKU %d · %s · %s · %d-%d°C / %d-%d°C",
                spool.id, title, spool.material,
                spool.extruderMin, spool.extruderMax, spool.bedMin, spool.bedMax));
    }

    private static void setSwatchColor(View swatch, int color) {
        if (swatch.getBackground() instanceof GradientDrawable) {
            ((GradientDrawable) swatch.getBackground().mutate()).setColor(color);
        } else {
            swatch.setBackgroundColor(color);
        }
    }

    private final class SpoolAdapter extends RecyclerView.Adapter<SpoolViewHolder> {
        @NonNull
        @Override
        public SpoolViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemSpoolmanBinding item = ItemSpoolmanBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false);
            return new SpoolViewHolder(item);
        }

        @Override
        public void onBindViewHolder(@NonNull SpoolViewHolder holder, int position) {
            Spool spool = filteredSpools.get(position);
            setSwatchColor(holder.views.swatch, spool.color);
            String title = spool.vendor.isEmpty()
                    ? String.format(Locale.ROOT, "#%d · %s", spool.id, spool.name)
                    : String.format(Locale.ROOT, "#%d · %s %s", spool.id, spool.vendor, spool.name);
            holder.views.title.setText(title);

            String loc = spool.location.isEmpty() ? "" : " · " + spool.location;
            holder.views.subtitle.setText(String.format(Locale.ROOT,
                    "%s%s · %d-%d°C / %d-%d°C",
                    spool.material, loc,
                    spool.extruderMin, spool.extruderMax, spool.bedMin, spool.bedMax));

            holder.views.getRoot().setOnClickListener(v -> select(spool));
        }

        @Override
        public int getItemCount() {
            return filteredSpools.size();
        }
    }

    private static final class SpoolViewHolder extends RecyclerView.ViewHolder {
        final ItemSpoolmanBinding views;

        SpoolViewHolder(ItemSpoolmanBinding views) {
            super(views.getRoot());
            this.views = views;
        }
    }
}

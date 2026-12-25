package dngsoftware.acerfid.ui;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import dngsoftware.acerfid.databinding.ItemTagBinding;
import java.util.List;

public final class TagMemoryAdapter extends RecyclerView.Adapter<TagMemoryAdapter.ViewHolder> {

    public static final class Row {
        final String title;
        final String value;
        @DrawableRes final int icon;

        public Row(String title, String value, @DrawableRes int icon) {
            this.title = title;
            this.value = value;
            this.icon = icon;
        }
    }

    public static final class ViewHolder extends RecyclerView.ViewHolder {
        final ItemTagBinding views;

        ViewHolder(ItemTagBinding views) {
            super(views.getRoot());
            this.views = views;
        }
    }

    private final List<Row> rows;

    public TagMemoryAdapter(List<Row> rows) {
        this.rows = rows;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemTagBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Row row = rows.get(position);
        holder.views.itemKey.setText(row.title);
        holder.views.itemValue.setText(row.value);
        holder.views.itemImage.setImageResource(row.icon);
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }
}

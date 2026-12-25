package dngsoftware.acerfid.ui;

import android.app.Dialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import dngsoftware.acerfid.databinding.TagDialogBinding;

/** Shows the raw contents of every page on the tag. */
public final class TagMemoryDialog {
    private TagMemoryDialog() {}

    public static void show(AppCompatActivity activity, TagActions actions) {
        TagDialogBinding views = TagDialogBinding.inflate(activity.getLayoutInflater());
        Dialog dialog = Dialogs.fullScreen(activity, views.getRoot());
        views.recyclerView.setLayoutManager(new LinearLayoutManager(activity));
        Runnable read = () -> actions.readMemory(memory -> {
            views.lbldesc.setText(memory.chip);
            views.recyclerView.setAdapter(new TagMemoryAdapter(memory.rows));
        });
        views.btncls.setOnClickListener(v -> dialog.dismiss());
        views.btnread.setOnClickListener(v -> read.run());
        Dialogs.show(activity, dialog);
        read.run();
    }
}

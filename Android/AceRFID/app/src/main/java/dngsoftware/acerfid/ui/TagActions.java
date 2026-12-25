package dngsoftware.acerfid.ui;

import androidx.annotation.StringRes;
import androidx.core.util.Consumer;
import dngsoftware.acerfid.nfc.TagData;
import java.util.List;

/** Tag operations shared by the screens. Failures are reported to the user by the implementation. */
public interface TagActions {
    void readTag(Consumer<TagData> onRead);

    void writeTag(TagData data);

    void confirmFormat();

    void readMemory(Consumer<TagMemory> onRead);

    void toast(@StringRes int message);

    final class TagMemory {
        final String chip;
        final List<TagMemoryAdapter.Row> rows;

        public TagMemory(String chip, List<TagMemoryAdapter.Row> rows) {
            this.chip = chip;
            this.rows = rows;
        }
    }
}

package dngsoftware.acerfid.ui;

import android.graphics.Color;
import androidx.annotation.ColorInt;
import java.util.Locale;

public final class Colors {
    private Colors() {}

    public static String toHex(@ColorInt int color) {
        return String.format(Locale.ROOT, "%08X", color);
    }

    /** Parses AARRGGBB. Returns null if the text is anything else. */
    public static Integer parse(String hex) {
        return hex.matches("[0-9a-fA-F]{8}") ? (int) Long.parseLong(hex, 16) : null;
    }

    /** Black or white, whichever is readable on the given colour. */
    public static int contrasting(@ColorInt int background) {
        double luminance = (0.299 * Color.red(background) + 0.587 * Color.green(background)
                + 0.114 * Color.blue(background)) / 255.0;
        return luminance > 0.5 ? Color.BLACK : Color.WHITE;
    }
}

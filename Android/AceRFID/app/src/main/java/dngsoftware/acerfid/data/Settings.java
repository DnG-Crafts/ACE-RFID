package dngsoftware.acerfid.data;

import android.content.Context;
import android.content.SharedPreferences;

/** On/off preferences. Keys match earlier versions so existing choices carry over. */
public enum Settings {
    AUTO_LAUNCH("autoLaunch", true),
    AUTO_READ("autoread", false),
    DARK_MODE("enabledm", false),
    CUSTOM_FILAMENT_NOTICE_ACCEPTED("CFN", false),
    SHOW_SLIDERS("RGB_VIEW", false),
    SHOW_PICKER("PICKER_VIEW", true),
    SHOW_PRESETS("PRESET_VIEW", true),
    SHOW_PHOTO("PHOTO_VIEW", false);

    private final String key;
    private final boolean defaultValue;

    Settings(String key, boolean defaultValue) {
        this.key = key;
        this.defaultValue = defaultValue;
    }

    public boolean get(Context context) {
        return preferences(context).getBoolean(key, defaultValue);
    }

    public void set(Context context, boolean value) {
        preferences(context).edit().putBoolean(key, value).apply();
    }

    public static String getSpoolmanUrl(Context context) {
        return preferences(context).getString("spoolman_url", "");
    }

    public static void setSpoolmanUrl(Context context, String url) {
        preferences(context).edit().putString("spoolman_url", url == null ? "" : url.trim()).apply();
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("Settings", Context.MODE_PRIVATE);
    }
}

package dngsoftware.acerfid.ui;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.content.res.Resources;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.util.Log;
import dngsoftware.acerfid.R;
import java.io.IOException;

public final class Sounds {
    private static final String[] NFC_PACKAGES = {"com.android.nfc", "com.google.android.nfc"};
    private static final String NFC_TAG_SOUND = "end";

    private final SoundPool pool;
    private final int tagSound;

    public Sounds(Context context) {
        pool = new SoundPool.Builder()
                // Follows the system volume, like Android's own NFC sounds, not the notification volume.
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        tagSound = loadSystemTagSound(context);
    }

    private int loadSystemTagSound(Context context) {
        for (String name : NFC_PACKAGES) {
            try {
                Resources resources = context.getPackageManager().getResourcesForApplication(name);
                int id = resources.getIdentifier(NFC_TAG_SOUND, "raw", name);
                if (id == 0) continue;
                try (AssetFileDescriptor file = resources.openRawResourceFd(id)) {
                    return pool.load(file, 1);
                }
            } catch (PackageManager.NameNotFoundException | IOException | RuntimeException e) {
                // Try the next name.
            }
        }
        return pool.load(context, R.raw.tag_found, 1);
    }

    public void play() {
        pool.play(tagSound, 0.1f, 0.1f, 1, 0, 1f);
    }

    public void close() {
        pool.release();
    }
}

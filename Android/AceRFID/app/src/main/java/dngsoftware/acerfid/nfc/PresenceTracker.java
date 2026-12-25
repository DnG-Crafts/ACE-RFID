package dngsoftware.acerfid.nfc;

import java.util.Arrays;

/**
 * Tells a newly presented tag from one that is still on the reader and being reported again.
 * Not thread-safe; callers hold their own lock.
 */
public final class PresenceTracker {
    /** A tag unseen for this long counts as newly presented when it returns. */
    static final long ABSENT_AFTER_MS = 5000;

    private byte[] uid;
    private long lastSeen;

    /** Records a sighting. Returns true if the tag should be treated as newly presented. */
    public boolean seen(byte[] newUid, long now) {
        boolean fresh = !Arrays.equals(uid, newUid) || now - lastSeen >= ABSENT_AFTER_MS;
        uid = newUid.clone();
        lastSeen = now;
        return fresh;
    }

    /** Extends the current sighting, for example after talking to the tag. */
    public void touch(long now) {
        lastSeen = now;
    }

    public void clear() {
        uid = null;
    }
}

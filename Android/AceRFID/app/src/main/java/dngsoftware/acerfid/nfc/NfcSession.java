package dngsoftware.acerfid.nfc;

import android.app.Activity;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.NfcA;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Owns reader mode and the tag currently on the reader. All tag traffic runs on one background
 * thread and always goes through the newest handle Android has reported for the tag.
 */
public final class NfcSession implements NfcAdapter.ReaderCallback {

    /** Called on the main thread. */
    public interface Listener {
        /** A tag was newly presented. */
        void onTagFound(byte[] uid);

        void onTagIdentified(TagType type);

        /** Something was presented that cannot be a filament tag. */
        void onUnsupportedTag();
    }

    public interface Operation<T> {
        T run(Ntag tag) throws IOException;
    }

    /** Called on the main thread. */
    public interface Callback<T> {
        void onSuccess(T result);

        void onFailure(IOException error);
    }

    private static final int MIN_UID_LENGTH = 6;
    private static final int PRESENCE_CHECK_MS = 250;
    private static final int READER_FLAGS = NfcAdapter.FLAG_READER_NFC_A
            | NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
            // Otherwise the system beeps on every rediscovery of the same tag.
            | NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS;

    private final Activity activity;
    private final Listener listener;
    private final NfcAdapter adapter;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean closed;

    private final Object lock = new Object();
    // Guarded by lock.
    private final PresenceTracker presence = new PresenceTracker();
    private Tag latestTag;
    private TagType latestType;

    public NfcSession(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        this.adapter = NfcAdapter.getDefaultAdapter(activity);
    }

    /** False when the device has NFC but it is switched off. */
    public boolean isEnabled() {
        return adapter == null || adapter.isEnabled();
    }

    public void resume() {
        if (adapter == null || !adapter.isEnabled()) return;
        Bundle options = new Bundle();
        options.putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, PRESENCE_CHECK_MS);
        adapter.enableReaderMode(activity, this, READER_FLAGS, options);
    }

    public void pause() {
        if (adapter != null) adapter.disableReaderMode(activity);
    }

    public void close() {
        closed = true;
        executor.shutdownNow();
    }

    public boolean hasTag() {
        synchronized (lock) {
            return latestTag != null;
        }
    }

    @Override
    public void onTagDiscovered(Tag tag) {
        byte[] uid = tag.getId();
        if (uid == null || uid.length < MIN_UID_LENGTH) {
            synchronized (lock) {
                latestTag = null;
                latestType = null;
                presence.clear();
                lock.notifyAll();
            }
            postToMain(listener::onUnsupportedTag);
            return;
        }

        boolean fresh;
        boolean identify;
        synchronized (lock) {
            if (latestTag == null || !Arrays.equals(latestTag.getId(), uid)) latestType = null;
            // Always keep the new handle: the old one stopped working the moment this arrived.
            latestTag = tag;
            fresh = presence.seen(uid, SystemClock.elapsedRealtime());
            identify = latestType == null;
            lock.notifyAll();
        }
        // Talking to the tag here would provoke another rediscovery, and so on for ever.
        if (!fresh) return;

        postToMain(() -> {
            listener.onTagFound(uid);
            if (identify) {
                run(Ntag::type, null);
            } else {
                publishType(uid);
            }
        });
    }

    /**
     * Runs an operation on the current tag in the background.
     * Call only when {@link #hasTag()}.
     */
    public <T> void run(Operation<T> operation, Callback<T> callback) {
        byte[] uid;
        TagType knownType;
        synchronized (lock) {
            if (latestTag == null || closed) return;
            uid = latestTag.getId();
            knownType = latestType;
        }
        executor.execute(() -> {
            try (TagLink link = new TagLink(new HandleConnector(uid))) {
                Ntag tag = new Ntag(link, knownType);
                try {
                    T result = operation.run(tag);
                    if (callback != null) postToMain(() -> callback.onSuccess(result));
                } catch (IOException e) {
                    if (callback != null) postToMain(() -> callback.onFailure(e));
                } finally {
                    rememberType(uid, tag.knownType());
                }
            } finally {
                synchronized (lock) {
                    presence.touch(SystemClock.elapsedRealtime());
                }
            }
        });
    }

    private void rememberType(byte[] uid, TagType type) {
        synchronized (lock) {
            if (type == null || latestType == type || !isCurrent(uid)) return;
            latestType = type;
        }
        postToMain(() -> publishType(uid));
    }

    private void publishType(byte[] uid) {
        TagType type;
        synchronized (lock) {
            type = isCurrent(uid) ? latestType : null;
        }
        if (type != null) listener.onTagIdentified(type);
    }

    private boolean isCurrent(byte[] uid) {
        return latestTag != null && Arrays.equals(latestTag.getId(), uid);
    }

    private void postToMain(Runnable action) {
        mainHandler.post(() -> {
            if (!closed) action.run();
        });
    }

    /** Opens connections to one particular tag through whatever handle is newest. */
    private final class HandleConnector implements TagLink.Connector {
        private final byte[] uid;
        private Tag opened;

        HandleConnector(byte[] uid) {
            this.uid = uid;
        }

        @Override
        public TagLink.Connection open() throws IOException {
            synchronized (lock) {
                // Never carry on writing one spool's data to a different spool.
                if (!isCurrent(uid)) throw new TagException(TagException.Reason.TAG_CHANGED);
                opened = latestTag;
            }
            return new NfcAConnection(opened);
        }

        @Override
        public void awaitNewHandle(long timeoutMs) throws IOException {
            long deadline = SystemClock.elapsedRealtime() + timeoutMs;
            synchronized (lock) {
                long remaining;
                while (latestTag == opened && (remaining = deadline - SystemClock.elapsedRealtime()) > 0) {
                    try {
                        lock.wait(remaining);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new IOException("Interrupted", e);
                    }
                }
            }
        }
    }

    private static final class NfcAConnection implements TagLink.Connection {
        private final NfcA nfcA;

        NfcAConnection(Tag tag) throws IOException {
            nfcA = NfcA.get(tag);
            if (nfcA == null) throw new TagException(TagException.Reason.REJECTED);
            try {
                nfcA.connect();
            } catch (IOException | RuntimeException e) {
                close();
                throw asIOException(e);
            }
        }

        @Override
        public byte[] transceive(byte[] command) throws IOException {
            try {
                return nfcA.transceive(command);
            } catch (RuntimeException e) {
                throw asIOException(e);
            }
        }

        @Override
        public void close() {
            try {
                nfcA.close();
            } catch (IOException | RuntimeException ignored) {
                // Nothing useful can be done; the handle is discarded either way.
            }
        }

        /** An out-of-date handle is reported as a SecurityException, which is as recoverable as a lost tag. */
        private static IOException asIOException(Exception e) {
            return e instanceof IOException ? (IOException) e : new IOException(e);
        }
    }
}

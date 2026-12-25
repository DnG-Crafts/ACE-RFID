package dngsoftware.acerfid.nfc;

import java.io.Closeable;
import java.io.IOException;

/**
 * A command channel to one physical tag that survives Android dropping and re-reporting it.
 *
 * <p>Recent Pixel builds can rediscover a tag that never left the reader. Every rediscovery
 * invalidates the previous tag handle, so a failed command is retried on a freshly opened
 * connection, which uses the newest handle. All commands the app sends can safely be repeated.
 */
public final class TagLink implements Closeable {

    public interface Connection {
        byte[] transceive(byte[] command) throws IOException;

        void close();
    }

    public interface Connector {
        /** Connects through the newest handle for the tag. */
        Connection open() throws IOException;

        /** Waits for a newer handle than the one last opened, or until the timeout passes. */
        void awaitNewHandle(long timeoutMs) throws IOException;
    }

    private static final long[] RETRY_WAIT_MS = {75, 250, 500};

    private final Connector connector;
    private Connection connection;

    public TagLink(Connector connector) {
        this.connector = connector;
    }

    /** Sends a command, reconnecting and retrying if the link drops. */
    public byte[] transceive(byte[] command) throws IOException {
        for (int attempt = 0; ; attempt++) {
            try {
                return send(command);
            } catch (TagException e) {
                throw e;
            } catch (IOException e) {
                if (attempt == RETRY_WAIT_MS.length) throw e;
                connector.awaitNewHandle(RETRY_WAIT_MS[attempt]);
            }
        }
    }

    /** Sends a command the tag may not support. Returns null if it is refused or goes unanswered. */
    public byte[] probe(byte[] command) throws IOException {
        try {
            byte[] response = send(command);
            return isNak(response) ? null : response;
        } catch (TagException e) {
            throw e;
        } catch (IOException e) {
            return null;
        }
    }

    private byte[] send(byte[] command) throws IOException {
        try {
            if (connection == null) connection = connector.open();
            byte[] response = connection.transceive(command);
            // A tag that refuses a command drops back to idle and must be selected again.
            if (isNak(response)) close();
            return response;
        } catch (IOException e) {
            close();
            throw e;
        }
    }

    /** Tags answer a refused command with a single 4-bit code; 0xA means accepted. */
    static boolean isNak(byte[] response) {
        return response != null && response.length == 1 && (response[0] & 0x0F) != 0x0A;
    }

    @Override
    public void close() {
        if (connection != null) {
            connection.close();
            connection = null;
        }
    }
}

package dngsoftware.acerfid.nfc;

import java.io.IOException;

/** A tag failure with a definite cause, for which retrying the command is pointless. */
public final class TagException extends IOException {
    public enum Reason {
        /** A different tag is now on the reader. */
        TAG_CHANGED,
        /** The tag answered, but refused the command. */
        REJECTED,
        /** The data read back differs from what was written. */
        VERIFY_FAILED
    }

    public final Reason reason;

    public TagException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }
}

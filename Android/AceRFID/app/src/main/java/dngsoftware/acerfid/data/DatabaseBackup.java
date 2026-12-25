package dngsoftware.acerfid.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Copies the filament database to and from a file the user picks. */
public final class DatabaseBackup {
    public static final String FILE_NAME = "filament_database.db";

    public static final class InvalidBackupException extends IOException {
        InvalidBackupException(Throwable cause) {
            super("Not a filament database", cause);
        }
    }

    private DatabaseBackup() {}

    public static void export(Context context, Uri destination) throws IOException {
        // "wt" truncates, so replacing a larger file leaves no trailing data behind.
        try (InputStream in = new FileInputStream(FilamentDatabase.file(context));
             OutputStream out = context.getContentResolver().openOutputStream(destination, "wt")) {
            if (out == null) throw new IOException("Cannot write to " + destination);
            copy(in, out);
        }
    }

    /** Fetches and checks a backup without touching the live database. Safe to call off the main thread. */
    public static File fetch(Context context, Uri source) throws IOException {
        File staged = new File(context.getCacheDir(), "import.db");
        try {
            try (InputStream in = context.getContentResolver().openInputStream(source);
                 OutputStream out = new FileOutputStream(staged)) {
                if (in == null) throw new IOException("Cannot read " + source);
                copy(in, out);
            }
            validate(staged);
            return staged;
        } catch (IOException | RuntimeException e) {
            SQLiteDatabase.deleteDatabase(staged);
            throw e;
        }
    }

    /** Swaps in a backup from {@link #fetch}, putting the old database back if it cannot be opened. */
    public static void restore(Context context, File staged) throws IOException {
        File live = FilamentDatabase.file(context);
        File previous = new File(context.getCacheDir(), "previous.db");
        FilamentDatabase.closeInstance();
        copy(live, previous);
        try {
            replace(staged, live);
            FilamentDatabase.get(context);
        } catch (IOException | RuntimeException e) {
            FilamentDatabase.closeInstance();
            replace(previous, live);
            throw new IOException(e.getMessage(), e);
        } finally {
            SQLiteDatabase.deleteDatabase(staged);
            SQLiteDatabase.deleteDatabase(previous);
        }
    }

    private static void validate(File file) throws InvalidBackupException {
        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READWRITE,
                // The default handler deletes files it considers corrupt and logs noisily.
                corrupt -> {});
             Cursor ignored = db.rawQuery("SELECT dbKey, filament_position, filament_name, filament_id, "
                     + "filament_vendor, filament_param FROM filament_table LIMIT 1", null)) {
            ignored.getCount();
            // Any other version would make Room discard the contents.
            if (db.getVersion() != FilamentDatabase.VERSION) throw new InvalidBackupException(null);
        } catch (RuntimeException e) {
            throw new InvalidBackupException(e);
        }
    }

    private static void replace(File source, File live) throws IOException {
        // Also clears journal files, which would otherwise be applied to the new database.
        SQLiteDatabase.deleteDatabase(live);
        copy(source, live);
    }

    private static void copy(File source, File destination) throws IOException {
        try (InputStream in = new FileInputStream(source); OutputStream out = new FileOutputStream(destination)) {
            copy(in, out);
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[8192];
        int length;
        while ((length = in.read(buffer)) > 0) out.write(buffer, 0, length);
    }
}

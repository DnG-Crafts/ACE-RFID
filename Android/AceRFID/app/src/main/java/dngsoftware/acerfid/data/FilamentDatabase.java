package dngsoftware.acerfid.data;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import java.io.File;

@Database(entities = {Filament.class}, version = FilamentDatabase.VERSION, exportSchema = false)
public abstract class FilamentDatabase extends RoomDatabase {
    static final int VERSION = 1;
    private static final String NAME = "filament_database";
    private static FilamentDatabase instance;

    public abstract FilamentDao filaments();

    /** Opens the database, filling it with the stock filaments if it is empty. */
    public static synchronized FilamentDatabase get(Context context) {
        if (instance == null) {
            instance = Room.databaseBuilder(context.getApplicationContext(), FilamentDatabase.class, NAME)
                    .fallbackToDestructiveMigration()
                    // A few dozen rows, so background loading would only add complexity.
                    .allowMainThreadQueries()
                    // Keeps everything in the one file that backups copy.
                    .setJournalMode(JournalMode.TRUNCATE)
                    .build();
            if (instance.filaments().count() == 0) {
                instance.filaments().insertAll(FilamentCatalog.stockFilaments());
            }
        }
        return instance;
    }

    static synchronized void closeInstance() {
        if (instance != null) {
            instance.close();
            instance = null;
        }
    }

    static File file(Context context) {
        return context.getDatabasePath(NAME);
    }
}

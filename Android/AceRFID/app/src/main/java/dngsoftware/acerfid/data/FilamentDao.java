package dngsoftware.acerfid.data;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

@Dao
public interface FilamentDao {
    @Insert
    long insert(Filament filament);

    @Insert
    void insertAll(List<Filament> filaments);

    @Update
    void update(Filament filament);

    @Delete
    void delete(Filament filament);

    @Query("SELECT COUNT(dbKey) FROM filament_table")
    int count();

    @Query("SELECT * FROM filament_table ORDER BY filament_position ASC")
    List<Filament> getAll();
}

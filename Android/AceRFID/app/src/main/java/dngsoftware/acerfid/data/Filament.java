package dngsoftware.acerfid.data;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;
import dngsoftware.acerfid.nfc.TagData;
import java.util.Locale;

/** Table and column names must not change: they are shared with existing installs and backups. */
@Entity(tableName = "filament_table")
public class Filament {
    /** Filaments supplied with the app carry this vendor and cannot be edited. */
    static final String STOCK_VENDOR = "AC";

    @PrimaryKey(autoGenerate = true)
    public int dbKey;

    @ColumnInfo(name = "filament_position")
    public int position;

    @ColumnInfo(name = "filament_name")
    public String filamentName;

    @ColumnInfo(name = "filament_id")
    public String filamentID;

    @ColumnInfo(name = "filament_vendor")
    public String filamentVendor;

    /** extruder min|extruder max|bed min|bed max */
    @ColumnInfo(name = "filament_param")
    public String filamentParam;

    public Filament() {}

    @Ignore
    public Filament(String name, String sku, String vendor, Temperatures temps) {
        filamentName = name;
        filamentID = sku;
        filamentVendor = vendor;
        filamentParam = temps.toParam();
    }

    /** A filament that exists only on a tag. It is never stored. */
    public static Filament fromTag(TagData tag) {
        return new Filament(tag.material, tag.sku, tag.brand,
                new Temperatures(tag.extruderMin, tag.extruderMax, tag.bedMin, tag.bedMax));
    }

    public TagData toTagData(int color, int length) {
        Temperatures temps = temperatures();
        TagData data = new TagData();
        data.sku = filamentID == null ? "" : filamentID;
        data.brand = filamentVendor == null ? "" : filamentVendor;
        data.material = filamentName;
        data.color = color;
        data.extruderMin = temps.extruderMin;
        data.extruderMax = temps.extruderMax;
        data.bedMin = temps.bedMin;
        data.bedMax = temps.bedMax;
        data.length = length;
        return data;
    }

    public Temperatures temperatures() {
        return Temperatures.fromParam(filamentParam);
    }

    public boolean isEditable() {
        boolean stored = dbKey != 0;
        return stored && (filamentVendor == null
                || !filamentVendor.trim().toUpperCase(Locale.ROOT).equals(STOCK_VENDOR));
    }

    /** Shown in the material list. */
    @NonNull
    @Override
    public String toString() {
        return filamentName == null ? "" : filamentName;
    }
}

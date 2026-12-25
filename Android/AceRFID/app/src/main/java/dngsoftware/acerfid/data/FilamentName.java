package dngsoftware.acerfid.data;

/** Custom filaments are named "Vendor Type Serial". */
public final class FilamentName {
    public final String vendor;
    public final String type;
    public final String serial;

    public FilamentName(String vendor, String type, String serial) {
        this.vendor = vendor.trim();
        this.type = type;
        this.serial = serial.trim();
    }

    /** Splits a name at its first known type. Returns null if it does not contain one. */
    public static FilamentName parse(String name, String[] types) {
        int bestAt = -1;
        String bestType = null;
        for (String type : types) {
            int at = name.indexOf(" " + type + " ");
            if (at >= 0 && (bestType == null || at < bestAt)) {
                bestAt = at;
                bestType = type;
            }
        }
        if (bestType == null) return null;
        return new FilamentName(name.substring(0, bestAt), bestType,
                name.substring(bestAt + bestType.length() + 2));
    }

    @Override
    public String toString() {
        return vendor + " " + type + " " + serial;
    }
}

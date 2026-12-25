package dngsoftware.acerfid.data;

public final class Temperatures {
    private static final Temperatures FALLBACK = new Temperatures(200, 210, 50, 60);

    public final int extruderMin;
    public final int extruderMax;
    public final int bedMin;
    public final int bedMax;

    public Temperatures(int extruderMin, int extruderMax, int bedMin, int bedMax) {
        this.extruderMin = extruderMin;
        this.extruderMax = extruderMax;
        this.bedMin = bedMin;
        this.bedMax = bedMax;
    }

    static Temperatures fromParam(String param) {
        try {
            String[] parts = param.split("\\|");
            return new Temperatures(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim()), Integer.parseInt(parts[3].trim()));
        } catch (RuntimeException e) {
            return FALLBACK;
        }
    }

    String toParam() {
        return extruderMin + "|" + extruderMax + "|" + bedMin + "|" + bedMax;
    }
}

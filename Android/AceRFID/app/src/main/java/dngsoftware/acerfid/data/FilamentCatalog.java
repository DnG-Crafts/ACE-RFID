package dngsoftware.acerfid.data;

import java.util.ArrayList;
import java.util.List;

/** Built-in filament data. */
public final class FilamentCatalog {
    public static final String DEFAULT_TYPE = "PLA";

    /** Spool sizes, with the filament length in metres that stands for each on a tag. */
    public enum SpoolSize {
        KG_1("1 KG", 330),
        G_750("750 G", 247),
        G_600("600 G", 198),
        G_500("500 G", 165),
        G_250("250 G", 82);

        public final String label;
        public final int length;

        SpoolSize(String label, int length) {
            this.label = label;
            this.length = length;
        }

        public static SpoolSize fromLength(int length) {
            for (SpoolSize size : values()) {
                if (size.length == length) return size;
            }
            return KG_1;
        }

        /** Shown in the size list. */
        @Override
        public String toString() {
            return label;
        }
    }

    public static final String[] VENDORS = {
            "3Dgenius", "3DJake", "3DXTECH", "3D BEST-Q", "3D Hero", "3D-Fuel", "Aceaddity", "AddNorth",
            "Amazon Basics", "AMOLEN", "Ankermake", "Anycubic", "Atomic", "AzureFilm", "BASF", "Bblife",
            "BCN3D", "Beyond Plastic", "California Filament", "Capricorn", "CC3D", "colorFabb", "Comgrow",
            "Cookiecad", "Creality", "CERPRiSE", "Das Filament", "DO3D", "DOW", "DSM", "Duramic", "ELEGOO",
            "Eryone", "Essentium", "eSUN", "Extrudr", "Fiberforce", "Fiberlogy", "FilaCube", "Filamentive",
            "Fillamentum", "FLASHFORGE", "Formfutura", "Francofil", "FilamentOne", "Fil X", "GEEETECH",
            "Giantarm", "Gizmo Dorks", "GreenGate3D", "HATCHBOX", "Hello3D", "IC3D", "IEMAI", "IIID Max",
            "INLAND", "iProspect", "iSANMATE", "Justmaker", "Keene Village Plastics", "Kexcelled", "LDO",
            "MakerBot", "MatterHackers", "MIKA3D", "NinjaTek", "Nobufil", "Novamaker", "OVERTURE", "OVVNYXE",
            "Polymaker", "Priline", "Printed Solid", "Protopasta", "Prusament", "Push Plastic", "R3D",
            "Re-pet3D", "Recreus", "Regen", "Sain SMART", "SliceWorx", "Snapmaker", "SnoLabs", "Spectrum",
            "SUNLU", "TTYT3D", "Tianse", "UltiMaker", "Valment", "Verbatim", "VO3D", "Voxelab", "VOXELPLA",
            "YOOPAI", "Yousu", "Ziro", "Zyltech",
    };

    public static final String[] TYPES = {
            "ABS", "ASA", "HIPS", "PA", "PA-CF", "PC", "PLA", "PLA-CF", "PVA", "PP", "TPU", "PETG", "BVOH",
            "PET-CF", "PETG-CF", "PA6-CF", "PAHT-CF", "PPS", "PPS-CF", "PET", "ASA-CF", "PA-GF", "PETG-GF",
            "PP-CF", "PCTG", "PEBA", "PBT",
    };

    public static final int[] PRESET_COLORS = {
            0xFF25C4DA, 0xFF0099A7, 0xFF0B359A, 0xFF0A4AB6, 0xFF11B6EE, 0xFF90C6F5, 0xFFFA7C0C, 0xFFF7B30F,
            0xFFE5C20F, 0xFFB18F2E, 0xFF8D766D, 0xFF6C4E43, 0xFFE62E2E, 0xFFEE2862, 0xFFEA2A2B, 0xFFE83D89,
            0xFFAE2E65, 0xFF611C8B, 0xFF8D60C7, 0xFFB287C9, 0xFF006764, 0xFF018D80, 0xFF42B5AE, 0xFF1D822D,
            0xFF54B351, 0xFF72E115, 0xFF474747, 0xFF668798, 0xFFB1BEC6, 0xFF58636E, 0xFFF8E911, 0xFFF6D311,
            0xFFF2EFCE, 0xFFFFFFFF, 0xFF000000,
    };

    private FilamentCatalog() {}

    public static Temperatures defaultTemperatures(String type) {
        switch (type) {
            case "ABS": return new Temperatures(220, 250, 90, 100);
            case "ASA": return new Temperatures(240, 280, 90, 100);
            case "HIPS": return new Temperatures(230, 245, 80, 100);
            case "PA": return new Temperatures(220, 250, 70, 90);
            case "PA-CF": return new Temperatures(260, 280, 80, 100);
            case "PC": return new Temperatures(260, 300, 100, 110);
            case "PETG": return new Temperatures(230, 250, 70, 90);
            case "PLA": return new Temperatures(190, 230, 50, 60);
            case "PLA+": return new Temperatures(205, 215, 50, 60);
            case "PLA-CF": return new Temperatures(210, 240, 45, 65);
            case "PVA": return new Temperatures(215, 225, 45, 60);
            case "PP": return new Temperatures(225, 245, 80, 105);
            case "TPU": return new Temperatures(210, 230, 25, 60);
            case "PEBA": return new Temperatures(225, 255, 45, 90);
            case "PETG-CF": return new Temperatures(240, 270, 65, 75);
            case "PBT": return new Temperatures(230, 250, 60, 70);
            default: return new Temperatures(185, 300, 45, 110);
        }
    }

    static List<Filament> stockFilaments() {
        List<Filament> list = new ArrayList<>();
        addStock(list, "ABS", "SHABBK-102", 220, 250, 90, 100);
        addStock(list, "ASA", "", 240, 280, 90, 100);
        addStock(list, "PC", "", 260, 300, 100, 110);
        addStock(list, "PEBA", "", 225, 255, 45, 90);
        addStock(list, "PETG", "", 230, 250, 70, 90);
        addStock(list, "PETG-CF", "", 240, 270, 65, 75);
        addStock(list, "PLA", "AHPLBK-101", 190, 230, 50, 60);
        addStock(list, "PLA Galaxy", "", 190, 230, 50, 60);
        addStock(list, "PLA Glow", "", 190, 230, 50, 60);
        addStock(list, "PLA High Speed", "AHHSBK-103", 190, 230, 50, 60);
        addStock(list, "PLA Marble", "", 200, 230, 50, 60);
        addStock(list, "PLA Matte", "HYGBK-102", 190, 230, 55, 65);
        addStock(list, "PLA Metal", "", 190, 230, 35, 60);
        addStock(list, "PLA SE", "", 190, 230, 55, 65);
        addStock(list, "PLA Silk", "AHSCWH-102", 200, 230, 55, 65);
        addStock(list, "PLA+", "AHPLPBK-102", 205, 215, 50, 60);
        addStock(list, "PLA-CF", "", 210, 240, 45, 65);
        addStock(list, "TPU", "STPBK-101", 210, 230, 25, 60);
        return list;
    }

    private static void addStock(List<Filament> list, String name, String sku,
                                 int extruderMin, int extruderMax, int bedMin, int bedMax) {
        Filament filament = new Filament(name, sku, Filament.STOCK_VENDOR,
                new Temperatures(extruderMin, extruderMax, bedMin, bedMax));
        filament.position = list.size();
        list.add(filament);
    }
}

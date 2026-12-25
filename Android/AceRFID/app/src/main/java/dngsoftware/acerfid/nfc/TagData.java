package dngsoftware.acerfid.nfc;

import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The filament record stored on a spool tag, and its conversion to and from tag pages.
 * Numbers are little-endian; the colour is stored as A, B, G, R.
 */
public final class TagData {
    public static final int FIRST_PAGE = 4;
    public static final int LAST_PAGE = 31;

    /** The name occupies four pages, so longer names are cut to this many bytes on the tag. */
    static final int MATERIAL_BYTES = 16;
    private static final int TEXT_BYTES = 20;
    private static final byte MAGIC = 0x7B;
    private static final int DEFAULT_WEIGHT_GRAMS = 1000;
    private static final int BLACK = 0x000000;
    private static final int STORED_BLACK = 0x010101;
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    public String sku = "";
    public String brand = "";
    public String material = "";
    /** 0xAARRGGBB */
    public int color = 0xFF0000FF;
    public int extruderMin;
    public int extruderMax;
    public int bedMin;
    public int bedMax;
    /** Hundredths of a millimetre: 175 is 1.75 mm. */
    public int diameter = 175;
    /** Metres. */
    public int length = 330;

    public SortedMap<Integer, byte[]> toPages() {
        SortedMap<Integer, byte[]> pages = new TreeMap<>();
        pages.put(4, new byte[]{MAGIC, 0, 0x65, 0});
        putText(pages, 5, sku, TEXT_BYTES);
        putText(pages, 10, brand, TEXT_BYTES);
        putText(pages, 15, material, MATERIAL_BYTES);
        int rgb = color & 0xFFFFFF;
        // Pure black is treated as "no colour" by the printer, so store the nearest thing to it.
        if (rgb == BLACK) rgb = STORED_BLACK;
        pages.put(20, new byte[]{(byte) (color >>> 24), (byte) rgb, (byte) (rgb >> 8), (byte) (rgb >> 16)});
        pages.put(24, pair(extruderMin, extruderMax));
        pages.put(29, pair(bedMin, bedMax));
        pages.put(30, pair(diameter, length));
        pages.put(31, pair(DEFAULT_WEIGHT_GRAMS, 0));
        return pages;
    }

    /**
     * @param memory tag contents starting at {@link #FIRST_PAGE}
     * @return the record, or null if the tag is empty or holds something else
     */
    public static TagData parse(byte[] memory) {
        if (memory.length < (LAST_PAGE - FIRST_PAGE + 1) * 4 || memory[0] != MAGIC) return null;
        TagData data = new TagData();
        data.sku = text(memory, 5, TEXT_BYTES);
        data.brand = text(memory, 10, TEXT_BYTES);
        data.material = text(memory, 15, MATERIAL_BYTES);
        int c = offset(20);
        int rgb = (memory[c + 3] & 0xFF) << 16 | (memory[c + 2] & 0xFF) << 8 | (memory[c + 1] & 0xFF);
        if (rgb == STORED_BLACK) rgb = BLACK;
        data.color = (memory[c] & 0xFF) << 24 | rgb;
        data.extruderMin = number(memory, offset(24));
        data.extruderMax = number(memory, offset(24) + 2);
        data.bedMin = number(memory, offset(29));
        data.bedMax = number(memory, offset(29) + 2);
        data.diameter = number(memory, offset(30));
        data.length = number(memory, offset(30) + 2);
        return data;
    }

    /** The form a material name takes once it has been through a tag. */
    public static String materialAsStored(String name) {
        byte[] bytes = name.getBytes(UTF_8);
        return new String(bytes, 0, Math.min(bytes.length, MATERIAL_BYTES), UTF_8).trim();
    }

    private static int offset(int page) {
        return (page - FIRST_PAGE) * 4;
    }

    private static void putText(SortedMap<Integer, byte[]> pages, int page, String value, int size) {
        byte[] field = Arrays.copyOf(value.getBytes(UTF_8), size);
        for (int i = 0; i < size; i += 4) {
            pages.put(page + i / 4, Arrays.copyOfRange(field, i, i + 4));
        }
    }

    private static String text(byte[] memory, int page, int size) {
        int start = offset(page);
        int end = start;
        while (end < start + size && memory[end] != 0) end++;
        return new String(memory, start, end - start, UTF_8).trim();
    }

    private static byte[] pair(int first, int second) {
        return new byte[]{(byte) first, (byte) (first >> 8), (byte) second, (byte) (second >> 8)};
    }

    private static int number(byte[] memory, int at) {
        return (memory[at] & 0xFF) | (memory[at + 1] & 0xFF) << 8;
    }
}

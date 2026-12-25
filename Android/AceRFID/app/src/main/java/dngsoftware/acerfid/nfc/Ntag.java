package dngsoftware.acerfid.nfc;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/** NTAG21x / Ultralight C commands. */
public final class Ntag {
    private static final byte CMD_GET_VERSION = 0x60;
    private static final byte CMD_READ = 0x30;
    private static final byte CMD_WRITE = (byte) 0xA2;
    private static final byte CMD_ULC_AUTH = 0x1A;

    private static final int PAGE_SIZE = 4;
    private static final int PAGES_PER_READ = 4;

    private final TagLink link;
    private TagType type;

    public Ntag(TagLink link, TagType knownType) {
        this.link = link;
        this.type = knownType;
    }

    /** The chip type, identified on first use. */
    public TagType type() throws IOException {
        if (type == null) type = identify();
        return type;
    }

    TagType knownType() {
        return type;
    }

    private TagType identify() throws IOException {
        byte[] version = link.probe(new byte[]{CMD_GET_VERSION});
        if (version != null && version.length >= 7) {
            switch (version[6]) {
                case 0x0F: return TagType.NTAG213;
                case 0x11: return TagType.NTAG215;
                case 0x13: return TagType.NTAG216;
                default: break;
            }
        }
        // Older chips and clones: work it out from which pages exist.
        TagType result;
        if (canRead(220)) {
            result = TagType.NTAG216;
        } else if (canRead(125)) {
            result = TagType.NTAG215;
        } else if (link.probe(new byte[]{CMD_ULC_AUTH, 0}) != null || canRead(47)) {
            result = TagType.ULTRALIGHT_C;
        } else {
            result = TagType.NTAG213;
        }
        // Those probes also fail when the tag has gone, so only believe them if it is still there.
        read(0);
        return result;
    }

    private boolean canRead(int page) throws IOException {
        byte[] response = link.probe(new byte[]{CMD_READ, (byte) page});
        return response != null && response.length == PAGES_PER_READ * PAGE_SIZE;
    }

    /** Reads four pages (16 bytes). */
    private byte[] read(int page) throws IOException {
        byte[] response = link.transceive(new byte[]{CMD_READ, (byte) page});
        if (TagLink.isNak(response)) response = link.transceive(new byte[]{CMD_READ, (byte) page});
        if (response == null || response.length < PAGES_PER_READ * PAGE_SIZE) {
            throw new TagException(TagException.Reason.REJECTED);
        }
        return response;
    }

    public byte[] readPages(int first, int last) throws IOException {
        byte[] result = new byte[(last - first + 1) * PAGE_SIZE];
        for (int at = 0; at < result.length; at += PAGES_PER_READ * PAGE_SIZE) {
            byte[] block = read(first + at / PAGE_SIZE);
            System.arraycopy(block, 0, result, at, Math.min(PAGES_PER_READ * PAGE_SIZE, result.length - at));
        }
        return result;
    }

    /** @return the filament record, or null if the tag has none */
    public TagData readData() throws IOException {
        return TagData.parse(readPages(TagData.FIRST_PAGE, TagData.LAST_PAGE));
    }

    public void writeData(TagData data) throws IOException {
        writeAndVerify(data.toPages());
    }

    /** Blanks the area used by the filament record. */
    public void format() throws IOException {
        SortedMap<Integer, byte[]> blank = new TreeMap<>();
        for (int page = TagData.FIRST_PAGE; page <= TagData.LAST_PAGE; page++) {
            blank.put(page, new byte[PAGE_SIZE]);
        }
        writeAndVerify(blank);
    }

    private void writeAndVerify(SortedMap<Integer, byte[]> pages) throws IOException {
        for (Map.Entry<Integer, byte[]> page : pages.entrySet()) {
            write(page.getKey(), page.getValue());
        }
        int first = pages.firstKey();
        byte[] stored = readPages(first, pages.lastKey());
        for (Map.Entry<Integer, byte[]> page : pages.entrySet()) {
            int at = (page.getKey() - first) * PAGE_SIZE;
            if (!Arrays.equals(page.getValue(), Arrays.copyOfRange(stored, at, at + PAGE_SIZE))) {
                throw new TagException(TagException.Reason.VERIFY_FAILED);
            }
        }
    }

    private void write(int page, byte[] data) throws IOException {
        byte[] response = link.transceive(new byte[]{CMD_WRITE, (byte) page, data[0], data[1], data[2], data[3]});
        // Trust the memory over the status code, which NFC stacks do not all pass on faithfully.
        if (TagLink.isNak(response) && !Arrays.equals(data, readPages(page, page))) {
            throw new TagException(TagException.Reason.REJECTED);
        }
    }
}

package dngsoftware.acerfid.nfc;

public final class Hex {
    private static final char[] DIGITS = "0123456789ABCDEF".toCharArray();

    private Hex() {}

    public static String encode(byte[] data) {
        return encode(data, "");
    }

    public static String encode(byte[] data, String separator) {
        StringBuilder sb = new StringBuilder(data.length * (2 + separator.length()));
        for (byte b : data) {
            if (sb.length() > 0) sb.append(separator);
            sb.append(DIGITS[(b >> 4) & 0x0F]).append(DIGITS[b & 0x0F]);
        }
        return sb.toString();
    }
}

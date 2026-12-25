package dngsoftware.acerfid.nfc;

/** Tag chips the app knows about, with the memory layout of each. */
public enum TagType {
    NTAG213("NTAG213", 45, 41),
    NTAG215("NTAG215", 135, 131),
    NTAG216("NTAG216", 231, 227),
    ULTRALIGHT_C("Ultralight C", 48, 42);

    /** Ultralight C pages 44-47 hold the 3DES key and can never be read back. */
    static final int ULC_FIRST_KEY_PAGE = 44;

    public final String label;
    public final int pageCount;
    /** First configuration page. */
    final int configPage;

    TagType(String label, int pageCount, int configPage) {
        this.label = label;
        this.pageCount = pageCount;
        this.configPage = configPage;
    }

    public boolean isNtag() {
        return this != ULTRALIGHT_C;
    }

    public boolean isReadable(int page) {
        return isNtag() || page < ULC_FIRST_KEY_PAGE;
    }

    public boolean isUserPage(int page) {
        // The page just before the NTAG configuration area holds the dynamic lock bytes.
        int end = isNtag() ? configPage - 1 : 40;
        return page >= 4 && page < end;
    }

    public String describePage(int page) {
        if (page == 0) return "UID 0-2 / Internal";
        if (page == 1) return "UID 3-6";
        if (page == 2) return "Internal / BCC / Lock Bytes";
        if (page == 3) return "Capability Container (CC)";
        if (isUserPage(page)) return isNtag() ? "User Data / NDEF" : "User Data";
        if (isNtag()) {
            switch (page - configPage) {
                case -1: return "Dynamic Lock Bytes";
                case 0: return "Config (Mirror / Auth0)";
                case 1: return "Access (PROT / CFGLCK)";
                case 2: return "PWD (Password)";
                case 3: return "PACK / Target ID";
                default: return "End of Memory";
            }
        }
        switch (page) {
            case 40: return "Lock Bytes 2-3";
            case 41: return "Counter";
            case 42: return "Auth Start (AUTH0)";
            case 43: return "Auth Config (AUTH1)";
            default: return "3DES Keys (Write-Only)";
        }
    }
}

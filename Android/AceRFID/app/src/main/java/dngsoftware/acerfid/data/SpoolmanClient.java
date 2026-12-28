package dngsoftware.acerfid.data;

import dngsoftware.acerfid.nfc.TagData;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Fetches active spools from a Spoolman server and maps them to ACE-RFID tag payloads. */
public final class SpoolmanClient {
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 8000;

    private SpoolmanClient() {}

    public static final class Spool {
        public final int id;
        public final String vendor;
        public final String name;
        public final String material;
        public final String location;
        public final int color;
        public final int extruderMin;
        public final int extruderMax;
        public final int bedMin;
        public final int bedMax;
        public final int lengthMeters;

        Spool(int id, String vendor, String name, String material, String location, int color,
              int extruderMin, int extruderMax, int bedMin, int bedMax, int lengthMeters) {
            this.id = id;
            this.vendor = vendor;
            this.name = name;
            this.material = material;
            this.location = location;
            this.color = color;
            this.extruderMin = extruderMin;
            this.extruderMax = extruderMax;
            this.bedMin = bedMin;
            this.bedMax = bedMax;
            this.lengthMeters = lengthMeters;
        }

        public TagData toTagData() {
            TagData data = new TagData();
            data.sku = String.valueOf(id);
            data.brand = vendor;
            data.material = material;
            data.color = color;
            data.extruderMin = extruderMin;
            data.extruderMax = extruderMax;
            data.bedMin = bedMin;
            data.bedMax = bedMax;
            data.length = lengthMeters;
            return data;
        }

        public boolean matches(String query) {
            if (query == null || query.trim().isEmpty()) return true;
            String q = query.trim().toLowerCase(Locale.ROOT);
            return ("#" + id).contains(q)
                    || String.valueOf(id).equals(q)
                    || vendor.toLowerCase(Locale.ROOT).contains(q)
                    || name.toLowerCase(Locale.ROOT).contains(q)
                    || material.toLowerCase(Locale.ROOT).contains(q)
                    || location.toLowerCase(Locale.ROOT).contains(q);
        }
    }

    public static List<Spool> fetchSpools(String rawUrl) throws IOException {
        String baseUrl = normalizeUrl(rawUrl);
        if (baseUrl.isEmpty()) throw new IOException("Empty URL");

        HttpURLConnection conn = (HttpURLConnection) new URL(baseUrl + "/api/v1/spool").openConnection();
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Accept", "application/json");
        try {
            int status = conn.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("HTTP " + status);
            }
            String body = readStream(conn.getInputStream());
            return parseSpools(body);
        } catch (JSONException e) {
            throw new IOException("Invalid JSON: " + e.getMessage(), e);
        } finally {
            conn.disconnect();
        }
    }

    private static String normalizeUrl(String raw) {
        if (raw == null) return "";
        String url = raw.trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        if (!url.isEmpty() && !url.startsWith("http://") && !url.startsWith("https://")) {
            url = "http://" + url;
        }
        return url;
    }

    private static String readStream(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }

    private static List<Spool> parseSpools(String json) throws JSONException {
        JSONArray array = new JSONArray(json);
        List<Spool> spools = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            JSONObject obj = array.getJSONObject(i);
            if (obj.optBoolean("archived", false)) continue;

            int id = obj.getInt("id");
            String location = optText(obj, "location");
            JSONObject filament = obj.optJSONObject("filament");
            String material = filament == null ? FilamentCatalog.DEFAULT_TYPE : optText(filament, "material");
            if (material.isEmpty()) material = FilamentCatalog.DEFAULT_TYPE;

            String name = filament == null ? material : optText(filament, "name");
            if (name.isEmpty()) name = material;

            JSONObject vendorObj = filament == null ? null : filament.optJSONObject("vendor");
            String vendor = vendorObj == null ? "" : optText(vendorObj, "name");

            int color = parseColor(filament == null ? "" : optText(filament, "color_hex"));
            Temperatures temps = computeTemperatures(filament, material);
            int length = computeLengthMeters(obj, filament);

            spools.add(new Spool(id, vendor, name, material, location, color,
                    temps.extruderMin, temps.extruderMax, temps.bedMin, temps.bedMax, length));
        }
        Collections.sort(spools, Comparator.comparingInt(s -> s.id));
        return spools;
    }

    private static String optText(JSONObject obj, String key) {
        if (obj == null || obj.isNull(key)) return "";
        return obj.optString(key, "").trim();
    }

    private static int parseColor(String hex) {
        String clean = hex == null ? "" : hex.trim();
        if (clean.startsWith("#")) clean = clean.substring(1);
        if (clean.length() == 6) {
            try {
                return 0xFF000000 | Integer.parseInt(clean, 16);
            } catch (NumberFormatException ignored) {}
        } else if (clean.length() == 8) {
            try {
                return (int) Long.parseLong(clean, 16);
            } catch (NumberFormatException ignored) {}
        }
        return 0xFF0000FF;
    }

    private static Temperatures computeTemperatures(JSONObject filament, String material) {
        Temperatures base = FilamentCatalog.defaultTemperatures(material.toUpperCase(Locale.ROOT));
        int eMin = base.extruderMin;
        int eMax = base.extruderMax;
        int bMin = base.bedMin;
        int bMax = base.bedMax;

        if (filament != null) {
            double ext = filament.optDouble("settings_extruder_temp", 0);
            if (ext > 0) {
                int extI = (int) Math.round(ext);
                eMin = Math.min(eMin, extI - 10);
                eMax = Math.max(eMax, extI + 10);
            }
            double bed = filament.optDouble("settings_bed_temp", 0);
            if (bed > 0) {
                int bedI = (int) Math.round(bed);
                bMin = Math.min(bMin, bedI - 5);
                bMax = Math.max(bMax, bedI + 5);
            }
        }
        return new Temperatures(eMin, eMax, bMin, bMax);
    }

    private static int computeLengthMeters(JSONObject spool, JSONObject filament) {
        double weight = spool.optDouble("initial_weight", 0);
        if (weight <= 0 && filament != null) weight = filament.optDouble("weight", 0);
        if (weight <= 0) return FilamentCatalog.SpoolSize.KG_1.length;
        int grams = (int) Math.round(weight);
        if (grams <= 300) return FilamentCatalog.SpoolSize.G_250.length;
        if (grams <= 550) return FilamentCatalog.SpoolSize.G_500.length;
        if (grams <= 680) return FilamentCatalog.SpoolSize.G_600.length;
        if (grams <= 850) return FilamentCatalog.SpoolSize.G_750.length;
        return FilamentCatalog.SpoolSize.KG_1.length;
    }
}

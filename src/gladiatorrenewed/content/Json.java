package gladiatorrenewed.content;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Reads the arena JSON safely. org.json's optString gives the string "null" for a JSON null, so every reader
 * checks isNull first.
 */
public final class Json {

    private Json() {}

    public static String str(JSONObject o, String key, String fallback) {
        if (o == null || !o.has(key) || o.isNull(key)) return fallback;
        String v = o.optString(key, fallback);
        return v == null || v.isEmpty() ? fallback : v;
    }

    public static int integer(JSONObject o, String key, int fallback) {
        if (o == null || !o.has(key) || o.isNull(key)) return fallback;
        return o.optInt(key, fallback);
    }

    public static float number(JSONObject o, String key, float fallback) {
        if (o == null || !o.has(key) || o.isNull(key)) return fallback;
        return (float) o.optDouble(key, fallback);
    }

    public static boolean bool(JSONObject o, String key, boolean fallback) {
        if (o == null || !o.has(key) || o.isNull(key)) return fallback;
        return o.optBoolean(key, fallback);
    }

    public static List<String> strings(JSONObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o == null || !o.has(key) || o.isNull(key)) return out;
        JSONArray a = o.optJSONArray(key);
        if (a == null) {
            String single = str(o, key, null);
            if (single != null) out.add(single);
            return out;
        }
        for (int i = 0; i < a.length(); i++) {
            if (a.isNull(i)) continue;
            String s = a.optString(i, null);
            if (s != null && !s.isEmpty()) out.add(s);
        }
        return out;
    }

    public static List<JSONObject> objects(JSONObject o, String key) {
        List<JSONObject> out = new ArrayList<>();
        if (o == null || !o.has(key) || o.isNull(key)) return out;
        JSONArray a = o.optJSONArray(key);
        if (a == null) return out;
        for (int i = 0; i < a.length(); i++) {
            JSONObject item = a.optJSONObject(i);
            if (item != null) out.add(item);
        }
        return out;
    }

    /** A JSON object of numbers, kept in file order. */
    public static Map<String, Integer> intMap(JSONObject o, String key) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (o == null || !o.has(key) || o.isNull(key)) return out;
        JSONObject m = o.optJSONObject(key);
        if (m == null) return out;
        JSONArray names = m.names();
        if (names == null) return out;
        for (int i = 0; i < names.length(); i++) {
            String name = names.optString(i, null);
            if (name == null || m.isNull(name)) continue;
            out.put(name, m.optInt(name, 0));
        }
        return out;
    }
}

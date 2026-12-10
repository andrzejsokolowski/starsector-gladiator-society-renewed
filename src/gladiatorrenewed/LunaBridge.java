package gladiatorrenewed;

import lunalib.lunaSettings.LunaSettings;
import lunalib.lunaSettings.LunaSettingsListener;

/** The only class that names LunaLib. */
final class LunaBridge implements LunaSettingsListener {

    private LunaBridge() {}

    static void listen() {
        LunaSettings.addSettingsListener(new LunaBridge());
    }

    static Boolean bool(String key) {
        return LunaSettings.getBoolean(Ids.MOD_ID, key);
    }

    static Double number(String key) {
        return LunaSettings.getDouble(Ids.MOD_ID, key);
    }

    static Integer integer(String key) {
        return LunaSettings.getInt(Ids.MOD_ID, key);
    }

    @Override
    public void settingsChanged(String modId) {
        if (Ids.MOD_ID.equals(modId)) Settings.load();
    }
}

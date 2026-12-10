package justnickem;
import lunalib.lunaSettings.LunaSettings;

/** Optional linkage boundary: never loaded by JneSettings unless LunaLib is enabled. */
final class JneLunaSettings {
    private static final String MOD_ID="just_nick_em";
    private JneLunaSettings() {}
    static String text(String key) { return LunaSettings.getString(MOD_ID,key); }
    static Integer integer(String key) { return LunaSettings.getInt(MOD_ID,key); }
}

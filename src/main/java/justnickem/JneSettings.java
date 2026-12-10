package justnickem;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;

/** All gameplay consumers use the same live settings, regardless of UI availability. */
final class JneSettings {
    private static final String INFRA="jneInfrastructureTransportCapacity", SOLAR="jneSolarTransportCapacity",
        LOSS="jneDisabledPayloadLossProbability", SCOPE="jneDeploymentScope";
    private static boolean warned;
    private JneSettings() {}
    // Keep all direct LunaLib references in the guarded adapter, not in this class.
    // Read on demand so UI changes apply without campaign listeners or cached settings.
    private static Object luna(String key,boolean string) {
        SettingsAPI settings=Global.getSettings();
        if(settings==null || settings.getModManager()==null || !settings.getModManager().isModEnabled("lunalib")) return null;
        try {
            return string?JneLunaSettings.text(key):JneLunaSettings.integer(key);
        } catch(RuntimeException | LinkageError ex) {
            if(!warned) {
                warned=true;
                Global.getLogger(JneSettings.class).warn("JNE: LunaLib settings unavailable; falling back to settings.json",ex);
            }
            return null;
        }
    }
    private static int capacity(String key,int defaultValue) {
        // LunaLib renders Int and Double fields with a mandatory slider.
        // String fields have no slider; accept only positive whole numbers.
        Object value=luna(key,true);
        if(value instanceof String) {
            String text=((String)value).trim();
            if(text.matches("[0-9]+")) {
                try {
                    int parsed=Integer.parseInt(text);
                    if(parsed>0) return parsed;
                } catch(NumberFormatException ignored) { /* out of integer range */ }
            }
        } else if(value==null) {
            // Preserve settings saved by 0.3.5 as JSON numbers on versions
            // of LunaLib/JSON that do not coerce numeric values to strings.
            Object legacy=luna(key,false);
            if(legacy instanceof Integer && (Integer)legacy>0) return (Integer)legacy;
        }
        SettingsAPI settings=Global.getSettings();
        int fallback=settings==null?defaultValue:settings.getInt(key);
        return fallback>0?fallback:defaultValue;
    }
    static int infrastructureCapacity() { return capacity(INFRA,780); }
    static int solarCapacity() { return capacity(SOLAR,2000); }
    static float disabledLossProbability() {
        Object value=luna("jneDisabledPayloadLossPercent",false);
        if(value instanceof Integer && (Integer)value>=0 && (Integer)value<=100) return (Integer)value/100f;
        SettingsAPI settings=Global.getSettings();
        float fallback=settings==null?0.65f:settings.getFloat(LOSS);
        return Float.isNaN(fallback)?0.65f:Math.max(0f,Math.min(1f,fallback));
    }
    static String deploymentScope() {
        Object value=luna(SCOPE,true);
        if(value instanceof String) {
            switch((String)value) {
                case "Player controlled only": return "player_only";
                case "Neutral or player controlled": return "neutral_or_player";
                case "Every valid target": return "all";
                default: break;
            }
        }
        SettingsAPI settings=Global.getSettings();
        return settings==null?"player_only":settings.getString(SCOPE);
    }
}

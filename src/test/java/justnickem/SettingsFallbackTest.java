package justnickem;
import java.lang.reflect.Proxy;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;

public final class SettingsFallbackTest {
    static boolean enabled;
    static void setup(boolean luna) {
        enabled=luna;
        Global.setSettings((SettingsAPI)Proxy.newProxyInstance(SettingsAPI.class.getClassLoader(),new Class<?>[]{SettingsAPI.class},(p,m,a)->{
            switch(m.getName()) {
                case "getModManager":
                    Class<?> type=m.getReturnType();
                    return Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},(q,n,b)->n.getName().equals("isModEnabled")&&"lunalib".equals(b[0])&&enabled);
                case "getInt": return "jneInfrastructureTransportCapacity".equals(a[0])?800:2100;
                case "getFloat": return 0.4f;
                case "getString": return "neutral_or_player";
                default: return null;
            }
        }));
    }
    static void check(boolean b,String message) { if(!b)throw new AssertionError(message); }
    static void fallback() {
        check(JneSettings.infrastructureCapacity()==800,"fallback infrastructure");
        check(JneSettings.solarCapacity()==2100,"fallback solar");
        check(JneSettings.disabledLossProbability()==0.4f,"fallback probability");
        check(JneSettings.deploymentScope().equals("neutral_or_player"),"fallback scope");
    }
    public static void main(String[] args) {
        setup(false); fallback();
        System.out.println("PASS: standalone settings without LunaLib on classpath");
    }
}

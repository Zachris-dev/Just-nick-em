package lunalib.lunaSettings;
import java.util.HashMap;
import java.util.Map;

/** Test double of public LunaLib API only; not packaged. */
public final class LunaSettings {
    public static final Map<String,Object> values=new HashMap<>();
    public static boolean fail;
    public static Integer getInt(String mod,String field) {
        if(fail) throw new IllegalStateException("test failure");
        if(!"just_nick_em".equals(mod)) throw new AssertionError(mod);
        return (Integer)values.get(field);
    }
    public static String getString(String mod,String field) {
        if(fail) throw new IllegalStateException("test failure");
        if(!"just_nick_em".equals(mod)) throw new AssertionError(mod);
        return (String)values.get(field);
    }
}

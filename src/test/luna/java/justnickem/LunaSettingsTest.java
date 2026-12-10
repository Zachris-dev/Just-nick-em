package justnickem;
import lunalib.lunaSettings.LunaSettings;

public final class LunaSettingsTest {
    public static void main(String[] args) {
        SettingsFallbackTest.setup(true);
        SettingsFallbackTest.fallback(); // No saved Luna values.
        LunaSettings.values.put("jneInfrastructureTransportCapacity",950);
        LunaSettings.values.put("jneSolarTransportCapacity",2500);
        LunaSettings.values.put("jneDisabledPayloadLossPercent",75);
        LunaSettings.values.put("jneDeploymentScope","Every valid target");
        SettingsFallbackTest.check(JneSettings.infrastructureCapacity()==950,"Luna infrastructure");
        SettingsFallbackTest.check(JneSettings.solarCapacity()==2500,"Luna solar");
        SettingsFallbackTest.check(JneSettings.disabledLossProbability()==0.75f,"Luna percent conversion");
        SettingsFallbackTest.check(JneSettings.deploymentScope().equals("all"),"Luna all scope");
        LunaSettings.values.put("jneDeploymentScope","Player controlled only");
        SettingsFallbackTest.check(JneSettings.deploymentScope().equals("player_only"),"live scope change");
        LunaSettings.values.put("jneDeploymentScope","Neutral or player controlled");
        SettingsFallbackTest.check(JneSettings.deploymentScope().equals("neutral_or_player"),"Luna neutral scope");
        LunaSettings.values.put("jneInfrastructureTransportCapacity",0);
        LunaSettings.values.put("jneSolarTransportCapacity",-1);
        LunaSettings.values.put("jneDisabledPayloadLossPercent",101);
        LunaSettings.values.put("jneDeploymentScope","invalid");
        SettingsFallbackTest.fallback();
        LunaSettings.fail=true;
        SettingsFallbackTest.fallback();
        LunaSettings.fail=false;
        SettingsFallbackTest.setup(false);
        LunaSettings.values.put("jneInfrastructureTransportCapacity",9999);
        SettingsFallbackTest.fallback();
        System.out.println("PASS: optional LunaLib override, live reads, invalid and failed values, disabled library");
    }
}

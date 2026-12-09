package justnickem;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;

/** Test geography is opt-in and only generated during new campaign creation. */
public final class JneModPlugin extends BaseModPlugin {
    @Override public void onNewGameAfterProcGen() {
        if(Global.getSettings().getBoolean("jneGenerateTestSystems"))
            JneTestSystems.generate(Global.getSector());
    }
}

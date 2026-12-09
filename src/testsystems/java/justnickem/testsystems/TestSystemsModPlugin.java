package justnickem.testsystems;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;

/** Development companion mod: generate only during a fresh campaign. */
public final class TestSystemsModPlugin extends BaseModPlugin {
    @Override public void onNewGameAfterProcGen() {
        JneTestSystems.generate(Global.getSector());
    }
    @Override public void onGameLoad(boolean newGame) {
        JneTestSystems.addLogisticsFixtures(Global.getSector());
    }
}

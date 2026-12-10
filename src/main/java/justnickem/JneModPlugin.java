package justnickem;
import java.util.ArrayList;
import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignEventListener;
import com.fs.starfarer.api.campaign.SectorAPI;

public final class JneModPlugin extends BaseModPlugin {
    @Override public void onGameLoad(boolean newGame) {
        // Register once per loaded campaign; the transient listener is not serialized.
        SectorAPI sector=Global.getSector();
        for(CampaignEventListener listener:new ArrayList<>(sector.getAllListeners()))
            if(listener instanceof JneEngagementListener) sector.removeListener(listener);
        sector.addTransientListener(new JneEngagementListener());
    }
}

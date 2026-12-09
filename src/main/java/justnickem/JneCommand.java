package justnickem;
import java.util.*;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.impl.campaign.intel.misc.CommSnifferIntel;
import com.fs.starfarer.api.util.Misc.Token;
import justnickem.Policy.Payload;

public final class JneCommand extends BaseCommandPlugin {
    private static final String PREFIX="$jne_payload_";
    private MemoryAPI ledger() { return Global.getSector().getMemoryWithoutUpdate(); }
    private FleetDataAPI fleet() { return Global.getSector().getPlayerFleet().getFleetData(); }
    private boolean live(SectorEntityToken target) {
        return target!=null && target.getContainingLocation() instanceof StarSystemAPI &&
            target.getContainingLocation().getEntityById(target.getId())==target;
    }
    private boolean protectedTarget(SectorEntityToken target) {
        return target.hasTag("story_critical") || target.hasTag("non_clickable") ||
            target.hasTag("fading_out_and_expiring") ||
            target.getMemoryWithoutUpdate().getBoolean("$story_critical") ||
            target.getMemoryWithoutUpdate().getBoolean("$missionImportant") ||
            (target.hasTag("comm_relay") && CommSnifferIntel.getExistingSnifferIntelForRelay(target)!=null);
    }
    private boolean inhabited(SectorEntityToken target) {
        for(MarketAPI market:Global.getSector().getEconomy().getMarketsCopy())
            if(market.isInEconomy() && market.getContainingLocation()==target.getContainingLocation()) return true;
        return false;
    }
    private boolean recoverable(SectorEntityToken target) {
        return live(target) && Policy.canRecover(Policy.domain(target.getCustomEntityType()), inhabited(target), protectedTarget(target), true);
    }
    private Payload carried(FleetMemberAPI ship) {
        Object value=ledger().get(PREFIX+ship.getId());
        if(!(value instanceof String)) return null;
        Payload p=Policy.domain((String)value);
        return p!=null && ship.getVariant().hasHullMod(p.marker)?p:null;
    }
    private boolean hasMarker(FleetMemberAPI ship) {
        for(Payload p:Payload.values()) if(ship.getVariant().hasHullMod(p.marker)) return true;
        return ledger().get(PREFIX+ship.getId())!=null;
    }
    private boolean officer(FleetMemberAPI ship) {
        return ship.getCaptain()!=null && !ship.getCaptain().isDefault();
    }
    private List<FleetMemberAPI> pool(SectorEntityToken target, boolean recover) {
        List<FleetMemberAPI> result=new ArrayList<FleetMemberAPI>();
        if(!live(target)) return result;
        Payload wanted=recover?Policy.domain(target.getCustomEntityType()):Policy.makeshift(target.getCustomEntityType());
        if(recover && !recoverable(target)) return result;
        if(!recover && (wanted==null || protectedTarget(target))) return result;
        int required=Global.getSettings().getInt("jneInfrastructureTransportCapacity");
        for(FleetMemberAPI ship:fleet().getMembersListCopy()) {
            if(recover) {
                if(Policy.eligible(ship.getCargoCapacity(),required,ship.isFlagship(),officer(ship),
                    ship.isStation()||ship.isFighterWing(),hasMarker(ship))) result.add(ship);
            } else if(!ship.isFlagship() && !officer(ship) && !ship.isStation() && !ship.isFighterWing()
                && Policy.canDeploy(wanted,carried(ship),false,true)) result.add(ship);
        }
        return result;
    }
    @Override public boolean execute(String ruleId, final InteractionDialogAPI dialog, List<Token> params, Map<String,MemoryAPI> memoryMap) {
        if(dialog==null || params.isEmpty() || Global.getSector().getPlayerFleet()==null) return false;
        final SectorEntityToken target=dialog.getInteractionTarget();
        String action=params.get(0).getString(memoryMap);
        if("recoverable".equals(action)) return recoverable(target);
        if("noTransport".equals(action)) return recoverable(target) && pool(target,true).isEmpty();
        if("deployable".equals(action)) return !pool(target,false).isEmpty();
        if(!"recover".equals(action) && !"deploy".equals(action)) return false;
        final boolean recover="recover".equals(action);
        List<FleetMemberAPI> choices=pool(target,recover);
        if(choices.isEmpty()) { dialog.getTextPanel().addPara("No eligible transport. Unassign its officer and check cargo capacity."); return false; }
        final Payload payload=recover?Policy.domain(target.getCustomEntityType()):Policy.makeshift(target.getCustomEntityType());
        dialog.showFleetMemberPickerDialog(
            recover?"Load "+payload.label+" (ship sacrificed on deployment)":"Sacrifice transport to deploy "+payload.label,
            recover?"Dismantle and load":"Dismantle ship and deploy","Cancel",4,6,64f,true,false,choices,
            new FleetMemberPickerListener() {
                @Override public void cancelledFleetMemberPicking() {}
                @Override public void pickedFleetMembers(List<FleetMemberAPI> picked) {
                    if(picked.size()!=1) return;
                    FleetMemberAPI ship=picked.get(0);
                    if(!pool(target,recover).contains(ship)) {
                        dialog.getTextPanel().addPara("The target or transport is no longer eligible."); return;
                    }
                    try {
                        relocate(target,ship,payload,recover);
                    } catch(RuntimeException e) {
                        Global.getLogger(JneCommand.class).error("Just Nick Em: relocation failed",e);
                        dialog.getTextPanel().addPara("Relocation failed. Check starsector.log and reload your pre-operation save if needed.");
                        return;
                    }
                    dialog.getTextPanel().addPara(recover?"Installation loaded. This ship now has no ordinary cargo capacity.":"Installation deployed. The transport ship has been dismantled.");
                    dialog.dismiss();
                }
            });
        return true;
    }
    private void refresh(FleetMemberAPI ship) { ship.updateStats(); fleet().setSyncNeeded(); fleet().syncIfNeeded(); }
    private void relocate(final SectorEntityToken old,final FleetMemberAPI ship,final Payload payload,final boolean recover) {
        final LocationAPI loc=old.getContainingLocation();
        final String key=PREFIX+ship.getId();
        final ShipVariantAPI previous=ship.getVariant();
        final List<SectorEntityToken> satellites=new ArrayList<SectorEntityToken>();
        for(SectorEntityToken e:loc.getAllEntities()) if(e!=old && e.getOrbitFocus()==old) satellites.add(e);
        final SectorEntityToken[] replacement=new SectorEntityToken[1];
        final Policy.Transaction tx=new Policy.Transaction();
        try {
            tx.step(()->{
                replacement[0]=loc.addCustomEntity(null,null,recover?"stable_location":payload.domain,
                    recover?"neutral":old.getFaction().getId());
                if(old.getOrbit()!=null) replacement[0].setOrbit(old.getOrbit().makeCopy());
                replacement[0].setLocation(old.getLocation().x,old.getLocation().y);
                if(!recover) {
                    Object original=old.getMemoryWithoutUpdate().get("$originalStableLocation");
                    if(original!=null) replacement[0].getMemoryWithoutUpdate().set("$originalStableLocation",original);
                }
            },()->{if(replacement[0]!=null) loc.removeEntity(replacement[0]);});
            for(final SectorEntityToken e:satellites) tx.step(()->e.setOrbitFocus(replacement[0]),()->e.setOrbitFocus(old));
            if(recover) {
                final ShipVariantAPI loaded=previous.clone();
                loaded.addPermaMod(payload.marker);
                tx.step(()->{ship.setVariant(loaded,false,true);refresh(ship);},()->{ship.setVariant(previous,false,true);refresh(ship);});
                tx.step(()->ledger().set(key,payload.domain),()->ledger().unset(key));
            }
            tx.step(()->loc.removeEntity(old),()->{if(loc.getEntityById(old.getId())==null) loc.addEntity(old);});
            if(!recover) {
                tx.step(()->{fleet().removeFleetMember(ship);fleet().setSyncNeeded();fleet().syncIfNeeded();},
                    ()->{if(!fleet().getMembersListCopy().contains(ship))fleet().addFleetMember(ship);fleet().setSyncNeeded();fleet().syncIfNeeded();});
                tx.step(()->ledger().unset(key),()->ledger().set(key,payload.domain));
            }
            tx.commit();
        } catch(RuntimeException e) {
            try { tx.rollback(); } catch(RuntimeException rollback) { e.addSuppressed(rollback); }
            throw e;
        }
        if(!recover) {
            // Recover only player-fitted equipment; built-in weapons and wings belong to the consumed hull.
            CargoAPI cargo=Global.getSector().getPlayerFleet().getCargo();
            for(String slot:previous.getNonBuiltInWeaponSlots()) {
                String weapon=previous.getWeaponId(slot);
                if(weapon!=null && !weapon.isEmpty()) cargo.addWeapons(weapon,1);
            }
            for(int i=0;i<previous.getWings().size();i++) {
                String wing=previous.getWingId(i);
                if(wing!=null && !wing.isEmpty() && !ship.getHullSpec().isBuiltInWing(i)) cargo.addFighters(wing,1);
            }
        }
    }
}

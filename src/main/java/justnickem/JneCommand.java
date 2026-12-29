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

/** Rule-engine entry point: menu visibility, live eligibility, picker callbacks and relocation.
 * The rule CSV supplies triggers; this class rechecks the same constraints at confirmation.
 * A visible menu or an old picker result is never authority to mutate campaign state. */
public final class JneCommand extends BaseCommandPlugin {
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
        return recoveryPayload(target)!=null;
    }
    private Payload recoveryPayload(SectorEntityToken target) {
        if(!live(target)) return null;
        PlanetAPI planet=JneSolar.planet(target);
        if(planet!=null) return JneSolar.recoverable(planet,inhabited(planet));
        Payload p=Policy.domain(target.getCustomEntityType());
        return Policy.canRecover(p,inhabited(target),protectedTarget(target),true)?p:null;
    }
    private Payload carried(FleetMemberAPI ship) { return JneTransport.carried(ship.getVariant()); }
    private boolean hasMarker(FleetMemberAPI ship) { return JneTransport.hasAnyMarker(ship.getVariant()); }
    private boolean officer(FleetMemberAPI ship) {
        return ship.getCaptain()!=null && !ship.getCaptain().isDefault();
    }
    private int requiredCapacity(Payload p) {
        return Policy.requiredCapacity(p,JneSettings.infrastructureCapacity(),
            JneSettings.solarCapacity());
    }
    // Package-visible so the RC10 API-double suite can exercise the exact production filter.
    boolean eligibleRecovery(FleetMemberAPI ship, Payload p) {
        return Policy.eligible(ship.getCargoCapacity(),requiredCapacity(p),ship.isFlagship(),officer(ship),
            ship.isStation()||ship.isFighterWing(),hasMarker(ship));
    }
    private String recoveryExplanation(SectorEntityToken target) {
        return "Requires a non-flagship, unassigned transport with at least "+requiredCapacity(recoveryPayload(target))+
            " effective cargo capacity and no existing payload.";
    }
    /** Planet ownership is determined by the colony, not the orbital component or system.
     * Makeshift installations use their own faction. */
    static boolean deploymentAllowed(SectorEntityToken target,String scope) {
        if(target==null) return false;
        PlanetAPI planet=JneSolar.planet(target);
        if(planet!=null) {
            MarketAPI market=planet.getMarket();
            FactionAPI faction=market.getFaction();
            boolean player=market.isInEconomy() && market.isPlayerOwned();
            boolean neutral=!market.isInEconomy() && (faction==null || "neutral".equals(faction.getId()));
            return Policy.deploymentAllowed(scope,player,neutral);
        }
        FactionAPI faction=target.getFaction();
        String id=faction==null?null:faction.getId();
        return Policy.deploymentAllowed(scope,"player".equals(id),"neutral".equals(id));
    }
    private boolean deploymentAllowed(SectorEntityToken target) {
        return deploymentAllowed(target,JneSettings.deploymentScope());
    }
    private List<FleetMemberAPI> pool(SectorEntityToken target, boolean recover) {
        List<FleetMemberAPI> result=new ArrayList<FleetMemberAPI>();
        if(!live(target) || !recover && !deploymentAllowed(target)) return result;
        PlanetAPI planet=JneSolar.planet(target);
        Payload wanted=recover?recoveryPayload(target):Policy.makeshift(target.getCustomEntityType());
        if(recover && !recoverable(target)) return result;
        if(!recover && (JneSolar.component(target) || planet==null && (wanted==null || protectedTarget(target)))) return result;
        List<FleetMemberAPI> members=fleet().getMembersListCopy();
        if(!recover && members.size()<=1) return result;
        for(FleetMemberAPI ship:members) {
            if(recover) {
                if(eligibleRecovery(ship,wanted)) result.add(ship);
            } else if(!ship.isFlagship() && !officer(ship) && !ship.isStation() && !ship.isFighterWing()
                && (planet!=null?JneSolar.deployable(planet,carried(ship)):Policy.canDeploy(wanted,carried(ship),false,true))) result.add(ship);
        }
        return result;
    }
    private boolean hasSolarPayload() {
        for(FleetMemberAPI ship:fleet().getMembersListCopy()) {
            Payload p=carried(ship);
            if(p!=null && p.solar()) return true;
        }
        return false;
    }
    private String solarDeploymentExplanation(PlanetAPI planet) {
        if(fleet().getMembersListCopy().size()<=1) return "You cannot sacrifice your last ship.";
        Set<String> reasons=new LinkedHashSet<String>();
        for(FleetMemberAPI ship:fleet().getMembersListCopy()) {
            Payload p=carried(ship);
            if(p==null || !p.solar()) continue;
            String blocked=JneSolar.deploymentBlock(planet,p);
            if(blocked!=null) reasons.add(blocked);
            else if(ship.isFlagship()) reasons.add("Transfer your flagship designation to another ship.");
            else if(officer(ship)) reasons.add("Unassign the officer from the loaded transport.");
            else if(ship.isStation() || ship.isFighterWing()) reasons.add("The loaded transport is not an eligible fleet member.");
        }
        return reasons.isEmpty()?"No eligible solar array transport.":String.join("\n",reasons);
    }
    // Native component dialogs need a disabled option even when there is no planetary array.
    static boolean wanderingArrayOption(InteractionDialogAPI dialog,SectorEntityToken target) {
        if(!JneSolar.wandering(target)) return false;
        dialog.getOptionPanel().addOption("This array has wandered off and is too damaged to use","jne_wandering_array");
        dialog.getOptionPanel().setEnabled("jne_wandering_array",false);
        return true;
    }
    @Override public boolean execute(String ruleId, final InteractionDialogAPI dialog, List<Token> params, Map<String,MemoryAPI> memoryMap) {
        if(dialog==null || params.isEmpty() || Global.getSector().getPlayerFleet()==null) return false;
        final SectorEntityToken target=dialog.getInteractionTarget();
        String action=params.get(0).getString(memoryMap);
        // Rule text belongs in the interaction's dedicated text panel, not the buttons.
        if("describeRecovery".equals(action)) {
            Payload p=recoveryPayload(target);
            if(p==null) return false;
            PlanetAPI parent=JneSolar.planet(target);
            dialog.getTextPanel().addPara("Recover: dismantle the entire "+p.label+(parent==null?"":" around "+parent.getName())+" and load it onto a transport. "+
                recoveryExplanation(target)+" Its cargo capacity will be occupied and maximum hull points reduced by "+(p.solar()?50:20)+" percent until the ship is sacrificed to deploy the installation.");
            return true;
        }
        if("describeDeployment".equals(action)) {
            if(!deploymentAllowed(target)) return false;
            PlanetAPI p=JneSolar.planet(target);
            if(p!=null) {
                if(!hasSolarPayload()) return false;
                List<FleetMemberAPI> available=pool(target,false);
                if(available.isEmpty()) dialog.getTextPanel().addPara("Deploy: "+solarDeploymentExplanation(p));
                else {
                    Set<Payload> types=new LinkedHashSet<Payload>();
                    for(FleetMemberAPI ship:available) types.add(carried(ship));
                    for(Payload type:types) dialog.getTextPanel().addPara("Deploy: "+type.label+" - "+JneSolar.benefits(p,type)+".");
                    dialog.getTextPanel().addPara("The selected transport will be dismantled to install the array.");
                }
            } else {
                Payload type=Policy.makeshift(target.getCustomEntityType());
                if(type==null || pool(target,false).isEmpty()) return false;
                dialog.getTextPanel().addPara("Deploy: replace the makeshift installation with the transported Domain "+type.label+
                    ". The selected transport will be dismantled.");
            }
            return true;
        }
        if("recoverable".equals(action)) return !(target instanceof PlanetAPI) && !JneSolar.component(target) && recoverable(target);
        if("wanderingArray".equals(action)) return JneSolar.wandering(target);
        if("wanderingArrayOption".equals(action)) return wanderingArrayOption(dialog,target);
        if("destroyedArray".equals(action)) return JneSolar.destroyed(target);
        if("destroyedArrayOption".equals(action)) {
            if(!JneSolar.destroyed(target)) return false;
            dialog.getOptionPanel().addOption("Destroyed array won't be loaded","jne_destroyed_array");
            dialog.getOptionPanel().setEnabled("jne_destroyed_array",false);
            dialog.getOptionPanel().setTooltip("jne_destroyed_array","Only a functioning solar array can be dismantled for transport. The remaining orbital structures are wreckage.");
            return true;
        }
        if("componentRecoverable".equals(action)) return JneSolar.component(target) && recoverable(target);
        if("componentRecoveryOption".equals(action)) {
            if(!JneSolar.component(target) || !recoverable(target)) return false;
            dialog.getOptionPanel().addOption("Dismantle entire orbital solar array for transport","jne_recover");
            if(pool(target,true).isEmpty()) {
                dialog.getOptionPanel().setEnabled("jne_recover",false);
                dialog.getOptionPanel().setTooltip("jne_recover",recoveryExplanation(target));
            }
            return true;
        }
        if("componentNoTransport".equals(action)) return JneSolar.component(target) && recoverable(target) && pool(target,true).isEmpty();
        if("planetRecoverable".equals(action)) return target instanceof PlanetAPI && recoverable(target);
        if("planetDeployable".equals(action)) return target instanceof PlanetAPI && JneSolar.planet(target)!=null && deploymentAllowed(target) && hasSolarPayload();
        if("planetDeployBlocked".equals(action)) return target instanceof PlanetAPI && JneSolar.planet(target)!=null && deploymentAllowed(target) && hasSolarPayload() && pool(target,false).isEmpty();
        if("explainSolarBlock".equals(action)) {
            PlanetAPI p=JneSolar.planet(target);
            if(p==null || !deploymentAllowed(target) || !pool(target,false).isEmpty()) return false;
            dialog.getOptionPanel().setEnabled("jne_deploy",false);
            dialog.getOptionPanel().setTooltip("jne_deploy",solarDeploymentExplanation(p));
            return true;
        }
        if("planetNoTransport".equals(action)) return target instanceof PlanetAPI && recoverable(target) && pool(target,true).isEmpty();
        if("explainRecoveryBlock".equals(action)) {
            if(!recoverable(target) || !pool(target,true).isEmpty()) return false;
            dialog.getOptionPanel().setEnabled("jne_recover",false);
            dialog.getOptionPanel().setTooltip("jne_recover",recoveryExplanation(target));
            return true;
        }
        if("noTransport".equals(action)) return !(target instanceof PlanetAPI) && !JneSolar.component(target) && recoverable(target) && pool(target,true).isEmpty();
        if("deployable".equals(action)) return !(target instanceof PlanetAPI) && !pool(target,false).isEmpty();
        if(!"recover".equals(action) && !"deploy".equals(action)) return false;
        final boolean recover="recover".equals(action);
        if(!recover && !deploymentAllowed(target)) return false;
        logFleet(action,target);
        List<FleetMemberAPI> choices=pool(target,recover);
        if(choices.isEmpty()) {
            PlanetAPI p=JneSolar.planet(target);
            dialog.getTextPanel().addPara(!recover && p!=null?solarDeploymentExplanation(p):
                recover?recoveryExplanation(target):"No eligible transport. Unassign its officer and check cargo capacity.");
            return false;
        }
        final PlanetAPI planet=JneSolar.planet(target);
        final Payload wanted=recover?recoveryPayload(target):Policy.makeshift(target.getCustomEntityType());

        JneShipPicker.show(dialog,recover,choices,
            new FleetMemberPickerListener() {
                @Override public void cancelledFleetMemberPicking() {}
                @Override public void pickedFleetMembers(List<FleetMemberAPI> picked) {
                    if(picked.size()!=1) return;
                    FleetMemberAPI ship=picked.get(0);
                    if(!pool(target,recover).contains(ship) || (planet!=null && JneSolar.planet(target)!=planet)) {
                        dialog.getTextPanel().addPara(!recover && planet!=null && pool(target,false).isEmpty()?solarDeploymentExplanation(planet):"The target or transport is no longer eligible."); return;
                    }
                    try {
                        Payload payload=recover?recoveryPayload(target):carried(ship);
                        Global.getLogger(JneCommand.class).info("JNE selected "+action+" "+payload+" at "+target.getId()+": "+JneTransport.describe(ship));
                        if(payload.solar()) relocateSolar(planet,ship,payload,recover);
                        else relocate(target,ship,payload,recover);
                    } catch(RuntimeException e) {
                        Global.getLogger(JneCommand.class).error("Just Nick Em: relocation failed",e);
                        dialog.getTextPanel().addPara("Relocation failed. Check starsector.log and reload your pre-operation save if needed.");
                        return;
                    }
                    dialog.getTextPanel().addPara(recover?"Installation loaded aboard "+ship.getShipName()+". This ship now has no ordinary cargo capacity.":"Installation deployed. The transport ship has been dismantled.");
                    if(recover) Global.getLogger(JneCommand.class).info("JNE recovery committed: "+JneTransport.describe(ship));
                    dialog.dismiss();
                }
            });
        return true;
    }
    private void logFleet(String action,SectorEntityToken target) {
        for(FleetMemberAPI ship:fleet().getMembersListCopy())
            Global.getLogger(JneCommand.class).info("JNE "+action+" at "+target.getId()+": "+JneTransport.describe(ship));
    }
    private void refresh(FleetMemberAPI ship) { ship.updateStats(); fleet().setSyncNeeded(); fleet().syncIfNeeded(); }
    // Replace the entity, preserving position/orbit and destination faction. For recovery,
    // verify the loaded variant before removing the source; for deployment, consume the ship.
    // Equipment return happens after commit and is not covered by the compensation stack.
    private void relocate(final SectorEntityToken old,final FleetMemberAPI ship,final Payload payload,final boolean recover) {
        final LocationAPI loc=old.getContainingLocation();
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
                JneTransport.load(tx,ship,payload,()->refresh(ship));
                Global.getLogger(JneCommand.class).info("JNE payload verified before removal: "+JneTransport.describe(ship));
            }
            tx.step(()->loc.removeEntity(old),()->{if(loc.getEntityById(old.getId())==null) loc.addEntity(old);});
            if(!recover) {
                tx.step(()->{fleet().removeFleetMember(ship);fleet().setSyncNeeded();fleet().syncIfNeeded();},
                    ()->{if(!fleet().getMembersListCopy().contains(ship))fleet().addFleetMember(ship);fleet().setSyncNeeded();fleet().syncIfNeeded();});
            }
            if(recover) JneTransport.verifyLoaded(ship,payload);
            tx.commit();
        } catch(RuntimeException e) {
            try { tx.rollback(); } catch(RuntimeException rollback) { e.addSuppressed(rollback); }
            throw e;
        }
        if(!recover) returnEquipment(ship,previous);
    }
    private void returnEquipment(FleetMemberAPI ship,ShipVariantAPI previous) {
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
    // Solar arrays have a planet-local condition and several physical components. The
    // same compensation stack covers their changes and the carrier variant/fleet changes.
    private void relocateSolar(final PlanetAPI planet,final FleetMemberAPI ship,final Payload payload,final boolean recover) {
        final ShipVariantAPI previous=ship.getVariant();
        final Policy.Transaction tx=new Policy.Transaction();
        try {
            if(recover) {
                if(JneSolar.recoverable(planet,inhabited(planet))!=payload) throw new IllegalStateException("Array no longer recoverable");
                JneTransport.load(tx,ship,payload,()->refresh(ship));
                Global.getLogger(JneCommand.class).info("JNE payload verified before removal: "+JneTransport.describe(ship));
                JneSolar.recover(tx,planet);
            } else {
                if(carried(ship)!=payload || !JneSolar.deployable(planet,payload)) throw new IllegalStateException("Array no longer deployable");
                JneSolar.deploy(tx,planet,payload);
                tx.step(()->{fleet().removeFleetMember(ship);fleet().setSyncNeeded();fleet().syncIfNeeded();},
                    ()->{if(!fleet().getMembersListCopy().contains(ship))fleet().addFleetMember(ship);fleet().setSyncNeeded();fleet().syncIfNeeded();});
            }
            if(recover) JneTransport.verifyLoaded(ship,payload);
            tx.commit();
        } catch(RuntimeException e) {
            try { tx.rollback(); } catch(RuntimeException rollback) { e.addSuppressed(rollback); }
            throw e;
        }
        if(!recover) returnEquipment(ship,previous);
    }
}

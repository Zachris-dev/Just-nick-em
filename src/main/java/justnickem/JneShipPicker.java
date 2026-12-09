package justnickem;

import java.util.*;
import java.awt.Color;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.*;
import com.fs.starfarer.api.util.Misc;
import justnickem.Policy.Payload;

/** Native ship-list renderer, with explicit single selection and ordinary dialog controls. */
final class JneShipPicker implements CustomDialogDelegate, CustomUIPanelPlugin {
    private final InteractionDialogAPI dialog;
    private final boolean recovery;
    private final List<FleetMemberAPI> pool;
    private final FleetMemberPickerListener listener;
    private final Map<FleetMemberAPI,ButtonAPI> buttons=new LinkedHashMap<>();
    private final Map<FleetMemberAPI,CustomPanelAPI> icons=new LinkedHashMap<>();
    private PositionAPI viewport;
    private FleetMemberAPI selected;
    private boolean finished;
    private JneShipPicker(InteractionDialogAPI dialog,boolean recovery,List<FleetMemberAPI> pool,FleetMemberPickerListener listener) {
        this.dialog=dialog; this.recovery=recovery; this.pool=new ArrayList<>(pool); this.listener=listener;
    }
    static void show(InteractionDialogAPI dialog,boolean recovery,List<FleetMemberAPI> pool,FleetMemberPickerListener listener) {
        dialog.showCustomDialog(650f,Math.min(480f,105f+pool.size()*122f),new JneShipPicker(dialog,recovery,pool,listener));
    }
    @Override public void createCustomDialog(CustomPanelAPI panel,CustomDialogCallback callback) {
        float width=panel.getPosition().getWidth()-20f, height=panel.getPosition().getHeight()-8f;
        TooltipMakerAPI list=panel.createUIElement(width,height,true);
        list.setForceProcessInput(true);
        viewport=panel.getPosition();
        list.addPara(recovery?"Select one transport to load. Its cargo capacity will be occupied.":"Select one loaded transport. The selected ship will be dismantled.",0f);
        Color base=Misc.getBasePlayerColor(), dark=Misc.getDarkPlayerColor(), bright=Misc.getBrightPlayerColor();
        for(FleetMemberAPI ship:pool) {
            // Use the game's ship-list icon renderer rather than a texture approximation.
            // Route clicks at the child panel too: the scrollable tooltip can consume
            // an event before the outer custom-dialog plugin sees it.
            CustomPanelAPI icon=panel.createCustomPanel(76f,72f,new BaseCustomUIPanelPlugin() {
                private PositionAPI position;
                @Override public void positionChanged(PositionAPI p) { position=p; }
                @Override public void processInput(List<InputEventAPI> events) {
                    if(finished || position==null || viewport==null) return;
                    for(InputEventAPI event:events)
                        if(event.isLMBDownEvent() && viewport.containsEvent(event) && position.containsEvent(event)) {
                            JneShipPicker.this.buttonPressed(ship);
                            event.consume();
                        }
                }
            });
            TooltipMakerAPI picture=icon.createUIElement(76f,72f,false);
            picture.setForceProcessInput(true);
            picture.addShipList(1,1,64f,base,Collections.singletonList(ship),0f);
            icon.addUIElement(picture).inTL(0f,0f);
            list.addCustom(icon,8f);
            icons.put(ship,icon);
            int s=ship.getVariant().getSMods().size(), d=DModManager.getNumDMods(ship.getVariant());
            Payload p=JneTransport.carried(ship.getVariant());
            String detail=recovery?String.format(Locale.ROOT,"%.0f cargo capacity",(float)ship.getCargoCapacity()):p==null?"No payload":p.label;
            String name=ship.getShipName()+"  |  "+detail+"  |  "+s+" S-mods / "+d+" D-mods";
            ButtonAPI button=list.addAreaCheckbox(name,ship,base,dark,bright,width-20f,28f,2f);
            button.setChecked(false);
            buttons.put(ship,button);
        }
        panel.addUIElement(list).inTL(8f,4f);
    }
    @Override public void buttonPressed(Object id) {
        if(!(id instanceof FleetMemberAPI) || !buttons.containsKey(id)) return;
        selected=(FleetMemberAPI)id;
        for(Map.Entry<FleetMemberAPI,ButtonAPI> e:buttons.entrySet()) e.getValue().setChecked(e.getKey()==selected);
    }
    @Override public void advance(float amount) {
        // Some native controls only toggle checked state instead of emitting buttonPressed.
        for(Map.Entry<FleetMemberAPI,ButtonAPI> e:buttons.entrySet()) {
            if(e.getKey()!=selected && e.getValue().isChecked()) { buttonPressed(e.getKey()); return; }
        }
        if(selected!=null && !buttons.get(selected).isChecked()) selected=null;
    }
    @Override public boolean hasCancelButton(){return true;}
    @Override public String getConfirmText(){return recovery?"Recover":"Deploy";}
    @Override public String getCancelText(){return "Cancel";}
    @Override public void customDialogConfirm(){
        if(finished) return; finished=true;
        if(selected==null) {
            dialog.getTextPanel().addPara("No transport selected. Nothing was changed.");
            listener.cancelledFleetMemberPicking();
        } else listener.pickedFleetMembers(Collections.singletonList(selected));
    }
    @Override public void customDialogCancel(){if(!finished){finished=true;listener.cancelledFleetMemberPicking();}}
    @Override public CustomUIPanelPlugin getCustomPanelPlugin(){return this;}
    @Override public void positionChanged(PositionAPI position){}
    @Override public void renderBelow(float alphaMult){}
    @Override public void render(float alphaMult){}
    @Override public void processInput(List<InputEventAPI> events){
        if(finished || viewport==null) return;
        for(InputEventAPI event:events) {
            if(!event.isLMBDownEvent() || !viewport.containsEvent(event)) continue;
            for(Map.Entry<FleetMemberAPI,CustomPanelAPI> e:icons.entrySet()) {
                if(e.getValue().getPosition().containsEvent(event)) {
                    buttonPressed(e.getKey());
                    event.consume();
                    break;
                }
            }
        }
    }
}

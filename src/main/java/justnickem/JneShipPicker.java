package justnickem;

import java.util.*;
import java.awt.Color;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.*;
import com.fs.starfarer.api.util.Misc;
import justnickem.Policy.Payload;
import org.lwjgl.opengl.GL11;

/** Icon-only picker. Native area checkboxes handle input and selection; decorative
 * sprites and mod bars never consume events. The scroll panel owns clipping. */
final class JneShipPicker implements CustomDialogDelegate, CustomUIPanelPlugin {
    private static final float TILE=84f, GAP=8f;
    private static final int COLS=6;
    private static final Color SMOD=new Color(93,220,118), DMOD=new Color(241,147,50);
    private final InteractionDialogAPI dialog;
    private final boolean recovery;
    private final List<FleetMemberAPI> pool;
    private final FleetMemberPickerListener listener;
    private final Map<FleetMemberAPI,ButtonAPI> buttons=new LinkedHashMap<>();
    private final Map<FleetMemberAPI,SpriteAPI> sprites;
    private FleetMemberAPI selected;
    private boolean finished;
    private JneShipPicker(InteractionDialogAPI dialog,boolean recovery,List<FleetMemberAPI> pool,
                         FleetMemberPickerListener listener,Map<FleetMemberAPI,SpriteAPI> sprites) {
        this.dialog=dialog; this.recovery=recovery; this.pool=new ArrayList<>(pool); this.listener=listener; this.sprites=sprites;
    }
    static void show(InteractionDialogAPI dialog,boolean recovery,List<FleetMemberAPI> pool,FleetMemberPickerListener listener) {
        Map<FleetMemberAPI,SpriteAPI> sprites=new LinkedHashMap<>();
        try {
            for(FleetMemberAPI ship:pool) {
                String path=ship.getHullSpec().getSpriteName();
                SpriteAPI sprite;
                try { sprite=Global.getSettings().getSprite(path); }
                catch(RuntimeException missing) { Global.getSettings().loadTexture(path); sprite=Global.getSettings().getSprite(path); }
                if(sprite==null || sprite.getWidth()<=0 || sprite.getHeight()<=0) {
                    Global.getSettings().loadTexture(path);
                    sprite=Global.getSettings().getSprite(path);
                }
                if(sprite==null || sprite.getWidth()<=0 || sprite.getHeight()<=0)
                    throw new IllegalStateException("Ship sprite unavailable: "+path);
                sprites.put(ship,sprite);
            }
        } catch(Exception failure) {
            // An unusual modded hull must not prevent use of the relocation feature.
            Global.getLogger(JneShipPicker.class).warn("JNE icon picker sprite unavailable; using native fleet picker",failure);
            dialog.showFleetMemberPickerDialog(recovery?"Select transport to load":"Select transport to dismantle",
                    recovery?"Recover":"Deploy","Cancel",4,6,64f,true,false,pool,listener);
            return;
        }
        int columns=Math.min(COLS,Math.max(1,pool.size()));
        int rows=(pool.size()+columns-1)/columns;
        float width=Math.max(360f,columns*(TILE+GAP)+36f);
        float height=Math.min(480f,54f+rows*(TILE+GAP));
        dialog.showCustomDialog(width,height,new JneShipPicker(dialog,recovery,pool,listener,sprites));
    }
    @Override public void createCustomDialog(CustomPanelAPI panel,CustomDialogCallback callback) {
        float width=panel.getPosition().getWidth()-20f, height=panel.getPosition().getHeight()-8f;
        TooltipMakerAPI list=panel.createUIElement(width,height,true);
        list.addPara(recovery?"Select one transport to load.":"Select one loaded transport to dismantle.",0f);
        Color base=Misc.getBasePlayerColor(), dark=Misc.getDarkPlayerColor(), bright=Misc.getBrightPlayerColor();
        int columns=Math.min(COLS,Math.max(1,pool.size()));
        for(int start=0;start<pool.size();start+=columns) {
            final List<FleetMemberAPI> ships=new ArrayList<>(pool.subList(start,Math.min(start+columns,pool.size())));
            CustomPanelAPI row=panel.createCustomPanel(columns*(TILE+GAP),TILE,new BaseCustomUIPanelPlugin() {
                @Override public void buttonPressed(Object id) { JneShipPicker.this.buttonPressed(id); }
                @Override public void render(float alphaMult) {
                    for(FleetMemberAPI ship:ships) {
                        ButtonAPI button=buttons.get(ship);
                        if(button!=null) renderIcon(ship,sprites.get(ship),button.getPosition(),alphaMult);
                    }
                }
            });
            for(int col=0;col<ships.size();col++) {
                final FleetMemberAPI ship=ships.get(col);
                TooltipMakerAPI cell=row.createUIElement(TILE,TILE,false);
                // The entire ship tile is the actual native selectable control.
                // No second checkbox, ship-list widget or manual mouse handling.
                ButtonAPI button=cell.addAreaCheckbox(" ",ship,base,dark,bright,TILE,TILE,0f);
                button.setChecked(false);
                buttons.put(ship,button);
                cell.addTooltipTo(new TooltipMakerAPI.TooltipCreator() {
                    @Override public boolean isTooltipExpandable(Object param) { return false; }
                    @Override public float getTooltipWidth(Object param) { return 330f; }
                    @Override public void createTooltip(TooltipMakerAPI tip,boolean expanded,Object param) {
                        tip.addTitle(ship.getShipName().replace("%","%%"));
                        tip.addPara("%s",4f,Misc.getHighlightColor(),ship.getHullSpec().getHullNameWithDashClass());
                        tip.addPara("Cargo capacity: %s",8f,Misc.getHighlightColor(),String.format(Locale.ROOT,"%.0f",(float)ship.getCargoCapacity()));
                        Payload p=JneTransport.carried(ship.getVariant());
                        if(p!=null) tip.addPara("Transported installation: %s",4f,Misc.getHighlightColor(),p.label);
                        tip.addPara("S-mods: %s",6f,SMOD,Integer.toString(sCount(ship)));
                        tip.addPara("D-mods: %s",2f,DMOD,Integer.toString(DModManager.getNumDMods(ship.getVariant())));
                        tip.addPara(recovery?"Loading occupies all cargo capacity and compromises the hull.":"Deploying sacrifices the selected transport.",8f);
                    }
                },button,TooltipMakerAPI.TooltipLocation.BELOW);
                row.addUIElement(cell).inTL(col*(TILE+GAP),0f);
            }
            list.addCustom(row,8f);
        }
        panel.addUIElement(list).inTL(8f,4f);
    }
    private static int sCount(FleetMemberAPI ship) {
        ShipVariantAPI v=ship.getVariant();
        Set<String> ids=new HashSet<>(v.getSMods());
        ids.addAll(v.getSModdedBuiltIns());
        return ids.size();
    }
    private static void renderIcon(FleetMemberAPI ship,SpriteAPI sprite,PositionAPI p,float alpha) {
        if(alpha<=0f || p==null) return;
        float x=p.getX(), y=p.getY(), w=p.getWidth(), h=p.getHeight();
        float sw=sprite.getWidth(), sh=sprite.getHeight(), oldAlpha=sprite.getAlphaMult(), angle=sprite.getAngle();
        float cx=sprite.getCenterX(), cy=sprite.getCenterY();
        Color old=sprite.getColor();
        int src=sprite.getBlendSrc(), dst=sprite.getBlendDest();
        // Keep shared game sprites and OpenGL state unchanged for other UI elements.
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT|GL11.GL_COLOR_BUFFER_BIT|GL11.GL_CURRENT_BIT|GL11.GL_TEXTURE_BIT);
        try {
            float scale=Math.min((w-18f)/sw,(h-24f)/sh);
            float drawWidth=sw*scale, drawHeight=sh*scale;
            sprite.setSize(drawWidth,drawHeight);
            // Ship sprites may have a zero or combat-specific pivot. renderAtCenter
            // uses that pivot, so resizing alone does not center the artwork.
            sprite.setCenter(drawWidth/2f,drawHeight/2f);
            sprite.setAngle(0f); sprite.setColor(Color.WHITE); sprite.setAlphaMult(alpha);
            sprite.setNormalBlend();
            sprite.renderAtCenter(p.getCenterX(),p.getCenterY());
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);
            int s=sCount(ship), d=DModManager.getNumDMods(ship.getVariant()), count=s+d;
            // Group S-mod and D-mod bars across the upper-right edge. Compress
            // spacing for unusual modded fleets rather than draw outside the tile.
            float step=Math.min(5f,(w-16f)/Math.max(1,count));
            float barWidth=Math.min(3f,step*0.75f);
            for(int i=0;i<count;i++) {
                float bx=x+w-8f-barWidth-(count-1-i)*step, by=y+h-18f;
                rect(bx-0.7f,by-0.7f,barWidth+1.4f,11.4f,new Color(12,18,22),alpha);
                rect(bx,by,barWidth,10f,i<s?SMOD:DMOD,alpha);
            }
        } finally {
            sprite.setSize(sw,sh); sprite.setCenter(cx,cy); sprite.setAngle(angle);
            sprite.setColor(old); sprite.setAlphaMult(oldAlpha); sprite.setBlendFunc(src,dst);
            GL11.glPopAttrib();
        }
    }
    private static void rect(float x,float y,float w,float h,Color c,float alpha) {
        GL11.glColor4f(c.getRed()/255f,c.getGreen()/255f,c.getBlue()/255f,alpha);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x,y); GL11.glVertex2f(x+w,y); GL11.glVertex2f(x+w,y+h); GL11.glVertex2f(x,y+h);
        GL11.glEnd();
    }
    // Reconcile native checked state even when a nested UI control does not forward
    // buttonPressed. Selection is temporary and never grants deployment eligibility.
    static FleetMemberAPI resolveSelection(Map<FleetMemberAPI,ButtonAPI> buttons,FleetMemberAPI current) {
        for(Map.Entry<FleetMemberAPI,ButtonAPI> e:buttons.entrySet())
            if(e.getKey()!=current && e.getValue().isChecked()) return e.getKey();
        return current!=null && buttons.get(current)!=null && buttons.get(current).isChecked()?current:null;
    }
    static void applySelection(Map<FleetMemberAPI,ButtonAPI> buttons,FleetMemberAPI choice) {
        for(Map.Entry<FleetMemberAPI,ButtonAPI> e:buttons.entrySet()) e.getValue().setChecked(e.getKey()==choice);
    }
    @Override public void buttonPressed(Object id) {
        if(finished || !(id instanceof FleetMemberAPI) || !buttons.containsKey(id)) return;
        selected=(FleetMemberAPI)id;
        applySelection(buttons,selected);
    }
    @Override public void advance(float amount) {
        if(finished) return;
        // Native checkbox toggles are authoritative even if the UI does not
        // emit buttonPressed to the parent plugin.
        FleetMemberAPI next=resolveSelection(buttons,selected);
        if(next!=selected) { selected=next; applySelection(buttons,selected); }
    }
    @Override public boolean hasCancelButton(){return true;}
    @Override public String getConfirmText(){return recovery?"Recover":"Deploy";}
    @Override public String getCancelText(){return "Cancel";}
    @Override public void customDialogConfirm(){
        if(finished) return;
        // Reconcile any checkbox state change immediately before confirmation.
        advance(0f); finished=true;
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
    @Override public void processInput(List<InputEventAPI> events){}
}

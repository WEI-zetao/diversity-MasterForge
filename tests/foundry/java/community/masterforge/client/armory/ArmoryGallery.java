package community.masterforge.client.armory;

import community.masterforge.client.screen.PartTableScreen;
import community.masterforge.client.screen.ToolStationScreen;

import community.masterforge.registry.ModBlocks;
import community.masterforge.registry.ModDataComponents;
import community.masterforge.registry.ModItems;
import community.masterforge.registry.ModParts;
import community.masterforge.tool.ToolStacks;
import community.masterforge.MasterForge;
import community.masterforge.tool.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.List;
import java.util.Map;

/** Isolated render harness. Uses only the isolated Armory-Lab test world. */
final class ArmoryGallery extends Screen {
    private static ArmoryGallery gallery;
    private static int ticks;
    private int frames, page;
    private long overlayUntil;
    private int stylePass;
    private java.util.List<String> originalPacks;

    private void switchStyle(Minecraft game) {
        var packs=game.getResourcePackRepository();
        if(originalPacks==null) originalPacks=java.util.List.copyOf(packs.getSelectedIds());
        var selected=new java.util.ArrayList<>(originalPacks);
        if(stylePass<3) {
            var name="file/MasterForge-"+(stylePass==1?"Classic-32x":"Bright-16x")+".zip";
            if(!packs.getAvailableIds().contains(name)) throw new AssertionError("Missing "+name);
            selected.add(name);
        }
        packs.setSelected(selected);
        pending=true;
        game.reloadResourcePacks().thenRunAsync(()->{
            if(ArmoryVisuals.classic()!=(stylePass==1)) throw new AssertionError("Wrong material style "+stylePass);
            verifyPalette(game);
            overlayUntil=System.nanoTime()+3_000_000_000L;
            pending=false;
            System.out.println("ARMORY PACK PASS "+stylePass);
        },game);
    }
    private boolean pending;
    private final java.util.ArrayList<ItemStack> stress = new java.util.ArrayList<>();
    private final long[] durations = new long[90];
    private long previousFrame;

    private void stressFrame(GuiGraphicsExtractor g) {
        if(stress.isEmpty()) for(int i=0;i<256;i++) stress.add(tool(TOOLS.get(i%TOOLS.size()),HEADS[i%4]));
        long now=System.nanoTime();
        if(frames>=31 && frames<=120) durations[frames-31]=now-previousFrame;
        previousFrame=now;
        if(frames==120) {
            java.util.Arrays.sort(durations);
            System.out.println("ARMORY BENCH items="+(page==12?256:0)+" median_ms="+durations[45]/1e6+" p95_ms="+durations[85]/1e6);
        }
        if(page==12) for(int i=0;i<256;i++) g.item(stress.get(i),i%20*16,i/20*16);
    }

    private static void exerciseArmorStation(ToolStationScreen screen) {
        var menu = screen.getMenu();
        for (int i = 0; i < 4; i++) {
            int mode = community.masterforge.station.ToolStationMenu.FIRST_ARMOR_MODE + i;
            menu.setData(1, mode);
            var kinds = community.masterforge.tool.ModularArmor.parts(i);
            for (int slot = 0; slot < kinds.size(); slot++) {
                menu.getSlot(slot).set(ModParts.part(Material.IRON, kinds.get(slot)));
            }
            var output = menu.getSlot(menu.inputCount()).getItem();
            if (!output.is(community.masterforge.station.ToolStationMenu.armorIcon(mode).getItem()))
                throw new AssertionError("Missing armor output " + i);
        }
    }
    private int worldTicks;
    private net.minecraft.client.CameraType camera;
    private final java.util.Map<net.minecraft.world.entity.EquipmentSlot, ItemStack> previous =
        new java.util.EnumMap<>(net.minecraft.world.entity.EquipmentSlot.class);

    private void showEquipment(Minecraft game) {
        camera = game.options.getCameraType();
        var player = java.util.Objects.requireNonNull(game.player);
        var slots = List.of(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET,
            net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        for(int i=0;i<slots.size();i++) {
            var slot = slots.get(i);
            previous.put(slot,player.getItemBySlot(slot));
            player.setItemSlot(slot,i==4 ? tool(ToolType.CLEAVER,Material.MANYULLYN) : armor(i,Material.COBALT));
        }
        game.gui.setScreen(null);
        game.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
    }

    private void showWorkshop(Minecraft game) {
        var menu = new community.masterforge.station.ToolStationMenu(0, game.player.getInventory(),
            net.minecraft.world.inventory.ContainerLevelAccess.NULL, true);
        var type = ToolType.SWORD;
        menu.setData(1,type.ordinal()+1);
        menu.getSlot(0).set(ModParts.part(Material.WOOD,type.parts().get(0)));
        menu.getSlot(1).set(ModParts.part(Material.COBALT,type.parts().get(1)));
        menu.getSlot(2).set(ModParts.part(Material.BRONZE,type.parts().get(2)));
        if(menu.getSlot(menu.inputCount()).getItem().isEmpty())
            throw new AssertionError("No workshop output");
        game.gui.setScreen(new ToolStationScreen(menu,game.player.getInventory(),
            Component.translatable("block.masterforge.tool_forge")));
    }

    private ArmoryVisuals.Finish lastFinish;

    private void verifyPalette(Minecraft game) {
        var finish=ArmoryVisuals.finish(Material.COBALT);
        if(finish==lastFinish || finish!=ArmoryVisuals.finish(Material.COBALT))
            throw new AssertionError("Material cache did not reuse within or invalidate across reloads");
        lastFinish=finish;
        var sword = tool(ToolType.SWORD, Material.IRON);
        var cobalt = tool(ToolType.SWORD, Material.COBALT);
        var compact=new CompactToolModel();
        var remote=new net.minecraft.world.entity.decoration.ArmorStand(
                EntityTypes.ARMOR_STAND,game.level);
        var hand=net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        remote.setPos(game.player.position().add(31,0,0));
        if(compact.get(sword,game.level,remote,0,hand)) throw new AssertionError("Near LOD");
        remote.setPos(game.player.position().add(33,0,0));
        if(compact.get(sword,game.level,remote,0,hand)!=ArmoryVisuals.COMPACT.get()
            || compact.get(sword,game.level,null,0,net.minecraft.world.item.ItemDisplayContext.GROUND)!=ArmoryVisuals.COMPACT.get()
            || compact.get(sword,game.level,remote,0,net.minecraft.world.item.ItemDisplayContext.GUI))
            throw new AssertionError("LOD context");
        var blade = new ToolMaterialTint(2, 4, 2);
        var grip = new ToolMaterialTint(0, 4, 1);
        if(blade.calculate(sword,game.level,null) == blade.calculate(cobalt,game.level,null)
            || grip.calculate(sword,game.level,null)!=grip.calculate(cobalt,game.level,null))
            throw new AssertionError("Material leaked into another layer");
        if(ArmoryVisuals.finish(Material.MANYULLYN).pattern()!=ArmoryVisuals.Pattern.CRYSTAL)
            throw new AssertionError("Material palette failed to load");
    }
    private static final Material[] HEADS = {Material.IRON,Material.COBALT,Material.MANYULLYN,Material.COPPER};
    private static final List<ToolType> TOOLS = List.of(ToolType.values());

    ArmoryGallery() { super(Component.literal("Armory")); }

    static void advance(Minecraft game) {
        if(++ticks%100==0) System.out.println("ARMORY WAIT "+game.gui.screen()+" / "+game.level);
        if(ticks > 1600) throw new AssertionError("Armory screenshot timed out");
        if(gallery == null) {
            if(game.level == null || game.player == null || game.gui.screen() != null) return;
            gallery = new ArmoryGallery();
            gallery.verifyPalette(game);
            game.gui.setScreen(gallery);
            return;
        }
        if(gallery.pending || System.nanoTime() < gallery.overlayUntil) return;
        if(gallery.page==11 || gallery.page==12) {
            if(gallery.frames<120) return;
        } else if(gallery.page>=5) {
            if(++gallery.worldTicks < 28) return;
            gallery.worldTicks=0;
        } else if(gallery.frames < 10) return;
        gallery.pending = true;
        int page = gallery.page;
        Screenshot.takeScreenshot(game.gameRenderer.mainRenderTarget(), image -> {
            try(image) {
                String suffix=page==4 && gallery.stylePass>0 ? (gallery.stylePass==1?"classic":"bright") : Integer.toString(page);
                image.writeToFile(game.gameDirectory.toPath().resolve("armory-" + suffix + ".png"));
            } catch(java.io.IOException ex) { throw new RuntimeException(ex); }
            game.execute(() -> {
                gallery.frames = 0;
                gallery.pending = false;
                if(page==4 && Boolean.getBoolean("masterforge.packGallery")) {
                    if(++gallery.stylePass==3) gallery.page++;
                    gallery.switchStyle(game);
                    return;
                }
                gallery.page++;
                if(gallery.page==5) {
                    gallery.pending=true;
                    game.reloadResourcePacks().thenRunAsync(() -> {
                        gallery.verifyPalette(game);
                        gallery.frames=0;
                        gallery.overlayUntil=System.nanoTime()+3_000_000_000L;
                        gallery.pending=false;
                        System.out.println("ARMORY RELOAD PASSED");
                    },game);
                }
                if(gallery.page==6) gallery.showEquipment(game);
                if(gallery.page==7) game.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                if(gallery.page==8) {
                    game.options.setCameraType(gallery.camera);
                    gallery.previous.forEach(game.player::setItemSlot);
                    gallery.showWorkshop(game);
                }
                if(gallery.page==9) {
                    exerciseArmorStation((ToolStationScreen)game.gui.screen());
                    community.masterforge.compat.GalleryJei.show(false);
                }
                if(gallery.page==10) community.masterforge.compat.GalleryJei.show(true);
                if(gallery.page==11) game.gui.setScreen(gallery);
                if(gallery.page==15) {
                    var menu=new community.masterforge.parts.PartTableMenu(0,game.player.getInventory(),net.minecraft.world.inventory.ContainerLevelAccess.NULL,true);
                    menu.getSlot(0).set(new ItemStack(ModItems.BLANK_PATTERN.get(),28));
                    game.gui.setScreen(new PartTableScreen(menu,game.player.getInventory(),ModBlocks.STENCIL_TABLE.get().getName()));
                }
                if(gallery.page==16) {
                    var menu=new community.masterforge.station.ToolStationMenu(0,game.player.getInventory(),net.minecraft.world.inventory.ContainerLevelAccess.NULL,true);
                    var gear=gallery.tool(ToolType.CLEAVER,Material.MANYULLYN);
                    gear.set(ModDataComponents.MODIFIERS.get(),new ToolModifiers(Map.of(ToolModifiers.Upgrade.BEHEADING,3)));
                    menu.getSlot(0).set(gear);
                    menu.getSlot(1).set(new ItemStack(net.minecraft.world.item.Items.DIAMOND));
                    if(menu.slotWarning()==null) throw new AssertionError("Missing slot warning");
                    game.gui.setScreen(new ToolStationScreen(menu,game.player.getInventory(),ModBlocks.TOOL_FORGE.get().getName()));
                }
                if(gallery.page==17) {
                    var server=game.getSingleplayerServer();
                    var uuid=game.player.getUUID();
                    game.gui.setScreen(null);
                    server.execute(()->{
                        var player=server.getPlayerList().getPlayer(uuid);
                        var guide=ModItems.workshopGuide();
                        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,guide);
                        guide.getItem().use(player.level(),player,net.minecraft.world.InteractionHand.MAIN_HAND);
                    });
                    return;
                }
                if(gallery.page==18) {
                    if(game.gui.screen()==null || !game.gui.screen().getClass().getSimpleName().equals("GuidebookScreen"))
                        throw new AssertionError("Core book did not open");
                    var stack=game.player.getMainHandItem();
                    if (!ModItems.WORKSHOP_BOOK.equals(net.aquiferic.diversitycore.api.datapack.DatapackCatalog.bookId(stack).orElseThrow()))
                        throw new AssertionError("Wrong native book ID");
                    System.out.println("CORE GUIDE OPEN PASSED");
                }
                if(gallery.page==18) {
                    var screen=game.gui.screen();
                    var click=new net.minecraft.client.input.MouseButtonEvent(screen.width*.13,screen.height*.42,
                        new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
                    if(!screen.mouseClicked(click,false)) throw new AssertionError("Core sidebar entry not clickable");
                }
                if(gallery.page==19 || gallery.page==20) {
                    var last=game.player.getMainHandItem().get(net.aquiferic.diversitycore.datapack.Guidebooks.LAST_READ_ENTRY.get());
                    if(!net.minecraft.resources.Identifier.parse("masterforge:patterns").equals(last))
                        throw new AssertionError("Unexpected reading position "+last);
                    if(gallery.page==19) {
                        game.gui.screen().onClose();
                        game.gameMode.useItem(game.player,net.minecraft.world.InteractionHand.MAIN_HAND);
                        return;
                    }
                    if(game.gui.screen()==null || !game.gui.screen().getClass().getSimpleName().equals("GuidebookScreen"))
                        throw new AssertionError("Core did not reopen");
                    System.out.println("NATIVE GUIDE RESUME PASSED");
                }
                if(gallery.page>=20) {
                    System.out.println("ARMORY GALLERY COMPLETE");
                    game.stop();
                }
            });
        });
    }

    private ItemStack tool(ToolType type, Material head) {
        var item = ToolStacks.toolItem(type).getDefaultInstance();
        item.set(ModDataComponents.COMPOSITION.get(), type.composition(head, Material.WOOD, Material.BRONZE));
        return item;
    }

    private ItemStack armor(int slot, Material head) {
        var item = community.masterforge.station.ToolStationMenu.armorIcon(
            community.masterforge.station.ToolStationMenu.FIRST_ARMOR_MODE + slot);
        item.set(ModDataComponents.COMPOSITION.get(), new ToolComposition(head, Material.MANYULLYN, Material.BRONZE));
        return item;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        frames++;
        g.fill(0,0,width,height,0xff171b26);
        if(page==11||page==12) { stressFrame(g); return; }
        if(page==14) {
            int row=0, size=width/12;
            for(String kind:List.of("gear","plate","ingot","nugget")) {
                int column=0;
                for(String metal:List.of("alubrass","energized_electrum","cobalt","copper","gold","iron","knightslime","manyullyn","pigiron")) {
                    var key=net.minecraft.resources.Identifier.fromNamespaceAndPath("masterforge",metal+"_"+kind);
                    var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(key);
                    if(item!=null) icon(g,item.getDefaultInstance(),column*size,row*size,size);
                    column++;
                }
                row++;
            }
            for(int i=0;i<4;i++) {
                int x=i*80,y=height-76;
                g.fill(x,y,x+76,y+76,i%2==0?0xff181818:0xffeaeaea);
                g.pose().pushMatrix();
                g.pose().translate(x+6,y+6);
                g.pose().scale(4);
                g.item(tool(ToolType.SWORD,i<2?Material.ICE:Material.SLIME),0,0);
                g.pose().popMatrix();
            }
            return;
        }
        int cell = Math.min(width/11, height/5);
        int x0 = (width-11*cell)/2, y0 = (height-5*cell)/2;
        if(page < 2) {
            for(int row=0;row<4;row++) {
                for(int col=0;col<11;col++) {
                    var type = TOOLS.get(page*11+col);
                    icon(g,tool(type,HEADS[row]),x0+col*cell,y0+row*cell,cell);
                }
            }
            for(int col=0;col<11;col++) {
                var stack = tool(TOOLS.get(page*11+col),Material.IRON);
                stack.set(ModDataComponents.BROKEN.get(),true);
                icon(g,stack,x0+col*cell,y0+4*cell,cell);
            }
        } else if(page==2 || page==13) {
            int w=width/4;
            for(int k=0;k<4;k++) {
                var state = new ArmorStandRenderState();
                state.entityType=EntityTypes.ARMOR_STAND;
                state.showArms=true;
                state.boundingBoxHeight=2;
                state.showBasePlate=false;
                state.headEquipment=armor(0,HEADS[k]);
                state.chestEquipment=armor(1,HEADS[k]);
                state.legsEquipment=armor(2,HEADS[k]);
                state.feetEquipment=armor(3,HEADS[k]);
                if(page==13) {
                    var upgrades=new java.util.EnumMap<ToolModifiers.Upgrade,Integer>(ToolModifiers.Upgrade.class);
                    for(var u:ToolModifiers.Upgrade.values()) upgrades.put(u,u.maximum());
                    for(var piece:List.of(state.headEquipment,state.chestEquipment,state.legsEquipment,state.feetEquipment))
                        piece.set(ModDataComponents.MODIFIERS.get(),new ToolModifiers(upgrades));
                }
                state.bodyRot=180-k*(page==13?60:15);
                g.entity(state,Math.min(w*.68F,(height-cell)*.44F),new Vector3f(0,1,0),
                    new Quaternionf().rotateZ((float)Math.PI),new Quaternionf(),k*w,0,(k+1)*w,height-cell);
                for(int i=0;i<4;i++) icon(g,armor(i,HEADS[k]),k*w+i*w/4,height-cell,w/4);
            }
        } else if(page==4) {
            int i=0,step=Math.min(width/8,height/4);
            for(var material:Material.values()) {
                if(!material.structural()) continue;
                icon(g,tool(ToolType.SWORD,material),(i%8)*step,(i/8)*step,step);
                i++;
            }
        } else if(page==5) {
            int i=0,step=Math.min(width/8,height/4);
            for(var kind:ToolPartItem.Kind.values()) {
                var part=ModParts.part(kind.defaultMaterial(Material.COBALT),kind);
                icon(g,part,(i%8)*step,(i/8)*step,step);
                i++;
            }
        } else {
            int step = Math.min(width/8,height/4);
            var mods = ToolModifiers.Upgrade.values();
            for(int i=0;i<16;i++) {
                var stack=tool(ToolType.CLEAVER,Material.IRON);
                stack.set(ModDataComponents.MODIFIERS.get(),new ToolModifiers(Map.of(mods[i],mods[i].maximum())));
                icon(g,stack,(i%8)*step,i/8*step,step);
            }
            for(int i=0;i<5;i++) {
                var stack=tool(ToolType.SWORD,Material.COBALT);
                stack.set(net.minecraft.core.component.DataComponents.MAX_DAMAGE,100);
                stack.setDamageValue(i*23);
                icon(g,stack,i*step,2*step,step);
            }
            icon(g,tool(ToolType.SWORD,Material.MANYULLYN),5*step,2*step,2*step);
        }
    }

    private void icon(GuiGraphicsExtractor g, ItemStack stack, int x,int y,int size) {
        g.fill(x+1,y+1,x+size-1,y+size-1,0xff2a3040);
        g.pose().pushMatrix();
        g.pose().translate(x+2,y+2);
        g.pose().scale((size-4)/16F);
        g.item(stack,0,0);
        g.pose().popMatrix();
    }
}

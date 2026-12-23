package dev.riftstrata.world.wayfinding;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Actual normal native trade on an existing route, no charts forged in production state. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class CrystalMerchantNativeQA {
    static final boolean ON=Boolean.getBoolean("qa.crystal.merchant");
    static final boolean CUE=Boolean.getBoolean("qa.crystal.cue");
    static final ResourceLocation CRYSTAL=new ResourceLocation("riftstrata","crystal_cavern");
    static final ResourceLocation CORRUPT=new ResourceLocation("riftstrata","corruption_ravine");
    static final BlockPos NATURAL=new BlockPos(148,-32,135);
    static int cues,packets,opens,age;
    static ServerPlayer actor;static Villager merchant;static EmbeddedChannel wire;
    static String stockOffer;static boolean terminal;
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(!ON||terminal||e.phase!=TickEvent.Phase.END)return;
        var level=e.getServer().overworld();
        try {
            require(level.getSeed()==2029,"wrong seed");
            if(actor==null){
                if(level.getChunkSource().getChunkNow(9,8)==null)return;
                require(VillageWayfinding.chart(level,NATURAL,CORRUPT).isPresent(),"archived other natural map missing");
                require(VillageWayfinding.chart(level,NATURAL,CRYSTAL).isEmpty(),"archive already has crystal map");
                actor=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.fromString("0b126eae-4b40-43cf-9a85-63f614182b83"),"MerchantCrystalQA")){
                    @Override public void displayClientMessage(Component c,boolean overlay){cues+=countCue(c);}
                };
                var socket=new Connection(PacketFlow.SERVERBOUND){
                    @Override public void send(Packet<?> p){if(p instanceof ClientboundMerchantOffersPacket)packets++;}
                    @Override public void send(Packet<?> p,PacketSendListener cb){if(p instanceof ClientboundMerchantOffersPacket)packets++;}
                };
                wire=new EmbeddedChannel(socket);
                actor.connection=new ServerGamePacketListenerImpl(level.getServer(),socket,actor);
                actor.setGameMode(GameType.SURVIVAL);
                actor.moveTo(146.5,-32,136.5,0,0);
                level.addNewPlayer(actor);
                merchant=EntityType.VILLAGER.create(level);
                require(merchant!=null,"merchant");
                merchant.setVillagerData(merchant.getVillagerData().setProfession(VillagerProfession.CARTOGRAPHER).setLevel(3));
                merchant.moveTo(147.5,-32,136.5,0,0);
                return;
            }
            actor.doTick();
            switch(++age){
                case 4 -> {
                    normal();
                    require(cues==(CUE?1:0),"normal existing route cue count "+cues);
                    require(merchant.getOffers().stream().anyMatch(o->CORRUPT.equals(VillageWayfinding.mapTarget(o.getResult()))),"actual existing-route map not offered");
                    stockOffer=merchant.getOffers().createTag().toString();
                }
                case 11 -> {
                    normal(); require(cues==(CUE?1:0),"cooldown cue repeated");
                    require(stockOffer.equals(merchant.getOffers().createTag().toString()),"normal cooldown changed trade offers");
                }
                case 110 -> {
                    var provenance=new Wayfinding.Result(Wayfinding.Status.ENTRANCE,level.dimension(),NATURAL,"verified_crystal_mouth");
                    ItemStack known=VillageWayfinding.issueObserved(level,CRYSTAL,provenance).orElseThrow();
                    // Reconstitute the independently demonstrated same-seed witness for an actual filled map
                    // in this isolated inventory only; do not persist an entrance as part of this control.
                    actor.getInventory().setItem(1,known);
                    require(VillageWayfinding.chart(level,NATURAL,CRYSTAL).isEmpty(),"owned-map control contaminated live chart");
                    normal();
                    require(cues==(CUE?1:0),"already-holding real map showed clue");
                    require(stockOffer.equals(merchant.getOffers().createTag().toString()),"owned map changed stock offers");
                }
                case 117 -> {
                    actor.getInventory().setItem(1,ItemStack.EMPTY);
                    normal();
                    require(cues==(CUE?2:0),"expired cooldown/no held map did not restore cue "+cues);
                    require(stockOffer.equals(merchant.getOffers().createTag().toString()),"cue-only path perturbed offers");
                    require(opens==4&&packets>=4,"did not open actual native trade menu/packets");
                    actor.setShiftKeyDown(true);
                    var clue=actor.interactOn(merchant,InteractionHand.MAIN_HAND);
                    actor.setShiftKeyDown(false);
                    require(clue.consumesAction()&&!(actor.containerMenu instanceof MerchantMenu),"crouch should ask, not open a trade");
                    require(cues==(CUE?2:0),"crouch explicit clue changed prompt count");
                    finish();
                    System.out.println("QA_CRYSTAL_TRADE_PASS existingOtherMap=true opens="+opens+" vanillaOfferPackets="+packets+" cues="+cues+" heldMapSuppressed=true cooldownSuppressed=true");
                }
            }
        }catch(RuntimeException ex){finish();System.out.println("QA_CRYSTAL_TRADE_HOLD "+ex);}
    }
    static void normal(){
        require(actor.getMainHandItem().isEmpty(),"test must talk normally empty-handed");
        var action=actor.interactOn(merchant,InteractionHand.MAIN_HAND);
        require(action.consumesAction()&&actor.containerMenu instanceof MerchantMenu&&merchant.getTradingPlayer()==actor,"normal vanilla MerchantMenu did not open: "+action);
        opens++;
        actor.closeContainer();
        require(merchant.getTradingPlayer()==null,"vendor remained locked");
    }
    static int countCue(Component c){
        int n=c.getContents() instanceof TranslatableContents t&&t.getKey().equals("riftstrata.wayfinding.ask_crystal")?1:0;
        for(var x:c.getSiblings())n+=countCue(x);
        return n;
    }
    static void require(boolean ok,String claim){if(!ok)throw new IllegalStateException(claim);}
    static void finish(){terminal=true;if(merchant!=null)merchant.discard();if(actor!=null)actor.discard();if(wire!=null)wire.finishAndReleaseAll();}
}

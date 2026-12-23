package privateqa.summon;

import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

/** Call on the owning server thread after native login, teleport acknowledgement and fixture setup. */
public final class NativeSummonProbe {
    public record Case(String id, InteractionHand hand, BlockHitResult block, String expectedOverlay, boolean vanillaConsumesAction) {}
    public record Receipt(String id, String result, List<String> overlays, int stackSize, int activeBosses) {}

    public static Receipt rejection(ServerPlayer p, EmbeddedChannel wire, Case c,
            java.util.function.Supplier<?> encounterSnapshot) {
        if (!p.serverLevel().getServer().isSameThread()) throw new IllegalStateException("Wrong server thread");
        overlays(wire); // discard only traffic already emitted by this dedicated test actor
        var before = p.getItemInHand(c.hand()).copy();
        var state = encounterSnapshot.get();
        Set<UUID> entities = identities(p);
        InteractionResult result = c.block() == null
            ? p.gameMode.useItem(p, p.serverLevel(), p.getItemInHand(c.hand()), c.hand())
            : p.gameMode.useItemOn(p, p.serverLevel(), p.getItemInHand(c.hand()), c.hand(), c.block());
        List<String> seen = overlays(wire);
        List<String> expected = c.expectedOverlay() == null ? List.of() : List.of(c.expectedOverlay());
        if (!seen.equals(expected) || !ItemStack.matches(before, p.getItemInHand(c.hand()))
            || !Objects.equals(state, encounterSnapshot.get()) || !entities.equals(identities(p))
            || (!c.vanillaConsumesAction() && result.consumesAction()))
            throw new AssertionError(c.id()+" result="+result+" overlays="+seen+" expected="+expected+
                " itemSame="+ItemStack.matches(before,p.getItemInHand(c.hand()))+
                " stateSame="+Objects.equals(state,encounterSnapshot.get())+
                " entitiesSame="+entities.equals(identities(p)));
        return new Receipt(c.id(),result.name(),seen,before.getCount(),entities.size());
    }

    public static void acceptedEye(ServerPlayer p, EmbeddedChannel wire) {
        overlays(wire);
        var ids=identities(p);
        var result=p.gameMode.useItem(p,p.serverLevel(),p.getMainHandItem(),InteractionHand.MAIN_HAND);
        var fresh=new HashSet<>(identities(p));
        fresh.removeAll(ids);
        var seen=overlays(wire);
        if (!result.consumesAction() || !p.getMainHandItem().isEmpty() || fresh.size()!=1 || !seen.isEmpty())
            throw new AssertionError("Eye positive result="+result+" stack="+p.getMainHandItem()+" spawned="+fresh+" overlays="+seen);
        var made=p.serverLevel().getEntity(fresh.iterator().next());
        var key=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(made.getType());
        if (!key.toString().equals("riftstrata:eye_of_cthulhu")) throw new AssertionError(key);
        System.out.println("SUMMON_NATIVE_POSITIVE eye_of_cthulhu item_consumed=true entity="+made.getUUID()+" overlays=[]");
        made.discard(); // isolate the next fixture; no claims regarding combat
    }

    public static void manaShortage(ServerPlayer p, EmbeddedChannel wire) {
        try {
            var tracker=Class.forName("dev.riftstrata.progression.PlayerProgression");
            var restore=tracker.getMethod("restoreMana",ServerPlayer.class,float.class);
            var consume=tracker.getMethod("tryConsumeMana",ServerPlayer.class,int.class);
            var mana=tracker.getMethod("getMana",net.minecraft.world.entity.player.Player.class);
            var cast=tracker.getMethod("cast",ServerPlayer.class,ItemStack.class,int.class,int.class);
            restore.invoke(null,p,100f);
            if(!(boolean)consume.invoke(null,p,5) || !mana.invoke(null,p).equals(15f))
                throw new AssertionError("fresh 20 mana fixture not at 15");
            overlays(wire);
            var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation("riftstrata","rift_wing"));
            var held=new ItemStack(item);
            if(item==net.minecraft.world.item.Items.AIR || (boolean)cast.invoke(null,p,held,20,90))
                throw new AssertionError("cost 20 falsely accepted at mana 15");
            List<String> received=new ArrayList<>();
            wire.runPendingTasks();
            for(Object packet;(packet=wire.readOutbound())!=null;){
                try{
                    if(packet instanceof ClientboundSystemChatPacket msg && msg.overlay()
                        && msg.content().getContents() instanceof TranslatableContents tr)
                        received.add(tr.getKey()+Arrays.toString(tr.getArgs()));
                } finally{ReferenceCountUtil.release(packet);}
            }
            if(!received.equals(List.of("riftstrata.progression.insufficient[5]"))
                || !mana.invoke(null,p).equals(15f) || p.getCooldowns().isOnCooldown(item))
                throw new AssertionError("shortage packet or unchanged mana/cooldown mismatch "+received);
            restore.invoke(null,p,100f);
            System.out.println("SUMMON_NATIVE_MANA before=15 required=20 shortage=5 overlayArg=5 noConsumption=true noCooldown=true");
        } catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }

    private static Set<UUID> identities(ServerPlayer p) {
        Set<UUID> ids = new HashSet<>();
        for (var entity : p.serverLevel().getAllEntities()) {
            var name=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            if (name.getNamespace().equals("riftstrata")) ids.add(entity.getUUID());
        }
        return ids;
    }
    private static List<String> overlays(EmbeddedChannel wire) {
        wire.runPendingTasks();
        List<String> seen = new ArrayList<>();
        Object packet;
        while ((packet=wire.readOutbound())!=null) {
            try {
                if (packet instanceof ClientboundSystemChatPacket msg && msg.overlay()) {
                    seen.add(msg.content().getContents() instanceof TranslatableContents tr
                        ? tr.getKey() : "literal:"+msg.content().getString());
                }
            } finally { ReferenceCountUtil.release(packet); }
        }
        return List.copyOf(seen);
    }
}

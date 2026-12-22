package dev.riftstrata.world.crafts.rites;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.client.DraughtVisionClient;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Only the affected player receives entity IDs. This channel has no inbound request. */
public final class DraughtVisionNetwork {
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(Riftstrata.ID,"draught_vision"),()->"1","1"::equals,"1"::equals);
    public record Target(int id,UUID uuid){}
    public record View(boolean spirit,List<Target> targets){}
    private DraughtVisionNetwork(){}
    static void register(){
        CHANNEL.messageBuilder(View.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((v,b)->{
                b.writeBoolean(v.spirit());b.writeVarInt(v.targets().size());
                for(var t:v.targets()){b.writeVarInt(t.id());b.writeUUID(t.uuid());}
            })
            .decoder(b->{
                boolean s=b.readBoolean();int n=b.readVarInt();
                if(n<0||n>24)throw new IllegalArgumentException("Invalid draught targets");
                List<Target> list=new ArrayList<>(n);
                for(int i=0;i<n;i++)list.add(new Target(b.readVarInt(),b.readUUID()));
                return new View(s,List.copyOf(list));
            })
            .consumerMainThread((v,c)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->DraughtVisionClient.accept(v)))
            .add();
    }
    static void send(ServerPlayer p,boolean spiritual,List<Target> targets){
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new View(spiritual,targets));
    }
}

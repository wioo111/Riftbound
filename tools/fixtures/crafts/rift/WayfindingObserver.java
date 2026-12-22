package dev.riftstrata.qa.wayfinding;

import com.mojang.authlib.GameProfile;
import dev.riftstrata.world.farrift.FarRiftPortal;
import dev.riftstrata.progression.FirstJoinGuide;
import dev.riftstrata.progression.PlayerProgression;
import dev.riftstrata.encounter.BloodNight;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.event.entity.player.PlayerEvent;
import dev.riftstrata.world.wayfinding.SummonSensing;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("private_wayfinding_observer")
public final class WayfindingObserver {
    private ServerPlayer player;
    private BlockPos gatePos, sensorNear, sensorFar;
    private int landedTicks, journey;
    private Wire wire;
    private EmbeddedChannel open;
    private int step, age;
    private static final String ROOT = "riftstrata_far_rift";
    private static final String[] SUMMON_ITEMS = {
        "frost_sigil", "hostile_flare", "sky_lure", "slime_crown",
        "worm_food", "bloody_spine", "abyssal_conch", "mechanical_worm",
        "suspicious_lens", "celestial_sigil"
    };

    public WayfindingObserver() { MinecraftForge.EVENT_BUS.register(this); }

    private static void require(boolean value, String label) {
        if (!value) throw new IllegalStateException(label);
    }

    @SubscribeEvent public void drive(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || step < 0) return;
        try {
            if (step == 0 && ++age < 30) return;
            switch (step) {
                case 0 -> setup(event.getServer());
                case 1 -> { player.doTick(); inside(); }
                case 2 -> { player.doTick(); returned(); }
                case 3 -> { player.doTick(); verifyClosed(); }
                case 4 -> { player.doTick(); brokenGate(); }
            }
        } catch (Throwable t) {
            step = -1;
            System.out.println("N34_FAIL " + t.getClass().getName() + " " + t.getMessage());
            t.printStackTrace();
        }
    }

    private void setup(MinecraftServer server) {
        var over = server.overworld();
        BlockPos origin = over.getSharedSpawnPos();
        int padY = over.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ()) + 3;
        BlockPos pad = new BlockPos(origin.getX(), padY, origin.getZ());
        for (var pos : BlockPos.betweenClosed(pad.offset(-5, 0, -5), pad.offset(5, 0, 5)))
            over.setBlockAndUpdate(pos.immutable(), Blocks.STONE.defaultBlockState());
        BlockPos gate = pad.above();
        gatePos=gate;
        sensorNear=gate.offset(0,0,-5);
        sensorFar=gate.offset(0,0,-33);
        for(var at:new BlockPos[]{sensorNear,sensorFar})
            over.setBlockAndUpdate(at,dev.riftstrata.world.crafts5.RedstoneCrafts.RIFT.get().defaultBlockState());
        require(sensor(over,sensorNear)==0 && sensor(over,sensorFar)==0,"sensor triggered before entering");
        BlockPos stand = pad.offset(0, 1, 3);
        over.removeBlock(stand, false);
        over.removeBlock(stand.above(), false);
        var profile = new GameProfile(UUID.fromString("4cbc6a82-0534-4707-9092-5d4edcac2291"), "NativeWayfind");
        player = new ServerPlayer(server, over, profile);
        wire = new Wire();
        open = new EmbeddedChannel(wire);
        player.connection = new ServerGamePacketListenerImpl(server, wire, player);
        player.moveTo(pad.getX()+.5, padY+1, pad.getZ()+3.5, 0, -80);
        over.addNewPlayer(player);
        require(player.connection.isAcceptingMessages(), "synthetic embedded connection is not open");

        original(server);

        int verified = 0;
        for (var id : SUMMON_ITEMS) {
            var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata", id));
            require(item != null && item != Items.AIR, id + " is missing");
            for (var hand : InteractionHand.values()) {
                var stack = new ItemStack(item, 2);
                player.setItemInHand(hand, stack);
                player.setShiftKeyDown(false);
                var usual = new PlayerInteractEvent.RightClickItem(player, hand);
                SummonSensing.sense(usual);
                require(!usual.isCanceled() && stack.getCount() == 2, id+" standing was intercepted");
                player.setShiftKeyDown(true);
                var air = new PlayerInteractEvent.RightClickItem(player, hand);
                SummonSensing.sense(air);
                require(air.isCanceled() && stack.getCount() == 2, id+" crouch failed or consumed for "+hand);
                ++verified;
                player.setItemInHand(hand, ItemStack.EMPTY);
            }
        }
        var empty = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
        SummonSensing.sense(empty);
        require(!empty.isCanceled(), "ordinary empty hand intercepted");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.AMETHYST_SHARD));
        var vanilla = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
        SummonSensing.sense(vanilla);
        require(!vanilla.isCanceled(), "amethyst outside frames intercepted");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPYGLASS));
        var glass = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
        SummonSensing.sense(glass);
        require(!glass.isCanceled(), "overworld spyglass intercepted");
        over.setBlockAndUpdate(player.blockPosition().above(2), Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","sky_lure"))));
        var actualBlock = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
        SummonSensing.sense(actualBlock);
        require(!actualBlock.isCanceled(), "crouch hit block was intercepted");
        over.removeBlock(player.blockPosition().above(2), false);
        System.out.println("N34_N3_PASS hands="+verified+" normal=preserved stack=unchanged empty=pass shard=pass spyglass=pass hit_block=pass");

        over.setBlockAndUpdate(gate, Blocks.LODESTONE.defaultBlockState());
        over.setBlockAndUpdate(gate.above(3), Blocks.AMETHYST_BLOCK.defaultBlockState());
        for(int dx:new int[]{-2,2}) {
            over.setBlockAndUpdate(gate.offset(dx,1,0), Blocks.CUT_COPPER.defaultBlockState());
            over.setBlockAndUpdate(gate.offset(dx,2,0), Blocks.CRYING_OBSIDIAN.defaultBlockState());
        }
        launch();
    }

    private void launch() {
        var over=player.getServer().overworld();
        var gate=gatePos;
        var stand=gate.offset(0,0,3);
        player.connection.teleport(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,-80);
        player.getCooldowns().removeCooldown(Items.AMETHYST_SHARD);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.AMETHYST_SHARD));
        player.setShiftKeyDown(false);
        var enter = block(gate);
        FarRiftPortal.onUse(enter);
        System.out.println("N34_ENTRY canceled="+enter.isCanceled()+" dimension="+player.serverLevel().dimension().location()
            +" feet="+player.blockPosition()+" supportedAt="+stand+" actualFloor="+over.getBlockState(stand.below())
            +" feetBlock="+over.getBlockState(stand)+" headBlock="+over.getBlockState(stand.above())
            +" portalTag="+player.getPersistentData().getCompound(ROOT)
            +" messages="+wire.messages);
        require(enter.isCanceled(), "fixture ring was not recognized");
        require(player.serverLevel().dimension().equals(FarRiftPortal.DIMENSION), "recognized ring did not cross");
        age=0;landedTicks=0;step=1;
    }


    private void original(MinecraftServer server) {
        var level = player.serverLevel();
        String[] bosses = {"froststone_guardian","rift_ray","eye_of_cthulhu","deerclops","king_slime","eater_of_worlds",
            "brain_of_cthulhu","the_destroyer","eidolon_wyrm","moon_lord","sky_whale","crystal_matriarch",
            "court_lord","wall_of_flesh"};
        int created=0;
        for (String path:bosses) {
            var id=new ResourceLocation("riftstrata",path);
            var type=ForgeRegistries.ENTITY_TYPES.getValue(id);
            require(type!=null,"boss missing "+path);
            var entity=type.create(level);
            require(entity!=null && entity.getType()==type,"boss creation failed "+path);
            // Registration smoke only; do not insert or pretend to test a fight.
            created++;
        }
        String[] journal={"start","first_tools","grow_stronger","signs_in_night","first_exploration","corruption_and_crimson",
            "echoes_of_deep","visitors_in_snow","shadow_over_peaks","edge_of_lava_sea","far_rift","lost_court","where_giants_dwell"};
        FirstJoinGuide.onLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        int readable=0;
        for (String path:journal) {
            var page=server.getAdvancements().getAdvancement(new ResourceLocation("riftstrata","guide/"+path));
            require(page!=null && player.getAdvancements().getOrStartProgress(page).isDone(),"guide page absent "+path);
            readable++;
        }
        FirstJoinGuide.onLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        long welcomes=wire.messages.stream().filter(line->line.contains("riftstrata.guide.welcome")).count();
        require(welcomes==1,"expected one guide welcome, saw "+welcomes);
        player.getAdvancements().save();

        for (String path:new String[]{"life_crystal","mana_crystal"}) {
            var crystal=ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata",path));
            require(crystal!=null && crystal!=Items.AIR,"crystal absent "+path);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(crystal,1));
            var used=crystal.use(level,player,InteractionHand.MAIN_HAND);
            require(used.getResult().consumesAction() && player.getMainHandItem().isEmpty(),"growth rejected "+path);
        }
        require(PlayerProgression.getLifeCrystalCount(player)==1 && player.getMaxHealth()==22f,"life growth values");
        require(PlayerProgression.getManaCrystalCount(player)==1 && PlayerProgression.getMaxMana(player)==40,"mana growth values");
        require(PlayerProgression.tryConsumeMana(player, 7),"mana did not consume");
        float remaining=PlayerProgression.getMana(player);
        var serialized=player.saveWithoutId(new CompoundTag());
        var clone=new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),"OldSaveProbe"));
        clone.load(serialized);
        require(PlayerProgression.getLifeCrystalCount(clone)==1 && PlayerProgression.getManaCrystalCount(clone)==1
            && PlayerProgression.getMana(clone)==remaining,"serialized player growth did not round trip");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        var blade=ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","rimeblade"));
        require(blade!=null && blade!=Items.AIR && new ItemStack(blade).getMaxDamage()>0,
            "legacy rimeblade equipment registration absent");
        // The freshly started level is not necessarily an eligible blood night; verify native world-event APIs, not a night scenario.
        require(BloodNight.phase(level)!=null,"blood-night phase path missing");
        System.out.println("N34_ORIGINAL_PASS bossesCreated="+created+" journal="+readable+" welcome="+welcomes
            +" restoredLife=1 restoredMana=1 mana="+remaining+" eventPhase="+BloodNight.phase(level));
    }

    private void inside() {
        require(++age < 460, "no validated Far Rift landing: "+player.getPersistentData().getCompound(ROOT));
        var travel=player.getPersistentData().getCompound(ROOT);
        require(player.serverLevel().dimension().equals(FarRiftPortal.DIMENSION),"crossing recovered before Far Rift arrival");
        if (travel.getBoolean("pending")) return;
        require(travel.contains("rift_departure",4),"departure was not retained");
        require(wire.messages.stream().anyMatch(s -> s.contains("riftstrata.far_rift_wayfinding.arrive")),"arrival instruction not sent");
        require(wire.sound>0, "arrival directional packet not sent");
        BlockPos at=BlockPos.of(travel.getLong("rift_departure"));
        require(at.distSqr(player.blockPosition()) <= 1, "saved aperture differs from actual landing");
        var overworld = player.getServer().overworld();
        if (++landedTicks < 25) return;
        require(sensor(overworld,sensorNear)==15 && sensor(overworld,sensorFar)==0,
            "success-only redstone radius failed: near="+sensor(overworld,sensorNear)+" far="+sensor(overworld,sensorFar));
        require(dev.riftstrata.encounter.RiftResonance.signalAt(overworld, gatePos.offset(32,0,0)) == 15
            && dev.riftstrata.encounter.RiftResonance.signalAt(overworld,gatePos.offset(33,0,0)) == 0, "exact 32 block range not respected");
        System.out.println("N34_CRAFTS5_SENSOR_ACTIVE native_gate=1 near=15 radius32=15 radius33=0");
        if(journey==2) {
            overworld.removeBlock(gatePos.above(3),false);
            age=0; step=4;
            return;
        }
        if(journey==1) {
            player.setShiftKeyDown(false);
            player.getCooldowns().removeCooldown(Items.AMETHYST_SHARD);
            var exit=block(at.below());
            FarRiftPortal.onUse(exit);
            require(exit.isCanceled() && player.serverLevel().dimension().equals(Level.OVERWORLD),
                "stationary shard paired return did not cross");
            require(player.getPersistentData().getCompound(ROOT).getString("phase").equals("return"),
                "standing with shard did not take the real paired return");
            age=0;step=2;
            return;
        }
        var dimensionUse=new PlayerInteractEvent.RightClickItem(player,InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(true);
        player.setXRot(-80);
        SummonSensing.sense(dimensionUse);
        require(dimensionUse.isCanceled() && player.getMainHandItem().getCount()==1,"Far Rift shard cue consumed or missed");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        var exit=block(at.below());
        FarRiftPortal.onUse(exit);
        require(exit.isCanceled(),"no-shard block action did not engage");
        require(player.serverLevel().dimension().equals(Level.OVERWORLD),"keyless fallback did not cross");
        age=0;step=2;
    }

    private void returned() {
        require(++age < 460,"no validated Overworld fallback landing");
        var travel=player.getPersistentData().getCompound(ROOT);
        if(travel.getBoolean("pending")) return;
        require(player.serverLevel().dimension().equals(Level.OVERWORLD),"return dimension incorrect");
        if (journey==0) {
            require(player.getMainHandItem().isEmpty() && travel.contains("rift_departure",4) && travel.getBoolean("pair"),
                "keyless return lost prior aperture or changed inventory");
            System.out.println("N34_N4_PASS actual_far_rift=true saved_aperture=true private_packet=true shard_unchanged=true keyless_overworld=true no_inventory_change=true");
        } else {
            require(!travel.getBoolean("pair") && player.blockPosition().distSqr(gatePos)<=100
                && player.getMainHandItem().is(Items.AMETHYST_SHARD) && player.getMainHandItem().getCount()==1,
                "paired return did not reconnect the original physical gate or changed inventory");
        }
        age=0; step=3;
    }
    private void verifyClosed() {
        if (++age < 25) return;
        var overworld=player.getServer().overworld();
        require(sensor(overworld,sensorNear)==0 && sensor(overworld,sensorFar)==0,
            "real gate fallback return did not clear both sensor outputs: near="+sensor(overworld,sensorNear)+" far="+sensor(overworld,sensorFar));
        System.out.println("N34_CRAFTS5_SENSOR_CLOSED route="+(journey==0?"keyless_spawn pair_preserved=true":"return same_gate=true")+" near=0 far=0");
        journey++;
        launch();
    }
    private void brokenGate() {
        if (++age < 25) return;
        var overworld=player.getServer().overworld();
        require(sensor(overworld,sensorNear)==0 && sensor(overworld,sensorFar)==0,
            "real missing amethyst cap did not clear the loaded nearby sensor");
        System.out.println("N34_CRAFTS5_SENSOR_DAMAGED cap_removed=true near=0 far=0");
        System.out.println("N34_COMPLETE");
        step=-1;
    }
    private static int sensor(net.minecraft.server.level.ServerLevel level, BlockPos at) {
        return level.getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER);
    }

    private PlayerInteractEvent.RightClickBlock block(BlockPos p) {
        return new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, p,
            new BlockHitResult(Vec3.atCenterOf(p), Direction.UP,p,false));
    }

    private static final class Wire extends Connection {
        final java.util.ArrayList<String> messages=new java.util.ArrayList<>();
        int sound;
        Wire() { super(PacketFlow.SERVERBOUND); }
        @Override public void send(Packet<?> packet) { collect(packet); }
        @Override public void send(Packet<?> packet, PacketSendListener listener) { collect(packet); }
        private void collect(Packet<?> packet) {
            if(packet instanceof ClientboundSystemChatPacket p) messages.add(p.content().toString());
            if(packet instanceof ClientboundSoundPacket) sound++;
            // Private fixture: the observer records the outgoing packets without a physical client.
        }
    }
}

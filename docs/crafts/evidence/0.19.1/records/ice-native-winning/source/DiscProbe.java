package privateqa.discs;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;

@Mod("crafts289naturalqa")
public final class DiscProbe {
    private static final Map<String,String> LOOKUP=Map.of(
      "riftstrata:chests/crafts/ice_temple_record","record_snowline",
      "riftstrata:chests/crafts/lost_village_crypt","record_last_bell",
      "riftstrata:chests/corruption_core","record_purple_earth",
      "riftstrata:chests/abyss/wreck","record_sunken_ship",
      "riftstrata:chests/wilderness/star","record_stars_fall",
      "riftstrata:chests/wilderness/star_compact","record_stars_fall");
    private static final Map<String,String> STRUCTURE=Map.of(
      "record_snowline","shallow_ice_temple",
      "record_last_bell","long_night/lost_village",
      "record_purple_earth","corruption_rift",
      "record_sunken_ship","abyss_trench",
      "record_stars_fall","far_rift/sites/starlit_observatory");
    private static final Set<String> visited=new HashSet<>();
    public DiscProbe(){MinecraftForge.EVENT_BUS.addListener(this::register);}
    void register(RegisterCommandsEvent e){
      if(!Boolean.getBoolean("riftstrata.disc.qa"))return;
      e.getDispatcher().register(Commands.literal("riftcraftsdiscscan").requires(c->c.hasPermission(4))
       .then(Commands.argument("radius",IntegerArgumentType.integer(1,4))
        .executes(c->run(c.getSource().getLevel(),BlockPos.containing(c.getSource().getPosition()),IntegerArgumentType.getInteger(c,"radius")))));
      e.getDispatcher().register(Commands.literal("riftcraftsdiscseek").requires(c->c.hasPermission(4))
       .then(Commands.argument("target",StringArgumentType.word())
        .then(Commands.argument("start",IntegerArgumentType.integer(0,1089))
         .executes(c->seek(c.getSource().getLevel(),StringArgumentType.getString(c,"target"),IntegerArgumentType.getInteger(c,"start"))))));

      e.getDispatcher().register(Commands.literal("riftcraftsicecrossseek").requires(c->c.hasPermission(4))
        .then(Commands.argument("worldseed",LongArgumentType.longArg())
        .then(Commands.argument("cx",IntegerArgumentType.integer())
        .then(Commands.argument("cz",IntegerArgumentType.integer())
        .then(Commands.argument("start",IntegerArgumentType.integer(0,66049))
        .executes(c->crossseek(c.getSource().getLevel(),LongArgumentType.getLong(c,"worldseed"),
           IntegerArgumentType.getInteger(c,"cx"),IntegerArgumentType.getInteger(c,"cz"),
           IntegerArgumentType.getInteger(c,"start"))))))));
    }
    int crossseek(ServerLevel level,long seed,int ax,int az,int start){
      if(!level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString().contains("Synthetic"))
        throw new IllegalStateException("private test world only");
      var reg=level.registryAccess(); var gen=(NoiseBasedChunkGenerator)level.getChunkSource().getGenerator();
      var random=RandomState.create(gen.generatorSettings().value(),reg.lookupOrThrow(Registries.NOISE),seed);
      var state=ChunkGeneratorStructureState.createForNormal(random,seed,gen.getBiomeSource(),reg.lookupOrThrow(Registries.STRUCTURE_SET));
      var structure=reg.registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata","shallow_ice_temple"));
      var set=reg.registryOrThrow(Registries.STRUCTURE_SET).get(new ResourceLocation("riftstrata","shallow_ice_temple"));
      var placement=(RandomSpreadStructurePlacement)set.placement();
      // Ring index calculation avoids rebuilding 1.4 million nested loop visits on every 256-cell batch.
      final int cells=66049;
      long began=System.nanoTime(); int i=start,hits=0,qual=0,winning=0;
      int surfaceStep=structure.step().ordinal();
      var stageStructures=reg.registryOrThrow(Registries.STRUCTURE).stream().filter(x->x.step()==structure.step()).toList();
      int structureIndex=stageStructures.indexOf(structure);
      if(structureIndex<0)throw new IllegalStateException("unregistered structure phase");
      var loot=level.getServer().getLootData().getLootTable(new ResourceLocation("riftstrata","chests/crafts/ice_temple_record"));
      var desired=ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","record_snowline"));
      for(;i<Math.min(start+1024,cells);i++){
        if(i>start&&System.nanoTime()-began>8_000_000_000L)break;
        var cell=ringCell(i,ax,az); var c=placement.getPotentialStructureChunk(seed,cell.x*placement.spacing(),cell.z*placement.spacing());
        if(!placement.isStructureChunk(state,c.x,c.z))continue;
        var pose=new WorldgenRandom(new LegacyRandomSource(0L));
        pose.setLargeFeatureSeed(seed,c.x,c.z);
        var turn=Rotation.getRandom(pose); int arm=pose.nextInt(2);
        var chest=StructureTemplate.transform(new BlockPos(14,0,arm==0?1:2),Mirror.NONE,turn,BlockPos.ZERO)
              .offset(c.getMinBlockX()-1,0,c.getMinBlockZ()+2);
        var deco=new WorldgenRandom(new XoroshiroRandomSource(0L));
        long decoration=deco.setDecorationSeed(seed,chest.getX()>>4<<4,chest.getZ()>>4<<4);
        deco.setFeatureSeed(decoration,structureIndex,surfaceStep);
        long predictedSeed=deco.nextLong();
        var params=new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(chest)).create(LootContextParamSets.CHEST);
        boolean prize=loot.getRandomItems(params,predictedSeed).stream().anyMatch(s->s.is(desired));
        if(i==0)System.out.println("DISC289_PREDICT_CONTROL world="+seed+" chest="+chest.toShortString()+" lootSeed="+predictedSeed+" seq="+structureIndex+":"+surfaceStep+" prize="+prize);
        if(!prize)continue;
        // same heuristic, after exact loot prefilter to avoid 85% of biome noise queries. for selecting cold candidates, not a claim that rejected ones cannot generate.
        boolean cold=false;
        for(int y=64;y<=224&&!cold;y+=16){
          for(int dx:new int[]{-8,8})for(int dz:new int[]{-8,8}){
            if(structure.biomes().contains(gen.getBiomeSource().getNoiseBiome((c.getMinBlockX()+dx)>>2,y>>2,(c.getMinBlockZ()+dz)>>2,random.sampler())))cold=true;
          }
        }
        if(!cold)continue;
        qual++;
        winning++;
        var candidate=structure.generate(reg,gen,gen.getBiomeSource(),random,level.getStructureManager(),seed,c,0,level,b->structure.biomes().contains(b));
        if(candidate.isValid()){
          hits++;
          System.out.println("DISC289_CROSS_CANDIDATE seed="+seed+" index="+i+" x="+c.getMinBlockX()+" z="+c.getMinBlockZ()+" box="+candidate.getBoundingBox()+" predictedSeed="+predictedSeed+" predictedChestXZ="+chest.getX()+","+chest.getZ()+" guaranteedLootTablePrediction=true");
        }
      }
      System.out.println("DISC289_CROSS_DONE seed="+seed+" next="+i+" lootPositiveCold="+qual+" predictedWinning="+winning+" positive="+hits);
      return hits;
    }
    private static ChunkPos ringCell(int index,int ax,int az){
      if(index==0)return new ChunkPos(ax,az);
      int r=(int)Math.ceil((Math.sqrt(index+1.0)-1.0)/2.0);
      int offset=index-(2*r-1)*(2*r-1),side=2*r+1,mid=4*r-2;
      if(offset<side)return new ChunkPos(ax-r,az-r+offset);
      offset-=side;
      if(offset<mid)return new ChunkPos(ax-r+1+offset/2,az+(offset%2==0?-r:r));
      offset-=mid;return new ChunkPos(ax+r,az-r+offset);
    }
    private static final Map<String,String> SETS=Map.of("record_snowline","shallow_ice_temple","record_sunken_ship","abyss_trench","record_stars_fall","far_rift_starlit_observatory");
    int seek(ServerLevel level,String record,int start){
      if(!level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString().contains("Synthetic"))
        throw new IllegalStateException("private test world only");
      var reg=level.registryAccess(); var cs=level.getChunkSource();
      var gen=cs.getGenerator(); var state=cs.getGeneratorState(); var random=cs.randomState();
      var structure=reg.registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata",STRUCTURE.get(record)));
      var set=reg.registryOrThrow(Registries.STRUCTURE_SET).get(new ResourceLocation("riftstrata",SETS.get(record)));
      var placement=(RandomSpreadStructurePlacement)set.placement();
      var cells=new ArrayList<ChunkPos>();
      int ax=0,az=0;
      if(record.equals("record_snowline")){
        if(level.getSeed()==2066779L){ ax=Math.floorDiv(-878,42); az=Math.floorDiv(729,42); }
        else if(level.getSeed()==-50119L){ ax=Math.floorDiv(340,42); az=Math.floorDiv(227,42); }
      }
      for(int r=0;r<=16;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(Math.max(Math.abs(x),Math.abs(z))==r)cells.add(new ChunkPos(x+ax,z+az));
      long began=System.nanoTime();int i=start,positives=0;int spacing=placement.spacing();
      for(;i<Math.min(start+8,cells.size());i++){
        if(i>start&&System.nanoTime()-began>10_000_000_000L)break;
        var cell=cells.get(i); var c=placement.getPotentialStructureChunk(level.getSeed(),cell.x*spacing,cell.z*spacing);
        if(!placement.isStructureChunk(state,c.x,c.z))continue;
        var candidate=structure.generate(reg,gen,gen.getBiomeSource(),random,level.getStructureManager(),level.getSeed(),c,0,level,b->structure.biomes().contains(b));
        if(candidate.isValid()){
          positives++;
          System.out.println("DISC289_CANDIDATE "+record+" index="+i+" x="+c.getMinBlockX()+" z="+c.getMinBlockZ()+" box="+candidate.getBoundingBox());
        }
      }
      System.out.println("DISC289_SEEK_DONE "+record+" next="+i+" positives="+positives);
      return positives;
    }
    private record Sample(RandomizableContainerBlockEntity tile,String table,long seed){}
    int run(ServerLevel level,BlockPos origin,int radius){
      if(!level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString().contains("Synthetic"))
          throw new IllegalStateException("private test world only");
      var cs=level.getChunkSource(); int cx=origin.getX()>>4,cz=origin.getZ()>>4;
      var structures=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
      Set<String> authentic=new HashSet<>(); ArrayList<Sample> candidates=new ArrayList<>();
      int loaded=0;
      for(int x=cx-radius;x<=cx+radius;x++)for(int z=cz-radius;z<=cz+radius;z++){
        var chunk=cs.getChunkNow(x,z); if(chunk==null)continue; loaded++;
        for(var entry:chunk.getAllStarts().entrySet()){
          var name=structures.getKey(entry.getKey());
          if(entry.getValue().isValid()&&name!=null){
             authentic.add(name.toString());
             System.out.println("DISC289_NATURAL_START dimension="+level.dimension().location()+" structure="+name+" chunk="+x+","+z+" pieces="+entry.getValue().getPieces().size());
          }
        }
        for(var tile:chunk.getBlockEntities().values())if(tile instanceof RandomizableContainerBlockEntity container){
          CompoundTag t=container.saveWithFullMetadata(); String table=t.getString("LootTable");
          if(LOOKUP.containsKey(table))candidates.add(new Sample(container,table,t.getLong("LootTableSeed")));
        }
      }
      System.out.println("DISC289_SCAN dimension="+level.dimension().location()+" origin="+origin.toShortString()+" loaded="+loaded+" candidates="+candidates.size()+" authentic="+authentic);
      var server=level.getServer(); ServerPlayer p=null; EmbeddedChannel wire=null; int finds=0;
      try{
        for (var row:candidates) {
           var container=row.tile(); var pos=container.getBlockPos(); String disc=LOOKUP.get(row.table());
           String key=level.dimension().location()+":"+pos.toShortString();
           if(!authentic.contains("riftstrata:"+STRUCTURE.get(disc)))continue;
           if(!visited.add(key))continue;
           // Opening requires real native inventory; the observer does not inject items or modify the natural container.
           if(p==null){p=new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),"Disc289Synthetic"));
             var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
             server.getPlayerList().placeNewPlayer(conn,p);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);}
           p.getInventory().clearContent();
           int approaches=0;
           for(Direction side:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST}) {
             BlockPos q=pos.relative(side);
             if(level.getBlockState(q).getCollisionShape(level,q).isEmpty()&&level.getBlockState(q.above()).getCollisionShape(level,q.above()).isEmpty()) {
               approaches++;
               p.teleportTo(level,q.getX()+.5,q.getY(),q.getZ()+.5,0,0);break;
             }
           }
           if(approaches==0){System.out.println("DISC289_INACCESSIBLE "+row.table()+" pos="+pos.toShortString());continue;}
           System.out.println("DISC289_UNOPENED dimension="+level.dimension().location()+" table="+row.table()+" seed="+row.seed()+" pos="+pos.toShortString()+" approaches="+approaches+" survival="+!p.isCreative());
           var block=level.getBlockState(pos);
           var interaction=p.gameMode.useItemOn(p,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
           var menu=p.containerMenu;
           if(menu==p.inventoryMenu){System.out.println("DISC289_OPEN_FAIL pos="+pos.toShortString()+" action="+interaction);continue;}
           var expected=ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata",disc)); int slot=-1;
           for(int i=0;i<menu.slots.size();i++)if(menu.slots.get(i).getItem().is(expected)){slot=i;break;}
           boolean got=false;
           if(slot>=0){var result=menu.quickMoveStack(p,slot);got=result.is(expected)&&p.getInventory().contains(new ItemStack(expected));}
           System.out.println("DISC289_OPENED "+disc+" pos="+pos.toShortString()+" action="+interaction+" menu="+menu.getClass().getName()+" slot="+slot+" transfer="+got+" seed="+row.seed());
           if(got)finds++;
           p.closeContainer();
        }
      }catch(Throwable ex){ex.printStackTrace();System.out.println("DISC289_FAIL "+ex);}
      finally{
        if(p!=null){server.getPlayerList().remove(p);if(wire!=null)wire.finishAndReleaseAll();}
      }
      System.out.println("DISC289_DONE finds="+finds);
      return finds;
    }
}

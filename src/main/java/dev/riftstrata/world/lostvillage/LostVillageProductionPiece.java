package dev.riftstrata.world.lostvillage;

import dev.riftstrata.world.badlands.BadlandsProductionPiece;
import net.minecraft.network.chat.Component;
import com.google.gson.JsonParser;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** New native piece format. Old jigsaw children continue their original normal save reader.
 * Each 16x16 source tile has exactly one local writer for its authored vertical geometry.
 * All preflight requirements for the supplied fresh chunk are evaluated before the first write. */
public final class LostVillageProductionPiece extends StructurePiece {
    private static final DeferredRegister<StructurePieceType> TYPES=DeferredRegister.create(Registries.STRUCTURE_PIECE,"riftstrata");
    private static final RegistryObject<StructurePieceType> TYPE=TYPES.register("lost_village_production_piece",()->LostVillageProductionPiece::new);
    private static final ResourceLocation STRUCTURE=new ResourceLocation("riftstrata","long_night/lost_village");
    static final BlockState STRATUM=Blocks.STONE.defaultBlockState(),AIR=Blocks.AIR.defaultBlockState();
    private final LostVillageProductionStructure.Instance instance;
    private final int order;
    public static void register(IEventBus bus){TYPES.register(bus);}
    public LostVillageProductionPiece(LostVillageProductionStructure.Instance instance,int order){
        super(TYPE.get(),0,bounds(instance,order));this.instance=instance;this.order=order;
    }
    private LostVillageProductionPiece(StructurePieceSerializationContext c,CompoundTag t){
        super(TYPE.get(),t);
        instance=LostVillageProductionStructure.Instance.read(t).orElse(null);
        order=t.contains("VillagePart",Tag.TAG_INT)?t.getInt("VillagePart"):-1;
    }
    public LostVillageProductionStructure.Instance instance(){return instance;}
    public int order(){return order;}
    static BoundingBox bounds(LostVillageProductionStructure.Instance i,int order){
        if(order>=0&&order<81)return i.worldBox(order/9*16,0,order%9*16,16,64,16);
        if(order==81||order==82&&i.adaptiveApproachMode()==3){
            int lo=Math.min(24,i.adaptiveApproachEnd()),hi=Math.max(24,i.adaptiveApproachEnd())+3;
            return i.worldBox(48,lo,order==81?144:160,32,hi-lo+1,16);
        }
        throw new IllegalArgumentException("village piece order "+order);
    }
    static int[] boundsArray(LostVillageProductionStructure.Instance i,int order){
        var b=bounds(i,order);return new int[]{b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()};
    }
    public boolean canonicalBounds(){
        if(instance==null||!instance.valid()||order<0||order>82||order==82&&instance.adaptiveApproachMode()!=3)return false;
        var b=getBoundingBox();return Arrays.equals(boundsArray(instance,order),new int[]{b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()});
    }
    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext c,CompoundTag t){
        if(instance==null||!canonicalBounds())return;
        t.merge(instance.save());t.putInt("VillagePart",order);
    }
    public static boolean stable(BlockState state,BlockPos p){return BadlandsProductionPiece.stable(state,p);}
    static boolean geological(BlockState state){return stable(state,BlockPos.ZERO);}
    public static boolean adaptiveReplaceable(BlockState state){return BadlandsProductionPiece.adaptiveReplaceable(state);}
    private static void hold(ChunkPos chunk,LostVillageProductionStructure.Instance i,String reason){
        com.mojang.logging.LogUtils.getLogger().warn("RIFTSTRATA_LOST_VILLAGE_PRODUCTION_HOLD root={} chunk={} reason={}",i.root(),chunk,reason);
    }
    static boolean clearForeign(WorldGenRegion region,ChunkAccess chunk,LostVillageProductionStructure.Instance i,List<BoundingBox> foreign){
        var key=region.registryAccess().registryOrThrow(Registries.STRUCTURE).get(STRUCTURE);
        if(key==null)return false;
        var own=chunk.getAllReferences().get(key);
        if(own==null||own.size()!=1||!own.contains(i.root().toLong())||!region.hasChunk(i.root().x,i.root().z))return false;
        var ownerRoot=region.getChunk(i.root().x,i.root().z,ChunkStatus.STRUCTURE_STARTS,false);
        if(ownerRoot==null||!LostVillageProductionStructure.fromStart(ownerRoot.getAllStarts().get(key)).filter(i::equals).isPresent())return false;
        // WorldGenRegion only preprovided STRUCTURE_STARTS metadata, never world blocks in external chunks.
        int refCount=0;
        for(var e:chunk.getAllReferences().entrySet())for(long l:e.getValue()){
            if(++refCount>64)return false;
            var q=new ChunkPos(l);if(e.getKey()==key&&q.equals(i.root()))continue;
            if(!region.hasChunk(q.x,q.z))return false;
            var owner=region.getChunk(q.x,q.z,ChunkStatus.STRUCTURE_STARTS,false);
            if(owner==null)return false;
            var start=owner.getAllStarts().get(e.getKey());
            if(start==null||!start.isValid()||!start.getChunkPos().equals(q)||start.getStructure()!=e.getKey()||start.getPieces().size()>512)return false;
            for(var p:start.getPieces())foreign.add(p.getBoundingBox());
        }
        for(var e:chunk.getAllStarts().entrySet()){
            if(e.getKey()==key&&chunk.getPos().equals(i.root()))continue;
            if(e.getValue().isValid())for(var p:e.getValue().getPieces())foreign.add(p.getBoundingBox());
        }
        return true;
    }
    static boolean protectedCell(ChunkAccess chunk,BlockPos p,List<BoundingBox> foreign){
        if(chunk.getBlockEntityNbt(p)!=null||chunk.getBlockEntity(p)!=null)return true;
        for(var b:foreign)if(b.isInside(p))return true;
        return false;
    }
    private record Column(int x,int z,int lower,int upper,int foot){}
    private static void write(WorldGenRegion region,ChunkAccess supplied,BlockPos w,BlockState s){
        if(supplied.getBlockState(w).equals(s))return;
        if(!region.setBlock(w,s,2))throw new IllegalStateException("native write failed "+w);
        if(!s.isAir()&&!s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,w))supplied.markPosForPostprocessing(w);
    }
    private static boolean preflight(ChunkAccess supplied,BlockPos w,BlockState target,List<BoundingBox> foreign){
        var old=supplied.getBlockState(w);
        return !protectedCell(supplied,w,foreign)&&(old.equals(target)||adaptiveReplaceable(old));
    }
    private record NaturalPumpkin(BlockState before,BlockState below){}
    /** Only the actual fresh source typed AIR cut may remove a vanilla
     * natural patch pumpkin on grass. Never extend the general geology,
     * footing, approach, or late repair whitelist to this plant. */
    private static boolean preflightTyped(ChunkAccess supplied,BlockPos w,BlockState target,boolean originalSourceAir,List<BoundingBox> foreign,
                                           Map<BlockPos,NaturalPumpkin> naturalPumpkins){
        if(preflight(supplied,w,target,foreign))return true;
        if(supplied.getClass()!=ProtoChunk.class||supplied.getStatus()!=ChunkStatus.CARVERS
            ||supplied.isUpgrading()||supplied.isOldNoiseGeneration()||!originalSourceAir||!target.isAir()
            ||protectedCell(supplied,w,foreign)||protectedCell(supplied,w.below(),foreign))return false;
        var old=supplied.getBlockState(w);var below=supplied.getBlockState(w.below());
        if(!old.equals(Blocks.PUMPKIN.defaultBlockState())||!below.is(Blocks.GRASS_BLOCK))return false;
        naturalPumpkins.put(w,new NaturalPumpkin(old,below));return true;
    }
    @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,RandomSource random,BoundingBox writable,ChunkPos chunk,BlockPos start){
        if(!(level instanceof WorldGenRegion region)||!canonicalBounds()||!region.getCenter().equals(chunk))return;
        var supplied=region.getChunk(chunk.x,chunk.z,ChunkStatus.CARVERS,false);
        if(supplied==null||supplied.getClass()!=ProtoChunk.class||supplied.isUpgrading()||supplied.isOldNoiseGeneration()
            ||supplied.getStatus().isOrAfter(ChunkStatus.FEATURES))return;
        var foreign=new ArrayList<BoundingBox>();
        if(!clearForeign(region,supplied,instance,foreign)){hold(chunk,instance,"missing or ambiguous native structure metadata");return;}
        try{
            var footings=new HashMap<BlockPos,Integer>();
            boolean success=order<81?source(region,supplied,writable,foreign,footings):approach(region,supplied,writable,foreign,footings);
            if(success){
                LostVillageProductionWitness.note(region.getLevel(),supplied,instance,footings);
                com.mojang.logging.LogUtils.getLogger().info("RIFTSTRATA_LOST_VILLAGE_PRODUCTION_WRITE root={} chunk={} order={}",instance.root(),chunk,order);
            }
        }catch(Exception e){
            // A native HOLD remains a failure; retain the exact causal stack
            // instead of omitting the failing block entity/update distinction.
            com.mojang.logging.LogUtils.getLogger().warn("RIFTSTRATA_LOST_VILLAGE_PRODUCTION_HOLD root={} chunk={} reason={}",instance.root(),chunk,e.toString(),e);
        }
    }
    private boolean source(WorldGenRegion region,ChunkAccess supplied,BoundingBox writable,List<BoundingBox> foreign,Map<BlockPos,Integer> footings)throws Exception{
        var c=supplied.getPos();BlockPos a=instance.local(new BlockPos(c.getMinBlockX(),instance.origin().getY(),c.getMinBlockZ()));
        int lx=a.getX()&~15,lz=a.getZ()&~15;
        var tile=LostVillageProductionSource.tile(lx,lz);var states=LostVillageProductionSource.states(instance.rotation());
        var columns=new ArrayList<Column>(256);var naturalPumpkins=new HashMap<BlockPos,NaturalPumpkin>();int min=region.getMinBuildHeight(),max=region.getMaxBuildHeight();
        for(int x=lx;x<lx+16;x++)for(int z=lz;z<lz+16;z++){
            int high=LostVillageProductionSource.metadata().upper(x,z),lower=LostVillageProductionSource.metadata().lower(x,z);
            if(high==255)continue;
            // Derived offline from exact grid: hidden basal geology only, at least four retained
            // courses and every source-exposed side/cavity retained. Validate loaded rows.
            if(lower>high||high>=64||tile.state(x,high,z)==0)throw new IllegalStateException("source column mask");
            for(int y=0;y<lower;y++)if(tile.state(x,y,z)==0||!geological(states[tile.state(x,y,z)]))throw new IllegalStateException("non-geological source trim");
            BlockPos bottom=instance.world(new BlockPos(x,lower,z));
            int naturalTop=region.getHeight(Heightmap.Types.WORLD_SURFACE_WG,bottom.getX(),bottom.getZ())-instance.origin().getY();
            int upper=Math.min(max-1-instance.origin().getY(),Math.max(high+3,naturalTop));
            int footing=bottom.getY()-1;
            while(footing>=min){
                var q=bottom.atY(footing);var old=supplied.getBlockState(q);
                if(protectedCell(supplied,q,foreign)){hold(c,instance,"protected footing "+q);return false;}
                if(stable(old,q))break;
                if(!adaptiveReplaceable(old)){hold(c,instance,"protected natural support "+q+" "+old);return false;}
                footing--;
            }
            if(footing<min){hold(c,instance,"no actual rooted contact "+bottom);return false;}
            for(int wy=footing+1;wy<bottom.getY();wy++)if(!writable.isInside(bottom.atY(wy))||!preflight(supplied,bottom.atY(wy),STRATUM,foreign)){hold(c,instance,"foundation conflict "+bottom.atY(wy));return false;}
            for(int y=lower;y<=upper;y++){
                var q=instance.world(new BlockPos(x,y,z));var target=y<64?states[tile.state(x,y,z)]:AIR;
                boolean originalSourceAir=y<LostVillageProductionSource.HEIGHT&&tile.state(x,y,z)==0;
                if(!writable.isInside(q)||!preflightTyped(supplied,q,target,originalSourceAir,foreign,naturalPumpkins)){hold(c,instance,"typed conflict "+q+" "+supplied.getBlockState(q));return false;}
            }
            columns.add(new Column(x,z,lower,upper,footing));footings.put(bottom,footing);
        }
        // All actual local operations were preflighted before mutation. First foundation/full solid and clear air,
        // then supported attachments, then containers (native postprocess handles neighbor shape connections).
        for(var col:columns){
            var bottom=instance.world(new BlockPos(col.x(),col.lower(),col.z()));
            for(int y=col.foot()+1;y<bottom.getY();y++){
                int localY=y-instance.origin().getY();
                BlockState fill=localY>=0?states[tile.state(col.x(),localY,col.z())]:STRATUM;
                write(region,supplied,bottom.atY(y),stable(fill,bottom.atY(y))?fill:STRATUM);
            }
            for(int y=col.lower();y<=col.upper();y++){
                var q=instance.world(new BlockPos(col.x(),y,col.z()));var s=y<64?states[tile.state(col.x(),y,col.z())]:AIR;
                if(s.isAir()||s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,q)&&!s.hasBlockEntity()){
                    var pumpkin=naturalPumpkins.get(q);
                    if(pumpkin!=null&&!supplied.getBlockState(q).equals(pumpkin.before()))
                        throw new IllegalStateException("native pumpkin changed after typed preflight "+q);
                    write(region,supplied,q,s);
                    if(pumpkin!=null){
                        if(!s.isAir()||!supplied.getBlockState(q).isAir())throw new IllegalStateException("native pumpkin typed AIR readback "+q);
                        com.mojang.logging.LogUtils.getLogger().info("RIFTSTRATA_LOST_VILLAGE_NATURAL_PUMPKIN_CARVE root={} chunk={} pos={} before={} belowBefore={} target={} status={} fresh=true ownRefs=true foreignAndBeProtected=true",
                            instance.root(),c,q,pumpkin.before(),pumpkin.below(),s,supplied.getStatus());
                    }
                }
            }
        }
        for(var col:columns)for(int y=col.lower();y<=Math.min(63,col.upper());y++){
            var local=new BlockPos(col.x(),y,col.z());var q=instance.world(local);var s=states[tile.state(col.x(),y,col.z())];
            if(!s.isAir()&&(!s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,q)||s.hasBlockEntity()))write(region,supplied,q,s);
            var loot=LostVillageProductionSource.metadata().caches.get(local);
            if(loot!=null){
                if(!(region.getBlockEntity(q) instanceof RandomizableContainerBlockEntity be))throw new IllegalStateException("native container missing "+q);
                be.setLootTable(loot.table(),region.getSeed()^q.asLong());be.setChanged();

            }
            // Only the actual fresh source writer installs the unopened
            // brushable table. Late checkers never reinstall or unpack it.
            var archaeology=LostVillageProductionSource.metadata().archaeology.get(local);
            if(archaeology!=null){
                if(!s.is(Blocks.SUSPICIOUS_GRAVEL)||!supplied.getBlockState(q.below()).is(Blocks.MOSSY_COBBLESTONE)
                    ||!(region.getBlockEntity(q) instanceof BrushableBlockEntity be))
                    throw new IllegalStateException("authored village archaeology missing "+q);
                long seed=region.getSeed()^q.asLong();
                be.setLootTable(archaeology.table(),seed);be.setChanged();
                var tag=be.saveWithFullMetadata();
                if(!validArchaeologyTag(tag,archaeology.table())||tag.getLong("LootTableSeed")!=seed)
                    throw new IllegalStateException("authored village archaeology payload "+q);
                com.mojang.logging.LogUtils.getLogger().info("RIFTSTRATA_LOST_VILLAGE_ARCHAEOLOGY root={} local={} pos={} table={}",
                    instance.root(),local,q,archaeology.table());
            }
        }
        return sourceActors(region,supplied);
    }
    private boolean sourceActors(WorldGenRegion region,ChunkAccess supplied){
        var m=LostVillageProductionSource.metadata();
        BlockPos sign=instance.world(m.markers.get("sign"));
        if(new ChunkPos(sign).equals(supplied.getPos())){
            if(!(region.getBlockEntity(sign) instanceof SignBlockEntity be))throw new IllegalStateException("authored sign missing "+sign);
            initializeBoard(be,sign);
        }
        BlockPos cage=instance.world(m.markers.get("forge_cage"));
        if(new ChunkPos(cage).equals(supplied.getPos())){
            if(!(region.getBlockEntity(cage) instanceof SpawnerBlockEntity be))throw new IllegalStateException("authored cage missing "+cage);
            initializeForgeCage(be,cage);
        }
        BlockPos frame=instance.world(m.markers.get("frame"));
        if(new ChunkPos(frame).equals(supplied.getPos())){
            var actor=new ItemFrame(region.getLevel(),frame,instance.world(Direction.SOUTH));
            actor.setUUID(java.util.UUID.nameUUIDFromBytes(("riftstrata:lost_village:"+region.getSeed()+":"+instance.root()+":frame").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            if(!region.addFreshEntity(actor)||!storedEntity(supplied,actor.getUUID(),"minecraft:item_frame",frame,instance.world(Direction.SOUTH)))throw new IllegalStateException("authored neutral frame native UUID "+frame);
        }
        for(var row:m.residents){
            var q=instance.world(row.local());if(!new ChunkPos(q).equals(supplied.getPos()))continue;
            var type=BuiltInRegistries.ENTITY_TYPE.getOptional(row.type()).orElse(null);
            if(type==null||!(type.create(region.getLevel()) instanceof Mob mob))throw new IllegalStateException("authored entity type "+row.type());
            mob.setUUID(java.util.UUID.nameUUIDFromBytes(("riftstrata:lost_village:"+region.getSeed()+":"+instance.root()+":"+row.key()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            mob.moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,instance.rotation().rotate(Direction.NORTH).toYRot(),0);
            mob.setPersistenceRequired();
            if(!region.addFreshEntity(mob)||!storedEntity(supplied,mob.getUUID(),row.type().toString(),q,null))throw new IllegalStateException("authored native resident UUID "+row.key()+" "+q);
            com.mojang.logging.LogUtils.getLogger().info("RIFTSTRATA_LOST_VILLAGE_RESIDENT root={} key={} type={} uuid={} pos={}",instance.root(),row.key(),row.type(),mob.getUUID(),q);
        }
        return true;
    }
    static boolean validArchaeologyTag(CompoundTag tag,ResourceLocation table){
        return tag.getString("id").equals("minecraft:brushable_block")
            &&tag.getString("LootTable").equals(table.toString())&&!tag.contains("item");
    }
    /** Native BaseSpawner.load accepts a nullable Level. Supplying the live
     * ServerLevel while this ProtoChunk is generating triggers setNextSpawnData
     * -> getBlockState -> synchronous wait for the same native chunk.
     * Null uses the identical native data import without world notification. */
    static void initializeForgeCage(SpawnerBlockEntity be,BlockPos cage){
        var tag=new CompoundTag();tag.putShort("Delay",(short)60);tag.putShort("MinSpawnDelay",(short)100);
        tag.putShort("MaxSpawnDelay",(short)160);tag.putShort("SpawnCount",(short)1);tag.putShort("MaxNearbyEntities",(short)1);
        tag.putShort("RequiredPlayerRange",(short)4);tag.putShort("SpawnRange",(short)2);
        var data=new CompoundTag();var entity=new CompoundTag();entity.putString("id","riftstrata:coffin_revenant");
        data.put("entity",entity);tag.put("SpawnData",data);
        be.getSpawner().load(null,cage,tag);
        be.getPersistentData().putByte("RiftstrataLostForgeCage",(byte)1);be.setChanged();
        if(!validForgeTag(be.saveWithFullMetadata()))throw new IllegalStateException("authored cage payload "+cage);
    }
    static boolean validForgeTag(CompoundTag tag){
        return tag.getString("id").equals("minecraft:mob_spawner")&&tag.getInt("Delay")==60
            &&tag.getInt("MinSpawnDelay")==100&&tag.getInt("MaxSpawnDelay")==160&&tag.getInt("SpawnCount")==1
            &&tag.getInt("MaxNearbyEntities")==1&&tag.getInt("RequiredPlayerRange")==4&&tag.getInt("SpawnRange")==2
            &&tag.getCompound("SpawnData").getCompound("entity").getString("id").equals("riftstrata:coffin_revenant")
            &&tag.getCompound("ForgeData").getByte("RiftstrataLostForgeCage")==1;
    }
    /** Fresh native Proto signs may not own a live Level. Native setText
     * immediately calls markUpdated/sendBlockUpdated on that null Level.
     * Initialize only the authored front text through its own native codec.
     * Never assign a Level or invoke live player/world notification here. */
    static void initializeBoard(SignBlockEntity be,BlockPos sign){
        var text=be.getFrontText().setMessage(0,Component.translatable("riftstrata.lost_village.board.retreat"))
            .setMessage(1,Component.translatable("riftstrata.lost_village.board.cellar"))
            .setMessage(2,Component.translatable("riftstrata.lost_village.board.bell_tower"))
            .setMessage(3,Component.translatable("riftstrata.lost_village.board.old_well"));
        var before=be.saveWithFullMetadata();
        var encoded=SignText.DIRECT_CODEC.encodeStart(NbtOps.INSTANCE,text).result().orElseThrow(
            ()->new IllegalStateException("authored sign codec "+sign));
        if(!(encoded instanceof CompoundTag front))throw new IllegalStateException("authored sign front payload "+sign);
        var expected=before.copy();expected.put("front_text",front);
        be.load(expected);
        be.setChanged();
        var actual=be.saveWithFullMetadata();
        if(!validBoardTag(actual)||!front.equals(actual.getCompound("front_text")))
            throw new IllegalStateException("authored sign payload "+sign);
        // All native unmodified fields remain identical, including back,
        // id/position and any legitimate Forge persistent data.
        before.remove("front_text");actual.remove("front_text");
        if(!before.equals(actual))throw new IllegalStateException("authored sign unrelated payload changed "+sign);
    }
    static boolean validBoardTag(CompoundTag tag){
        if(!tag.getString("id").equals("minecraft:sign")
            ||tag.contains("is_waxed")&&(!tag.contains("is_waxed",Tag.TAG_BYTE)||tag.getBoolean("is_waxed")))return false;
        var keys=List.of("retreat","cellar","bell_tower","old_well");
        try{
            for(String face:List.of("front_text","back_text")){
                if(!tag.contains(face,Tag.TAG_COMPOUND))return false;
                var text=tag.getCompound(face);
                if(text.contains("color")&&(!text.contains("color",Tag.TAG_STRING)||!text.getString("color").equals("black"))
                    ||text.contains("has_glowing_text")&&(!text.contains("has_glowing_text",Tag.TAG_BYTE)||text.getBoolean("has_glowing_text")))return false;
                var decoded=SignText.DIRECT_CODEC.parse(NbtOps.INSTANCE,text).result().orElse(null);
                if(decoded==null||decoded.getColor()!=DyeColor.BLACK||decoded.hasGlowingText())return false;
                for(String list:List.of("messages","filtered_messages")){
                    if(!text.contains(list)){if(list.equals("filtered_messages"))continue;return false;}
                    if(!text.contains(list,Tag.TAG_LIST))return false;
                    var rows=text.getList(list,Tag.TAG_STRING);if(rows.size()!=4)return false;
                    for(int j=0;j<4;j++){
                        var expected=face.equals("front_text")?Component.translatable("riftstrata.lost_village.board."+keys.get(j)):Component.literal("");
                        // Native Gson can allocate a value-empty Style distinct from Style.EMPTY.
                        // Compare canonical authored JSON trees directly, before a component parser
                        // can normalize away an unknown field, a fallback or explicit styling.
                        if(!JsonParser.parseString(rows.getString(j)).equals(Component.Serializer.toJsonTree(expected)))return false;
                    }
                }
            }
            return true;
        }catch(RuntimeException invalid){return false;}
    }
    private static boolean storedEntity(ChunkAccess supplied,java.util.UUID uuid,String type,BlockPos q,Direction frameFacing){
        if(!(supplied instanceof ProtoChunk proto))return false;
        int n=0;
        for(var tag:proto.getEntities()){
            if(!tag.hasUUID("UUID")||!tag.getUUID("UUID").equals(uuid))continue;
            if(!tag.getString("id").equals(type))return false;
            if(frameFacing!=null){
                if(tag.getInt("TileX")!=q.getX()||tag.getInt("TileY")!=q.getY()||tag.getInt("TileZ")!=q.getZ()
                    ||tag.getByte("Facing")!=frameFacing.get3DDataValue()||tag.getBoolean("Fixed")||tag.getBoolean("Invisible")
                    ||tag.getByte("ItemRotation")!=0||!tag.getCompound("Item").isEmpty())return false;
            }else{
                var pos=tag.getList("Pos",Tag.TAG_DOUBLE);
                if(pos.size()!=3||Math.abs(pos.getDouble(0)-(q.getX()+.5))>1e-6||Math.abs(pos.getDouble(1)-q.getY())>1e-6
                    ||Math.abs(pos.getDouble(2)-(q.getZ()+.5))>1e-6||!tag.getBoolean("PersistenceRequired"))return false;
            }
            n++;
        }
        return n==1;
    }
    private boolean approach(WorldGenRegion region,ChunkAccess supplied,BoundingBox writable,List<BoundingBox> foreign,Map<BlockPos,Integer> footings){
        var plan=LostVillageApproach.plan(instance);
        var changes=new LinkedHashMap<BlockPos,BlockState>();var lowest=new HashMap<Long,BlockPos>();
        for(var row:plan.cells()){
            var q=instance.world(row.local());if(!new ChunkPos(q).equals(supplied.getPos()))continue;
            changes.put(q,row.state().rotate(instance.rotation()));
            if(row.foundation())lowest.merge(BlockPos.asLong(q.getX(),0,q.getZ()),q,(a,b)->a.getY()<b.getY()?a:b);
        }
        for(var bottom:lowest.values()){
            int y=bottom.getY()-1;
            while(y>=region.getMinBuildHeight()){
                var p=bottom.atY(y);var before=supplied.getBlockState(p);
                if(protectedCell(supplied,p,foreign)){hold(supplied.getPos(),instance,"approach protected bearing "+p);return false;}
                if(stable(before,p))break;
                if(changes.containsKey(p)||!adaptiveReplaceable(before)){hold(supplied.getPos(),instance,"approach unsupported "+p);return false;}
                changes.put(p,STRATUM);y--;
            }
            if(y<region.getMinBuildHeight()){hold(supplied.getPos(),instance,"approach no rooted bearing "+bottom);return false;}
            footings.put(bottom,y);
        }
        for(var e:changes.entrySet())if(!writable.isInside(e.getKey())||!preflight(supplied,e.getKey(),e.getValue(),foreign)){
            hold(supplied.getPos(),instance,"approach protected "+e.getKey());return false;}
        for(var e:changes.entrySet())if(e.getValue().isAir()||e.getValue().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,e.getKey()))write(region,supplied,e.getKey(),e.getValue());
        for(var e:changes.entrySet())if(!e.getValue().isAir()&&!e.getValue().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,e.getKey()))write(region,supplied,e.getKey(),e.getValue());
        return true;
    }
}

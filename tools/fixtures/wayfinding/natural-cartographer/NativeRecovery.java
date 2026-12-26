package privateqa.naturalcartographer;

import dev.riftstrata.world.wayfinding.VillageWayfinding;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** QA ONLY: first actual village on fixed seed, original resident UUID and actual authored table.
 * Never finds/loads a far chunk, creates a villager, sets a profession/XP, opens a menu,
 * issues an item/command, moves a player or writes to a world/player. No generated script
 * can be substituted for the independent graphical survival route evidence. */
@Mod("privateqa_recoverynative")
@Mod.EventBusSubscriber(modid="privateqa_recoverynative")
public final class NativeRecovery{
    private static final long SEED=7105814753089342048L;
    private static final List<String> VANILLA=List.of("village_plains","village_desert","village_savanna","village_snowy","village_taiga");
    private record Village(ResourceLocation id,ChunkPos root,StructureStart start){}
    private record Authored(ResourceLocation template,BlockPos origin){}
    private record Resident(UUID uuid,BlockPos pos,MobSpawnType type,boolean fresh){}
    private record Selected(Village village,Villager merchant,long tick,boolean structureSpawn,boolean freshSpawn,BlockPos poi,Authored table){}
    private record Session(Selected merchant,int menu,List<CompoundTag> ordinary,long started,int lastCount){}
    private record Pending(Selected source,ItemStack item,int tick){}
    private record RowCount(int vanillaGeneral,int vanillaMaps,int modMaps,int currentProofRows){}
    private static final Map<ServerLevel,Map<UUID,Resident>> RESIDENTS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Village> FIRST=new WeakHashMap<>();
    private static final Map<ServerPlayer,Selected> CLICKED=new WeakHashMap<>();
    private static final Map<ServerPlayer,Session> SESSIONS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Pending> PURCHASE=new WeakHashMap<>();
    private static final Map<ServerPlayer,Boolean> LEFT=new WeakHashMap<>();
    public NativeRecovery(){}

    private static boolean world(ServerLevel l){
        var path=l.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        return Boolean.getBoolean("qa.riftstrata.nativeNaturalCartographer")&&path!=null&&path.toString().equals("PrivateNaturalCartographer")
            &&l.dimension().equals(Level.OVERWORLD)&&l.getSeed()==SEED&&l.getForcedChunks().isEmpty();
    }
    private static boolean player(ServerPlayer p){return world(p.serverLevel())&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()
        &&p.connection!=null&&p.connection.isAcceptingMessages()&&!(p instanceof FakePlayer)&&p.serverLevel().players().contains(p);}
    private static void log(String s){System.out.println("NATURAL_CARTOGRAPHER "+s);}

    @SubscribeEvent public static void joined(EntityJoinLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel l)||!world(l)||!(e.getEntity() instanceof Villager v))return;
        var r=RESIDENTS.computeIfAbsent(l,ignored->new HashMap<>());
        if(r.size()>=4096&&!r.containsKey(v.getUUID()))return;
        var type=v.getSpawnType();boolean fresh=!e.loadedFromDisk()&&type==MobSpawnType.STRUCTURE;
        var old=r.get(v.getUUID());
        if(old!=null&&old.fresh())return;
        r.put(v.getUUID(),new Resident(v.getUUID(),v.blockPosition().immutable(),type,fresh));
        if(type==MobSpawnType.STRUCTURE)log("RESIDENT_STRUCTURE_SOURCE uuid="+v.getUUID()+" feet="+v.blockPosition()
            +" source=FORGE_STRUCTURE eventLoadedFromDisk="+e.loadedFromDisk()+" birthObservedThisSession="+fresh);
    }

    private static Village at(ServerLevel l,BlockPos pos,boolean pieceRequired){
        var c=l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(c==null)return null;
        var registry=l.registryAccess().registryOrThrow(Registries.STRUCTURE);Village answer=null;
        for(String name:VANILLA){
            var id=new ResourceLocation("minecraft",name);var type=registry.get(id);if(type==null)continue;
            var refs=c.getReferencesForStructure(type);if(refs.size()>16)return null;
            var keys=new LinkedHashSet<Long>();keys.add(c.getPos().toLong());for(long k:refs)keys.add(k);
            for(long k:keys){
                var rc=l.getChunkSource().getChunkNow(ChunkPos.getX(k),ChunkPos.getZ(k));if(rc==null)continue;
                var st=rc.getStartForStructure(type);
                if(st==null||!st.isValid()||st.getStructure()!=type||!st.getChunkPos().equals(rc.getPos())||!st.getBoundingBox().isInside(pos))continue;
                if(pieceRequired&&st.getPieces().stream().noneMatch(piece->piece.getBoundingBox().isInside(pos)))continue;
                if(answer!=null&&(!answer.id().equals(id)||!answer.root().equals(rc.getPos())))return null;
                answer=new Village(id,rc.getPos(),st);
            }
        }
        return answer;
    }
    private static boolean same(Village a,Village b){return a!=null&&b!=null&&a.id().equals(b.id())&&a.root().equals(b.root());}

    /** Only a real vanilla template instance can witness the original table, even if
     * a player-placed cartography table elsewhere happens to have a valid POI. */
    private static Authored originalTable(ServerLevel l,Village village,BlockPos pos){
        var ctx=StructurePieceSerializationContext.fromLevel(l);Authored found=null;
        for(var piece:village.start().getPieces()){
            if(!(piece instanceof PoolElementStructurePiece p)||!p.getBoundingBox().isInside(pos))continue;
            var saved=piece.createTag(ctx);var element=saved.getCompound("pool_element");
            // Native single element with a concrete vanilla asset; no guessed coordinates from a room box.
            var template=ResourceLocation.tryParse(element.getString("location"));
            if(template==null||!template.getNamespace().equals("minecraft")||!template.getPath().startsWith("village/"))continue;
            var source=l.getStructureManager().get(template).orElse(null);if(source==null)continue;
            var settings=new StructurePlaceSettings().setMirror(Mirror.NONE).setRotation(p.getRotation());
            boolean match=source.filterBlocks(p.getPosition(),settings,Blocks.CARTOGRAPHY_TABLE,true).stream()
                .anyMatch(row->row.pos().equals(pos)&&row.state().equals(l.getBlockState(pos)));
            if(match){if(found!=null)return null;found=new Authored(template,p.getPosition().immutable());}
        }
        return found;
    }

    private static Selected examine(ServerPlayer p,Villager merchant){
        var l=p.serverLevel();var first=FIRST.get(p);if(first==null||merchant.getVillagerData().getProfession()!=VillagerProfession.CARTOGRAPHER)return null;
        var poi=merchant.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElse(null);
        if(poi==null||!poi.dimension().equals(l.dimension())){log("HOLD_NO_JOB_MEMORY first="+first.root()+" villager="+merchant.getUUID());return null;}
        var pos=poi.pos();var c=l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);if(c==null)return null;
        if(!same(first,at(l,pos,true))||!first.start().getBoundingBox().isInside(merchant.blockPosition())||!c.getBlockState(pos).is(Blocks.CARTOGRAPHY_TABLE)){
            log("HOLD_NOT_ORIGINAL_VILLAGE_JOB first="+first.root()+" villager="+merchant.getUUID()+" table="+pos);return null;}
        var type=l.getPoiManager().getType(pos).orElse(null);var free=l.getPoiManager().getFreeTickets(pos);
        var source=originalTable(l,first,pos);
        var resident=RESIDENTS.getOrDefault(l,Map.of()).get(merchant.getUUID());
        boolean spawned=merchant.getSpawnType()==MobSpawnType.STRUCTURE;
        boolean seen=resident!=null&&resident.fresh();
        if(type==null||!type.is(PoiTypes.CARTOGRAPHER)||free!=0||source==null||!spawned||resident==null||resident.type()!=MobSpawnType.STRUCTURE){
            log("HOLD_NATIVE_PROVENANCE first="+first.root()+" uuid="+merchant.getUUID()+" occupiedPoiTicketsFree="+free+" originalTemplate="+(source==null?"none":source.template())
                +" spawnType="+merchant.getSpawnType()+" structureBornObserved="+seen);return null;
        }
        log("ORIGINAL_VILLAGE_CARTOGRAPHER root="+first.root()+" structure="+first.id()+" uuid="+merchant.getUUID()+" level="+merchant.getVillagerData().getLevel()
            +" villagerXp="+merchant.getVillagerXp()+" brainJobSite="+pos+" POI=minecraft:cartographer freeTickets=0 originalTemplate="+source.template()+" originalSourceOrigin="+source.origin()+" forgeStructureSpawn=true structureBirthObservedThisSession="+seen);
        return new Selected(first,merchant,l.getGameTime(),spawned,seen,pos.immutable(),source);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void interact(PlayerInteractEvent.EntityInteract e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!player(p)||!(e.getTarget() instanceof Villager v))return;
        if(!FIRST.containsKey(p)){var first=at(p.serverLevel(),p.blockPosition(),true);
            if(first==null)first=at(p.serverLevel(),v.blockPosition(),true);
            if(first!=null){FIRST.put(p,first);log("FIRST_VILLAGE root="+first.root()+" structure="+first.id()+" observedOnOriginalPlayerClick=true");}}
        CLICKED.remove(p);
        var selected=examine(p,v);if(selected!=null)CLICKED.put(p,selected);
    }

    private static CompoundTag stable(MerchantOffer o){
        var t=new CompoundTag();t.put("buy",o.getBaseCostA().save(new CompoundTag()));t.put("buyB",o.getCostB().save(new CompoundTag()));
        t.put("sell",o.getResult().save(new CompoundTag()));t.putInt("maxUses",o.getMaxUses());t.putInt("xp",o.getXp());t.putFloat("priceMultiplier",o.getPriceMultiplier());return t;
    }
    private static List<CompoundTag> ordinary(MerchantMenu m){return m.getOffers().stream().filter(o->VillageWayfinding.mapTarget(o.getResult())==null).map(NativeRecovery::stable).toList();}
    private static boolean retained(List<CompoundTag> before,List<CompoundTag> now){var rest=new ArrayList<>(now);for(var row:before)if(!rest.remove(row))return false;return true;}
    private static boolean marker(ServerLevel l,ItemStack item){
        var target=VillageWayfinding.mapTarget(item);if(target==null||!item.is(Items.FILLED_MAP))return false;
        var t=item.getTagElement(VillageWayfinding.MAP_TAG);var data=MapItem.getSavedData(item,l);
        if(t==null||!t.contains("anchor",Tag.TAG_LONG)||data==null||!data.dimension.equals(l.dimension())||!l.dimension().location().toString().equals(t.getString("dimension")))return false;
        var anchor=BlockPos.of(t.getLong("anchor"));var marks=item.getTag().getList("Decorations",Tag.TAG_COMPOUND);
        return marks.size()==1&&marks.getCompound(0).getDouble("x")==anchor.getX()&&marks.getCompound(0).getDouble("z")==anchor.getZ();
    }
    private static RowCount rows(ServerPlayer p,Session s,MerchantMenu m){
        int vanilla=0,vanillaMaps=0,mod=0,proof=0;
        for(var o:m.getOffers()){
            var item=o.getResult();var target=VillageWayfinding.mapTarget(item);
            if(target==null){vanilla++;if(item.is(Items.FILLED_MAP))vanillaMaps++;continue;}
            mod++;if(marker(p.serverLevel(),item))proof++;
            log("ACTUAL_MENU_MAP uid="+s.merchant().merchant().getUUID()+" menu="+m.containerId+" rowTarget="+target+" kind="+(VillageWayfinding.isSurvey(item)?"AREA":"ENTRANCE")
                +" storedMarkerMatches="+marker(p.serverLevel(),item)+" sellableNotProbed=true soldOut="+o.isOutOfStock()+" basePrice="+o.getBaseCostA()+" costB="+o.getCostB());
        }
        boolean kept=retained(s.ordinary(),ordinary(m));
        log((kept&&vanilla>0&&proof>0?"OBSERVED_BOTH_MENU_STOCK ":"OBSERVED_MENU_STATE ")+"firstRoot="+s.merchant().village().root()+" uuid="+s.merchant().merchant().getUUID()
            +" nativeTraderTier="+m.getTraderLevel()+" nativeTraderXp="+m.getTraderXp()+" vanillaRows="+vanilla+" vanillaExplorerMaps="+vanillaMaps
            +" realModRows="+mod+" proofRows="+proof+" originalStableRowsRetained="+kept+" guiScreenshotAndNaturalTravelStillIndependent=true");
        return new RowCount(vanilla,vanillaMaps,mod,proof);
    }
    @SubscribeEvent public static void menuOpen(PlayerContainerEvent.Open e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!player(p)||!(e.getContainer() instanceof MerchantMenu m))return;
        var click=CLICKED.remove(p);
        if(click==null||click.merchant().getTradingPlayer()!=p||p.serverLevel().getGameTime()-click.tick()>2)return;
        var s=new Session(click,m.containerId,ordinary(m),p.serverLevel().getGameTime(),m.getOffers().size());SESSIONS.put(p,s);rows(p,s,m);
    }
    @SubscribeEvent public static void trade(TradeWithVillagerEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!player(p))return;
        var s=SESSIONS.get(p);if(s==null||e.getAbstractVillager()!=s.merchant().merchant()||!(p.containerMenu instanceof MerchantMenu menu)||menu.containerId!=s.menu())return;
        var o=e.getMerchantOffer();if(marker(p.serverLevel(),o.getResult()))
            PURCHASE.put(p,new Pending(s.merchant(),o.getResult().copy(),p.tickCount));
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||!player(p)||p.tickCount%10!=0)return;
        var l=p.serverLevel();
        var f=FIRST.get(p);
        if(f==null){
            f=at(l,p.blockPosition(),true);
            if(f!=null){FIRST.put(p,f);log("FIRST_VILLAGE root="+f.root()+" structure="+f.id()+" firstActualEnteredPiece=true");}
        }else if(!LEFT.containsKey(p)&&!f.start().getBoundingBox().isInside(p.blockPosition())
            &&p.blockPosition().distSqr(new BlockPos(f.root().getMiddleBlockX(),p.getBlockY(),f.root().getMiddleBlockZ()))>256L*256L){
            LEFT.put(p,true);log("FIRST_VILLAGE_LEFT root="+f.root()+" laterVillageNotSubstituted=true");
        }
        var pending=PURCHASE.get(p);
        if(pending!=null){
            boolean kept=ItemStack.isSameItemSameTags(p.containerMenu.getCarried(),pending.item());
            for(int i=0;!kept&&i<p.getInventory().getContainerSize();i++)kept=ItemStack.isSameItemSameTags(p.getInventory().getItem(i),pending.item());
            if(kept){PURCHASE.remove(p);log("OBSERVED_NATIVE_CARTOGRAPHER_TRANSFER firstRoot="+pending.source().village().root()+" uuid="+pending.source().merchant().getUUID()
                +" actualItem="+pending.item().save(new CompoundTag())+" observedNativeStructureSpawn="+pending.source().structureSpawn()+" birthObservedThisSession="+pending.source().freshSpawn());}
            else if(p.tickCount-pending.tick()>40)PURCHASE.remove(p);
        }
        var s=SESSIONS.get(p);if(s==null)return;
        if(!(p.containerMenu instanceof MerchantMenu m)||m.containerId!=s.menu()||s.merchant().merchant().getTradingPlayer()!=p||l.getGameTime()-s.started()>2400){
            SESSIONS.remove(p);return;
        }
        if(m.getOffers().size()!=s.lastCount()||p.tickCount%200==0){rows(p,s,m);SESSIONS.put(p,new Session(s.merchant(),s.menu(),s.ordinary(),s.started(),m.getOffers().size()));}
    }
}

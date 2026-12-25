package dev.riftstrata.world.reshape;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;

/**
 * Bounded, detached reservation of actual native starts. The same native
 * spacing, frequency, host and first-valid weighted member are used. The
 * supplied shape, not a favorable terrain profile, determines the relation.
 * No live chunks, world tickets, writes, or alternate seed selection.
 */
public final class NativeStructureProtection {
    private NativeStructureProtection(){}
    public enum Verdict { CLEAR, CONFLICT, UNKNOWN }
    public record Start(Verdict verdict,List<BoundingBox> boxes) {
        public Start { boxes=List.copyOf(boxes); }
        public static Start empty(){return new Start(Verdict.CLEAR,List.of());}
        public static Start unknown(){return new Start(Verdict.UNKNOWN,List.of());}
    }
    public static List<StructureSet.StructureSelectionEntry> nativeMemberOrder(StructureSet set,long seed,ChunkPos root){
        var remaining=new ArrayList<>(set.structures());
        var order=new ArrayList<StructureSet.StructureSelectionEntry>();
        if(remaining.isEmpty()||remaining.size()>32)throw new IllegalArgumentException("native structure roster");
        if(remaining.size()==1){if(remaining.get(0).weight()<=0)throw new IllegalArgumentException("native weight");return List.copyOf(remaining);}
        int total=0;for(var e:remaining){int w=e.weight();if(w<=0||total>Integer.MAX_VALUE-w)throw new IllegalArgumentException("native weight");total+=w;}
        var draw=new WorldgenRandom(new LegacyRandomSource(0L));draw.setLargeFeatureSeed(seed,root.x,root.z);
        while(!remaining.isEmpty()){
            int selected=draw.nextInt(total),index=0;
            while((selected-=remaining.get(index).weight())>=0)index++;
            var e=remaining.remove(index);total-=e.weight();order.add(e);
        }
        return List.copyOf(order);
    }
    public static Survey begin(Structure.GenerationContext context){return new Survey(context);}
    public static Survey begin(Structure.GenerationContext context,ChunkGeneratorStructureState confined){return new Survey(context,confined);}
    public static final class Survey {
        private final Structure.GenerationContext c;
        private final ChunkGeneratorStructureState state;
        private final Map<Key,Start> starts=new HashMap<>();
        private record Key(ResourceLocation set,long root){}
        private int nativeAttempts;
        private Survey(Structure.GenerationContext c){
            this(c,ChunkGeneratorStructureState.createForNormal(c.randomState(),c.seed(),c.biomeSource(),
                    c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).asLookup()));
        }
        private Survey(Structure.GenerationContext c,ChunkGeneratorStructureState state){this.c=c;this.state=state;}
        public ChunkGeneratorStructureState state(){return state;}
        /** Explicit stock only. A mod or an altered unknown type cannot
         * recursively be guessed into absence by this helper. */
        private Start stock(StructureSet set,ChunkPos root){
            try{
                for(var entry:nativeMemberOrder(set,state.getLevelSeed(),root)){
                    var key=entry.structure().unwrapKey();
                    var other=entry.structure().value();
                    if(key.isEmpty()||!key.get().location().getNamespace().equals("minecraft")
                        ||!other.getClass().getName().startsWith("net.minecraft.world.level.levelgen.structure.structures."))return Start.unknown();
                    if(++nativeAttempts>96)return Start.unknown();
                    var start=other.generate(c.registryAccess(),c.chunkGenerator(),c.biomeSource(),c.randomState(),
                            c.structureTemplateManager(),c.seed(),root,0,c.heightAccessor(),other.biomes()::contains);
                    if(!start.isValid())continue; // only failure permits native fallback
                    var boxes=start.getPieces().stream().map(StructurePiece::getBoundingBox).toList();
                    return boxes.isEmpty()?Start.unknown():new Start(Verdict.CLEAR,boxes);
                }
                return Start.empty();
            }catch(RuntimeException unavailable){return Start.unknown();}
        }
        /** Explicit nearby roots only; native spread/stronghold positions are
         * the real source, with a bounded search even at mineshaft spacing 1. */
        private List<ChunkPos> roots(StructureSet set,BoundingBox bounds,int reach){
            if(reach<0||reach>16)throw new IllegalArgumentException("native reach");
            int loX=(bounds.minX()>>4)-reach,hiX=(bounds.maxX()>>4)+reach,
                loZ=(bounds.minZ()>>4)-reach,hiZ=(bounds.maxZ()>>4)+reach;
            var result=new ArrayList<ChunkPos>();
            var placement=set.placement();
            if(placement instanceof RandomSpreadStructurePlacement spread){
                int spacing=spread.spacing();if(spacing<=0)throw new IllegalArgumentException("native spacing");
                int x0=Math.floorDiv(loX,spacing),x1=Math.floorDiv(hiX,spacing),z0=Math.floorDiv(loZ,spacing),z1=Math.floorDiv(hiZ,spacing);
                if((long)(x1-x0+1)*(z1-z0+1)>4096)throw new IllegalArgumentException("native placement budget");
                for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                    var root=spread.getPotentialStructureChunk(state.getLevelSeed(),x*spacing,z*spacing);
                    if(root.x>=loX&&root.x<=hiX&&root.z>=loZ&&root.z<=hiZ&&placement.isStructureChunk(state,root.x,root.z))result.add(root);
                }
            }else if(placement instanceof ConcentricRingsStructurePlacement rings){
                var positions=state.getRingPositionsFor(rings);if(positions==null)return null;
                for(var root:positions)if(root.x>=loX&&root.x<=hiX&&root.z>=loZ&&root.z<=hiZ&&placement.isStructureChunk(state,root.x,root.z))result.add(root);
            }else return null;
            return List.copyOf(result);
        }
        public Verdict checkStock(String id,BoundingBox search,int reach,Function<BoundingBox,Verdict> relation){
            var key=new ResourceLocation(id);
            if(!key.getNamespace().equals("minecraft"))return Verdict.UNKNOWN;
            try{
                var set=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(key);
                if(set==null)return Verdict.UNKNOWN;
                if(set.structures().stream().noneMatch(e->c.biomeSource().possibleBiomes().stream().anyMatch(e.structure().value().biomes()::contains)))
                    return Verdict.CLEAR;
                var roots=roots(set,search,reach);if(roots==null)return Verdict.UNKNOWN;
                for(var root:roots){
                    var start=starts.computeIfAbsent(new Key(key,root.toLong()),ignored->stock(set,root));
                    if(start.verdict()!=Verdict.CLEAR)return start.verdict();
                    for(var box:start.boxes()){
                        var result=Objects.requireNonNull(relation.apply(box));
                        if(result!=Verdict.CLEAR)return result;
                    }
                }
                return Verdict.CLEAR;
            }catch(RuntimeException unavailable){return Verdict.UNKNOWN;}
        }
        public Verdict checkStock(String id,BoundingBox exact,int reach){
            return checkStock(id,exact,reach,box->exact.intersects(box)?Verdict.CONFLICT:Verdict.CLEAR);
        }
    }
}

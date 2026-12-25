package privateqa.structurecohort;

import dev.riftstrata.world.reshape.NativeStructureProtection;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** Test-only detached selector. Native host check uses the actual provider
 * with a deliberately false predicate, never a favorable terrain filter.
 * A caller must separately verify virgin Anvil slots and actual native
 * generation with ordinary player tickets at the frozen root. */
public final class FirstHostCohort {
    private FirstHostCohort(){}
    private static final long[] SEEDS={7105814753089342048L,5976480557733175271L,5189741696187694218L,8417549588219743953L,-8331096617781326846L,-3124860284662227210L};
    private static final int[][] CENTERS={{-10,11},{-12,2},{7,16},{-14,11},{-3,-4},{5,-11}};
    public static boolean seedMatches(int index,long seed){return index>=0&&index<SEEDS.length&&seed==SEEDS[index];}
    public enum Family {
        BADLANDS("wild_badlands_settlement","wild_badlands_settlement"),
        LOST("long_night_villages","long_night/lost_village"),
        COURT("ancient_waystations","ancient_waystation"),
        MINE("expansion_mine","expansion_mine"),
        WRECK("abyss_large_wrecks","abyss/large_wreck"),
        CITY("abyss_trench","abyss_trench"),
        CRIMSON("crimson_nest","crimson_nest"),
        FAR_RIFT("far_rift_collapsed_palace","far_rift/sites/collapsed_palace");
        public final ResourceLocation set,target;
        Family(String s,String t){set=new ResourceLocation("riftstrata",s);target=new ResourceLocation("riftstrata",t);}
    }
    public enum Outcome { NO_HOST, HOST_UNKNOWN, NATIVE_INVALID, OTHER_MEMBER, DETACHED_TARGET }
    public record Selection(Outcome outcome,ChunkPos root,StructureStart start,int examined) {}
    private enum Host { YES, NO, UNKNOWN }
    private static Host host(ServerLevel w,Structure member,ChunkPos q,Consumer<String> log){
        var chunks=w.getChunkSource();var g=chunks.getGenerator();
        var seen=new LinkedHashSet<Boolean>();
        var observed=new TreeSet<String>();
        var context=new Structure.GenerationContext(w.registryAccess(),g,g.getBiomeSource(),chunks.randomState(),
                w.getStructureManager(),w.getSeed(),q,w,holder->{
            seen.add(member.biomes().contains(holder));
            observed.add(holder.unwrapKey().map(k->k.location().toString()).orElse("<unbound>"));
            return false;
        });
        var plan=NativeStructureProtection.knownDirected(member,context,chunks.getGeneratorState());
        Host result=seen.size()!=1||observed.contains("<unbound>")||plan.verdict()!=NativeStructureProtection.Verdict.CLEAR||!plan.logical().isEmpty()
                ?Host.UNKNOWN:seen.contains(true)?Host.YES:Host.NO;
        log.accept("HOST root="+q.x+","+q.z+" holders="+observed+" members="+seen+" probe="+plan.verdict()+" result="+result);
        return result;
    }
    public static Selection select(ServerLevel w,Family family,int index,Consumer<String> log){
        if(!seedMatches(index,w.getSeed()))throw new IllegalArgumentException("fixed cohort");
        String dim=w.dimension().location().toString();
        if(!dim.equals(family==Family.FAR_RIFT?"riftstrata:far_rift":"minecraft:overworld"))throw new IllegalArgumentException("native dimension");
        var chunks=w.getChunkSource();var g=chunks.getGenerator();
        var structures=w.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Structure target=Objects.requireNonNull(structures.get(family.target));
        StructureSet set=Objects.requireNonNull(w.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(family.set));
        if(!(set.placement() instanceof RandomSpreadStructurePlacement spread)||set.structures().stream().noneMatch(e->e.structure().value()==target))
            throw new IllegalStateException("exact actual native set");
        var candidates=new LinkedHashSet<ChunkPos>();int spacing=spread.spacing();
        for(int d=0;d<=8;d++)for(int x=-d;x<=d;x++)for(int z=-d;z<=d;z++)if(Math.max(Math.abs(x),Math.abs(z))==d)
            candidates.add(spread.getPotentialStructureChunk(w.getSeed(),(CENTERS[index][0]+x)*spacing,(CENTERS[index][1]+z)*spacing));
        if(candidates.size()!=289)throw new IllegalStateException("exact predeclared 289 candidates");
        int examined=0;
        for(var q:candidates){
            examined++;
            if(chunks.getChunkNow(q.x,q.z)!=null)throw new IllegalStateException("candidate already FULL "+q);
            boolean placement=spread.isStructureChunk(chunks.getGeneratorState(),q.x,q.z);
            log.accept("CANDIDATE i="+examined+" root="+q.x+","+q.z+" placement="+placement);
            if(!placement)continue;
            Host h=host(w,target,q,log);
            if(chunks.getChunkNow(q.x,q.z)!=null)throw new IllegalStateException("host probe loaded target "+q);
            if(h==Host.UNKNOWN)return new Selection(Outcome.HOST_UNKNOWN,q,null,examined);
            if(h==Host.NO)continue;
            log.accept("FIRST_TARGET_HOST root="+q.x+","+q.z+" target="+family.target+" noReplacement=true");
            // Same actual member order as native ChunkGenerator. Do not
            // ignore another valid member or search a different root.
            for(var entry:NativeStructureProtection.nativeMemberOrder(set,w.getSeed(),q)){
                Structure member=entry.structure().value();
                var actual=member.generate(w.registryAccess(),g,g.getBiomeSource(),chunks.randomState(),w.getStructureManager(),w.getSeed(),q,0,w,member.biomes()::contains);
                log.accept("NATIVE_MEMBER root="+q.x+","+q.z+" id="+structures.getKey(member)+" valid="+actual.isValid());
                if(chunks.getChunkNow(q.x,q.z)!=null)throw new IllegalStateException("detached generation loaded target "+q);
                if(!actual.isValid())continue;
                if(!actual.getChunkPos().equals(q)||actual.getStructure()!=member)throw new IllegalStateException("detached native identity");
                return new Selection(member==target?Outcome.DETACHED_TARGET:Outcome.OTHER_MEMBER,q,actual,examined);
            }
            return new Selection(Outcome.NATIVE_INVALID,q,null,examined);
        }
        return new Selection(Outcome.NO_HOST,null,null,examined);
    }
}

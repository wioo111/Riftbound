package dev.riftstrata.world.farrift;

import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraftforge.event.RegisterCommandsEvent;

/** Opt-in scratch Forge-runner command, never registered or compiled into the production JAR. */
public final class SuspendedVillageNativeProbe {
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("suspendedvillagegates")
          .requires(s->s.hasPermission(4)).executes(c->probe(c.getSource().getLevel())));
    }

    public static int probe(ServerLevel l) {
        if(!l.dimension().location().equals(new ResourceLocation("riftstrata","far_rift"))||!l.players().isEmpty())
            throw new IllegalArgumentException("run in isolated unoccupied Far Rift only");
        long seed=l.getSeed();
        int[][] expected;
        if(seed==12001L)expected=new int[][]{{-34,-42},{-41,23},{4,-39},{4,5}};
        else if(seed==2029L)expected=new int[][]{{-40,-35},{-22,1},{0,-25},{4,17}};
        else if(seed==735L)expected=new int[][]{{-31,-30},{-36,1},{4,-37},{14,19}};
        else throw new IllegalArgumentException("seed outside preregistered cohort");
        var cs=l.getChunkSource();
        var g=cs.getGenerator();
        var ra=l.registryAccess();
        var v=(SuspendedVillageStructure)ra.registryOrThrow(Registries.STRUCTURE).get(SuspendedVillageStructure.VILLAGE);
        var set=ra.registryOrThrow(Registries.STRUCTURE_SET).get(new ResourceLocation("riftstrata","far_rift_suspended_village"));
        if(v==null||set==null||!(set.placement() instanceof RandomSpreadStructurePlacement p)
            ||p.spacing()!=42||p.separation()!=18) throw new IllegalStateException("unexpected village registry");
        int n=0;
        for(int x:new int[]{-1,0})for(int z:new int[]{-1,0}){
            var cp=p.getPotentialStructureChunk(seed,x*42,z*42);
            if(!cp.equals(new ChunkPos(expected[n][0],expected[n][1])))throw new IllegalStateException("cohort drift");
            boolean eligible=p.isStructureChunk(cs.getGeneratorState(),cp.x,cp.z);
            var c=new Structure.GenerationContext(ra,g,g.getBiomeSource(),cs.randomState(),
                l.getStructureManager(),seed,cp,l,v.biomes()::contains);
            var root=v.findGenerationPoint(c);
            System.out.println("SV_QA|seed="+seed+"|cell="+x+","+z+"|candidate="+cp+"|placement="+eligible
                +"|admitted="+root.isPresent()+"|native_stub="+root.map(s->s.position().toString()).orElse("NONE"));
            n++;
        }
        System.out.println("SV_QA_END|seed="+seed+"|count="+n);
        return n;
    }
}

package dev.riftstrata.world.wildlife;
import dev.riftstrata.world.ancient.CopperSentinel;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Existing, generated library wall fixtures only. Never searches for a new ruin or modifies a block. */
final class WatchmanRoute extends Goal {
    private static final ResourceLocation LIBRARY=new ResourceLocation("riftstrata","shallow_library");
    private final LamplessWatchman mob;
    private Lamp chosen;
    private int nextLamp,chosenIndex;
    private long next,deadline,resume,yieldCooldown,attemptAt;
    private int phase;
    private record Lamp(BlockPos lamp,BlockPos hook,BlockPos stand,Direction face){}
    WatchmanRoute(LamplessWatchman mob){this.mob=mob;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
    private static PoolElementStructurePiece pieceAt(StructureStart start,BlockPos p){
        if(start==null||!start.isValid()||start.getPieces().size()>8)return null;
        for(var raw:start.getPieces())if(raw instanceof PoolElementStructurePiece piece && piece.getBoundingBox().isInside(p))return piece;
        return null;
    }
    private static PoolElementStructurePiece library(ServerLevel level,BlockPos p){
        var source=level.getChunkSource();var local=source.getChunkNow(p.getX()>>4,p.getZ()>>4);
        if(local==null)return null;
        var structure=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(LIBRARY);
        if(structure==null)return null;
        var piece=pieceAt(local.getStartForStructure(structure),p);
        if(piece!=null)return piece;
        var refs=local.getReferencesForStructure(structure);
        if(refs.size()>8)return null;
        for(var it=refs.iterator();it.hasNext();){
            long ref=it.nextLong();var start=source.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
            if(start!=null && (piece=pieceAt(start.getStartForStructure(structure),p))!=null)return piece;
        }
        return null;
    }
    private static BlockPos at(PoolElementStructurePiece piece,int x,int y,int z){
        return piece.getPosition().offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,piece.getRotation(),BlockPos.ZERO));
    }
    private static List<Lamp> lamps(PoolElementStructurePiece piece){
        Direction dir=piece.getRotation().rotate(Direction.EAST);
        return List.of(new Lamp(at(piece,18,2,4),at(piece,17,4,4),at(piece,17,1,4),dir),
                new Lamp(at(piece,18,2,9),at(piece,17,4,9),at(piece,17,1,9),dir));
    }
    private static boolean floor(ServerLevel level,BlockPos p){
        return level.hasChunkAt(p) && level.getBlockState(p).getCollisionShape(level,p).isEmpty()
            && level.getBlockState(p.above()).getCollisionShape(level,p.above()).isEmpty()
            && level.getFluidState(p).isEmpty() && level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP);
    }
    private boolean valid(ServerLevel level,Lamp l){
        if(l==null||!level.hasChunkAt(l.lamp)||!level.hasChunkAt(l.hook)||!floor(level,l.stand))return false;
        var lamp=level.getBlockState(l.lamp);var hook=level.getBlockState(l.hook);
        return lamp.is(Blocks.REDSTONE_LAMP)&&!lamp.getValue(BlockStateProperties.LIT)
                && hook.is(Blocks.CHAIN)&&hook.getValue(BlockStateProperties.AXIS)==l.face.getAxis();
    }
    private boolean path(ServerLevel l,BlockPos destination,double speed){
        if(!floor(l,destination))return false;
        if(mob.distanceToSqr(Vec3.atBottomCenterOf(destination))<=.52)return true;
        Path p=mob.getNavigation().createPath(destination,0);
        if(p==null||!p.canReach()||p.getNodeCount()>25)return false;
        for(int i=0;i<p.getNodeCount();i++){var node=p.getNode(i);if(!l.hasChunkAt(new BlockPos(node.x,node.y,node.z)))return false;}
        return mob.getNavigation().moveTo(p,speed);
    }
    @Override public boolean canUse(){
        if(!(mob.level() instanceof ServerLevel level)||mob.getTarget()!=null||!mob.onGround()||mob.isInWater()
                ||level.getGameTime()<next||mob.hurtTime>0)return false;
        next=level.getGameTime()+75;
        var piece=library(level,mob.blockPosition());if(piece==null)return false;
        var lamps=lamps(piece);
        for(int i=0;i<2;i++){
            int index=(nextLamp+i)%2;Lamp l=lamps.get(index);
            if(!valid(level,l)||mob.distanceToSqr(Vec3.atBottomCenterOf(l.stand))>144)continue;
            chosen=l;chosenIndex=index;
            return true;
        }
        return false;
    }
    @Override public boolean canContinueToUse(){return chosen!=null&&mob.getTarget()==null&&mob.isAlive()&&mob.hurtTime==0&&!mob.isInWater();}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void start(){
        phase=0;mob.routePose(0);deadline=mob.level().getGameTime()+120;
        if(!(mob.level() instanceof ServerLevel l)||!path(l,chosen.stand,.79)){chosen=null;nextLamp=(chosenIndex+1)%2;}
    }
    @Override public void stop(){
        mob.getNavigation().stop();mob.routePose(0);phase=0;chosen=null;next=mob.level().getGameTime()+35;
    }
    private void lookAtLamp(){
        Vec3 delta=Vec3.atCenterOf(chosen.lamp).subtract(mob.position());
        float wanted=(float)(Math.atan2(delta.z,delta.x)*180/Math.PI)-90;
        float yaw=net.minecraft.util.Mth.approachDegrees(mob.yBodyRot,wanted,13f);
        mob.setYRot(yaw);mob.yBodyRot=yaw;
        mob.getLookControl().setLookAt(chosen.lamp.getX()+.5,chosen.lamp.getY()+.5,chosen.lamp.getZ()+.5,35,35);
    }
    private void atLamp(ServerLevel level,String cue,float volume){
        Vec3 p=Vec3.atCenterOf(chosen.lamp);
        level.playSound(null,p.x,p.y,p.z,mob.creatureSound(cue),SoundSource.HOSTILE,volume,.95f+mob.getRandom().nextFloat()*.1f);
    }
    private CopperSentinel copperAhead(ServerLevel level){
        Vec3 travel=Vec3.atBottomCenterOf(chosen.stand).subtract(mob.position()).multiply(1,0,1);
        if(travel.lengthSqr()<.1)return null;long now=level.getGameTime();
        for(var c:level.getEntitiesOfClass(CopperSentinel.class,mob.getBoundingBox().inflate(2.4,.7,2.4),
            e->e.isAlive()&&e.getTarget()==null&&(e.isPatrolling()||e.lastMechanicalStep()!=Long.MIN_VALUE&&now-e.lastMechanicalStep()<=20))){
            Vec3 d=c.position().subtract(mob.position()).multiply(1,0,1);
            if(d.lengthSqr()<5.76 && d.lengthSqr()>.02 && travel.normalize().dot(d.normalize())>.35 && mob.hasLineOfSight(c))return c;
        }
        return null;
    }
    private boolean sidestep(ServerLevel level,CopperSentinel c){
        Vec3 travel=Vec3.atBottomCenterOf(chosen.stand).subtract(mob.position()).multiply(1,0,1).normalize();
        Vec3 side=new Vec3(-travel.z,0,travel.x);
        for(int sign:new int[]{1,-1}){
            BlockPos p=BlockPos.containing(mob.position().add(side.scale(sign*1.3)));
            if(p.equals(mob.blockPosition())||!floor(level,p)||c.distanceToSqr(Vec3.atBottomCenterOf(p))<1.5)continue;
            if(path(level,p,.68))return true;
        }
        return false;
    }
    @Override public void tick(){
        if(!(mob.level() instanceof ServerLevel level)||!valid(level,chosen)){chosen=null;nextLamp=(chosenIndex+1)%2;return;}
        long now=level.getGameTime();
        if(phase==0){
            if(now>=deadline){chosen=null;nextLamp=(chosenIndex+1)%2;return;}
            if(mob.distanceToSqr(Vec3.atBottomCenterOf(chosen.stand))<=.52){
                mob.getNavigation().stop();mob.routePose(1);phase=1;deadline=now+14;
                lookAtLamp();
                atLamp(level,"clink",.42f);return;
            }
            if(now>=yieldCooldown && now%5==0 && copperAhead(level)!=null){
                mob.getNavigation().stop();mob.routePose(4);phase=4;resume=now+20;yieldCooldown=now+80;
                return;
            }
            if(mob.getNavigation().isDone()&&!path(level,chosen.stand,.79)){chosen=null;nextLamp=(chosenIndex+1)%2;}
        }else if(phase==4){
            if(now<resume)return;
            var copper=copperAhead(level);
            if(copper!=null && sidestep(level,copper)){phase=5;resume=now+24;mob.routePose(0);return;}
            phase=0;mob.routePose(0);deadline=now+100;
            if(!path(level,chosen.stand,.79))chosen=null;
        }else if(phase==5){
            if(now>=resume||mob.getNavigation().isDone()){
                phase=0;deadline=now+100;
                if(!path(level,chosen.stand,.79))chosen=null;
            }
        }else{
            if(mob.distanceToSqr(Vec3.atBottomCenterOf(chosen.stand))>.90){
                mob.routePose(0);mob.getNavigation().stop();
                chosen=null;nextLamp=chosenIndex;attemptAt=0;return;
            }
            lookAtLamp();
            if(phase==1 && now>=deadline){
                phase=2;mob.routePose(2);deadline=now+58;attemptAt=now+7;
            }else if(phase==2 && attemptAt>0 && now>=attemptAt){
                attemptAt=0;atLamp(level,"failure",.55f);
                Vec3 p=Vec3.atCenterOf(chosen.lamp).subtract(Vec3.atLowerCornerOf(chosen.face.getNormal()).scale(.56));
                level.sendParticles(ParticleTypes.SMOKE,p.x,p.y,p.z,2,.06,.05,.06,.004);
            }else if(phase==2 && now>=deadline){
                phase=3;mob.routePose(3);deadline=now+14;atLamp(level,"clink",.28f);
            }else if(phase==3 && now>=deadline){chosen=null;nextLamp=(chosenIndex+1)%2;}
        }
    }
}

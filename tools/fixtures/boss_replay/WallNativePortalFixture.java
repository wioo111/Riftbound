package dev.riftstrata.wall;

import java.util.UUID;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("riftstrata")
@PrefixGameTestTemplate(false)
public final class WallNativePortalFixture {
    static final String TEMPLATE="polish_synthetic_empty";
    static final ResourceKey<Level> SOURCE=Level.NETHER;
    static final BlockPos CONTACT=new BlockPos(20,112,4), EXIT=new BlockPos(160,112,32);

    private static final TicketType<UUID> FIXTURE_ACTIVE=TicketType.create("riftstrata_wall_fixture_only",
        Comparator.<UUID>naturalOrder(),400);
    private record Site(ServerLevel level,BlockPos pos) {}
    private record Hold(Site site,ChunkPos chunk,UUID ticket) {
        Hold(Site site) { this(site,new ChunkPos(site.pos()),UUID.randomUUID()); }
        void open() { site.level().getChunkSource().addRegionTicket(FIXTURE_ACTIVE,chunk,2,ticket); }
        void close() { site.level().getChunkSource().removeRegionTicket(FIXTURE_ACTIVE,chunk,2,ticket); }
        boolean ready() {
            return site.level().getChunkSource().getChunkNow(chunk.x,chunk.z)!=null
                && site.level().isPositionEntityTicking(site.pos());
        }
    }
    private static void inTrackedChunks(GameTestHelper h,Runnable caseBody,Site... sites) {
        var owned=new ArrayList<Hold>();
        try {
            for (Site site:sites) {
                var hold=new Hold(site); hold.open(); owned.add(hold);
            }
            awaitTracked(h,owned,caseBody,160);
        } catch (RuntimeException err) {
            owned.forEach(Hold::close); throw err;
        }
    }
    private static void awaitTracked(GameTestHelper h,ArrayList<Hold> owned,Runnable caseBody,int ticks) {
        if (owned.stream().allMatch(Hold::ready)) {
            try { caseBody.run(); } finally { owned.forEach(Hold::close); }
        } else if (ticks<=0) {
            owned.forEach(Hold::close);
            h.fail("fixture dimension did not reach FULL and EntityTicking with the owned ticket");
        } else {
            h.runAfterDelay(1,()->awaitTracked(h,owned,caseBody,ticks-1));
        }
    }

    private static ServerLevel world(GameTestHelper h, ResourceKey<Level> key) {
        var level=h.getLevel().getServer().getLevel(key);
        h.assertTrue(level!=null,"required native ServerLevel missing: "+key.location());
        return level;
    }
    private static WallOfFlesh spawn(GameTestHelper h,ServerLevel level,BlockPos pos,boolean managed) {
        // Administrative test staging only, in a real registered target dimension.
        h.assertTrue(level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null,
            "fixture source chunk is not FULL");
        h.assertTrue(level.isPositionEntityTicking(pos),"fixture source chunk not EntityTicking");
        var w=WallContent.WALL.get().create(level);
        h.assertTrue(w!=null,"could not create registered WallOfFlesh");
        w.moveTo(pos.getX()+.5,pos.getY()+.2,pos.getZ()+.5,0,0);
        w.setNoAi(true); w.setNoGravity(true);
        w.noPhysics=true;
        if(managed) w.commitLane(net.minecraft.core.Direction.EAST,UUID.randomUUID());
        h.assertTrue(level.addFreshEntity(w),"entity not added in real dimension");
        h.assertTrue(w.isAddedToWorld(),"Forge did not mark source entity as added");
        h.assertTrue(w.isAlive(),"source entity is not alive; health="+w.getHealth());
        h.assertTrue(level.getEntity(w.getUUID())==w,"real source UUID absent from ServerLevel after registration");
        h.assertTrue(w.saveWithoutId(new CompoundTag()).hasUUID("WallOwner")==managed,"binding not applied");
        return w;
    }
    private static void discard(ServerLevel level, UUID id) {
        if (level.getEntity(id)!=null) level.getEntity(id).discard();
    }

    private static void portalFrame(GameTestHelper h,ServerLevel l,BlockPos p) {
        var interior=Blocks.NETHER_PORTAL.defaultBlockState().setValue(
            net.minecraft.world.level.block.NetherPortalBlock.AXIS,net.minecraft.core.Direction.Axis.X);
        // Vanilla two-by-three interior surrounded by an obsidian rectangle.
        for(int x=-1;x<=2;x++)for(int y=-1;y<=3;y++){
            var at=p.offset(x,y,0);
            h.assertTrue(!l.isOutsideBuildHeight(at),"portal frame is outside the world's build bounds");
            boolean edge=x==-1||x==2||y==-1||y==3;
            if(edge&& !l.getBlockState(at).is(Blocks.OBSIDIAN))
                h.assertTrue(l.setBlock(at,Blocks.OBSIDIAN.defaultBlockState(),3),"native portal frame placement rejected");
        }
        for(int x=0;x<=1;x++)for(int y=0;y<=2;y++){
            var at=p.offset(x,y,0);
            if(l.getBlockState(at)!=interior)h.assertTrue(l.setBlock(at,interior,18),"native portal interior placement rejected");
        }
        for(int x=0;x<=1;x++)for(int y=0;y<=2;y++)
            h.assertTrue(l.getBlockState(p.offset(x,y,0))==interior,"native portal interior not installed");
    }

    private static void touch(GameTestHelper h,ServerLevel src,Entity entity) {
        var portal=src.getBlockState(CONTACT);
        h.assertTrue(src.dimension().equals(Level.NETHER)&&entity.level()==src&&!entity.isOnPortalCooldown()
            &&portal.is(Blocks.NETHER_PORTAL),"ordinary source portal, dimension or cooldown precondition failed");
        h.assertTrue(Shapes.joinIsNotEmpty(Shapes.create(entity.getBoundingBox().move(-CONTACT.getX(),-CONTACT.getY(),-CONTACT.getZ())),
            portal.getShape(src,CONTACT),BooleanOp.AND),"source entity did not intersect the portal");
        // Real block collision calls canChangeDimensions and then handleInsidePortal.
        // The engine processes the contact on normal entity ticks; we never call changeDimension here.
        portal.entityInside(src,CONTACT,entity);
    }

    private static void waitAcross(GameTestHelper h,ServerLevel src,ServerLevel dst,Entity e,int ticks,Runnable after) {
        if(dst.getEntity(e.getUUID())!=null && src.getEntity(e.getUUID())==null && e.isRemoved()){
            after.run();
        }else if(ticks<=0){
            h.fail("ordinary positive control never arrived at the real Overworld portal: "+e.getType());
        }else{
            h.runAfterDelay(1,()->waitAcross(h,src,dst,e,ticks-1,after));
        }
    }
    private static void clean(ServerLevel src,ServerLevel dst,UUID id){discard(src,id);discard(dst,id);}

    @GameTest(template=TEMPLATE,timeoutTicks=380)
    public static void ordinaryNetherPortalKeepsOnlyEncounterWall(GameTestHelper h) {
        var src=world(h,SOURCE);var dst=world(h,Level.OVERWORLD);
        // Bounded owned tickets are scoped to setup. Source crossing still uses normal
        // game tick/portal tickets; extend the setup tickets through the observation loop below.
        var holds=new Site[]{new Site(src,CONTACT),new Site(dst,EXIT)};
        var owned=new java.util.ArrayList<Hold>();
        for(Site site:holds){var item=new Hold(site);item.open();owned.add(item);}
        waitForPortalChunks(h,src,dst,owned,160);
    }
    private static void waitForPortalChunks(GameTestHelper h,ServerLevel src,ServerLevel dst,
        java.util.ArrayList<Hold> owned,int ticks){
        if(owned.stream().allMatch(Hold::ready)){startGateCheck(h,src,dst,owned);return;}
        if(ticks<=0){owned.forEach(Hold::close);h.fail("fixture portal chunks did not reach FULL/EntityTicking");return;}
        h.runAfterDelay(1,()->waitForPortalChunks(h,src,dst,owned,ticks-1));
    }
    private static void startGateCheck(GameTestHelper h,ServerLevel src,ServerLevel dst,
        java.util.ArrayList<Hold> owned) {
        portalFrame(h,src,CONTACT);portalFrame(h,dst,EXIT);
        var pig=EntityType.PIG.create(src);
        h.assertTrue(pig!=null,"vanilla positive pig not created");
        pig.moveTo(CONTACT.getX()+.5,CONTACT.getY()+.2,CONTACT.getZ()+.5,0,0);
        pig.setNoAi(true);pig.setNoGravity(true);pig.noPhysics=true;
        h.assertTrue(src.addFreshEntity(pig)&&src.getEntity(pig.getUUID())==pig,
            "native positive pig not tracked");
        touch(h,src,pig);
        waitAcross(h,src,dst,pig,40,()->{
            h.assertTrue(dst.getEntity(pig.getUUID()) instanceof Pig,"positive pig was not copied with the same UUID");
            clean(src,dst,pig.getUUID());
            var unowned=spawn(h,src,CONTACT,false);
            touch(h,src,unowned);
            waitAcross(h,src,dst,unowned,40,()->{
                h.assertTrue(dst.getEntity(unowned.getUUID()) instanceof WallOfFlesh,
                    "unowned wall was not copied with the same UUID");
                clean(src,dst,unowned.getUUID());
                var ownedWall=spawn(h,src,CONTACT,true);
                var nbt=ownedWall.saveWithoutId(new CompoundTag());
                var id=ownedWall.getUUID();var owner=nbt.getUUID("WallOwner");
                ownedWall.discard();
                var restored=WallContent.WALL.get().create(src);
                h.assertTrue(restored!=null,"could not restore registered encounter wall");
                restored.load(nbt);restored.setNoAi(true);restored.setNoGravity(true);restored.noPhysics=true;
                h.assertTrue(restored.getUUID().equals(id)&&restored.saveWithoutId(new CompoundTag()).getUUID("WallOwner").equals(owner),
                    "round trip lost encounter owner or entity UUID");
                h.assertTrue(src.addFreshEntity(restored)&&src.getEntity(id)==restored,"restored owned entity untracked");
                touch(h,src,restored);
                h.runAfterDelay(30,()->{
                    try{
                        if(dst.getEntity(id) instanceof WallOfFlesh)
                            h.fail("old wall escaped via native Nether portal: actual Overworld copy exists");
                        h.assertTrue(src.getEntity(id)==restored&&dst.getEntity(id)==null&&!restored.isRemoved(),
                            "owned wall was not retained in the Nether");
                    }finally{
                        clean(src,dst,id);owned.forEach(Hold::close);
                    }
                    h.succeed();
                });
            });
        });
    }
}

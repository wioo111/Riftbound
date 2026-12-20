package dev.riftstrata.wall;

import java.util.UUID;
import java.util.Comparator;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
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
        w.moveTo(pos.getX()+.5,pos.getY()+3.2,pos.getZ()+.5,0,0);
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

    private static void place(Entity entity) {
        entity.moveTo(CONTACT.getX()+.5,CONTACT.getY()+.2,CONTACT.getZ()+.5,0,0);
    }

    @GameTest(template=TEMPLATE,timeoutTicks=380)
    public static void ordinaryNetherPortalKeepsOnlyEncounterWall(GameTestHelper h) {
        var probe=new Observation(h, world(h,SOURCE), world(h,Level.OVERWORLD));
        probe.start();
    }

    private static final class Observation {
        final GameTestHelper h;
        final ServerLevel src,dst;
        final ArrayList<Hold> tickets=new ArrayList<>();
        final ArrayList<UUID> ids=new ArrayList<>();
        boolean closed;

        Observation(GameTestHelper h,ServerLevel src,ServerLevel dst) { this.h=h;this.src=src;this.dst=dst; }

        void start() {
            guarded(()->{
                for (Site site : new Site[]{new Site(src,CONTACT),new Site(dst,EXIT)}) {
                    var hold=new Hold(site);
                    tickets.add(hold);
                    hold.open();
                }
                // Two controlled coordinates only. In the cold R2 world both 5x5
                // neighborhoods stopped at proto-chunk SPAWN without promotion.
                for (Hold hold : tickets) {
                    var site=hold.site();
                    ChunkPos at=hold.chunk();
                    var initial=site.level().getChunkSource().getChunk(at.x,at.z,ChunkStatus.SPAWN,false);
                    var full=site.level().getChunkSource().getChunk(at.x,at.z,ChunkStatus.FULL,true);
                    String dim=site.level().dimension().location().toString();
                    System.out.println("WALL_PORTAL_CHUNK dimension="+dim+" x="+at.x+" z="+at.z+
                        " before="+(initial==null?"null":initial.getStatus())+
                        " after="+(full==null?"null":full.getStatus())+
                        " LevelChunk="+(full instanceof LevelChunk)+
                        " entityTicking="+site.level().isPositionEntityTicking(site.pos()));
                    h.assertTrue(full instanceof LevelChunk && full.getStatus()==ChunkStatus.FULL,
                        "controlled synchronous FULL failed at "+dim+"/"+at);
                }
                ready(160);
            });
        }

        void guarded(Runnable work) {
            if (closed) return;
            try {
                // In a test-only empty world, keep vanilla's dimension tick loop awake.
                // This does not call entity.tick() or change the production portal.
                src.resetEmptyTime();
                dst.resetEmptyTime();
                work.run();
            } catch (RuntimeException | AssertionError err) {
                close();
                throw err;
            }
        }

        void later(Runnable work) { h.runAfterDelay(1,()->guarded(work)); }

        void close() {
            if (closed) return;
            closed=true;
            try {
                for(UUID id:ids) { discard(src,id);discard(dst,id); }
            } finally {
                for(Hold hold:tickets) hold.close();
            }
        }

        void ready(int ticks) {
            if(!tickets.stream().allMatch(Hold::ready)) {
                if(ticks<=0) {
                    for(Hold hold : tickets) {
                        var site=hold.site();var pos=hold.chunk();
                        System.out.println("WALL_PORTAL_CHUNK_TIMEOUT dimension="+site.level().dimension().location()+
                            " x="+pos.x+" z="+pos.z+" levelChunkPresent="+
                            (site.level().getChunkSource().getChunkNow(pos.x,pos.z)!=null)+
                            " entityTicking="+site.level().isPositionEntityTicking(site.pos()));
                    }
                    h.fail("fixture portal chunks did not reach FULL/EntityTicking");
                    return;
                }
                later(()->ready(ticks-1));
                return;
            }
            portalFrame(h,src,CONTACT);portalFrame(h,dst,EXIT);
            var pig=EntityType.PIG.create(src);
            h.assertTrue(pig!=null,"vanilla positive pig not created");
            ids.add(pig.getUUID());
            pig.moveTo(CONTACT.getX()+.5,CONTACT.getY()+3.2,CONTACT.getZ()+.5,0,0);pig.setNoAi(true);pig.setNoGravity(true);pig.noPhysics=true;
            h.assertTrue(src.addFreshEntity(pig)&&src.getEntity(pig.getUUID())==pig,"native positive pig not tracked");
            arm(pig, "vanilla-pig", 0);
        }

        void arm(Entity e,String label,int stage) {
            warmup(e,label,stage,e.tickCount,12);
        }

        void warmup(Entity e,String label,int stage,int initial,int ticks) {
            UUID id=e.getUUID();
            h.assertTrue(src.getEntity(id)==e && dst.getEntity(id)==null && !e.isRemoved(),
                "source UUID moved or disappeared before the manual contact: "+label);
            if (e.tickCount-initial<2) {
                h.assertTrue(ticks>0,"native source tick precondition failed: "+label+", initial="+initial+", current="+e.tickCount);
                later(()->warmup(e,label,stage,initial,ticks-1));
                return;
            }
            place(e);
            int before=e.tickCount;
            long touched=src.getGameTime();
            int cooldown=cooldown(e);
            h.assertTrue(cooldown==0 && !e.isOnPortalCooldown(),"native cooldown positive before contact: "+label);
            touch(h,src,e);
            System.out.println("WALL_PORTAL_CONTACT case="+label+" id="+id+" sourceTime="+touched+
                " entityTicks="+before+" cooldownBefore="+cooldown+" cooldownImmediate="+cooldown(e));
            later(()->observe(e,label,stage,before,touched,40));
        }

        void observe(Entity e,String label,int stage,int before,long touched,int ticks) {
            UUID id=e.getUUID();
            Entity copy=dst.getEntity(id);
            if(copy!=null) {
                h.assertTrue(src.getEntity(id)==null && e.isRemoved() && copy!=e && copy.getType()==e.getType(),
                    "expected exactly one destination copy and no live source UUID: "+label);
                System.out.println("WALL_PORTAL_ARRIVAL case="+label+" id="+id+
                    " elapsedTicks="+(src.getGameTime()-touched)+" sourceEntityTicks="+(e.tickCount-before)+
                    " destinationCooldown="+cooldown(copy));
                if(stage==2) {
                    h.fail("old wall escaped via native Nether portal: actual Overworld copy exists, origin absent");
                    return;
                }
                discard(dst,id);
                if(stage==0) {
                    var free=spawn(h,src,CONTACT,false);
                    ids.add(free.getUUID());
                    arm(free,"unowned-wall",1);
                } else {
                    stageManaged();
                }
                return;
            }
            if(stage==2 && src.getGameTime()-touched>=30) {
                int advanced=e.tickCount-before;
                h.assertTrue(src.getEntity(id)==e && !e.isRemoved() && advanced>=2 && cooldown(e)==0 && !e.isOnPortalCooldown(),
                    "owned entity was absent, not natively ticking, or adopted portal cooldown: delta="+advanced);
                System.out.println("WALL_PORTAL_RETAINED case="+label+" id="+id+
                    " elapsedTicks="+(src.getGameTime()-touched)+" entityTickDelta="+advanced+" cooldown="+cooldown(e));
                close();
                h.succeed();
                return;
            }
            h.assertTrue(ticks>0,"native portal outcome not observed in the tick window: "+label);
            later(()->observe(e,label,stage,before,touched,ticks-1));
        }

        void stageManaged() {
            var original=spawn(h,src,CONTACT,true);
            var nbt=original.saveWithoutId(new CompoundTag());
            var id=original.getUUID();var owner=nbt.getUUID("WallOwner");
            ids.add(id);
            original.discard();
            var restored=WallContent.WALL.get().create(src);
            h.assertTrue(restored!=null,"could not restore registered encounter wall");
            restored.load(nbt);restored.setNoAi(true);restored.setNoGravity(true);restored.noPhysics=true;
            // Warm-up happens clear of the source portal, especially in the old arm.
            restored.moveTo(CONTACT.getX()+.5,CONTACT.getY()+3.2,CONTACT.getZ()+.5,0,0);
            h.assertTrue(restored.getUUID().equals(id)&&restored.saveWithoutId(new CompoundTag()).getUUID("WallOwner").equals(owner),
                "round trip lost encounter owner or entity UUID");
            h.assertTrue(src.addFreshEntity(restored)&&src.getEntity(id)==restored,"restored owned entity untracked");
            arm(restored,"restored-owned-wall",2);
        }

        static int cooldown(Entity e) { return e.saveWithoutId(new CompoundTag()).getInt("PortalCooldown"); }
    }
}

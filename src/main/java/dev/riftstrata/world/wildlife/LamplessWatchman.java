package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import java.util.function.BiConsumer;
import dev.riftstrata.world.stealth.InvestigateSoundGoal;
import dev.riftstrata.world.stealth.SoundMemory;
import dev.riftstrata.world.stealth.LoadedDynamicListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class LamplessWatchman extends WildMonster {
    private final SoundMemory memory = new SoundMemory(this, SoundMemory.Category.LIGHT);
    private final SoundMemory bellMemory = new SoundMemory(this,SoundMemory.Category.BELL);
    private final LoadedDynamicListener<SoundMemory> bellEars = new LoadedDynamicListener<>(bellMemory);
    private final LoadedDynamicListener<SoundMemory> ears = new LoadedDynamicListener<>(memory);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> ROUTE_POSE =
            net.minecraft.network.syncher.SynchedEntityData.defineId(LamplessWatchman.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final RawAnimation RAISE = RawAnimation.begin().thenPlayAndHold("raise_lamp");
    private static final RawAnimation WAIT = RawAnimation.begin().thenLoop("wait_lamp");
    private static final RawAnimation LOWER = RawAnimation.begin().thenPlayAndHold("lower_lamp");
    private static final RawAnimation YIELD = RawAnimation.begin().thenLoop("yield");
    void routePose(int pose){entityData.set(ROUTE_POSE,pose);}
    public int routePose(){return entityData.get(ROUTE_POSE);}
    public int textureVariant(){return Math.floorMod(getUUID().hashCode(),3);}
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(ROUTE_POSE,0);}
    @Override RawAnimation movementAnimation(boolean moving){
        return switch(routePose()){case 1->RAISE;case 2->WAIT;case 3->LOWER;case 4->YIELD;default->super.movementAnimation(moving);};
    }
    public LamplessWatchman(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        goalSelector.addGoal(1,new Goal(){
            private long handled=-1,until;
            {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
            @Override public boolean canUse(){
                var lead=bellMemory.current(level().getGameTime());
                return getTarget()==null&&lead!=null&&lead.time()!=handled;
            }
            @Override public boolean canContinueToUse(){return getTarget()==null&&level().getGameTime()<until;}
            @Override public void start(){
                var lead=bellMemory.current(level().getGameTime());
                if(lead==null)return;
                handled=lead.time();until=level().getGameTime()+40;
                getNavigation().stop();routePose(4);
                getLookControl().setLookAt(lead.origin().x,lead.origin().y,lead.origin().z,40,30);
                cue("alert",.55f);triggerAnim("body","listen");
            }
            @Override public void stop(){routePose(0);stopTriggeredAnimation("body","listen");}
        });
        goalSelector.addGoal(4,new WatchmanRoute(this));
        goalSelector.addGoal(3, new InvestigateSoundGoal(this, memory, .87, phase -> {
            if (phase == InvestigateSoundGoal.Phase.LISTEN) { cue("alert", .65F); triggerAnim("body", "listen"); }
        }));
    }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(24, .23, 6, 9); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); addMelee(); }
    @Override public void tick(){
        super.tick();
        if(level() instanceof ServerLevel server){
            if(ears!=null)ears.refresh(server);
            if(bellEars!=null)bellEars.refresh(server);
        }
    }
    @Override public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> change) {
        if (level() instanceof ServerLevel server){if(ears!=null)change.accept(ears,server);if(bellEars!=null)change.accept(bellEars,server);}
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if(routePose()==0 && getDeltaMovement().horizontalDistanceSqr()>.003 && tickCount%28==0)cue("clink",.28f);
        if ((tickCount + getId()) % 5 == 0 && getTarget() != null && !hasLineOfSight(getTarget())) {
            setTarget(null); getNavigation().stop();
        }
    }
}

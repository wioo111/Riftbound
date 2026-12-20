package dev.riftstrata.combat;


import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.function.Consumer;

/** Single-target server simulation. Movement and contact are integrated on the logical server. */
public final class AerialPursuit {
    public record Tuning(double approach,double radius,double speed,double overrun,double substep,
                         int windup,int lock,int brake,int reposition,int recovery,int passes,float damage) {
        public Tuning {
            if (!(approach>0 && radius>0 && speed>0 && overrun>0 && substep>0 &&
                lock>0 && lock<windup && brake>0 && reposition>0 && recovery>0 && passes>0 && damage>0))
                throw new IllegalArgumentException("Invalid aerial pursuit timing or distance");
        }
    }
    public enum Phase { APPROACH, WARN, DASH, BRAKE, REPOSITION, RECOVERY, DONE, CANCEL }
    public enum Cue { WARNING, LOCK, PASS, CONTACT, BLOCKED, STOP, OPEN, END, CANCEL }
    public record Event(Cue cue,int number,Vec3 at,Vec3 direction,float hp) {}

    private final Tuning cfg;
    private final LivingEntity hull;
    private final Player target;
    private final Consumer<Event> events;
    private Phase phase=Phase.APPROACH;
    private Vec3 direction=Vec3.ZERO, waypoint;
    private int number=1,age;
    private double remaining;
    private boolean contact,obstructed;

    public AerialPursuit(Tuning cfg,LivingEntity hull,Player target,Consumer<Event> events) {
        this.cfg=cfg;
        this.hull=hull;
        this.target=target;
        this.events=events;
    }

    public Phase phase() { return phase; }
    public int age() { return age; }
    public int number() { return number; }
    public boolean done() { return phase==Phase.CANCEL || phase==Phase.DONE; }
    private void emit(Cue cue) { events.accept(new Event(cue,number,hull.position(),direction,target.getHealth())); }
    private void enter(Phase next) { phase=next; age=0; }
    private void cancel() {
        direction=Vec3.ZERO;
        enter(Phase.CANCEL);
        emit(Cue.CANCEL);
    }
    private void warn() {
        enter(Phase.WARN);
        direction=Vec3.ZERO;
        contact=obstructed=false;
        emit(Cue.WARNING);
    }

    public void tick() {
        if (done()) return;
        if (hull.level().isClientSide || target.level()!=hull.level() || !hull.isAlive() ||
                !target.isAlive() || target.isCreative() || target.isSpectator() || target.isRemoved()
                || target.distanceToSqr(hull)>40*40) { cancel(); return; }
        Vec3 offset=hull.position().subtract(target.position());
        age++;
        switch (phase) {
            case APPROACH -> {
                if (offset.horizontalDistance()<=cfg.radius()) { warn(); return; }
                if (age>60) { cancel(); return; }
                RayFlight.move(hull,offset.normalize().scale(-cfg.approach()));
            }
            case WARN -> {
                if (age==cfg.lock()) {
                    Vec3 aim=target.position().add(0,.65,0).subtract(hull.position());
                    if (aim.length()<.05 || !hull.hasLineOfSight(target)) { cancel(); return; }
                    direction=aim.normalize();
                    remaining=aim.length()+cfg.overrun();
                    emit(Cue.LOCK);
                }
                if (age>=cfg.windup()) {
                    enter(Phase.DASH);
                    emit(Cue.PASS);
                }
            }
            case DASH -> {
                double distance=Math.min(remaining,cfg.speed());
                // Subdivide before moving so a frontal block is resolved on the incoming side.
                while (distance>1e-6) {
                    var before=hull.getBoundingBox();
                    double length=Math.min(cfg.substep(),distance);
                    var step=direction.scale(length);
                    Vec3 actual=RayFlight.move(hull,step);
                    remaining-=actual.length();
                    distance-=length;
                    float beforeHealth=target.getHealth();
                    if (!contact && RayFlight.strike(hull,target,before,actual,cfg.damage())) {
                        contact=true;
                        emit(Cue.CONTACT);
                        if (target.getHealth()<beforeHealth)
                            net.minecraft.world.item.enchantment.EnchantmentHelper.doPostHurtEffects(target,hull);
                        if (!hull.isAlive() || !target.isAlive()) { cancel(); return; }
                    }
                    if (actual.distanceToSqr(step)>1e-8) {
                        obstructed=true;
                        emit(Cue.BLOCKED);
                        break;
                    }
                }
                if (remaining<1e-5 || obstructed) enter(Phase.BRAKE);
            }
            case BRAKE -> {
                if (!obstructed) {
                    double f=1-age/(double)cfg.brake();
                    RayFlight.move(hull,direction.scale(cfg.speed()*.15*f*f));
                }
                if (age>=cfg.brake()) {
                    emit(Cue.STOP);
                    if (number==cfg.passes() || obstructed) {
                        enter(Phase.RECOVERY);
                        emit(Cue.OPEN);
                    } else {
                        Vec3 radial=offset.multiply(1,0,1).normalize();
                        if (radial.lengthSqr()<.1) radial=new Vec3(0,0,1);
                        waypoint=target.position().add(radial.yRot(number%2==1?1.05f:-1.05f)
                            .scale(cfg.radius())).add(0,.65,0);
                        enter(Phase.REPOSITION);
                    }
                }
            }
            case REPOSITION -> {
                RayFlight.move(hull,RayFlight.limit(waypoint.subtract(hull.position()),cfg.approach()));
                if (age>=cfg.reposition()) {
                    if (waypoint.distanceTo(hull.position())>1) { cancel(); return; }
                    number++;
                    warn();
                }
            }
            case RECOVERY -> {
                if (age>=cfg.recovery()) { enter(Phase.DONE); emit(Cue.END); }
            }
            default -> {}
        }
    }
}

package kr.cheongryong;

import java.util.*;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class DragonBoss extends Monster implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.cheongryong.dragon"),
        BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private String action = "";
    private int time, length, rest = 40, stormCd = 300, zoneCd;
    private boolean enraged;
    private final List<Zone> zones = new ArrayList<>();
    private static class Zone { Vec3 c; double half; int t; Zone(Vec3 c, double half, int t) { this.c = c; this.half = half; this.t = t; } }

    public DragonBoss(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 500;
    }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.ATTACK_DAMAGE, 14)
            .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 64)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 8);
    }
    @Override protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    private void start(String name, int ticks) {
        action = name; time = 0; length = ticks;
        getNavigation().stop();
        triggerAnim("act", name);
    }
    @Override public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive()) return;
        ServerLevel level = (ServerLevel) level();
        bar.setProgress(getHealth() / getMaxHealth());
        tickZones(level);
        LivingEntity target = getTarget();
        if (target == null) return;
        if (stormCd > 0) stormCd--;
        if (!action.isEmpty()) { tickAction(level, target); return; }

        if (!enraged && getHealth() < getMaxHealth() * 0.3f) { enraged = true; start("ultimate", 130); return; }
        if (enraged && --zoneCd <= 0) {
            zoneCd = 100;
            for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(48)))
                if (!p.isCreative() && !p.isSpectator()) zones.add(new Zone(p.position(), 10, 40));
        }

        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        double dist = to.length();
        Vec3 forward = Vec3.directionFromRotation(0, yBodyRot);
        double dot = forward.dot(to.normalize());
        if (rest > 0) rest--;
        if (rest == 0 && dot < -0.3 && dist < 14) { start("tail_whip", 46); return; }
        // 천천히 돌아서 뒤를 잡을 틈이 있음
        float want = (float) (Math.atan2(to.z, to.x) * 180 / Math.PI) - 90;
        float yaw = net.minecraft.util.Mth.approachDegrees(getYRot(), want, 4);
        setYRot(yaw); yBodyRot = yaw; yHeadRot = yaw;
        if (dist > 8) getNavigation().moveTo(target, 1.0); else getNavigation().stop();
        if (rest > 0) return;
        if (stormCd == 0) { stormCd = enraged ? 260 : 500; start("storm", 80); }
        else if (dist < 11 && dot > 0.3) start("claw", 40);
        else if (random.nextInt(40) == 0) start("lightning", 60);
    }
    private void tickAction(ServerLevel level, LivingEntity target) {
        time++;
        getNavigation().stop();
        if (action.equals("claw") && time == 22) sweep(level, 11, false, 1.0f);
        if (action.equals("tail_whip") && time == 26) sweep(level, 14, true, 1.2f);
        if (action.equals("lightning") && time == 10) zones.add(new Zone(target.position(), 3, 25));
        if (action.equals("storm") && time >= 30 && time % 4 == 0) {
            // 동서남북으로 뻗어 나가는 번개
            double r = 4 + (time - 30) / 4 * 2.5;
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                for (int side = -2; side <= 2; side += 2)
                    bolt(level, position().add(d[0] * r + d[1] * side, 0, d[1] * r + d[0] * side));
                hurtArea(level, position().add(d[0] * r, 0, d[1] * r), 3, 10);
            }
        }
        if (action.equals("ultimate") && time >= 40 && time % 20 == 0)
            zones.add(new Zone(target.position(), 10, 40));
        if (time >= length) {
            boolean claw = action.equals("claw");
            action = "";
            rest = enraged ? 15 : 35;
            if (claw) start("lightning", 60);
        }
    }
    private void sweep(ServerLevel level, double range, boolean behind, float mult) {
        Vec3 forward = Vec3.directionFromRotation(0, yBodyRot);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range))) {
            if (e == this) continue;
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            double dot = forward.dot(to.normalize());
            if (to.length() > range || (behind ? dot > 0 : dot < 0.2)) continue;
            e.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult);
            e.knockback(behind ? 2.0 : 0.8, -to.x, -to.z);
            e.hurtMarked = true;
        }
        for (int i = -60; i <= 60; i += 8) {
            Vec3 p = position().add(Vec3.directionFromRotation(0, yBodyRot + (behind ? 180 : 0) + i).scale(range * 0.7));
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y + 1.5, p.z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y + 1.5, p.z, 12, 0.6, 0.6, 0.6, 0.3);
        }
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3f, 0.5f);
    }
    private void tickZones(ServerLevel level) {
        DustParticleOptions edge = new DustParticleOptions(new Vector3f(1f, 0.15f, 0.15f), 2.5f);
        DustParticleOptions inner = new DustParticleOptions(new Vector3f(0.2f, 0.7f, 1f), 1.5f);
        for (Iterator<Zone> it = zones.iterator(); it.hasNext();) {
            Zone z = it.next();
            z.t--;
            if (z.t > 0 && z.t % 4 == 0) {
                for (double a = -z.half; a <= z.half; a += 1) {
                    double[][] pts = {{a, -z.half}, {a, z.half}, {-z.half, a}, {z.half, a}};
                    for (double[] p : pts) level.sendParticles(edge, z.c.x + p[0], z.c.y + 0.2, z.c.z + p[1], 1, 0, 0, 0, 0);
                }
                for (double x = -z.half + 2; x < z.half; x += 3)
                    for (double y = -z.half + 2; y < z.half; y += 3)
                        level.sendParticles(inner, z.c.x + x, z.c.y + 0.2, z.c.z + y, 1, 0, 0, 0, 0);
            }
            if (z.t <= 0) {
                int count = z.half > 5 ? 30 : 4;
                for (int i = 0; i < count; i++)
                    bolt(level, z.c.add((random.nextDouble() * 2 - 1) * z.half, 0, (random.nextDouble() * 2 - 1) * z.half));
                hurtArea(level, z.c, z.half, 16);
                it.remove();
            }
        }
    }
    private void bolt(ServerLevel level, Vec3 p) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(level);
        if (b == null) return;
        b.moveTo(p);
        b.setVisualOnly(true);
        level.addFreshEntity(b);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y + 0.5, p.z, 20, 0.5, 0.5, 0.5, 0.5);
    }
    private void hurtArea(ServerLevel level, Vec3 c, double half, float damage) {
        AABB box = new AABB(c.x - half, c.y - 3, c.z - half, c.x + half, c.y + 6, c.z + half);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box))
            if (e != this) e.hurt(damageSources().indirectMagic(this, this), damage);
    }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        enraged = tag.getBoolean("Enraged");
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Enraged", enraged);
    }
    @Override public boolean isPushable() { return false; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "base", 8, s -> s.setAndContinue(
            RawAnimation.begin().thenLoop(s.isMoving() ? "move" : "idle"))));
        AnimationController<DragonBoss> act = new AnimationController<>(this, "act", 4, s -> PlayState.STOP);
        for (String n : new String[] {"claw", "tail_whip", "lightning", "storm", "ultimate"})
            act.triggerableAnim(n, RawAnimation.begin().thenPlay(n));
        c.add(act);
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}

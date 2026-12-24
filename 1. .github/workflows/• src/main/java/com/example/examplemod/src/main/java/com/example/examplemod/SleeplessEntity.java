package com.example.examplemod;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;

public class SleeplessEntity extends Monster implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private boolean isCrawling = false;
    private boolean isBreaking = false;
    private int climbTicks = 0;

    public SleeplessEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setMaxUpStep(1.2F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new BreakObstacleAndClimbGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.35D, false));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (climbTicks > 0) climbTicks--;

        BlockPos headPos = this.blockPosition().above();
        boolean lowCeiling = !this.level().getBlockState(headPos).getCollisionShape(this.level(), headPos).isEmpty();
        boolean shouldCrawl = lowCeiling || climbTicks > 0;

        if (shouldCrawl != this.isCrawling) {
            this.isCrawling = shouldCrawl;
            this.refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isCrawling ? EntityDimensions.scalable(0.65F, 0.85F) : EntityDimensions.scalable(0.65F, 2.1F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 3, state -> {
            if (isBreaking) {
                return state.setAndContinue(RawAnimation.begin().thenPlay("animation.sleepless.break"));
            }
            if (climbTicks > 0) {
                return state.setAndContinue(RawAnimation.begin().thenPlay("animation.sleepless.climb_window"));
            }
            if (isCrawling) {
                return state.setAndContinue(RawAnimation.begin().thenLoop("animation.sleepless.crawl"));
            }
            if (state.isMoving()) {
                return state.setAndContinue(RawAnimation.begin().thenLoop("animation.sleepless.walk"));
            }
            return state.setAndContinue(RawAnimation.begin().thenLoop("animation.sleepless.idle"));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    static class BreakObstacleAndClimbGoal extends Goal {
        private final SleeplessEntity mob;
        private BlockPos targetBlock;
        private int breakProgress = 0;

        public BreakObstacleAndClimbGoal(SleeplessEntity mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (mob.getTarget() == null) return false;
            BlockPos front = mob.blockPosition().relative(mob.getDirection());
            for (BlockPos pos : new BlockPos[]{front, front.above()}) {
                BlockState state = mob.level().getBlockState(pos);
                if (isBreakableObstacle(state)) {
                    this.targetBlock = pos;
                    return true;
                }
            }
            return false;
        }

        private boolean isBreakableObstacle(BlockState state) {
            return state.getBlock() instanceof DoorBlock
                    || state.getBlock() instanceof GlassBlock
                    || state.getBlock() instanceof StainedGlassBlock
                    || state.getBlock() instanceof StainedGlassPaneBlock
                    || state.getBlock() instanceof IronBarsBlock;
        }

        @Override
        public void start() {
            breakProgress = 0;
            mob.isBreaking = true;
        }

        @Override
        public void tick() {
            if (targetBlock == null) return;
            mob.getLookControl().setLookAt(targetBlock.getX() + 0.5, targetBlock.getY() + 0.5, targetBlock.getZ() + 0.5);
            breakProgress++;

            if (breakProgress % 10 == 0) {
                mob.level().playSound(null, targetBlock, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1.0F, 0.7F);
            }

            if (breakProgress >= 30) {
                boolean wasWindow = targetBlock.getY() > mob.blockPosition().getY();
                mob.level().destroyBlock(targetBlock, false);
                mob.isBreaking = false;

                if (wasWindow) {
                    mob.climbTicks = 25;
                    mob.setDeltaMovement(mob.getLookAngle().scale(0.45).add(0, 0.35, 0));
                }
                targetBlock = null;
            }
        }

        @Override
        public boolean canContinueToUse() {
            return targetBlock != null && breakProgress < 30;
        }

        @Override
        public void stop() {
            mob.isBreaking = false;
            targetBlock = null;
        }
    }
}

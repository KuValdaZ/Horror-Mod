package com.example.examplemod;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class HorrorEvents {
    private int cooldown = 400;

    private static final String[] CREEPY_MESSAGES = {
            "<Null> Я вижу тебя.",
            "§4§k12345§r§c ОН УЖЕ ЗА СПИНОЙ §4§k12345",
            "<Sleepless> Закрой окна. Это не поможет.",
            "§7[Система]: Обнаружено стороннее присутствие в мире.",
            "<Watcher> Не оборачивайся.",
            "§eSystem_Error присоединился к игре"
    };

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        if (!(event.player instanceof ServerPlayer player)) return;

        if (cooldown > 0) {
            cooldown--;
            return;
        }

        ServerLevel level = player.serverLevel();
        RandomSource rand = level.getRandom();
        boolean isDarkOrNight = level.isNight() || level.getMaxLocalRawBrightness(player.blockPosition()) < 6;

        cooldown = isDarkOrNight ? (500 + rand.nextInt(700)) : (1800 + rand.nextInt(1200));

        int eventId = rand.nextInt(8);
        BlockPos pos = player.blockPosition();

        switch (eventId) {
            case 0 -> {
                double angle = rand.nextDouble() * Math.PI * 2;
                int dist = 18 + rand.nextInt(10);
                BlockPos spawnPos = pos.offset((int) (Math.cos(angle) * dist), 0, (int) (Math.sin(angle) * dist));
                SleeplessEntity mob = HorrorMod.SLEEPLESS.get().create(level);
                if (mob != null) {
                    mob.moveTo(spawnPos.getX(), spawnPos.getY(), spawnPos.getZ(), 0, 0);
                    level.addFreshEntity(mob);
                }
            }
            case 1 -> {
                for (BlockPos p : BlockPos.betweenClosed(pos.offset(-10, -5, -10), pos.offset(10, 5, 10))) {
                    BlockState state = level.getBlockState(p);
                    if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.LANTERN)) {
                        level.destroyBlock(p, false);
                    }
                }
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.AMBIENT, 1.2F, 0.4F);
            }
            case 2 -> {
                BlockPos behind = pos.relative(player.getDirection().getOpposite(), 3);
                level.playSound(null, behind, SoundEvents.STONE_STEP, SoundSource.HOSTILE, 1.0F, 0.6F);
            }
            case 3 -> {
                String msg = CREEPY_MESSAGES[rand.nextInt(CREEPY_MESSAGES.length)];
                player.sendSystemMessage(Component.literal(msg).withStyle(ChatFormatting.GRAY));
            }
            case 4 -> {
                for (BlockPos p : BlockPos.betweenClosed(pos.offset(-12, -4, -12), pos.offset(12, 4, 12))) {
                    BlockState state = level.getBlockState(p);
                    if (state.getBlock() instanceof DoorBlock door) {
                        door.setOpen(player, level, state, p, !state.getValue(DoorBlock.OPEN));
                    }
                }
            }
            case 5 -> level.playSound(null, pos, SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 1.0F, 0.8F);
            case 6 -> {
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
                level.playSound(null, pos, SoundEvents.AMBIENT_CAVE.get(), SoundSource.AMBIENT, 1.5F, 0.5F);
            }
            case 7 -> {
                float newYaw = player.getYRot() + (rand.nextBoolean() ? 35.0F : -35.0F);
                player.teleportTo(level, player.getX(), player.getY(), player.getZ(), newYaw, player.getXRot());
                level.playSound(null, pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.0F, 0.7F);
            }
        }
    }
}

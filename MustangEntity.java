package com.example.mustangmod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Auto conducible. Lo maneja el cliente del conductor (igual que un bote) y el servidor
 * recibe la posicion por el paquete normal de vehiculos.
 */
public class MustangEntity extends Entity {
    /** Altura del asiento respecto del piso del auto (negativo = mas abajo). */
    public static final float SEAT_HEIGHT = -0.6f;

    private static final EntityDataAccessor<Integer> PAINT =
            SynchedEntityData.defineId(MustangEntity.class, EntityDataSerializers.INT);

    // Ajustes de manejo (bloques por tick; 1 bloque/tick = 20 bloques/seg)
    private static final double ACCEL = 0.012;
    private static final double BRAKE = 0.03;
    private static final double MAX_FORWARD = 0.55;
    private static final double MAX_REVERSE = 0.18;
    private static final float TURN_RATE = 4.0f;

    private double speed;

    // Solo para dibujar
    public float wheelRot, wheelRotO, steer, steerO;

    public MustangEntity(EntityType<? extends MustangEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PAINT, 0xC8141E);
    }

    public int getPaint() {
        return this.entityData.get(PAINT);
    }

    public void setPaint(int rgb) {
        this.entityData.set(PAINT, rgb & 0xFFFFFF);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Paint")) {
            setPaint(tag.getInt("Paint"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Paint", getPaint());
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof LivingEntity living ? living : null;
    }

    public float maxUpStep() {
        return 1.0f;
    }

    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.5);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof DyeItem dye) {
            if (!level().isClientSide) {
                setPaint(dye.getDyeColor().getFireworkColor());
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }
            return level().isClientSide ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            if (player.startRiding(this)) {
                player.displayClientMessage(Component.translatable("message.mustangmod.controls"), true);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) {
            return false;
        }
        if (!level().isClientSide && !isRemoved()) {
            spawnAtLocation(MustangMod.MUSTANG_ITEM.get());
            discard();
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();

        LivingEntity driver = getControllingPassenger();
        boolean driven = driver instanceof Player;
        // Quien simula la fisica: el cliente del conductor, o el servidor si no hay conductor.
        boolean simulate = driven ? ((Player) driver).isLocalPlayer() : !level().isClientSide;

        if (simulate) {
            float forward = driven ? driver.zza : 0f;
            float strafe = driven ? driver.xxa : 0f;

            if (forward > 0) {
                speed += speed < 0 ? BRAKE : ACCEL;
            } else if (forward < 0) {
                speed -= speed > 0 ? BRAKE : ACCEL * 0.8;
            } else {
                speed *= 0.96;
                if (Math.abs(speed) < 0.003) {
                    speed = 0;
                }
            }
            speed = Mth.clamp(speed, -MAX_REVERSE, MAX_FORWARD);

            // Girar a la izquierda (A) baja el yaw, como en los botes. Marcha atras invierte el giro.
            float turn = strafe * TURN_RATE * (float) Mth.clamp(speed / 0.25, -1.0, 1.0);
            setYRot(getYRot() - turn);

            double rad = Math.toRadians(getYRot());
            double vy = (getDeltaMovement().y - 0.08) * 0.98;
            if (isInWater()) {
                speed *= 0.85;
                vy = Math.min(vy + 0.06, 0.1);
            }
            setDeltaMovement(-Math.sin(rad) * speed, vy, Math.cos(rad) * speed);
            move(MoverType.SELF, getDeltaMovement());
            if (horizontalCollision) {
                speed *= 0.6;
            }
        } else {
            setDeltaMovement(Vec3.ZERO);
            speed = 0;
        }

        if (level().isClientSide) {
            animateWheels();
        }
    }

    private void animateWheels() {
        double rad = Math.toRadians(getYRot());
        double dist = (getX() - xo) * -Math.sin(rad) + (getZ() - zo) * Math.cos(rad);
        wheelRotO = wheelRot;
        wheelRot += (float) (dist / MustangDims.FRONT_R * 57.29578);

        float dyaw = Mth.wrapDegrees(getYRot() - yRotO);
        steerO = steer;
        float target = Mth.clamp(-dyaw * 8f * (dist >= 0 ? 1f : -1f), -30f, 30f);
        steer += (target - steer) * 0.4f;
    }
}

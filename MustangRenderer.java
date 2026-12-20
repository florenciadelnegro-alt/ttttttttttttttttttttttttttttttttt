package com.example.mustangmod.client;

import com.example.mustangmod.MustangDims;
import com.example.mustangmod.MustangEntity;
import com.example.mustangmod.MustangMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class MustangRenderer extends EntityRenderer<MustangEntity> {
    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath(MustangMod.MODID, "textures/entity/white.png");

    /**
     * true  = RenderType propio con triangulos (mas liviano).
     * false = RenderType de vanilla con quads (por si el anterior diera problemas).
     */
    private static final boolean USE_TRIANGLES = true;

    public MustangRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.2f;
    }

    @Override
    public ResourceLocation getTextureLocation(MustangEntity entity) {
        return WHITE;
    }

    @Override
    public void render(MustangEntity car, float entityYaw, float partialTick, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        MustangMesh.ensureLoaded();

        RenderType type = USE_TRIANGLES ? MustangRenderTypes.car(WHITE) : RenderType.entityCutoutNoCull(WHITE);
        VertexConsumer vc = buffers.getBuffer(type);
        boolean quads = !USE_TRIANGLES;
        int paint = car.getPaint();

        stack.pushPose();
        // El modelo mira hacia +Z (como una entidad con yaw 0). El yaw de Minecraft gira al reves.
        stack.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, car.yRotO, car.getYRot())));

        MustangMesh.BODY.render(stack, vc, light, paint, quads);

        float roll = Mth.lerp(partialTick, car.wheelRotO, car.wheelRot);
        float steer = Mth.lerp(partialTick, car.steerO, car.steer);
        for (int side = -1; side <= 1; side += 2) {
            wheel(stack, vc, light, quads, MustangMesh.WHEEL_FRONT,
                    side * MustangDims.FRONT_X, MustangDims.FRONT_Y, MustangDims.FRONT_Z, steer, roll, side < 0);
            wheel(stack, vc, light, quads, MustangMesh.WHEEL_REAR,
                    side * MustangDims.REAR_X, MustangDims.REAR_Y, MustangDims.REAR_Z, 0f, roll, side < 0);
        }

        stack.popPose();
        super.render(car, entityYaw, partialTick, stack, buffers, light);
    }

    private static void wheel(PoseStack stack, VertexConsumer vc, int light, boolean quads, MustangMesh mesh,
                              float x, float y, float z, float steer, float roll, boolean leftSide) {
        stack.pushPose();
        stack.translate(x, y, z);
        if (steer != 0f) {
            stack.mulPose(Axis.YP.rotationDegrees(steer));
        }
        stack.mulPose(Axis.XP.rotationDegrees(roll));
        if (leftSide) {
            // La malla es de la rueda derecha; la izquierda es la misma girada 180 grados.
            stack.mulPose(Axis.YP.rotationDegrees(180f));
        }
        mesh.render(stack, vc, light, 0xFFFFFF, quads);
        stack.popPose();
    }
}

package com.example.mustangmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Malla de triangulos (sin indices) cargada desde assets/mustangmod/mesh/*.bin.
 * Formato: "MSTG", int n, float[n*9] posiciones, float[n*9] normales, byte[n*9] colores, byte[n] flags.
 * flag 0 = normal, 1 = pintura (se tiñe), 2 = luz (siempre iluminado).
 */
public final class MustangMesh {
    public static MustangMesh BODY;
    public static MustangMesh WHEEL_FRONT;
    public static MustangMesh WHEEL_REAR;

    private final int tris;
    private final float[] pos;
    private final float[] nor;
    private final byte[] col;
    private final byte[] flag;

    private final Vector3f tmp = new Vector3f();

    private MustangMesh(int tris, float[] pos, float[] nor, byte[] col, byte[] flag) {
        this.tris = tris;
        this.pos = pos;
        this.nor = nor;
        this.col = col;
        this.flag = flag;
    }

    public static synchronized void ensureLoaded() {
        if (BODY == null) {
            BODY = load("body");
            WHEEL_FRONT = load("wheel_front");
            WHEEL_REAR = load("wheel_rear");
        }
    }

    private static MustangMesh load(String name) {
        String path = "/assets/mustangmod/mesh/" + name + ".bin";
        try (InputStream in = MustangMesh.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("No se encontro " + path);
            }
            ByteBuffer bb = ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
            bb.position(4);
            int n = bb.getInt();
            float[] pos = new float[n * 9];
            float[] nor = new float[n * 9];
            FloatBuffer fb = bb.asFloatBuffer();
            fb.get(pos);
            fb.get(nor);
            bb.position(8 + n * 72);
            byte[] col = new byte[n * 9];
            byte[] flag = new byte[n];
            bb.get(col);
            bb.get(flag);
            return new MustangMesh(n, pos, nor, col, flag);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * @param quads true si el RenderType usa QUADS (se repite el ultimo vertice de cada triangulo)
     */
    public void render(PoseStack stack, VertexConsumer vc, int light, int paintRgb, boolean quads) {
        PoseStack.Pose pose = stack.last();
        Matrix4f m = pose.pose();
        Matrix3f nm = pose.normal();
        int pr = (paintRgb >> 16) & 255, pg = (paintRgb >> 8) & 255, pb = paintRgb & 255;

        for (int t = 0; t < tris; t++) {
            int f = flag[t];
            int l = f == 2 ? 0xF000F0 : light;
            for (int j = 0; j < (quads ? 4 : 3); j++) {
                int k = (t * 3 + Math.min(j, 2)) * 3;
                int r, g, b;
                if (f == 1) {
                    r = pr;
                    g = pg;
                    b = pb;
                } else {
                    r = col[k] & 255;
                    g = col[k + 1] & 255;
                    b = col[k + 2] & 255;
                }
                m.transformPosition(pos[k], pos[k + 1], pos[k + 2], tmp);
                float px = tmp.x, py = tmp.y, pz = tmp.z;
                tmp.set(nor[k], nor[k + 1], nor[k + 2]);
                nm.transform(tmp);
                vc.addVertex(px, py, pz)
                        .setColor(r, g, b, 255)
                        .setUv(0f, 0f)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(l)
                        .setNormal(tmp.x, tmp.y, tmp.z);
            }
        }
    }
}

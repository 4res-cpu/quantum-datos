package net.quantum.core;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/**
 * Modelo "Spilit" de fukuda1320 (Blockbench Workshop, CC BY-SA 4.0), sin modificaciones:
 * mismos cubos, UV, textura y animación. Su textura es casi transparente (efecto espíritu),
 * así que se dibuja con brillo emisivo para que se vea dentro de Minecraft.
 */
public final class Spilit {
    private Spilit() {}
    static final Identifier TEX = Identifier.of("quantumdungeonscliente", "textures/entity/spilit.png");

    // {x1,y1,z1,x2,y2,z2, inflate}, caras: north,east,south,west,up,down -> {u1,v1,u2,v2}
    static final float[][] CUBOS = {{-4, 0, -4, 4, 2, 4, 0}, {-4, 4, -4, 4, 12, 4, 0}, {-4, 4, -4, 4, 12, 4, -8.5f}, {-4, 4, -4, 4, 12, 4, 0.5f}};
    static final float[][][] UV = {
        {{8, 40, 16, 42}, {0, 40, 8, 42}, {24, 40, 32, 42}, {16, 40, 24, 42}, {16, 40, 8, 32}, {24, 32, 16, 40}},
        {{8, 24, 16, 32}, {0, 24, 8, 32}, {24, 24, 32, 32}, {16, 24, 24, 32}, {16, 24, 8, 16}, {24, 16, 16, 24}},
        {{8, 8, 16, 16}, {0, 8, 8, 16}, {24, 8, 32, 16}, {16, 8, 24, 16}, {16, 8, 8, 0}, {24, 0, 16, 8}},
        {{40, 24, 48, 32}, {32, 24, 40, 32}, {56, 24, 64, 32}, {48, 24, 56, 32}, {48, 24, 40, 16}, {56, 16, 48, 24}}};

    /** Dibuja el modelo en unidades de píxel (1 = 1/16 de bloque), con el origen en su base. */
    public static void dibujar(MatrixStack m, VertexConsumerProvider vc, float brillo) {
        for (int pasada = 0; pasada < 2; pasada++) {
            VertexConsumer v = vc.getBuffer(pasada == 0 ? RenderLayer.getEntityTranslucent(TEX) : RenderLayer.getEyes(TEX));
            float a = pasada == 0 ? 1f : brillo;
            for (int i = 0; i < CUBOS.length; i++) {
                float[] c = CUBOS[i]; float inf = c[6];
                float x1 = c[0] - inf, y1 = c[1] - inf, z1 = c[2] - inf, x2 = c[3] + inf, y2 = c[4] + inf, z2 = c[5] + inf;
                m.push();
                if (i == 2) { m.translate(0, 8, 0); m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(-180)); m.translate(0, -8, 0); }
                Matrix4f p = m.peek().getPositionMatrix();
                float[][] uv = UV[i];
                if (pasada == 1 && i == 0) { m.pop(); continue; } // la base no brilla
                float[] sombra = pasada == 0 ? new float[]{0.86f, 0.72f, 0.86f, 0.72f, 1f, 0.55f} : new float[]{1, 1, 1, 1, 1, 1};
                cara(v, p, uv[0], x2, y2, z1, x1, y2, z1, x1, y1, z1, x2, y1, z1, a, sombra[0]); // north
                cara(v, p, uv[1], x2, y2, z2, x2, y2, z1, x2, y1, z1, x2, y1, z2, a, sombra[1]); // east
                cara(v, p, uv[2], x1, y2, z2, x2, y2, z2, x2, y1, z2, x1, y1, z2, a, sombra[2]); // south
                cara(v, p, uv[3], x1, y2, z1, x1, y2, z2, x1, y1, z2, x1, y1, z1, a, sombra[3]); // west
                cara(v, p, uv[4], x2, y2, z2, x1, y2, z2, x1, y2, z1, x2, y2, z1, a, sombra[4]); // up
                cara(v, p, uv[5], x2, y1, z1, x1, y1, z1, x1, y1, z2, x2, y1, z2, a, sombra[5]); // down
                m.pop();
            }
        }
    }

    static void cara(VertexConsumer v, Matrix4f p, float[] uv, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float a, float sh) {
        float u1 = uv[0] / 64f, v1 = uv[1] / 64f, u2 = uv[2] / 64f, v2 = uv[3] / 64f;
        int g = (int) (255 * sh);
        int col = a >= 1 ? (0xFF << 24) | (g << 16) | (g << 8) | g : (0xFF << 24) | ((int) (0x9A * a) << 16) | ((int) (0x6B * a) << 8) | (int) (0xE0 * a);
        punto(v, p, ax, ay, az, u1, v1, col); punto(v, p, bx, by, bz, u2, v1, col);
        punto(v, p, cx, cy, cz, u2, v2, col); punto(v, p, dx, dy, dz, u1, v2, col);
    }

    static void punto(VertexConsumer v, Matrix4f p, float x, float y, float z, float u, float w, int col) {
        v.vertex(p, x, y, z).color(col).texture(u, w).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0, 1, 0);
    }
}

package net.quantum.dungeons.boss;

/** Cálculos sin dependencias del motor: las mismas áreas dibujadas son las que hacen daño. */
public final class Geometria {
    private Geometria() {}
    public static double distanciaSegmento2(double x, double z, double ax, double az, double bx, double bz) {
        double dx = bx - ax, dz = bz - az, l = dx * dx + dz * dz;
        double t = l == 0 ? 0 : Math.max(0, Math.min(1, ((x - ax) * dx + (z - az) * dz) / l));
        double ex = x - (ax + t * dx), ez = z - (az + t * dz);
        return ex * ex + ez * ez;
    }
    public static boolean anillo(double x, double z, double cx, double cz, double interior, double exterior) {
        double d = (x-cx)*(x-cx) + (z-cz)*(z-cz);
        return d >= interior*interior && d <= exterior*exterior;
    }
}

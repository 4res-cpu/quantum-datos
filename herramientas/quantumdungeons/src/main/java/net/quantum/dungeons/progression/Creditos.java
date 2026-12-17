package net.quantum.dungeons.progression;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Créditos de Expedición (CE): moneda propia de las mazmorras. Solo se ganan dentro de una expedición
 * y viven en el servidor (Perfil.creditos), con historial. Nada de CobbleDollars.
 */
public final class Creditos {
    private Creditos() {}
    static final SimpleDateFormat F = new SimpleDateFormat("yyyy-MM-dd HH:mm");
    public static final int MAX_HISTORIAL = 200;

    public static void ganar(Perfil pf, long n, String motivo) {
        if (n <= 0) return;
        pf.creditos += n;
        anotar(pf, "+" + n + " CE " + motivo);
    }
    /** Cobra si alcanza. Devuelve false (sin cobrar nada) si no hay saldo. */
    public static boolean gastar(Perfil pf, long n, String motivo) {
        if (n < 0 || pf.creditos < n) return false;
        pf.creditos -= n;
        anotar(pf, "-" + n + " CE " + motivo);
        return true;
    }
    static void anotar(Perfil pf, String l) {
        synchronized (F) { pf.historialCE.add(F.format(new Date()) + " " + l + " (saldo " + pf.creditos + ")"); }
        while (pf.historialCE.size() > MAX_HISTORIAL) pf.historialCE.remove(0);
        Datos.marcar();
    }
    public static String fmt(long n) { return String.format(java.util.Locale.ROOT, "%,d", n).replace(',', '.') + " CE"; }
}

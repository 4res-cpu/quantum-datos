import net.quantum.dungeons.gear.Reglas;
import net.quantum.dungeons.gear.Rareza;
import java.util.*;

/** Pruebas de las reglas puras del RPG y simulación del medidor RNG con miles de expediciones. */
public class RpgSmoke {
    static int tests;
    static void ok(boolean v, String t) { if (!v) throw new AssertionError(t); tests++; }
    public static void main(String[] a) {
        // estrellas: 0/12/24/36/48/60 % y nunca más de 5
        double[] esperado = {1.0, 1.12, 1.24, 1.36, 1.48, 1.60};
        for (int e = 0; e <= 5; e++) ok(Math.abs(Reglas.multEstrellas(e) - esperado[e]) < 1e-9, "estrella " + e);
        ok(Reglas.multEstrellas(9) == Reglas.multEstrellas(5), "tope de 5 estrellas");
        ok(Reglas.multEstrellas(-3) == 1.0, "estrellas negativas");
        int[] es = {8, 16, 28, 45, 70}, ce = {40, 90, 160, 260, 400};
        long antesE = 0, antesC = 0;
        for (int n = 0; n < 5; n++) { long[] c = Reglas.costoEstrella(n, es, ce, 1.7); ok(c[0] > antesE && c[1] > antesC, "coste creciente " + n); antesE = c[0]; antesC = c[1]; }
        ok(Reglas.costoEstrella(5, es, ce, 1) == null, "no hay sexta estrella");
        // reciclar nunca devuelve más de lo invertido en estrellas (no hay recursos infinitos)
        double[] factores = {1.0, 1.3, 1.7, 2.2, 2.8, 3.5};
        for (Rareza r : Rareza.values()) for (int n = 1; n <= 5; n++) {
            double f = factores[r.ordinal()];
            long invertido = 0; for (int k = 0; k < n; k++) invertido += Reglas.costoEstrella(k, es, ce, f)[0];
            long ganancia = Reglas.rendimiento(r.esencia, n, es, f, 1.0) - Reglas.rendimiento(r.esencia, 0, es, f, 1.0);
            ok(ganancia < invertido, "reciclar " + r.id + " " + n + " estrellas no genera esencia de la nada");
        }
        // cofres: S+ nunca con un rango inferior
        for (int rg = 0; rg < 6; rg++) for (int nv = 0; nv < 6; nv++) ok(Reglas.cofreDisponible(rg, nv) == (rg >= nv), "cofre " + rg + "/" + nv);
        ok(!Reglas.cofreDisponible(4, 5), "S no abre S+");
        // formas de jefe
        ok(Reglas.combinar("percent_cells=10", "percent_cells=complete").equals("percent_cells=complete"), "forma sustituye");
        ok(Reglas.combinar("dynamax_form=gmax level=40", "shiny=no").equals("dynamax_form=gmax level=40 shiny=no"), "forma añade");
        ok(Reglas.combinar("", "percent_cells=50").equals("percent_cells=50"), "forma sin base");
        // armaduras: bonos de conjunto sin duplicados ni piezas fuera de su hueco
        List<String[]> pz = new ArrayList<>(List.of(new String[]{"casco", "casco", "armadura_templar", "u1"}, new String[]{"pechera", "pechera", "armadura_templar", "u2"},
            new String[]{"grebas", "grebas", "armadura_thief", "u3"}, new String[]{"botas", "botas", "armadura_templar", "u4"}));
        ok(Reglas.contarConjuntos(pz).get("armadura_templar") == 3 && Reglas.contarConjuntos(pz).get("armadura_thief") == 1, "mezcla de conjuntos");
        pz.add(new String[]{"botas", "botas", "armadura_templar", "u4"});
        ok(Reglas.contarConjuntos(pz).get("armadura_templar") == 3, "la misma pieza no cuenta dos veces");
        pz.add(new String[]{"casco", "casco", "armadura_templar", "u9"});
        ok(Reglas.contarConjuntos(pz).get("armadura_templar") == 3, "un hueco solo cuenta una pieza");
        ok(Reglas.contarConjuntos(List.<String[]>of(new String[]{"casco", "botas", "armadura_templar", "u5"})).isEmpty(), "pieza en el hueco equivocado no cuenta");
        ok(Reglas.contarConjuntos(List.<String[]>of(new String[]{"casco", "casco", "", "u6"})).isEmpty(), "pieza sin conjunto");
        // medidor RNG
        ok(Reglas.probabilidad(2000, 2000, 0.02, 3) == 1, "lleno garantiza");
        ok(Reglas.probabilidad(0, 2000, 0.02, 3) == 0.02, "vacío = base");
        ok(Reglas.probabilidad(1999, 2000, 0.02, 3) < 0.09, "casi lleno no garantiza");
        ok(Reglas.probabilidad(500, 0, 0.02, 3) == 0, "sin umbral no da nada");
        String[] pisos = {"f1", "f2", "f3"}; int[] umbral = {2000, 2600, 3200}; double[] base = {0.02, 0.015, 0.01};
        Random rnd = new Random(20261217);
        StringBuilder informe = new StringBuilder();
        for (int i = 0; i < 3; i++) for (int puntos : new int[]{120, 250, 400}) {
            int jugadores = 20000, maxIntentos = 0; long suma = 0;
            int tope = (int) Math.ceil(umbral[i] / (double) puntos);
            for (int j = 0; j < jugadores; j++) {
                double prog = 0; int n = 0;
                while (true) {
                    n++; prog = Math.min(umbral[i], prog + puntos);
                    if (rnd.nextDouble() < Reglas.probabilidad(prog, umbral[i], base[i], 3)) break;
                    if (n > 10000) throw new AssertionError("medidor sin fin");
                }
                maxIntentos = Math.max(maxIntentos, n); suma += n;
            }
            ok(maxIntentos <= tope, pisos[i] + " garantizado en " + tope + " victorias (máx " + maxIntentos + ")");
            informe.append(String.format("  %s con %d pts/victoria: media %.1f victorias, máximo %d (umbral en %d)%n", pisos[i], puntos, suma / (double) jugadores, maxIntentos, tope));
        }
        System.out.print("Simulación medidor RNG (20 000 jugadores por caso):\n" + informe);
        System.out.println("RpgSmoke: " + tests + " comprobaciones correctas");
    }
}

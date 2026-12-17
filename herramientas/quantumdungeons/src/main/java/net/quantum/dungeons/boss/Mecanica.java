package net.quantum.dungeons.boss;

import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.quantum.dungeons.combat.Fx;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import org.joml.Vector3f;

import java.util.*;

/**
 * Mecánicas propias de un jefe que van más allá de los ataques por fase: puzles, escudos cooperativos y
 * ventanas de daño. Todo se anuncia con texto y partículas (se puede jugar sin sonido) y se limpia al terminar.
 */
abstract class Mecanica {
    final JefeVivo j;
    final Random r = new Random();
    Mecanica(JefeVivo j) { this.j = j; }

    static Mecanica de(String id, JefeVivo j) {
        if (id == null) return null;
        return switch (id) {
            case "rillaboom" -> new Rillaboom(j);
            case "zygarde" -> new Zygarde(j);
            default -> null;
        };
    }

    void fase(int f) {}
    void tick() {}
    /** true si la mecánica se encargó del ataque (o si el jefe no debe atacar ahora). */
    boolean atacar(String a, ServerPlayerEntity v, double d) { return false; }
    boolean inmune() { return false; }
    String motivo() { return "Derrota primero a sus guardianes."; }
    String estado() { return ""; }
    /** Clip de Cobblemon que existe para la forma actual. */
    String anim(String clase) { return clase; }
    void fin() {}

    // ---------------------------------------------------------------- utilidades
    ServerWorld w() { return j.in.mundo(); }
    Instancia in() { return j.in; }
    Vec3d centro() { return AtaquesAlpha.centro(j); }
    double radio() { return AtaquesAlpha.radio(j); }
    boolean vivo() { return j.activo() && j.jefe.vivo(); }
    static DustParticleEffect polvo(int rgb, float t) {
        return new DustParticleEffect(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), t);
    }
    void avisar(String m) { j.in.avisoTodos(m); }
    void barra(String m) { for (ServerPlayerEntity p : j.in.vivos()) Txt.bar(p, m); }
    void titulo(String sub) { for (ServerPlayerEntity p : j.in.jugadores()) Txt.title(p, "", sub, 30); }
    static double plano(Vec3d a, Vec3d b) { double dx = a.x - b.x, dz = a.z - b.z; return Math.sqrt(dx * dx + dz * dz); }
    List<ServerPlayerEntity> enSala() { List<ServerPlayerEntity> l = j.in.vivos(); l.removeIf(p -> !AtaquesAlpha.enSala(j, p)); return l; }

    // ==================================================================== F2 · Rillaboom Gigamax
    /**
     * Forma Gigamax real (dynamax_form=gmax). Ritmo y raíces: los golpes de tambor llegan en compases marcados en
     * pantalla, las raíces se trazan antes de brotar y, en fases 2 y 3, el Escudo de la Selva solo cae si el
     * grupo pisa los tambores en el orden que se ilumina.
     */
    static class Rillaboom extends Mecanica {
        static final int[] COLORES = {0x7CFC00, 0xFFD700, 0x00E5FF, 0xFF4FD8};
        static final String[] SIMBOLOS = {"§a▲", "§e■", "§b●", "§d✦"};
        static final net.minecraft.item.Item[] BLOQUES = {Items.LIME_CONCRETE, Items.YELLOW_CONCRETE, Items.CYAN_CONCRETE, Items.MAGENTA_CONCRETE};
        final List<Object[]> tambores = new ArrayList<>(); // {Vec3d pos, Entity bloque, Entity cartel, int idx}
        final List<Integer> secuencia = new ArrayList<>();
        final Set<Integer> pisados = new HashSet<>();
        boolean escudo;
        int paso, listoDesde, escudoDesde, ventanaHasta, intentos;
        Rillaboom(JefeVivo j) { super(j); }

        // El modelo Gigamax de Mega Showdown solo trae ground_idle, blink y cry: no se piden clips que no existen.
        @Override String anim(String clase) { return "cry"; }
        @Override boolean inmune() { return escudo; }
        @Override String motivo() { return "Pisad los tambores en el orden que se iluminó."; }
        @Override String estado() {
            if (escudo) return " §2[ESCUDO DE LA SELVA]";
            if (ventanaHasta > j.in.tick) return " §a[ATURDIDO]";
            return "";
        }

        // El escudo se levanta en cuanto empieza la fase: ni con el mejor equipo se salta el puzle.
        @Override void fase(int f) {
            if (f == 1 || f == 2) { escudo = true; escudoDesde = j.in.tick; listoDesde = Integer.MAX_VALUE; j.actualizarBarra(); }
            if (f == 1) j.despuesAlpha(40, () -> abrir(3));
            if (f == 2) j.despuesAlpha(40, () -> abrir(4));
        }

        void abrir(int n) {
            limpiar();
            Vec3d c = centro(); double R = radio() * 0.72;
            double off = r.nextDouble() * Math.PI * 2;
            for (int i = 0; i < n; i++) {
                double an = off + i * Math.PI * 2 / n;
                Vec3d p = new Vec3d(c.x + Math.cos(an) * R, c.y - 0.6, c.z + Math.sin(an) * R);
                Entity b = Fx.objeto(w(), p.x, p.y + 0.5, p.z, new ItemStack(BLOQUES[i]), 1.1f, "fixed", 0);
                Entity t = Fx.etiqueta(w(), p.x, p.y + 1.9, p.z, SIMBOLOS[i]);
                tambores.add(new Object[]{p, b, t, i});
            }
            secuencia.clear();
            for (int i = 0; i < n; i++) secuencia.add(i);
            Collections.shuffle(secuencia, r);
            escudo = true; escudoDesde = j.in.tick; intentos = 0;
            avisar("&2&l" + Txt.ESCUDO + " ¡Escudo de la Selva! &7Rillaboom es inmune. &fMirad el orden en que se iluminan los tambores y pisadlos igual.");
            mostrar();
            j.actualizarBarra();
        }

        void mostrar() {
            paso = 0; pisados.clear();
            listoDesde = j.in.tick + 24 * secuencia.size() + 10;
            for (int k = 0; k < secuencia.size(); k++) {
                final int idx = secuencia.get(k), n = k;
                j.despuesAlpha(10 + k * 24, () -> {
                    Object[] t = tambor(idx); if (t == null) return;
                    Vec3d p = (Vec3d) t[0];
                    for (int y = 0; y < 8; y++) w().spawnParticles(polvo(COLORES[idx], 2f), p.x, p.y + 1 + y * 0.5, p.z, 6, 0.2, 0.1, 0.2, 0);
                    Instancia.circulo(w(), p.add(0, 0.7, 0), 1.6, polvo(COLORES[idx], 1.5f), 24);
                    j.anim("cry");
                    StringBuilder s = new StringBuilder("§7Ritmo: ");
                    for (int q = 0; q <= n; q++) s.append(SIMBOLOS[secuencia.get(q)]).append(' ');
                    titulo(s.toString());
                });
            }
            j.despuesAlpha(listoDesde - j.in.tick, () -> barra("§a¡Ahora! §7Pisad los tambores en ese orden."));
        }

        Object[] tambor(int idx) { for (Object[] t : tambores) if ((int) t[3] == idx) return t; return null; }

        void limpiar() {
            for (Object[] t : tambores) { Fx.quitar((Entity) t[1]); Fx.quitar((Entity) t[2]); }
            tambores.clear(); escudo = false;
        }

        @Override void tick() {
            if (!vivo()) return;
            if (!escudo) return;
            if (j.in.tick % 5 == 0) for (Object[] t : tambores) {
                int idx = (int) t[3]; Vec3d p = (Vec3d) t[0];
                Instancia.circulo(w(), p.add(0, 0.7, 0), 1.6, polvo(COLORES[idx], 1f), 14);
            }
            if (j.in.tick < listoDesde) return;
            // Un tambor cuenta al entrar en él; quedarse encima no lo repite.
            Set<Integer> ahora = new HashSet<>();
            for (ServerPlayerEntity pl : enSala()) for (Object[] t : tambores)
                if (plano(pl.getPos(), (Vec3d) t[0]) < 1.6) ahora.add((int) t[3]);
            for (int idx : ahora) {
                if (pisados.contains(idx)) continue;
                pisados.add(idx);
                if (paso < secuencia.size() && secuencia.get(paso) == idx) {
                    paso++;
                    Vec3d p = (Vec3d) tambor(idx)[0];
                    w().spawnParticles(ParticleTypes.HAPPY_VILLAGER, p.x, p.y + 1, p.z, 20, 0.6, 0.4, 0.6, 0);
                    barra("§aTambor correcto §f" + paso + "/" + secuencia.size());
                    if (paso >= secuencia.size()) { romper(); return; }
                } else { fallo(); return; }
            }
            pisados.retainAll(ahora);
            // Si el grupo no lo resuelve en 45 s, las raíces castigan y se vuelve a mostrar.
            if (j.in.tick - escudoDesde > 900) { escudoDesde = j.in.tick; fallo(); }
        }

        void fallo() {
            intentos++;
            avisar("&c" + Txt.BOMBA + " ¡Orden equivocado! &7Las raíces brotan bajo vuestros pies. Mirad otra vez el ritmo.");
            double d = j.jefe.danio * 0.55;
            for (ServerPlayerEntity pl : enSala()) {
                Vec3d p = pl.getPos();
                w().spawnParticles(polvo(0x5B3A1A, 2f), p.x, p.y + 0.3, p.z, 30, 0.6, 0.4, 0.6, 0);
                j.in.danarObjetivo(pl, d, "grass", j.jefe);
                pl.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 3, false, true));
            }
            j.despuesAlpha(30, this::mostrar);
            paso = Integer.MAX_VALUE; listoDesde = Integer.MAX_VALUE;
        }

        void romper() {
            limpiar();
            ventanaHasta = j.in.tick + 160;
            j.jefe.e.getNavigation().stop();
            Vec3d b = j.jefe.e.getPos();
            w().spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, b.x, b.y + 2, b.z, 60, 1.5, 1.5, 1.5, 0.3);
            w().playSound(null, j.jefe.e.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), net.minecraft.sound.SoundCategory.HOSTILE, 1.5f, 0.6f);
            avisar("&a&l" + Txt.ESTRELLA + " ¡El Escudo de la Selva se rompe! &7Rillaboom queda aturdido 8 s.");
            titulo("§a¡Atacad ahora!");
            j.actualizarBarra();
            if (j.fase >= 2) j.despuesAlpha(160 + 500, () -> abrir(4));
        }

        @Override boolean atacar(String a, ServerPlayerEntity v, double d) {
            if (ventanaHasta > j.in.tick) return true; // aturdido: no ataca
            switch (a) {
                case "rb_tambor" -> tambor(d);
                case "rb_raices" -> raices(d);
                case "rb_hojas" -> hojas(v, d);
                case "rb_drum_solo" -> drumSolo(d);
                default -> { return false; }
            }
            return true;
        }

        /** Tres golpes con compás visible: cada onda sale con su marca ● en pantalla; saltar sobre ella la esquiva. */
        void tambor(double d) {
            Vec3d c = AtaquesAlpha.limitar(j, j.jefe.e.getPos());
            double R = radio() * 1.4;
            int golpes = j.fase >= 2 ? 4 : 3;
            avisar("&2" + Txt.FLECHA + " ¡Ritmo de tambor! &7Salta cuando la onda verde te alcance.");
            for (int g = 0; g < golpes; g++) {
                final int n = g;
                j.despuesAlpha(16 + g * 18, () -> {
                    j.anim("cry");
                    StringBuilder s = new StringBuilder("§2");
                    for (int q = 0; q < golpes; q++) s.append(q <= n ? "● " : "○ ");
                    barra(s.toString());
                    Instancia.circulo(w(), c, 1.5, polvo(0x7CFC00, 2f), 20);
                    Set<UUID> golpeados = new HashSet<>();
                    for (int k = 1; k <= 5; k++) {
                        final double rad = R * k / 5;
                        j.despuesAlpha(k * 3, () -> {
                            Instancia.circulo(w(), c.add(0, 0.2, 0), rad, polvo(0x3FA34D, 1.6f), Math.max(18, (int) (rad * 7)));
                            AtaquesAlpha.danar(j, e -> e.isOnGround() && net.quantum.dungeons.boss.Geometria.anillo(e.getX(), e.getZ(), c.x, c.z, Math.max(0, rad - 1.1), rad + 1.1) && golpeados.add(e.getUuid()), d * 0.8, "grass");
                        });
                    }
                });
            }
        }

        /** Una raíz por jugador: se traza 1,5 s antes de brotar y atrapa a quien siga encima. */
        void raices(double d) {
            Vec3d c = AtaquesAlpha.limitar(j, j.jefe.e.getPos());
            List<AtaquesAlpha.Trazo> trazos = new ArrayList<>();
            for (ServerPlayerEntity p : enSala()) {
                Vec3d dir = new Vec3d(p.getX() - c.x, 0, p.getZ() - c.z);
                if (dir.lengthSquared() < 0.01) dir = new Vec3d(1, 0, 0);
                trazos.add(new AtaquesAlpha.Trazo(c, AtaquesAlpha.limitar(j, c.add(dir.normalize().multiply(radio() * 2))), 1.2));
            }
            if (j.fase >= 2) {
                int extra = trazos.size();
                for (int i = 0; i < extra; i++) {
                    double an = r.nextDouble() * Math.PI * 2;
                    trazos.add(new AtaquesAlpha.Trazo(c, AtaquesAlpha.limitar(j, c.add(Math.cos(an) * radio() * 2, 0, Math.sin(an) * radio() * 2)), 1.2));
                }
            }
            avisar("&6" + Txt.FLECHA + " ¡Raíces trepadoras! &7Sal de las líneas marrones antes de que broten.");
            j.anim("cry");
            for (int k = 0; k < 30; k += 6) j.despuesAlpha(k, () -> AtaquesAlpha.mostrar(j, trazos, polvo(0x6B4423, 1.4f)));
            j.despuesAlpha(30, () -> {
                AtaquesAlpha.mostrar(j, trazos, ParticleTypes.COMPOSTER);
                for (AtaquesAlpha.Trazo t : trazos) Instancia.linea(w(), t.a().add(0, 0.6, 0), t.b().add(0, 0.6, 0), polvo(0x2E7D32, 2f));
                w().playSound(null, j.jefe.e.getBlockPos(), SoundEvents.BLOCK_ROOTED_DIRT_BREAK, net.minecraft.sound.SoundCategory.HOSTILE, 1.5f, 0.6f);
                for (ServerPlayerEntity p : enSala()) if (trazos.stream().anyMatch(t -> t.toca(p.getPos()))) {
                    j.in.danarObjetivo(p, d * 1.2, "grass", j.jefe);
                    p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 4, false, true));
                    Txt.bar(p, "§6Las raíces te atrapan.");
                }
                for (Entity p : new ArrayList<>(j.in.aliados.values())) if (p.isAlive() && AtaquesAlpha.enSala(j, p) && trazos.stream().anyMatch(t -> t.toca(p.getPos())))
                    j.in.danarObjetivo(p, d * 1.2, "grass", j.jefe);
            });
        }

        /** Cono de hojas hacia un jugador: el abanico se marca y solo golpea dentro de él. */
        void hojas(ServerPlayerEntity v, double d) {
            Vec3d c = AtaquesAlpha.limitar(j, j.jefe.e.getPos());
            Vec3d dir = new Vec3d(v.getX() - c.x, 0, v.getZ() - c.z);
            if (dir.lengthSquared() < 0.01) dir = new Vec3d(1, 0, 0);
            final Vec3d u = dir.normalize();
            final double R = radio() * 1.6, abre = Math.toRadians(j.fase >= 2 ? 40 : 30);
            avisar("&a" + Txt.FLECHA + " ¡Tormenta de hojas! &7Apártate del abanico verde.");
            j.anim("cry");
            for (int k = 0; k < 28; k += 7) j.despuesAlpha(k, () -> {
                for (double a = -abre; a <= abre + 1e-6; a += abre / 3) {
                    Vec3d q = u.rotateY((float) a);
                    Instancia.linea(w(), c.add(0, 0.2, 0), c.add(q.multiply(R)).add(0, 0.2, 0), polvo(0x9ACD32, 1.2f));
                }
            });
            j.despuesAlpha(28, () -> {
                for (int i = 0; i < 40; i++) {
                    Vec3d q = u.rotateY((float) ((r.nextDouble() * 2 - 1) * abre)).multiply(r.nextDouble() * R);
                    w().spawnParticles(ParticleTypes.CHERRY_LEAVES, c.x + q.x, c.y + 1, c.z + q.z, 3, 0.3, 0.3, 0.3, 0.05);
                }
                AtaquesAlpha.danar(j, e -> {
                    Vec3d o = new Vec3d(e.getX() - c.x, 0, e.getZ() - c.z);
                    double l = o.length();
                    if (l > R || l < 0.01) return l < 1.2;
                    return Math.acos(Math.max(-1, Math.min(1, o.normalize().dotProduct(u)))) <= abre;
                }, d * 1.3, "grass");
            });
        }

        /** G-Max Drum Solo: toda la arena estalla salvo dos claros de musgo que se marcan antes. */
        void drumSolo(double d) {
            Vec3d c = centro(); double R = radio() * 0.75;
            double an = r.nextDouble() * Math.PI * 2;
            List<Vec3d> claros = List.of(c.add(Math.cos(an) * R, 0, Math.sin(an) * R), c.add(Math.cos(an + Math.PI) * R, 0, Math.sin(an + Math.PI) * R));
            avisar("&2&l" + Txt.BOMBA + " ¡G-MAX DRUM SOLO! &7Corre a uno de los &aclaros verdes&7: todo lo demás va a estallar.");
            titulo("§2¡Busca un claro verde!");
            j.anim("cry");
            for (int k = 0; k < 56; k += 8) {
                final double prog = k / 56.0;
                j.despuesAlpha(k, () -> {
                    for (Vec3d q : claros) { Instancia.circulo(w(), q, 2.6, ParticleTypes.HAPPY_VILLAGER, 26); Instancia.circulo(w(), q, 2.6, polvo(0x7CFC00, 1.5f), 26); }
                    for (double rr = 2; rr <= radio() * 1.4; rr += 2.5) Instancia.circulo(w(), c, rr, polvo(0x8B0000, 1f + (float) prog), (int) (rr * 5));
                });
            }
            j.despuesAlpha(56, () -> {
                j.anim("cry");
                w().spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 1, c.z, 2, radio() / 2, 0.2, radio() / 2, 0);
                AtaquesAlpha.danar(j, e -> claros.stream().noneMatch(q -> plano(e.getPos(), q) <= 2.6), d * 1.8, "grass");
            });
        }

        @Override void fin() { limpiar(); }
    }

    // ==================================================================== F3 · Zygarde, Orden Absoluto
    /**
     * Las formas 10 %, 50 % y Completo las aplica cada fase (percent_cells). Desde la forma 50 % aparecen células que
     * se arrastran hacia Zygarde y lo curan si llegan; tocarlas las destruye. En la forma Completa el Escudo del Orden
     * solo cae si cada núcleo verde está ocupado a la vez.
     */
    static class Zygarde extends Mecanica {
        final List<Object[]> celulas = new ArrayList<>(); // {Entity, Vec3d}
        final List<Object[]> nucleos = new ArrayList<>(); // {Entity, Vec3d, int progreso}
        boolean escudo;
        int proximaCelula;
        Zygarde(JefeVivo j) { super(j); }

        // Poser de la forma 10 %: solo "cry". Las formas 50 % y Completa tienen physical, special y status.
        @Override String anim(String clase) { return j.formaActual.contains("percent_cells=10") ? "cry" : clase; }
        @Override boolean inmune() { return escudo; }
        @Override String motivo() { return "Ocupad todos los núcleos verdes a la vez."; }
        @Override String estado() { return escudo ? " §2[ESCUDO DEL ORDEN]" : ""; }

        @Override void fase(int f) {
            if (f >= 1) proximaCelula = j.in.tick + 100;
            if (f == 2) { escudo = true; j.actualizarBarra(); j.despuesAlpha(40, this::abrirNucleos); }
        }

        void abrirNucleos() {
            limpiarNucleos();
            int n = Math.max(1, Math.min(3, enSala().size()));
            double R = radio() * 0.7, off = r.nextDouble() * Math.PI;
            for (int i = 0; i < n; i++) {
                double an = off + i * Math.PI * 2 / n;
                Vec3d c = centro().add(Math.cos(an) * R, -0.6, Math.sin(an) * R);
                Entity e = Fx.objeto(w(), c.x, c.y + 1.2, c.z, new ItemStack(Items.EMERALD_BLOCK), 0.8f, "fixed", 0);
                nucleos.add(new Object[]{e, c, 0});
            }
            escudo = true;
            avisar("&2&l" + Txt.ESCUDO + " ¡Escudo del Orden! &7Zygarde es inmune. &fOcupad " + (n > 1 ? "los " + n + " núcleos verdes a la vez" : "el núcleo verde") + " hasta cargarlos.");
            j.actualizarBarra();
        }

        void limpiarNucleos() { for (Object[] o : nucleos) Fx.quitar((Entity) o[0]); nucleos.clear(); escudo = false; }

        void soltarCelulas() {
            int n = 2 + j.fase + (j.in.vivos().size() > 2 ? 1 : 0);
            Vec3d c = centro(); double R = radio();
            for (int i = 0; i < n; i++) {
                double an = r.nextDouble() * Math.PI * 2;
                Vec3d p = c.add(Math.cos(an) * R, -0.6, Math.sin(an) * R);
                Entity e = Fx.objeto(w(), p.x, p.y + 0.4, p.z, new ItemStack(Items.SLIME_BALL), 0.7f, "fixed", 0);
                celulas.add(new Object[]{e, p});
            }
            avisar("&2" + Txt.FLECHA + " ¡Las células vuelven a Zygarde! &7Tócalas antes de que lleguen o lo curarán.");
        }

        @Override void tick() {
            if (!vivo()) return;
            if (j.fase >= 1 && j.in.tick >= proximaCelula) { soltarCelulas(); proximaCelula = j.in.tick + (j.fase >= 2 ? 360 : 460); }
            Vec3d bp = j.jefe.e.getPos();
            for (Iterator<Object[]> it = celulas.iterator(); it.hasNext(); ) {
                Object[] o = it.next();
                Entity e = (Entity) o[0]; Vec3d p = (Vec3d) o[1];
                Vec3d dir = new Vec3d(bp.x - p.x, 0, bp.z - p.z);
                if (dir.length() < 1.4) {
                    j.jefe.hp = Math.min(j.jefe.max, j.jefe.hp + j.jefe.max * 0.015);
                    w().spawnParticles(ParticleTypes.HAPPY_VILLAGER, bp.x, bp.y + 1.5, bp.z, 10, 0.5, 0.5, 0.5, 0);
                    barra("§2Una célula llegó a Zygarde §7(+1,5 % de vida)");
                    Fx.quitar(e); it.remove(); j.actualizarBarra(); continue;
                }
                p = p.add(dir.normalize().multiply(0.07));
                o[1] = p;
                if (e != null) e.setPosition(p.x, p.y + 0.4, p.z);
                if (j.in.tick % 4 == 0) w().spawnParticles(polvo(0x39D353, 1.2f), p.x, p.y + 0.5, p.z, 2, 0.15, 0.15, 0.15, 0);
                for (ServerPlayerEntity pl : j.in.vivos()) if (pl.getPos().squaredDistanceTo(p) < 2.6) {
                    w().spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, p.x, p.y + 0.5, p.z, 8, 0.2, 0.2, 0.2, 0.2);
                    Txt.bar(pl, "§aDestruiste una célula de Zygarde.");
                    Fx.quitar(e); it.remove(); break;
                }
            }
            if (escudo && j.in.tick % 5 == 0) {
                boolean todos = true;
                for (Object[] o : nucleos) {
                    Vec3d c = (Vec3d) o[1];
                    boolean ocupado = false;
                    for (ServerPlayerEntity pl : j.in.vivos()) if (plano(pl.getPos(), c) < 2.2) ocupado = true;
                    Instancia.circulo(w(), c.add(0, 0.6, 0), 2.2, ocupado ? ParticleTypes.HAPPY_VILLAGER : polvo(0x39D353, 1f), 18);
                    if (!ocupado) todos = false;
                }
                for (Object[] o : nucleos) o[2] = todos ? (int) o[2] + 5 : Math.max(0, (int) o[2] - 5);
                int prog = nucleos.isEmpty() ? 0 : (int) nucleos.get(0)[2];
                if (todos) barra("§2Cargando núcleos: §f" + Math.min(100, prog * 100 / 60) + " %");
                if (prog >= 60) {
                    limpiarNucleos();
                    Vec3d b = j.jefe.e.getPos();
                    w().spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, b.x, b.y + 2, b.z, 60, 1.5, 1.5, 1.5, 0.3);
                    avisar("&a&l" + Txt.ESTRELLA + " ¡El Escudo del Orden se rompe! &7Zygarde queda expuesto.");
                    j.actualizarBarra();
                    j.despuesAlpha(560, this::abrirNucleos);
                }
            }
        }

        @Override void fin() {
            limpiarNucleos();
            for (Object[] o : celulas) Fx.quitar((Entity) o[0]);
            celulas.clear();
        }
    }
}

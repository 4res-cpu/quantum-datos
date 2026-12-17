package net.quantum.dungeons.gui;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.item.PokemonItem;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.boss.BossDef;
import net.quantum.dungeons.classsystem.Clases;
import net.quantum.dungeons.command.Comandos;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.FloorDef;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.party.Grupo;
import net.quantum.dungeons.party.Grupos;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;
import net.quantum.dungeons.reward.Recompensas;
import net.quantum.dungeons.security.Objetos;

import java.util.*;

/** Interfaces de Quantum Dungeons. */
public final class Menus {
    private Menus() {}
    static final String T = "§f" + Txt.JEFE + " §5§l";

    static ItemStack poke(String especie, boolean shiny, String nombre, String... lore) {
        ItemStack s;
        try { s = PokemonItem.Companion.from(PokemonProperties.Companion.parse(especie + (shiny ? " shiny=yes" : ""))); } catch (Throwable t) { s = new ItemStack(Items.NETHER_STAR); }
        if (s == null || s.isEmpty()) s = new ItemStack(Items.NETHER_STAR);
        return Menu.icono(s, nombre, lore);
    }
    static ItemStack poke(Pokemon pk, String nombre, String... lore) { return poke(pk.getSpecies().getName().toLowerCase(Locale.ROOT), pk.getShiny(), nombre, lore); }

    // ------------------------------------------------------------------ principal
    public static void principal(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Clases.Def c = Clases.DEFS.getOrDefault(pf.clase, Clases.DEFS.get("asesino"));
        Menu m = new Menu(T + "Quantum Dungeons", 6);
        List<FloorDef> pisos = new ArrayList<>(Cfg.PISOS.values());
        pisos.sort(Comparator.comparingInt(f -> f.orden));
        int n = 0, mm = 0;
        for (FloorDef f : pisos) {
            int slot = f.master ? 28 + mm++ : 10 + n++;
            if (!f.master && slot > 16) slot = 19 + (slot - 17);
            if (f.master && slot > 34) continue;
            String falta = QuantumDungeons.puedeEntrar(p, f);
            BossDef b = Cfg.JEFES.get(f.jefe);
            String mejor = pf.mejorPuntuacion.containsKey(f.id) ? "§7Mejor puntuación: §f" + pf.mejorPuntuacion.get(f.id) + "\n§7Completado: §f" + pf.completados.getOrDefault(f.id, 0) + " veces" : "§8Aún sin completar";
            if (falta == null) {
                ItemStack ic = b != null ? poke(b.especie, f.master, (f.master ? "§4§l" : "§d§l") + f.nombre,
                    "§7" + f.tema, "", "§fJefe: §c" + b.nombre, "§fEnemigos: §7nivel " + f.nivelEnemigos + (f.master ? " §4(Master)" : ""), "", mejor, "", "§a▶ Clic para entrar")
                    : Menu.icono(Items.MOSSY_STONE_BRICKS, "§d§l" + f.nombre, "§7" + f.tema, "", "§a▶ Clic para entrar");
                m.poner(slot, ic, (pl, der, sh) -> { pl.closeHandledScreen(); Comandos.unirse(pl, f.id); });
            } else {
                m.poner(slot, Menu.icono(f.master ? Items.RED_STAINED_GLASS : Items.GRAY_DYE, "§8§l" + f.nombre + " §8🔒", "§c" + falta), null);
            }
        }
        Grupo g = Grupos.de(p.getUuid());
        m.poner(45, Menu.icono("grupo", "§b§lGrupo", g == null ? "§7No estás en un grupo.\n§7Clic: crear uno." : "§7Miembros: §f" + g.miembros.size() + "/" + Cfg.general.maxJugadoresGrupo + "\n§7Clic: ver tu grupo."), (pl, d, s) -> grupo(pl));
        m.poner(46, Menu.icono("finder", "§e§lParty Finder", "§7Grupos públicos buscando gente."), (pl, d, s) -> finder(pl));
        m.poner(47, Menu.icono(Objetos.arma(c), c.color + "§lClase: " + c.nombre, "§7Clic: cambiar de clase."), (pl, d, s) -> clases(pl));
        m.poner(48, Menu.icono("perfil", "§a§lPerfil", "§bNivel de mazmorra " + pf.nivel() + "\n§6" + net.quantum.dungeons.progression.Creditos.fmt(pf.creditos)), (pl, d, s) -> perfil(pl));
        m.poner(49, Menu.icono("reciclar", "§d§lReciclador Pokémon", "§7Recicla Pokémon por §bEsencia Pokémon§7 y úsala", "§7para hacer más fuertes a los tuyos", "§7dentro de las mazmorras."), (pl, d, s) -> reciclador(pl));
        m.poner(50, Menu.icono("ranking", "§6§lRanking", "§7Los mejores de Quantum."), (pl, d, s) -> { pl.closeHandledScreen(); Comandos.ranking(pl, null); });
        m.poner(51, Menu.icono("diario", "§f§lDiario y bestiario", "§7Pisos, jefes y enemigos."), (pl, d, s) -> { pl.closeHandledScreen(); Comandos.diario(pl); });
        m.poner(52, Menu.icono("cofre", "§6§lÚltima expedición", "§7Resultados y recompensas."), (pl, d, s) -> resultados(pl));
        m.poner(53, Menu.icono("salir", "§cCerrar"), (pl, d, s) -> pl.closeHandledScreen());
        m.poner(0, Menu.icono(Items.IRON_SWORD, "§b§lEquipo", "§7Tus armas, cartera y mercado."), (pl, d, s) -> MenusEquipo.equipo(pl));
        m.poner(1, Menu.icono(Items.SMITHING_TABLE, "§5§lForjador de Esencias", "§7Estrellas, encantamientos y reciclaje."), (pl, d, s) -> MenusEquipo.forja(pl));
        { int pend = 0; for (var se : pf.cofres) if (se.rpg && !se.cerrada()) pend++;
          m.poner(2, Menu.icono(Items.ENDER_CHEST, "§6§lCofres pendientes: §f" + pend, "§7Cofres finales sin abrir."), (pl, d, s) -> net.quantum.dungeons.gear.CofresFinales.pendientes(pl)); }
        {
            var rd = net.quantum.dungeons.reward.Retos.diario(); var rs = net.quantum.dungeons.reward.Retos.semanal();
            var pfr = net.quantum.dungeons.progression.Datos.perfil(p.getUuid(), p.getGameProfile().getName());
            m.poner(8, Menu.icono("retos", "§6§lRetos",
                rd == null ? "" : (pfr.retos.contains(rd.clave()) ? "§a✔ " : "§bDiario: §f") + rd.texto() + " §d+" + rd.esencia(),
                rs == null ? "" : (pfr.retos.contains(rs.clave()) ? "§a✔ " : "§dSemanal: §f") + rs.texto() + " §d+" + rs.esencia()), null);
        }
        m.poner(4, Menu.icono("pisos", "§5§lQUANTUM DUNGEONS", "§7Fila de arriba: pisos normales", "§4Fila de abajo: Master Mode", "", "§7Entra solo o en grupo (hasta 5).", "§7Tu Pokémon lucha a tu lado en tiempo real."), null);
        m.marco(Items.PURPLE_STAINED_GLASS_PANE).abrir(p);
    }

    // ------------------------------------------------------------------ clases
    public static void clases(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Menu m = new Menu(T + "Clases", 3);
        int i = 11;
        for (Clases.Def c : Clases.DEFS.values()) {
            boolean sel = c.id.equals(pf.clase);
            m.poner(i++, Menu.icono(Objetos.arma(c), c.color + "§l" + c.nombre + (sel ? " §a(elegida)" : ""), "§7" + c.descripcion, "§8Nivel de clase " + pf.nivelClase(c.id), "",
                "§fHabilidad §7(clic derecho): " + c.activa, "§fDefinitiva §7(agachado + clic derecho): §d" + c.definitiva, "§fPasiva: §7" + c.pasiva, "", sel ? "§aYa es tu clase" : "§e▶ Clic para elegir"),
                (pl, d, s) -> { Comandos.elegirClase(pl, c.id); clases(pl); });
        }
        m.poner(22, Menu.icono(Items.ARROW, "§7← Volver"), (pl, d, s) -> principal(pl));
        m.marco(Items.BLACK_STAINED_GLASS_PANE).abrir(p);
    }

    // ------------------------------------------------------------------ perfil
    public static void perfil(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Menu m = new Menu(T + "Perfil", 4);
        m.poner(10, Menu.icono("corona", "§b§lNivel de mazmorra " + pf.nivel(), "§7XP: §f" + pf.xp + " §8/ " + Perfil.xpPara(pf.nivel() + 1)), null);
        m.poner(11, Menu.icono("esencia", "§d§lEsencias", "§dEspectral: §f" + pf.esencia("espectral"), "§aSilvestre: §f" + pf.esencia("silvestre"), "§6Telúrica: §f" + pf.esencia("telurica"), "§6Créditos: §f" + net.quantum.dungeons.progression.Creditos.fmt(pf.creditos), "§bEsencia Pokémon: §f" + pf.esencia), null);
        m.poner(12, Menu.icono("espada", "§c§lCombate", "§7Enemigos derrotados: §f" + pf.enemigos, "§7Muertes: §f" + pf.muertes, "§7Reanimaciones: §f" + pf.revividos), null);
        m.poner(13, Menu.icono("finder", "§b§lExploración", "§7Secretos: §f" + pf.secretos, "§7Partidas: §f" + pf.partidas), null);
        int i = 19;
        for (Clases.Def c : Clases.DEFS.values()) m.poner(i++, Menu.icono(Objetos.arma(c), c.color + c.nombre + " §7nivel §f" + pf.nivelClase(c.id), "§7XP: §f" + pf.xpClase.getOrDefault(c.id, 0L)), null);
        StringBuilder h = new StringBuilder();
        for (int k = 0; k < Math.min(8, pf.historial.size()); k++) h.append("§7").append(pf.historial.get(k)).append("\n");
        m.poner(15, Menu.icono("pergamino", "§f§lHistorial", h.length() == 0 ? "§8Sin partidas" : h.toString().trim()), null);
        StringBuilder j = new StringBuilder();
        for (BossDef b : Cfg.JEFES.values()) { int n = pf.jefesDerrotados.getOrDefault(b.id, 0); if (n > 0) j.append("§a✔ §f").append(b.nombre).append(" §7x").append(n).append("\n"); }
        m.poner(16, Menu.icono("jefe", "§c§lColección de jefes", j.length() == 0 ? "§8Ninguno todavía" : j.toString().trim()), null);
        m.poner(14, Menu.icono(Items.SMITHING_TABLE, "§5§lEquipo y forja", "§7Tus armas, el Forjador de Esencias,", "§7el mercado y tu cartera."), (pl, d, s) -> MenusEquipo.equipo(pl));
        m.poner(31, Menu.icono(Items.ARROW, "§7← Volver"), (pl, d, s) -> principal(pl));
        m.marco(Items.BLACK_STAINED_GLASS_PANE).abrir(p);
    }

    public static void reliquias(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Menu m = new Menu(T + "Reliquias", 4);
        int i = 0;
        for (var r : new ArrayList<>(pf.reliquias)) {
            var ra = net.quantum.dungeons.reward.Reliquias.rareza(r.rareza);
            boolean eq = r.id.equals(pf.reliquiaEquipada);
            m.poner(i++, Menu.icono(net.quantum.dungeons.reward.Reliquias.icono(r), ra.color() + r.nombre, net.quantum.dungeons.reward.Reliquias.lore(r, eq)), (pl, der, sh) -> {
                if (der) {
                    if (eq) { Txt.msg(pl, "&cNo puedes reciclar la reliquia equipada."); return; }
                    pf.reliquias.remove(r); long v = (long) ra.valor() * (1 + r.mejoras); pf.esencia += v;
                    Txt.msg(pl, "&a" + Txt.CHECK + " Reciclaste " + ra.color() + r.nombre + " &8· &d+" + v + " Esencia");
                } else if (sh) {
                    int c = net.quantum.dungeons.reward.Reliquias.costoMejora(r);
                    if (r.mejoras >= 10) { Txt.msg(pl, "&eEsta reliquia ya está al máximo (+10)."); return; }
                    if (pf.esencia < c) { Txt.msg(pl, "&cTe faltan " + (c - pf.esencia) + " de Esencia."); return; }
                    pf.esencia -= c; r.mejoras++;
                    Txt.msg(pl, "&b" + Txt.ESTRELLA + " " + r.nombre + " mejorada a &e+" + r.mejoras);
                } else { pf.reliquiaEquipada = eq ? "" : r.id; }
                Datos.marcar(); reliquias(pl);
            });
        }
        m.poner(31, Menu.icono(Items.ARROW, "§7← Volver"), (pl, d, s) -> perfil(pl));
        m.abrir(p);
    }

    // ------------------------------------------------------------------ grupo y finder
    public static void grupo(ServerPlayerEntity p) {
        Grupo g = Grupos.crear(p);
        Menu m = new Menu(T + "Tu grupo", 4);
        int i = 11;
        for (UUID u : g.miembros) {
            ServerPlayerEntity o = QuantumDungeons.jugador(u);
            Perfil pf = Datos.perfil(u, null);
            Clases.Def c = Clases.DEFS.getOrDefault(pf.clase, Clases.DEFS.get("asesino"));
            ItemStack cabeza = new ItemStack(Items.PLAYER_HEAD);
            if (o != null) cabeza.set(net.minecraft.component.DataComponentTypes.PROFILE, new net.minecraft.component.type.ProfileComponent(o.getGameProfile()));
            m.poner(i++, Menu.icono(cabeza, (u.equals(g.lider) ? "§6★ " : "§f") + pf.nombre, c.color + c.nombre + " §8· §bNv " + pf.nivel(), g.listos.contains(u) ? "§a✔ Listo" : "§7Esperando", o == null ? "§cDesconectado" : ""), null);
        }
        boolean lider = g.lider.equals(p.getUuid());
        FloorDef f = Cfg.PISOS.get(g.piso);
        m.poner(24, Menu.icono(g.publico ? Items.LIME_DYE : Items.GRAY_DYE, g.publico ? "§a§lGrupo público" : "§7§lGrupo privado", "§7Clic: cambiar.", "§8Para invitar: /dungeons party invite <jugador>"),
            lider ? (pl, d, s) -> { g.publico = !g.publico; grupo(pl); } : null);
        net.quantum.dungeons.instance.Dificultad df = net.quantum.dungeons.instance.Dificultad.de(g.dificultad);
        m.poner(20, Menu.icono("dificultad", df.color() + "§lDificultad: " + df.nombre(), "§7" + df.descripcion(), "§7Vida x" + df.vida() + " §8· §7Daño x" + df.danio() + " §8· §7Botín x" + df.botin(), lider ? "§eClic: cambiar." : "§8Solo el líder la cambia."),
            lider ? (pl, d, s) -> { g.dificultad = df.siguiente().id(); grupo(pl); } : null);
        if (lider) m.poner(19, Menu.icono("finder", "§a§lInvitar jugadores", "§7Clic: elige a quién invitar."), (pl, d, s) -> invitar(pl));
        m.poner(22, Menu.icono("portal", "§d§lEmpezar: " + (f == null ? g.piso : f.nombre), lider ? "§7Clic: pedir [LISTO] al grupo." : "§7Solo el líder puede empezar."),
            lider ? (pl, d, s) -> { pl.closeHandledScreen(); Comandos.unirse(pl, null); } : null);
        m.poner(27, Menu.icono(Items.ARROW, "§7← Volver"), (pl, d, s) -> principal(pl));
        m.poner(35, Menu.icono("salir", "§cSalir del grupo"), (pl, d, s) -> { Grupos.salir(pl.getUuid()); principal(pl); });
        m.marco(Items.CYAN_STAINED_GLASS_PANE).abrir(p);
    }
    /** Lista de jugadores conectados para invitarlos al grupo con un clic. */
    public static void invitar(ServerPlayerEntity p) {
        Menu m = new Menu(T + "Invitar al grupo", 6);
        int i = 10;
        for (ServerPlayerEntity o : QuantumDungeons.server.getPlayerManager().getPlayerList()) {
            if (o == p || Grupos.de(o.getUuid()) != null || i > 43) continue;
            if (i % 9 == 8) i += 2;
            Perfil pf = Datos.perfil(o.getUuid(), o.getGameProfile().getName());
            ItemStack cabeza = new ItemStack(Items.PLAYER_HEAD);
            cabeza.set(net.minecraft.component.DataComponentTypes.PROFILE, new net.minecraft.component.type.ProfileComponent(o.getGameProfile()));
            m.poner(i++, Menu.icono(cabeza, "§f" + o.getGameProfile().getName(), "§bNivel de mazmorra " + pf.nivel(), "§aClic: invitar"), (pl, d, s) -> { Grupos.invitar(pl, o); invitar(pl); });
        }
        if (i == 10) m.poner(22, Menu.icono("pergamino", "§7No hay jugadores libres conectados"), null);
        m.poner(49, Menu.icono(Items.ARROW, "§7← Volver al grupo"), (pl, d, s) -> grupo(pl));
        m.marco(Items.CYAN_STAINED_GLASS_PANE).abrir(p);
    }
    public static void finder(ServerPlayerEntity p) {
        Menu m = new Menu(T + "Party Finder", 4);
        int i = 10;
        for (Grupo g : Grupos.TODOS) {
            if (!g.publico || QuantumDungeons.instancias.de(g.lider) != null || i > 25) continue;
            FloorDef f = Cfg.PISOS.get(g.piso);
            Set<String> cl = new TreeSet<>();
            for (UUID u : g.miembros) cl.add(Datos.perfil(u, null).clase);
            String lider = Datos.perfil(g.lider, null).nombre;
            m.poner(i++, Menu.icono("grupo", "§f" + lider, "§d" + (f == null ? g.piso : f.nombre), "§7" + g.miembros.size() + "/" + Cfg.general.maxJugadoresGrupo + " jugadores", "§7Clases: §f" + String.join(", ", cl),
                "§7Nivel mínimo: §f" + g.nivelMinimo, g.descripcion.isEmpty() ? "" : "§f“" + g.descripcion + "”", "", "§a▶ Clic para unirte"), (pl, d, s) -> { pl.closeHandledScreen(); Grupos.unir(pl, g); });
            if (i % 9 == 8) i += 2;
        }
        if (i == 10) m.poner(13, Menu.icono("pergamino", "§7No hay grupos públicos", "§7Publica el tuyo desde §bGrupo§7."), null);
        m.poner(31, Menu.icono(Items.ARROW, "§7← Volver"), (pl, d, s) -> principal(pl));
        m.marco(Items.YELLOW_STAINED_GLASS_PANE).abrir(p);
    }

    // ------------------------------------------------------------------ reciclador
    public static void reciclador(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Menu m = new Menu(T + "Reciclador Pokémon", 5);
        m.poner(4, Menu.icono("esencia", "§b§lEsencia Pokémon: §f" + pf.esencia, "§7Clic izquierdo en un Pokémon: §amejorarlo§7 (gasta Esencia).",
            "§7Clic derecho: §creciclarlo§7 (lo pierdes y ganas Esencia).", "", "§8El refuerzo solo cuenta dentro de las mazmorras:", "§8+2% de daño y +3% de vida por nivel (máx. 50)."), null);
        int i = 19;
        List<Pokemon> eq = new ArrayList<>();
        for (Pokemon pk : Cobblemon.INSTANCE.getStorage().getParty(p)) if (pk != null) eq.add(pk);
        for (Pokemon pk : eq) {
            int poder = Instancia.poderPokemon(pk);
            m.poner(i++, poke(pk, "§f" + pk.getSpecies().getTranslatedName().getString() + " §7nv " + pk.getLevel() + (pk.getShiny() ? " §e✦" : ""),
                "§dRefuerzo de mazmorra: §f" + poder + "/50", "", "§a◀ Izquierdo: mejorar §7(" + coste(poder) + " Esencia)", "§c▶ Derecho: reciclar §7(+" + valor(pk) + " Esencia)"),
                (pl, der, sh) -> { if (der) confirmar(pl, pk); else mejorar(pl, pk); });
        }
        m.poner(40, Menu.icono(Items.ARROW, "§7← Volver"), (pl, d, s) -> principal(pl));
        m.marco(Items.MAGENTA_STAINED_GLASS_PANE).abrir(p);
    }
    static int coste(int poder) { return 15 + poder * 10; }
    static int valor(Pokemon pk) {
        boolean leg = pk.isLegendary() || pk.isMythical();
        return 5 + pk.getLevel() / 4 + (pk.getShiny() ? 40 : 0) + (leg ? 60 : 0);
    }
    static void mejorar(ServerPlayerEntity p, Pokemon pk) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        int poder = Instancia.poderPokemon(pk);
        if (poder >= 50) { Txt.msg(p, "&dEse Pokémon ya tiene el refuerzo máximo."); return; }
        int c = coste(poder);
        if (pf.esencia < c) { Txt.msg(p, "&cTe falta Esencia Pokémon: &f" + pf.esencia + "/" + c + "&c. Juega mazmorras o recicla Pokémon."); p.playSoundToPlayer(SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.MASTER, 0.6f, 1); return; }
        pf.esencia -= c;
        pk.getPersistentData().putInt("qd_poder", poder + 1);
        Datos.guardarPerfiles();
        p.playSoundToPlayer(SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.MASTER, 0.8f, 1.3f);
        Txt.msg(p, "&d" + Txt.CRISTAL + " &f" + pk.getSpecies().getTranslatedName().getString() + " &dsube a refuerzo &f" + (poder + 1) + "&d.");
        reciclador(p);
    }
    static void confirmar(ServerPlayerEntity p, Pokemon pk) {
        Menu m = new Menu(T + "¿Reciclar?", 3);
        m.poner(13, poke(pk, "§c§l¿Reciclar a " + pk.getSpecies().getTranslatedName().getString() + "?", "§7Nivel " + pk.getLevel(), "§cLo perderás para siempre.", "§dRecibirás " + valor(pk) + " Esencia Pokémon."), null);
        m.poner(11, Menu.icono(Items.LIME_CONCRETE, "§a§lSÍ, reciclar"), (pl, d, s) -> reciclar(pl, pk));
        m.poner(15, Menu.icono(Items.RED_CONCRETE, "§c§lNo, cancelar"), (pl, d, s) -> reciclador(pl));
        m.marco(Items.RED_STAINED_GLASS_PANE).abrir(p);
    }
    static void reciclar(ServerPlayerEntity p, Pokemon pk) {
        var party = Cobblemon.INSTANCE.getStorage().getParty(p);
        int n = 0; boolean esta = false;
        for (Pokemon x : party) if (x != null) { n++; if (x == pk) esta = true; }
        if (!esta) { Txt.msg(p, "&cEse Pokémon ya no está en tu equipo."); reciclador(p); return; }
        if (n <= 1) { Txt.msg(p, "&cNo puedes reciclar tu único Pokémon."); reciclador(p); return; }
        if (QuantumDungeons.instancias.de(p.getUuid()) != null) { Txt.msg(p, "&cNo puedes reciclar dentro de una mazmorra."); return; }
        if (com.cobblemon.mod.common.battles.BattleRegistry.getBattleByParticipatingPlayer(p) != null) { Txt.msg(p, "&cNo puedes reciclar en combate."); return; }
        int v = valor(pk);
        if (pk.getEntity() != null) net.quantum.dungeons.core.Rf.call(pk, "recall");
        if (!party.remove(pk)) { Txt.msg(p, "&cNo se pudo reciclar."); return; }
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        pf.esencia += v; pf.reciclados++;
        Datos.guardarPerfiles();
        QuantumDungeons.LOG.info("[Dungeons] {} recicló {} nv{} (+{} esencia)", p.getGameProfile().getName(), pk.getSpecies().getName(), pk.getLevel(), v);
        p.playSoundToPlayer(SoundEvents.BLOCK_GRINDSTONE_USE, SoundCategory.MASTER, 0.8f, 1);
        Txt.msg(p, "&d" + Txt.CRISTAL + " Reciclado. &f+" + v + " Esencia Pokémon &8(total " + pf.esencia + ")");
        reciclador(p);
    }

    // ------------------------------------------------------------------ resultados
    public static void resultados(ServerPlayerEntity p) {
        Recompensas.Resultado r = Recompensas.ULTIMO.get(p.getUuid());
        if (r == null) { Txt.msg(p, "&7Todavía no has terminado ninguna expedición desde el último reinicio."); return; }
        Menu m = new Menu(T + "Resultados · " + r.piso, 5);
        Item cofre = switch (r.rango) { case "S+" -> Items.BEACON; case "S" -> Items.DIAMOND_BLOCK; case "A" -> Items.GOLD_BLOCK; case "B" -> Items.IRON_BLOCK; case "C" -> Items.COPPER_BLOCK; default -> Items.CHEST; };
        m.poner(4, Menu.icono(cofre, (r.victoria ? "§a§l¡VICTORIA! " : "§c§lDERROTA ") + "§fRango " + net.quantum.dungeons.scoring.Puntuacion.color(r.rango) + "§l" + r.rango,
            "§7Total: §f" + r.puntos[4] + " puntos", "§7Cofre " + Recompensas.cofre(r.rango) + (r.primera ? " §6(¡primera vez! botín x2)" : "")), null);
        m.poner(10, Menu.icono("espada", "§c§lHabilidad §f" + r.puntos[0] + "/100", "§7Muertes y fallos de puzle restan."), null);
        m.poner(11, Menu.icono("finder", "§b§lExploración §f" + r.puntos[1] + "/100", "§7Salas limpias y secretos."), null);
        m.poner(12, Menu.icono("tiempo", "§e§lVelocidad §f" + r.puntos[2] + "/100", "§7Tiempo frente al objetivo del piso."), null);
        m.poner(13, Menu.icono("corona", "§d§lBonus §f+" + r.puntos[3], "§7Miniboss, enemigos y jefe."), null);
        m.poner(15, Menu.icono("resultado", "§b§l+" + r.xp + " XP de mazmorra"), null);
        m.poner(16, Menu.icono("esencia", "§d§l+" + r.esencia + " Esencia"), null);
        int i = 28;
        for (ItemStack st : r.objetos) { if (i > 34) break; m.poner(i++, st.copy(), null); }
        m.poner(40, Menu.icono(Items.ARROW, "§7Menú de mazmorras"), (pl, d, s) -> principal(pl));
        m.marco(Items.ORANGE_STAINED_GLASS_PANE).abrir(p);
    }
}

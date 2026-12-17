package net.quantum.dungeons.core;

import net.quantum.dungeons.boss.BossDef;
import net.quantum.dungeons.instance.FloorDef;
import net.quantum.dungeons.instance.GengarClasico;
import net.quantum.dungeons.instance.FloorDef.EnemyDef;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Contenido inicial funcional: Entrada, F1-F7 y M1-M7 con sus jefes. Solo se escribe si el archivo no existe. */
public final class Defaults {
    private Defaults() {}
    /** Reescribe pisos y jefes por defecto (cambio de versión del contenido). */
    public static boolean forzar;

    public static Cfg.Recompensas recompensas() {
        Cfg.Recompensas r = new Cfg.Recompensas();
        r.rangos.add(rango("S+", 300, "&d", "tokens dar {jugador} {tokens3}", "cobbledollars give {jugador} {dinero3}", "give {jugador} cobblemon:rare_candy 3"));
        r.rangos.add(rango("S", 270, "&6", "tokens dar {jugador} {tokens2}", "cobbledollars give {jugador} {dinero2}", "give {jugador} cobblemon:rare_candy 2"));
        r.rangos.add(rango("A", 230, "&a", "tokens dar {jugador} {tokens}", "cobbledollars give {jugador} {dinero}", "give {jugador} cobblemon:rare_candy 1"));
        r.rangos.add(rango("B", 160, "&b", "cobbledollars give {jugador} {dinero}", "give {jugador} cobblemon:ultra_ball 3"));
        r.rangos.add(rango("C", 100, "&e", "cobbledollars give {jugador} {mitad}"));
        r.rangos.add(rango("D", 0, "&7", "give {jugador} cobblemon:poke_ball 3"));
        r.primeraVez.add("tokens dar {jugador} {tokens}");
        return r;
    }
    static Cfg.Rango rango(String n, int min, String c, String... cmds) { Cfg.Rango r = new Cfg.Rango(); r.rango = n; r.minimo = min; r.color = c; r.comandos.addAll(List.of(cmds)); return r; }

    static EnemyDef e(String esp, String rol, int peso) { return new EnemyDef(esp, rol, peso); }
    static BossDef.Fase fase(double hp, String nombre, String msg, int intervalo, String... ataques) {
        BossDef.Fase f = new BossDef.Fase(); f.hpBajo = hp; f.nombre = nombre; f.mensaje = msg; f.intervalo = intervalo; f.ataques.addAll(List.of(ataques)); return f;
    }

    static FloorDef piso(String id, int orden, String nombre, String tema, String req, int nivelMin, int nivelEnem, int salas, String jefe,
                         String pared, String suelo, String luz, EnemyDef mini, EnemyDef... enem) {
        FloorDef f = new FloorDef();
        f.id = id; f.orden = orden; f.nombre = "Piso " + orden + " · " + nombre; f.tema = tema; f.requisito = req; f.nivelMinimo = nivelMin; f.nivelEnemigos = nivelEnem;
        f.salasCombate = salas; f.jefe = jefe; f.bloquePared = pared; f.bloqueSuelo = suelo; f.bloqueLuz = luz; f.miniboss = mini;
        f.enemigos.addAll(List.of(enem)); f.xp = 80 + orden * 60; f.tiempoPar = 420 + orden * 60;
        return f;
    }

    static List<Object[]> contenido() {
        List<Object[]> l = new ArrayList<>();
        // ---- pisos normales
        l.add(new Object[]{piso("entrada", 0, "Ruinas del Origen", "Tutorial: combate híbrido, secretos, puertas y reanimación", null, 0, 10, 2, "golem_guardian",
            "minecraft:mossy_stone_bricks", "minecraft:stone_bricks", "minecraft:glowstone", e("onix", "tanque", 1),
            e("geodude", "melee", 10), e("rattata", "veloz", 8), e("zubat", "veloz", 6), e("sandshrew", "melee", 6)),
            jefe("golem_guardian", "Golem Guardián", "golem", 18, 260, 3, fase(1.0, "Despertar", "&7El Golem Guardián se sacude el polvo de siglos...", 70, "onda", "embestida"),
                fase(0.5, "Avalancha", "&6¡El Golem se enfurece y hace temblar las ruinas!", 55, "onda", "lluvia", "embestida"))});
        l.add(new Object[]{GengarClasico.piso(), GengarClasico.jefe()});
        l.add(new Object[]{rillaboomPiso(), rillaboomJefe()});
        l.add(new Object[]{piso("f3", 3, "Santuario de la Resonancia", "Convergencia celular, ondas tectónicas y líneas de energía", "f2", 6, 40, 5, "zygarde_resonancia",
            "minecraft:deepslate_tiles", "minecraft:polished_deepslate", "minecraft:verdant_froglight", e("flygon", "distancia", 1),
            e("golett", "tanque", 7), e("trapinch", "melee", 8), e("vibrava", "veloz", 7), e("gabite", "melee", 5), e("claydol", "distancia", 4)),
            zygardeJefe()});
        l.add(new Object[]{piso("f4", 4, "Arena Primordial", "Oleadas, invocaciones y ataques desde todas partes", "f3", 9, 50, 6, "zarude_jungla",
            "minecraft:mossy_cobblestone", "minecraft:moss_block", "minecraft:shroomlight", e("tangrowth", "tanque", 1),
            e("scyther", "veloz", 8), e("heracross", "melee", 8), e("vileplume", "distancia", 6), e("breloom", "melee", 6), e("ludicolo", "sanador", 3)),
            jefe("zarude_jungla", "Zarude, Dominador de la Jungla", "zarude", 60, 1400, 7,
                invocar(fase(1.0, "La jungla despierta", "&2¡Esta arena es mi territorio!", 45, "embestida", "onda"), "scyther", 3),
                invocar(fase(0.5, "Llamada de la manada", "&2¡A mí, la manada!", 40, "lluvia", "embestida", "curar"), "heracross", 3))});
        l.add(new Object[]{piso("f5", 5, "Palacio del Engaño", "Clones idénticos: encuentra al verdadero", "f4", 12, 60, 6, "zoroark_engano",
            "minecraft:red_nether_bricks", "minecraft:nether_bricks", "minecraft:crimson_hyphae", e("hypno", "distancia", 1),
            e("zorua", "emboscada", 10), e("sableye", "emboscada", 6), e("mismagius", "distancia", 6), e("honchkrow", "veloz", 6), e("liepard", "veloz", 6)),
            jefe("zoroark_engano", "Zoroark de Hisui, Maestro del Engaño", "zoroark", 70, 1500, 8,
                clonesFase(fase(1.0, "Ilusión", "&4¿Estás seguro de a quién golpeas?", 40, "proyectil", "embestida", "invisible"), 4),
                clonesFase(fase(0.4, "Palacio de espejos", "&4Mil reflejos, una sola verdad.", 35, "circulo", "embestida", "laser"), 6))});
        l.add(new Object[]{piso("f6", 6, "Santuario de los Colosos", "Gigantes antiguos y núcleos que destruir", "f5", 15, 70, 7, "regigigas_titan",
            "minecraft:chiseled_stone_bricks", "minecraft:cracked_stone_bricks", "minecraft:ochre_froglight", e("golurk", "tanque", 1),
            e("golem", "tanque", 8), e("bronzong", "tanque", 6), e("claydol", "distancia", 6), e("rhyperior", "melee", 6), e("probopass", "distancia", 4)),
            jefe("regigigas_titan", "Regigigas, Titán Primordial", "regigigas", 80, 2400, 10,
                inmune(invocar(fase(1.0, "Los guardianes", "&eLos tres golems protegen el sueño del titán.", 60, "onda"), "regirock", 1)),
                invocar(fase(0.7, "Hielo y acero", "&e¡Regice y Registeel acuden!", 50, "onda", "circulo"), "registeel", 1),
                fase(0.35, "Despertar del titán", "&6&l¡REGIGIGAS DESPIERTA!", 35, "onda", "embestida", "lluvia", "circulo"))});
        l.add(new Object[]{piso("f7", 7, "Fractura Dimensional", "Distorsión del espacio-tiempo y fases cooperativas", "f6", 18, 80, 8, "necrozma_fractura",
            "minecraft:end_stone_bricks", "minecraft:obsidian", "minecraft:end_rod", e("giratina", "tanque", 1),
            e("sigilyph", "distancia", 8), e("bronzong", "tanque", 6), e("beheeyem", "distancia", 6), e("hydreigon", "melee", 4), e("deoxys", "veloz", 2)),
            jefe("necrozma_fractura", "Necrozma, el Prisma Roto", "necrozma", 90, 4000, 12,
                invocar(fase(1.0, "Guardián del tiempo", "&dDialga distorsiona el tiempo a su alrededor.", 45, "laser", "circulo"), "dialga", 1),
                invocar(fase(0.75, "Guardián del espacio", "&dPalkia rasga el espacio.", 40, "onda", "proyectil"), "palkia", 1),
                invocar(fase(0.5, "Mundo distorsión", "&5Giratina emerge de la sombra.", 38, "embestida", "lluvia", "invisible"), "giratina", 1),
                fase(0.2, "Ultra Necrozma", "&f&l¡LUZ CEGADORA!", 25, "laser", "lluvia", "onda", "circulo", "escudo"))});
        // ---- master mode: requiere F7 y el piso anterior, enemigos y jefes con ataques extra
        String[] base = {"f1", "f2", "f3", "f4", "f5", "f6", "f7"};
        for (int i = 0; i < 7; i++) l.add(null); // marcador, se generan en escribirSiFaltan
        return l;
    }

    // ---- F2 · Rillaboom Gigamax (sustituye a Volcarona; el archivo antiguo de Volcarona se conserva)
    static FloorDef rillaboomPiso() {
        return piso("f2", 2, "Selva del Tambor Ancestral", "Ritmo, raíces y tambores: seguid el compás de la selva", "f1", 3, 30, 5, "rillaboom_gmax",
            "minecraft:mud_bricks", "minecraft:moss_block", "minecraft:shroomlight", e("thwackey", "tanque", 1),
            e("grookey", "melee", 10), e("steenee", "veloz", 7), e("tangela", "tanque", 6), e("leafeon", "distancia", 4), e("breloom", "melee", 4));
    }
    static BossDef rillaboomJefe() {
        BossDef b = alfa("rillaboom_gmax", "Rillaboom Gigamax · Tambor de la Selva", "rillaboom", 40, 660, 5.8, "GREEN",
            fase(1.0, "Ritmo de la selva", "&2Rillaboom marca el compás. ¡Salta las ondas y sal de las raíces marrones!", 70, "rb_tambor", "rb_raices", "rb_hojas"),
            invocar(fase(0.66, "Raíces del bosque", "&2¡Se alza el Escudo de la Selva! Seguid el orden de los tambores.", 72, "rb_raices", "rb_hojas", "rb_tambor"), "thwackey", 2),
            fase(0.33, "G-Max Drum Solo", "&2&l¡Rillaboom Gigamax toca su solo final!", 54, "rb_drum_solo", "rb_tambor", "rb_raices", "rb_hojas"));
        b.props = "dynamax_form=gmax";   // forma Gigamax real de Cobblemon/Mega Showdown, no un Rillaboom escalado
        b.mecanica = "rillaboom";
        return b;
    }
    // ---- F3 · Zygarde: 10 % -> 50 % -> Completo sin reiniciar vida, daño registrado ni victoria
    static BossDef zygardeJefe() {
        BossDef b = alfa("zygarde_resonancia", "Zygarde · Núcleo de la Resonancia", "zygarde", 50, 950, 7, "GREEN",
            forma(fase(1.0, "Forma 10 %", "&aEl núcleo despierta. ¡Evita los canales de energía!", 73, "fractura", "pulso_tectonico"), "percent_cells=10"),
            forma(inmune(invocar(fase(0.66, "Forma 50 %", "&aLas células se reúnen. ¡Romped la red y tocad las células!", 80, "fractura", "red_celular"), "claydol", 3)), "percent_cells=50"),
            forma(fase(0.30, "Zygarde Completo", "&2&l¡Orden absoluto! Ocupad los núcleos, saltad las ondas.", 57, "fractura", "red_celular", "pulso_tectonico"), "percent_cells=complete"));
        b.props = "percent_cells=10";
        b.mecanica = "zygarde";
        return b;
    }
    static BossDef.Fase forma(BossDef.Fase f, String forma) { f.forma = forma; return f; }

    /**
     * Contenido 6: Rillaboom Gigamax sustituye a Volcarona en F2 (y su versión master) y Zygarde gana sus formas.
     * Hace copia .pre-rpg6.bak de cada archivo que toca y conserva vida, daño, salas y opciones del administrador.
     */
    static void migrarJefesRpg() {
        try {
            FloorDef nuevo = rillaboomPiso();
            for (String rel : List.of("floors/02_f2.json", "floors/12_m2.json")) {
                var archivo = Cfg.DIR.resolve(rel);
                if (!Files.exists(archivo)) continue;
                FloorDef viejo = Cfg.G.fromJson(Files.readString(archivo), FloorDef.class);
                if (viejo == null || viejo.jefe == null || !viejo.jefe.startsWith("volcarona_sol")) continue;
                respaldar(archivo);
                boolean master = viejo.jefe.endsWith("_master");
                viejo.jefe = master ? "rillaboom_gmax_master" : "rillaboom_gmax";
                viejo.nombre = master ? "Master 2 · Selva del Tambor Ancestral" : nuevo.nombre;
                viejo.tema = nuevo.tema; viejo.enemigos = nuevo.enemigos; viejo.miniboss = nuevo.miniboss;
                viejo.bloquePared = nuevo.bloquePared; viejo.bloqueSuelo = nuevo.bloqueSuelo; viejo.bloqueLuz = nuevo.bloqueLuz;
                if (!Files.exists(Cfg.DIR.resolve("bosses/" + viejo.jefe + ".json"))) throw new IllegalStateException("falta bosses/" + viejo.jefe + ".json");
                Cfg.escribir(archivo, viejo);
            }
            BossDef z = zygardeJefe();
            for (String id : List.of("zygarde_resonancia", "zygarde_resonancia_master")) {
                var archivo = Cfg.DIR.resolve("bosses/" + id + ".json");
                if (!Files.exists(archivo)) continue;
                BossDef viejo = Cfg.G.fromJson(Files.readString(archivo), BossDef.class);
                if (viejo == null || (viejo.mecanica != null && !viejo.mecanica.isBlank())) continue;
                respaldar(archivo);
                viejo.props = z.props; viejo.mecanica = z.mecanica;
                for (int i = 0; i < Math.min(3, viejo.fases.size()); i++) viejo.fases.get(i).forma = z.fases.get(i).forma;
                Cfg.escribir(archivo, viejo);
            }
        } catch (Exception ex) { Cfg.ERRORES.add("migración jefes RPG: " + ex.getMessage()); }
    }
    static void respaldar(java.nio.file.Path archivo) throws java.io.IOException {
        var respaldo = archivo.resolveSibling(archivo.getFileName() + ".pre-rpg6.bak");
        if (!Files.exists(respaldo)) Files.copy(archivo, respaldo);
    }

    static BossDef.Fase clonesFase(BossDef.Fase f, int n) { f.clones = n; return f; }
    static BossDef.Fase invocar(BossDef.Fase f, String esp, int n) { f.invocar = esp; f.invocarN = n; return f; }
    static BossDef.Fase inmune(BossDef.Fase f) { f.inmuneHastaInvocados = true; return f; }
    static BossDef alfa(String id, String nombre, String especie, int nivel, double hp, double danio, String color, BossDef.Fase... fases) {
        BossDef b = new BossDef(); b.id = id; b.nombre = nombre; b.especie = especie; b.nivel = nivel;
        b.hp = hp; b.danio = danio; b.color = color; b.enrageSegundos = 420; b.fases.addAll(List.of(fases));
        b.estiloAlpha = true;
        b.dialogoInicio.add("&7" + nombre + " &7custodia el último sello de la expedición.");
        return b;
    }

    /** Migra solamente los tres pisos conocidos. Conserva salas, tamaños, multiplicadores y demás opciones del administrador. */
    static void migrarAlpha() {
        var antiguos = java.util.Map.of("f1", "gengar_ilusiones", "f2", "dusknoir_almas", "f3", "genesect_experimental");
        for (Object[] o : contenido()) {
            if (o == null) continue;
            FloorDef nuevo = (FloorDef)o[0]; BossDef jefe = (BossDef)o[1];
            if (!antiguos.containsKey(nuevo.id)) continue;
            var archivo = Cfg.DIR.resolve("floors/" + String.format("%02d", nuevo.orden) + "_" + nuevo.id + ".json");
            if (!Files.exists(archivo)) continue;
            try {
                FloorDef viejo = Cfg.G.fromJson(Files.readString(archivo), FloorDef.class);
                if (viejo == null || !antiguos.get(nuevo.id).equals(viejo.jefe)) continue;
                var respaldo = archivo.resolveSibling(archivo.getFileName() + ".pre-alpha-v5.bak");
                if (!Files.exists(respaldo)) Files.copy(archivo, respaldo);
                // Comprobar que el nuevo jefe se puede leer antes de apuntar hacia él.
                var destino = Cfg.DIR.resolve("bosses/" + jefe.id + ".json");
                if (!Files.exists(destino)) Cfg.escribir(destino, jefe);
                BossDef comprobado = Cfg.G.fromJson(Files.readString(destino), BossDef.class);
                if (comprobado == null || !jefe.id.equals(comprobado.id)) throw new IllegalStateException("jefe nuevo no válido");
                viejo.jefe = nuevo.jefe; viejo.nombre = nuevo.nombre; viejo.tema = nuevo.tema;
                viejo.enemigos = nuevo.enemigos; viejo.miniboss = nuevo.miniboss;
                Cfg.escribir(archivo, viejo);
                FloorDef guardado = Cfg.G.fromJson(Files.readString(archivo), FloorDef.class);
                if (!nuevo.jefe.equals(guardado.jefe)) throw new IllegalStateException("no se guardó la migración");
            } catch (Exception ex) { Cfg.ERRORES.add("migración Alpha " + nuevo.id + ": " + ex.getMessage()); }
        }
    }

    static BossDef jefe(String id, String nombre, String esp, int nivel, double hp, double danio, BossDef.Fase... fases) {
        BossDef b = new BossDef(); b.id = id; b.nombre = nombre; b.especie = esp; b.nivel = nivel; b.hp = hp * 1.6; b.danio = danio * 1.35; b.fases.addAll(List.of(fases));
        // fase extra en todos los jefes: furia final con ataques nuevos y un legendario de apoyo
        String[] apoyo = nivel < 30 ? new String[]{"zapdos", "moltres", "articuno"} : nivel < 60 ? new String[]{"latios", "heatran", "landorus"} : nivel < 85 ? new String[]{"kyurem", "lugia", "palkia"} : new String[]{"mewtwo", "rayquaza", "arceus"};
        b.fases.add(1, fase(0.85, "Portales", "&d" + nombre + " &7abre portales a su alrededor.", Math.max(30, fases[0].intervalo - 5), "portales", fases[0].ataques.isEmpty() ? "proyectil" : fases[0].ataques.get(0)));
        b.fases.get(1).hpBajo = 0.85;
        BossDef.Fase furia = invocar(fase(0.15, "Furia desatada", "&4&l" + nombre + " &cpierde el control: &f¡todo o nada!", 22, "meteoro", "vortice", "portales", "laser", "lluvia"), apoyo[Math.abs(id.hashCode()) % apoyo.length], 1);
        b.fases.add(furia);
        b.fases.sort((x, y) -> Double.compare(y.hpBajo, x.hpBajo));
        b.dialogoInicio.add("&7" + nombre + " &7los estaba esperando...");
        return b;
    }

    static BossDef aegislashOriginal() { return alfa("aegislash_bastion", "Aegislash · Centinela del Juramento", "aegislash", 30, 420, 4.8, "BLUE",
                fase(1.0, "Filo del juramento", "&bEl centinela desenvaina su acero. ¡Lee las marcas del suelo!", 66, "filo", "estocada"),
                inmune(invocar(fase(0.64, "Guardia real", "&b¡Rompe la formación de Honedge para desactivar el escudo!", 72, "filo", "contraataque"), "honedge", 2)),
                fase(0.30, "Sentencia", "&eLa guardia cae. ¡No permanezcas sobre las marcas!", 53, "filo", "estocada", "contraataque")); }

    public static void escribirSiFaltan() {
        // Conserva Aegislash para futuras expediciones, nunca sobreescribir su archivo.
        var aegislash = Cfg.DIR.resolve("bosses/aegislash_bastion.json");
        if (!Files.exists(aegislash)) Cfg.escribir(aegislash, aegislashOriginal());
        List<FloorDef> normales = new ArrayList<>();
        for (Object[] o : contenido()) {
            if (o == null) continue;
            FloorDef f = (FloorDef) o[0]; BossDef b = (BossDef) o[1];
            normales.add(f);
            escribirNuevo("floors/" + String.format("%02d", f.orden) + "_" + f.id + ".json", f);
            escribirNuevo("bosses/" + b.id + ".json", b);
        }
        for (FloorDef n : normales) {
            if (n.orden == 0) continue;
            FloorDef m = Cfg.G.fromJson(Cfg.G.toJson(n), FloorDef.class);
            m.id = "m" + n.orden; m.orden = 10 + n.orden; m.master = true; m.nombre = "Master " + n.orden + " · " + n.nombre.substring(n.nombre.indexOf("· ") + 2);
            m.requisito = n.orden == 1 ? "f7" : "m" + (n.orden - 1); m.nivelMinimo = 20 + n.orden * 3;
            m.nivelEnemigos = Math.min(100, n.nivelEnemigos + 20); m.multHp = 2.2; m.multDanio = 1.8; m.salasCombate = n.salasCombate + 1;
            m.modificadores = new ArrayList<>(List.of("elites", "curacion_reducida", "jefe_alterado")); m.xp = n.xp * 3;
            m.jefe = n.jefe + "_master";
            escribirNuevo("floors/" + (10 + n.orden) + "_" + m.id + ".json", m);
            try {
                BossDef b = Cfg.G.fromJson(Files.readString(Cfg.DIR.resolve("bosses/" + n.jefe + ".json")), BossDef.class);
                b.id = n.jefe + "_master"; b.nombre = "§c[M] §r" + b.nombre; b.hp *= 2.5; b.danio *= 1.8; b.enrageSegundos = 300;
                for (BossDef.Fase f : b.fases) { f.intervalo = Math.max(18, (int) (f.intervalo * 0.75)); if (!f.ataques.contains("lluvia")) f.ataques.add("lluvia"); if (f.clones > 0) f.clones += 2; }
                BossDef.Fase extra = fase(0.12, "Furia maestra", "&4&l¡ÚLTIMO ALIENTO!", 18, "laser", "onda", "lluvia", "circulo");
                b.fases.add(extra);
                escribirNuevo("bosses/" + b.id + ".json", b);
            } catch (Exception ignored) {}
        }
    }
    static void escribirNuevo(String rel, Object o) {
        var p = Cfg.DIR.resolve(rel);
        if (forzar || !Files.exists(p)) Cfg.escribir(p, o);
    }
}

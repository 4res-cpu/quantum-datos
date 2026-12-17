package net.quantum.dungeons.puzzle;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.quantum.dungeons.combat.Fx;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.instance.Obras;
import net.quantum.dungeons.instance.Sala;

import java.util.*;

/** Oráculo Pokédex: tres preguntas, se responde con clic derecho en el pilar correcto. Un fallo y se pierde. */
public class Quiz extends Puzle {
    static final String[][] BANCO = {
        {"¿Qué tipo es superefectivo contra Agua?", "Planta", "Fuego", "Roca"},
        {"¿En qué evoluciona Eevee con una Piedra Trueno?", "Jolteon", "Flareon", "Vaporeon"},
        {"¿Qué tipo es inmune al tipo Normal?", "Fantasma", "Roca", "Acero"},
        {"¿Cuántos tipos de Pokémon existen?", "18", "17", "16"},
        {"¿Qué legendario controla el tiempo?", "Dialga", "Palkia", "Giratina"},
        {"¿Qué Pokémon tiene el número 1 de la Pokédex?", "Bulbasaur", "Pikachu", "Mew"},
        {"¿De qué tipo es Gengar?", "Fantasma y Veneno", "Fantasma", "Siniestro"},
        {"¿Qué tipo es inmune a Tierra?", "Volador", "Planta", "Bicho"},
        {"¿Qué naturaleza sube Velocidad y baja Ataque Especial?", "Alegre", "Miedosa", "Firme"},
        {"¿Qué Pokémon solo aprende Transformación?", "Ditto", "Smeargle", "Mew"},
        {"¿Cuál es el máximo de EVs en una estadística?", "252", "255", "510"},
        {"¿Qué tipo es inmune a Dragón?", "Hada", "Acero", "Hielo"},
        {"¿En qué evoluciona Magikarp?", "Gyarados", "Milotic", "Sharpedo"},
        {"¿Qué objeto cambia el tipo de Arceus?", "Tabla", "Megapiedra", "Disco"},
        {"¿Qué tipo resiste el ataque Psíquico y además es inmune?", "Siniestro", "Acero", "Lucha"}};
    final List<BlockPos> pilares = new ArrayList<>();
    final List<String[]> preguntas = new ArrayList<>();
    int actual, correcta;
    final Entity[] carteles = new Entity[4];

    public Quiz(Sala s) { super(s); }
    public String nombre() { return "Oráculo Pokédex"; }
    public String instrucciones() { return "Responde 3 preguntas con clic derecho en el pilar correcto. Un solo error y el puzle se pierde."; }

    public void construir(int cx, int base, int cz, Random r) {
        BlockState[] col = {Blocks.RED_CONCRETE.getDefaultState(), Blocks.BLUE_CONCRETE.getDefaultState(), Blocks.LIME_CONCRETE.getDefaultState()};
        for (int i = 0; i < 3; i++) {
            BlockPos p = new BlockPos(cx - 5 + i * 5, base + 1, cz + 2);
            Obras.bloque(p, Blocks.POLISHED_BLACKSTONE.getDefaultState());
            Obras.bloque(p.up(), col[i]);
            pilares.add(p.up());
        }
        Obras.bloque(new BlockPos(cx, base + 1, cz - 5), Blocks.ENCHANTING_TABLE.getDefaultState());
        List<String[]> b = new ArrayList<>(Arrays.asList(BANCO));
        Collections.shuffle(b, r);
        preguntas.addAll(b.subList(0, 3));
    }
    @Override public void iniciar(Instancia in) { in.avisoTodos("&d" + Txt.LIBRO + " &f" + nombre() + ": &7" + instrucciones()); mostrar(in); }

    void mostrar(Instancia in) {
        for (Entity e : carteles) if (e != null) Fx.quitar(e);
        String[] q = preguntas.get(actual);
        List<String> op = new ArrayList<>(List.of(q[1], q[2], q[3]));
        Collections.shuffle(op);
        correcta = op.indexOf(q[1]);
        BlockPos c = s.centro();
        carteles[3] = Fx.cartel(in.mundo(), c.getX() + 0.5, c.getY() + 4, c.getZ() - 4.5, "§d§lPregunta " + (actual + 1) + "/3\n§f" + q[0]);
        String[] colores = {"§c", "§9", "§a"};
        for (int i = 0; i < 3; i++) { BlockPos p = pilares.get(i); carteles[i] = Fx.cartel(in.mundo(), p.getX() + 0.5, p.getY() + 1.6, p.getZ() + 0.5, colores[i] + "§l" + op.get(i)); }
        for (Entity e : carteles) registrar(e);
    }
    @Override public boolean usar(Instancia in, ServerPlayerEntity p, BlockPos pos) {
        int i = pilares.indexOf(pos);
        if (i < 0) return false;
        if (terminado || s.estado != Sala.Estado.ACTIVA) return true;
        if (i != correcta) { fallar(in, "respuesta incorrecta («" + preguntas.get(actual)[1] + "» era la buena)."); return true; }
        in.mundo().playSound(null, pos, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 0.7f, 1.5f);
        actual++;
        if (actual >= 3) resolver(in, p); else { in.avisoTodos("&a" + Txt.CHECK + " ¡Correcto! &7Siguiente pregunta."); mostrar(in); }
        return true;
    }
}

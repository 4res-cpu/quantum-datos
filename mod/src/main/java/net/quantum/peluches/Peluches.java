package net.quantum.peluches;

import java.util.LinkedHashMap;
import java.util.Map;

/** Lista de peluches. Escala y altura salen de escalas.json (medidas sobre el modelo). */
public final class Peluches {
    /** id -> {escala, desplazamiento vertical en píxeles del modelo} */
    public static final Map<String, float[]> COSMICOS = new LinkedHashMap<>();
    /** id del cojín -> especie de Cobblemon */
    public static final Map<String, String> COJINES = new LinkedHashMap<>();

    static {
        COSMICOS.put("astroral", new float[]{0.488f, 0.0f});
        COSMICOS.put("astrobosco", new float[]{0.337f, 0.1f});
        COSMICOS.put("astronautil", new float[]{0.197f, 0.0f});
        COSMICOS.put("solaris", new float[]{0.326f, 0.13f});
        COSMICOS.put("solkage", new float[]{0.267f, -0.12f});
        COSMICOS.put("solashin", new float[]{0.164f, -13.09f});
        COSMICOS.put("nebupus", new float[]{0.422f, 0.06f});
        COSMICOS.put("nebulamar", new float[]{0.304f, -1.74f});
        COSMICOS.put("nebumortis", new float[]{0.229f, 2.28f});

        for (String s : new String[]{"shaymin", "pichu", "mew", "celebi", "jirachi", "victini",
                "manaphy", "phione", "cosmog", "meloetta", "togepi"}) {
            COJINES.put("cojin_" + s, s);
        }
    }

    private Peluches() {}
}

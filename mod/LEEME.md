# Quantum Peluches (sin compilar aún)

20 bloques: 9 peluches de la región cósmica (GeckoLib, animados) y 11 cojines de exhibición
(Shaymin, Pichu, Mew, Celebi, Jirachi, Victini, Manaphy, Phione, Cosmog, Meloetta, Togepi).

- Peluches: reposo en bucle (animación original de cada especie), apretón con clic derecho
  (aplastón + grito), especial cada 45–90 s si hay un jugador a 12 bloques.
- Cojines: el cojín es un modelo GeckoLib propio; encima se dibuja el objeto `pokemon_model`
  de Cobblemon de la especie, así que se ve el modelo que el jugador tenga instalado.
- Se consiguen solo por creativo o /give (sin receta).

## Compilar
- Versiones ya ajustadas a las del servidor network: Cobblemon 1.8.4+1.21.1, GeckoLib 4.9.3, Fabric API 0.116.19.
- En un PC con Java 21: `./gradlew build` (Windows: `gradlew.bat build`). El jar sale en build/libs.
- Hace falta red hacia maven.fabricmc.net, libraries.minecraft.net, piston-meta.mojang.com,
  piston-data.mojang.com, resources.download.minecraft.net, dl.cloudsmith.io y maven.impactdev.net.
- Sin verificar todavía: la llamada `PokemonItem.Companion.from(...)` en CojinRenderer contra Cobblemon 1.8.4.

## Al instalar
- Va en servidor y en cliente (modpack), igual que GeckoLib.
- No desplegar un commit parcial en Wispbyte; copia de seguridad antes de tocar Network.

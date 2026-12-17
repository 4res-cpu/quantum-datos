# Manual para builders

Las salas se construyen en el juego y se registran sin tocar código.

## Reglas de una sala
- Tamaño máximo **40 × 20 × 40**. El **suelo** es la capa más baja de la selección.
- Deja **libre el centro de cada pared** (3 bloques de ancho y 4 de alto, a partir del suelo + 1). Por ahí entra el pasillo si la sala tiene una vecina en ese lado.
- Usa `structure_void` en los huecos que no quieras que sobrescriban nada.

## Pasos
1. `/dungeons admin room pos1` y `/dungeons admin room pos2` en dos esquinas opuestas. Verás el contorno con partículas.
2. `/dungeons admin room create <id> <tipo> [pisos]`
   - `tipo`: `entrada`, `combate`, `puzle`, `secreto`, `miniboss`, `guardian` o `jefe`.
   - `pisos`: lista separada por comas (`f1,f2,m1`). Si no pones nada, vale para todos.
3. Colócate en cada punto y márcalo con `/dungeons admin room mark <tipo>`:
   - `spawn`: donde aparecen enemigos.
   - `secreto`: un **botón** o un bloque que cuenta como secreto al pulsarlo.
   - `cofre`: un **barril** secreto.
   - `cristal`: los bloques del puzle de orden. Hacen falta 3 o más.
4. `/dungeons admin room save` escribe el NBT (`world/generated/quantumdungeons/structures/<id>.nbt`) y el JSON (`config/quantumdungeons/rooms/<id>.json`).
5. `/dungeons admin room test <id>` la coloca en la zona de pruebas y te lleva allí. Los spawns se ven con llamas.
6. `/dungeons admin validate` revisa todas las salas y todos los pisos.

Si para un tipo y un piso no hay sala de builders, el motor usa una **sala de prueba generada** con los bloques del piso (`bloquePared`, `bloqueSuelo`, `bloqueLuz`).

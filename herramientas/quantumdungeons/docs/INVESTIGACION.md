# Quantum Dungeons · Investigación y decisiones

## Referencia: Hypixel SkyBlock Dungeons (The Catacombs)
Elementos adoptados como **concepto** (no se usa código ni recursos de Hypixel):
- **Salas en cuadrícula** conectadas por puertas, con un recorrido de entrada a jefe y ramas opcionales → `Generador.trazar` (camino sin bucles + ramas de puzle y secreto, reproducible por semilla).
- **Blood Room / Watcher** → sala del *Guardián*: un Pokémon invulnerable invoca oleadas y abre la puerta del jefe al terminar.
- **Wither Door / puertas de llave** → puerta roja (se abre al vencer al miniboss) y puerta negra (se abre al superar al Guardián). La sala secreta se abre con un botón escondido.
- **Secretos** (cofres, botones, pasadizos) contados por grupo, sin revelar su posición.
- **Puzles** que penalizan los fallos y pueden activar trampas.
- **Puntuación ~300** (Habilidad, Exploración, Velocidad, Bonus) y rangos D–S+. Terminar rápido sin explorar no da S+.
- **Clases** (Berserker≈Berserk, Mago≈Mage, Arquero≈Archer, Tanque≈Tank, Sanador≈Healer), **fantasmas** y **reanimación**.
- **Catacombs Level** → Nivel de mazmorra y nivel por clase.
- **Master Mode** → pisos M1–M7 con requisitos, más vida/daño, intervalos más cortos, ataques añadidos y una fase extra en cada jefe.

## Proyectos revisados y licencias
No se ha copiado código de terceros. Estado de cada referencia:

| Proyecto | Uso |
|---|---|
| Hypixel SkyBlock | Solo referencia conceptual (servidor privado, sin código) |
| Skyblocker, Skytils, Dungeons Guide, DungeonRoomsMod, FunnyMap, CryptKit | Mods de cliente de Hypixel: referencia de UX (mapa, puntuación estimada). No reutilizados |
| DungeonZ, RustClear, HyblixelSkyBlock, M7-TAS | Referencia conceptual de generación y jefes |
| Cobblemon 1.8.4 | **Dependencia** (API pública: especies, entidades, eventos, moveset) |
| Cobblemon BattlePlus / Trainers / Dungeon | Referencia; no se depende de ellos |
| Fabric API | **Dependencia** |

Antes de copiar código de cualquiera de ellos hay que comprobar su licencia; esta versión no lo hace.

## Decisiones técnicas
- **Instancias en una dimensión propia** (`quantum:mazmorras`, vacía, bioma `the_void` para que no aparezcan Pokémon salvajes). Cada instancia ocupa un hueco a 4000 bloques de las demás; los chunks se fuerzan solo mientras dura la expedición y se limpian (bloque a bloque, repartido entre ticks) al terminar o tras un reinicio.
- **Combate híbrido sin tocar el sistema de turnos**: los enemigos son entidades reales de Cobblemon (modelo y animaciones) con vida lógica propia. Los combates por turnos y las capturas se cancelan con eventos de Cobblemon. La vida real de los Pokémon del jugador nunca se modifica: su vida en la mazmorra es un estado temporal.
- **Movimientos → acciones**: cada movimiento del moveset se convierte por categoría, potencia, tipo y nombre en golpe, embestida, proyectil, láser, área, escudo, curación o mejora (`Accion.convertir`). Cualquier movimiento sin regla propia funciona con el respaldo genérico.
- **IA por amenaza**: provocación del tanque > amenaza acumulada (daño y curación) > el más cercano. Roles: melee, distancia, veloz, tanque, sanador, explosivo, invocador y emboscada.
- **Sin escaneos globales**: los enemigos y aliados viven en mapas por instancia; las flechas solo se buscan en las salas activas.
- **Lectura tolerante de la API Kotlin** de Cobblemon (moveset, estadísticas, tipos) por reflexión, para que un cambio menor de firma no rompa el servidor.

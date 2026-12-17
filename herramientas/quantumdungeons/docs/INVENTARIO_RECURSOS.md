# Inventario de recursos entregados (14-12-2026)

| Recurso | Contenido | Formato | Licencia o origen | Uso en Quantum Dungeons | Estado |
|---|---|---|---|---|---|
| Dungeoneering Modules Free (BetterStructures) | 15 módulos de 32×16×32 (centro, cruce, esquinas, rectos, tres salidas, escaleras, finales), más configuración de EliteMobs y un jefe | .schem (Sponge v3, DataVersion 3955 = 1.21.1), .yml, .bbmodel | Pack gratuito de BetterStructures; lo entregó Quantum | **Salas de combate, miniboss, guardián, entrada y jefe** con conectores y rotación | **11 importados** como NBT en `data/quantumdungeons/structure/` con su JSON en `config/quantumdungeons/rooms/`. Spawners eliminados. Cofres y ender chests pasados a barriles; 2 por sala son secretos. Excluidos `DeadEnd_1` (salida a otra altura), `Center_1` y `Fourway_2` (sin salidas detectables) |
| Dungeons Pack (MCCustom, BuiltByBit) | `dungeons01.schem` 413×84×112, `dungeons02.schem` 291×141×326, mundo `Dungeons02` (100 regiones) y 28 blueprints .bp | .schem 1.21, mundo Anvil | Premium (BuiltByBit), lo entregó Quantum | Mazmorras prediseñadas o extracción de salas | **Pendiente**: hace falta el modo de mazmorra prediseñada y cortar las salas. Solo va al repositorio privado `quantum-web` |
| CastleDungeon | Castillo 237×154×192 en varias versiones | .schem, .schematic, mundo | Lo entregó Quantum (licencia sin especificar en el zip) | Piso prediseñado o arena de jefe | Pendiente |
| Fantasy Weapons Pack 1 | `flame_spear`, `gladiator_sword`, `void_staff` | .bbmodel (java_block) | Lo entregó Quantum | Armas de clase 3D | **Integrado**: convertido a modelo JSON 3D en el pack Quantum (Gladiador = Berserker, Báculo del Vacío = Mago, Lanza Ígnea = Tanque) |
| Ginko elven sword pack | `skymeteor`, `tree` y `vine` | .bbmodel, JSON, PNG (ItemsAdder/Oraxen) | Lo entregó Quantum | Espada del Sanador y armas de botín | **Integrado**: `tree` = Sanador; `skymeteor` y `vine` registradas (custom_model_data 72010 y 72011) para futuros objetos |
| WeaponReskins vol1 | Espadas `necromancer`, `ninja` y `warrior` | .bbmodel (java_block) | Lo entregó Quantum | Armas de botín | Modelos convertidos y registrados (72013–72015), sin objeto todavía |
| Crates and Stuff Model Pack | Cofres, escudo y sombrero | .bbmodel (free con animación, y java_block) | Lo entregó Quantum | Cofres de recompensa con Easy Model Entities; escudo del Tanque | Pendiente |
| Dungeon Guardian | Modelo y textura | JSON y PNG | Lo entregó Quantum | Modelo del Guardián o NPC | Pendiente |
| Village NPCs Pack | 6 NPC animados | .bbmodel (ModelEngine/MythicMobs) | Lo entregó Quantum | NPC del lobby de mazmorras con Easy Model Entities | Pendiente (ModelEngine no es compatible con Fabric: hay que convertirlos a EME) |
| Wooden Dummy (BlockverseStudio) | Muñeco de entrenamiento | .bbmodel (ModelEngine) | Se permite modificar; prohibido revender | Sala de entrenamiento o tutorial | Pendiente |

Ningún recurso premium se publica en repositorios públicos: los NBT van dentro del jar del servidor, que sale del repositorio privado. Las texturas de armas sí llegan a los jugadores a través del resource pack, que es lo normal para usarlas en el juego.

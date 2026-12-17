# Quantum Dungeons RPG (plan maestro del 17-12-2026)

Base: 0.5.10 (`quantum/dungeons-fx-0.5.10`, commit `dc5ca41`). No se reconstruyó nada desde cero: se reutilizan instancias, generador, salas de builders, combate, IA, minimapa y progreso.

## Qué cambia para el jugador

- **Armas físicas y permanentes.** Cada arma es un ItemStack real con identidad única (uid firmado con HMAC y registrado en el libro `armas.json`). Se conserva al morir, fallar o salir. Se puede guardar, vender en el mercado del Forjador, intercambiar y pasar a otro jugador. Una copia o un objeto falsificado no da estadísticas.
- **5 clases**: Asesino, Mago, Tanque, Arquero y Sanador. Cualquier clase usa cualquier arma; la afinidad da bonificación. Cada clase sube por separado y hay un nivel general con tope. Las clases antiguas se migran conservando su XP.
- **Catálogo 3D**: 24 armas más el Orbe Stormcall. Los modelos los dibuja el mod cliente con GeckoLib desde los .bbmodel entregados por Quantum; el pack no se fuerza desde el servidor.
- **Equipo antiguo retirado**: armas 2D, armaduras, escudos, accesorios, reliquias, orbes antiguos, materiales y cofres antiguos sin abrir se compensan con esencias. No se borra nada: hay copia `*.pre-rpg.json.bak` e informe en `data/migracion-rpg.txt`.
- **Economía**: Créditos de Expedición (CE), solo se ganan en mazmorras. Cartera e historial persistentes. Sin CobbleDollars. El GTS no se toca.
- **Forjador de Esencias** (NPC): esencias Espectral (F1), Silvestre (F2) y Telúrica (F3). Estrellas, encantamientos, reciclaje con rendimiento exacto y confirmación, mercado con precio mínimo configurable.
- **Estrellas**: 0–5 = +0/12/24/36/48/60 % solo a estadísticas principales y solo dentro de mazmorras. Nunca crítico, robo de vida, velocidad ni reducción de recarga.
- **Cofre final** (modelo big_dark_chest): menú por jugador, rangos D–S+, una recompensa por jugador y expedición, sin repetir tiradas. Sin jefe derrotado no hay recompensa. Los compañeros caídos se reaniman al ganar.
- **Medidor RNG**: persistente por jugador y piso; garantiza al llegar al umbral. Ya no sube el rango de la expedición (se eliminó la protección anterior que lo promocionaba).

## Jefes

| Piso | Jefe | Mecánica propia | Animaciones usadas |
|---|---|---|---|
| F1 | Gengar "Señor de las Ilusiones" | 4 fases, clones e ilusiones | Solo `cry`: es la única animación de acción que registra `GengarModel` de Cobblemon 1.8.4 (comprobado con javap). Poses `ground_idle` y `walk` las pone Cobblemon solo. |
| F2 | Rillaboom Gigamax "Tambor de la Selva" | Escudo de la Selva: tambores que se pisan en el orden mostrado; raíces, ondas rítmicas, abanico de hojas y G-Max Drum Solo con dos claros seguros | Solo `cry` (el poser `rillaboomgmax` de Mega Showdown 1.3.3 solo tiene ground_idle, blink y cry) |
| F3 | Zygarde | Forma 10 % → 50 % → Completo sin reiniciar vida, registro de daño ni victoria; células que curan al jefe si llegan; Escudo del Orden con núcleos cooperativos | 10 %: solo `cry`; 50 % y Completo: cry, physical, special, status |

- Rillaboom es Gigamax de verdad: aspecto `gmax` con `dynamax_form=gmax`, no un Rillaboom escalado.
- Todos los ataques se avisan con partículas, título y barra de acción, sin depender del sonido.
- Los escudos de Rillaboom y Zygarde se levantan en cuanto empieza la fase. Con equipo máximo no se puede saltar la mecánica; `limitarDanio` impide pasar del umbral de la siguiente fase de un golpe.
- Los ficheros de Volcarona se conservan; el piso F2 y su versión maestra se migran a Rillaboom con copia `.pre-rpg6.bak` (`general.versionContenido` 6).

## Animaciones de armas

Solo se piden clips que existen en el `.animation.json` de cada modelo:

| Modelo | Habilidad | Golpe normal |
|---|---|---|
| anvilfall_warhammer, stormfold_katana | heavy_attack | attack_1 / attack_2 |
| emberheart_fire_staff, rimefrost_wand, stormcall_rune_orb | cast | attack_1 / attack_2 |
| boltfeeder_crossbow | rapid_fire | shoot |
| frostfang_greatsword | spin | swing |
| tidebreaker_trident | ninguno (solo tiene idle) | ninguno |
| death_crossbow, death_sword, gravewake_blade, sword_of_daylight | ninguno (sin animaciones) | ninguno |
| big_dark_chest | chest al abrir | idle |

El cliente además ignora cualquier clip que el modelo no tenga.

## Balance (modelo de tiempo para matar)

Asesino, 1,6 golpes/s con 70 % de tiempo útil, sin contar mecánicas ni escudos.

| Equipo | Daño por golpe | F1 Gengar (solo / 4) | F2 Rillaboom | F3 Zygarde |
|---|---|---|---|---|
| Inicial común 0★ | 10,4 | 142 / 80 s | 113 / 64 s | 163 / 92 s |
| Épica de F1 0★ | 26,4 | 56 / 32 s | 45 / 25 s | 64 / 36 s |
| Legendaria de F2 5★ | 74,6 | 20 / 11 s | 16 / 9 s | 23 / 13 s |
| Mítica de F3 5★ | 128,3 | 12 / 7 s | 9 / 5 s | 13 / 7 s |

La furia de los jefes alpha llega a los 420 s. El tiempo real es mayor porque los escudos detienen el daño hasta resolver la mecánica.

## Pruebas automáticas (`tests/check.sh`)

- Sintaxis Java 21 de 97 archivos.
- AlphaSmoke 14, CombatFxSmoke 22, GengarSmoke 19 y RpgSmoke 97 comprobaciones.
- RpgSmoke cubre estrellas y su tope, costes crecientes, que reciclar nunca devuelva más de lo invertido (encontró y corrigió un abuso: una mítica de 1★ costaba 28 esencias y subía el reciclaje en 128), disponibilidad del cofre para todos los rangos y la simulación del medidor RNG.

Simulación del medidor (20 000 jugadores por caso): el máximo de victorias sin premio coincide siempre con el umbral de garantía.

| Piso | 120 pts por victoria (media / máx.) | 250 pts | 400 pts |
|---|---|---|---|
| F1 | 12,4 / 17 | 6,9 / 8 | 4,6 / 5 |
| F2 | 16,3 / 22 | 9,4 / 11 | 6,3 / 7 |
| F3 | 21,0 / 27 | 11,5 / 13 | 7,4 / 8 |

## Sin probar dentro de Minecraft

Todo lo anterior compila y las reglas puras están probadas, pero nada se ha jugado todavía. Hay que comprobar en el servidor: migración de perfiles reales, cofres sin doble cobro tras reinicio, Forjador, Orbe Stormcall, salas secretas, los tres jefes con sus mecánicas y cambios de forma, y las animaciones 3D en el cliente.

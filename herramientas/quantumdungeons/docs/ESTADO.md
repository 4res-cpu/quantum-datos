# Estado del desarrollo (v0.1.0, base jugable)

## Hecho
- Motor de instancias: dimensión propia, huecos, cola, chunks forzados solo durante la expedición, limpieza repartida en ticks y recuperación de limpiezas tras un reinicio.
- Generación por semilla: entrada, combates, miniboss, guardián y jefe, con ramas de puzle y secreto. Usa salas NBT de builders o salas generadas.
- Combate híbrido en tiempo real:
  - Enemigos Cobblemon reales con vida lógica.
  - IA por amenaza, con ocho roles.
  - Movimientos reales convertidos en acciones.
  - Proyectiles, láseres y áreas con aviso previo.
  - Golpes del jugador con espada (carga y críticos) y con flechas.
  - Pokémon aliado propio con órdenes y vida temporal.
- Jefes configurables por fases: invocaciones, clones, inmunidad, escudo, invisibilidad, láser, ondas que se esquivan saltando, lluvia de impactos, furia por tiempo y bossbar.
- Entrada, F1–F7 y M1–M7 configurados con sus jefes.
- Cinco clases, cada una con habilidad activa, definitiva y pasiva.
- Grupos, invitaciones, Party Finder, nivel mínimo y confirmación de preparación.
- Secretos, puzle de orden con trampa al fallar, sala secreta con botón y puertas de miniboss y de jefe.
- Muerte como fantasma, reanimación (Sanador o Pluma) y derrota cuando caen todos.
- Puntuación de unos 300 puntos con rangos D–S+.
- Recompensas transaccionales por expedición, primera vez y protección de mala suerte.
- Nivel de mazmorra y por clase, récords, historial, colección de jefes y ranking.
- Editor de salas para builders, con validación y zona de pruebas.

## Limitaciones reales de esta versión
- **Interfaces**: los menús son de chat con botones, el HUD va en la barra de acción y la bossbar, y el mapa es de chat. Todavía no hay pantallas propias de cliente ni minimapa en pantalla (fase 8).
- **Equipamiento RPG** (armas con estadísticas, estrellas, esencias, conjuntos) no está implementado. Las recompensas se entregan por comandos configurables.
- **Fantasmas**: usan el modo espectador, que deja ver a través de las paredes. Se les mantiene dentro de la mazmorra, pero no tienen habilidades de fantasma.
- **Pisos F2–F7 y Master**: son jugables con salas generadas y sus jefes por fases. Las mecánicas especiales descritas (drones con núcleos, armas de arena, plataformas de gravedad) quedan resumidas en invocaciones, inmunidad y patrones de ataque. Les faltan los mapas oficiales.
- **Puzles**: solo existe el de orden de cristales. Las trampas son la invocación de enemigos al fallar el puzle.
- **Música y Quantum Pad**: sin integrar todavía.
- **Pruebas**: compila en CI, pero no se ha probado en juego con jugadores reales. Ver el procedimiento de prueba más abajo.

## Procedimiento de prueba
1. Reiniciar el servidor network (hace falta para que cargue la dimensión `quantum:mazmorras`).
2. `/dungeons admin validate` debe mostrar todo en verde.
3. `/dungeons admin test entrada`, sacar un Pokémon y comprobar:
   - que los enemigos atacan al jugador y a su Pokémon;
   - que pegar con espada baja su ❤;
   - el puzle y los secretos;
   - el miniboss (abre la puerta roja), el Guardián (sus oleadas abren la puerta negra) y el jefe con su bossbar.
4. Morir a propósito: se pasa a fantasma; una Pluma (`/dungeons admin give pluma`) en otro jugador lo reanima.
5. Al terminar: se muestra la puntuación, se dan las recompensas una sola vez y el jugador vuelve a donde estaba en su modo de juego.
6. Desconectarse en mitad de la expedición y volver a entrar: debe volver a la expedición (o a su sitio si ya terminó).

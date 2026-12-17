# Quantum Dungeons 2.0 · Auditoría (14-12-2026)

Versiones verificadas en el repositorio:
- Minecraft 1.21.1, Fabric Loader 0.16.5, Fabric API 0.116.0 y Yarn 1.21.1+build.3, según `build.gradle`.
- Cobblemon 1.8.4: el CI descarga `Cobblemon-fabric-1.8.4+1.21.1.jar` y compila contra él con `modCompileOnly`.
- El mod es solo de servidor: se fusiona en `quantum-network-1.0.0.jar` y no lleva parte de cliente.

## Sistemas completos
- Ciclo de vida de las instancias: huecos, cola, construcción por lotes, chunks forzados, cierre, limpieza y limpiezas pendientes tras un reinicio.
- Generación de salas por semilla (camino sin bucles, ramas de puzle y de secreto), salas generadas o NBT.
- Combate en tiempo real:
  - Enemigos Cobblemon reales con vida lógica e IA por amenaza (8 roles).
  - Movimientos reales convertidos en acciones, con ataques anunciados y animaciones de Cobblemon.
  - Números de daño flotantes.
- Pokémon compañero propio con órdenes, vida temporal y refuerzo del reciclador (solo dentro de la mazmorra).
- Motor de jefes por fases configurado por datos. Hay 15 pisos con jefe y contenido Master.
- 5 clases con habilidad, definitiva y pasiva.
- Grupos, Party Finder, confirmación de listo y reconexión.
- Puntuación de unos 300 puntos con rangos D–S+.
- Recompensas idempotentes, botín ponderado, Esencia y protección contra mala suerte.
- Menús de cofre: principal, clases, perfil, grupo, buscador, reciclador y resultados.
- Mapa real pintado desde el servidor.
- Seguridad:
  - no se puede capturar ni combatir a los enemigos;
  - los objetos de mazmorra se retiran al salir y no se pueden tirar;
  - no hay fuego amigo;
  - se expulsa a quien entra a la dimensión sin expedición.

## Parcialmente implementados
- **Editor de builders**: selección, marcadores, guardado NBT, exportar y editar en una zona de pruebas, activar y desactivar. Le faltan marcadores de trampas y puertas, la vista previa de conexiones y la edición de probabilidades desde el juego (hoy se hace con `peso` en el JSON).
- **Generación**: ya usa rotaciones y conectores con salas de tamaño variable hasta 46×46. Le faltan las salas de varias celdas, las diferencias de altura entre salas y los mapas completos prediseñados.
- **Puzles**: solo existe el de orden de cristales.
- **Trampas**: solo las que se activan al fallar el puzle.
- **Muerte**: los fantasmas están en modo espectador y pueden ver a través de las paredes.
- **Equipamiento**: hay un arma 3D por clase, pero todavía no hay sistema de ítems con rarezas, afijos ni mejoras.

## Pendientes
- Interfaz de cliente nativa (pantallas Fabric propias, HUD y minimapa en pantalla). Requiere un mod de cliente nuevo en el modpack.
- Sistema de ítems completo: rarezas Común→Cuántico, afijos, gemas, reforja, conjuntos, fabricación y tienda.
- Árboles de habilidades por clase y renombre de las clases: Guardián, Duelista, Canalizador, Explorador y Vínculo. Hay que migrar `perfil.clase` sin perder la XP.
- Tipos de sala nuevos: parkour, tesoros, trampas, descanso, comerciante, eventos, contrarreloj, defensa, supervivencia, rescate y santuario.
- Dificultades (Exploración→Cuántica), desafíos diarios y semanales, y semilla fija.
- Lobby y NPC de mazmorras, y sonido propio.
- Estados alterados (quemadura, veneno, congelación, parálisis) en el combate.

## Rediseñar
- `Instancia.java` mezcla demasiadas responsabilidades. Conviene separar combate, salas e interfaz antes de multiplicar el contenido.
- Las clases están fijas en código (`Instancia.habilidad`). Hay que pasarlas a un registro de habilidades configurable por datos.

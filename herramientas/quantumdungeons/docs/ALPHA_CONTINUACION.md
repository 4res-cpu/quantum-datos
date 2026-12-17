# Quantum Dungeons — continuación del Alpha

Rama de pruebas independiente del servidor activo. Base: trabajo de Claude en `4552eccc497ebd7dfc2bcbe9494b99620befe313`.

## Alcance

Entrada y tres primeros pisos. Los pisos restantes no se añaden al alcance de publicación de esta alpha. Se conserva el progreso y la construcción existente; la migración de los jefes por defecto no sustituye jefes personalizados. No se entrega arma ni silbato de bienvenida. El primer arma se consigue derrotando enemigos; el Orbe Vital al reclamar un cofre de Entrada. El catálogo contiene equipo, componentes, consumibles y mejoras de orbe. El RNG y los cofres se resuelven en el servidor; solo cuentan para la mala suerte las piezas realmente entregadas. El reclamo del cofre guarda perfiles antes de anunciar el premio y revierte el cambio si falla el guardado.

## Encuentros

- F1: Bastión del Acero Espectral — Aegislash, estocadas, cortes y guardianes.
- F2: Cámara del Sol de Ceniza — Volcarona, zonas de calor, lluvia de fuego e invocaciones.
- F3: Santuario de la Resonancia — Zygarde, fracturas, rayos celulares y ondas.

Los patrones son originales, anuncian áreas de impacto y se cancelan al cambiar de fase o acabar la expedición. Se utilizan efectos y animaciones que expone Cobblemon, sin copiar archivos de CobbleSafari. Un fallo al crear un jefe no concede victoria. El minimapa sincroniza el identificador de expedición, los límites, las salas activas y completadas y el estado de los jugadores; se limpia al salir.

## Modelos del launcher 0.5.8

Se contrastaron las asignaciones con los overrides del resource pack existente. No se distribuyen nuevos modelos externos ni se generan archivos de arte.

- PAPER 72201: cofre_common, 72202: cofre_rare, 72203: cofre_legendary.
- Seis niveles de cofre utilizan estos tres modelos; los nombres y colores indican su nivel. `rng.json → cofres.modelos` puede sobrescribirse; seis ceros con modeloBase=0 utilizan cofres nativos.
- NETHERITE_SWORD 72001, 72010, 72014, 72015; BLAZE_ROD 72002; BOW 72003; NETHERITE_AXE 72004.
- Modelos específicos adicionales de armadura/orbe quedan pendientes de verificar con el equipo de arte.

## Verificación y despliegue

Con JDK 21: desde la raíz, ejecutar `bash herramientas/quantumdungeons/tests/check.sh`. Comprueba el parseo de las fuentes Java de ambos módulos y las funciones puras de geometría/rareza; no equivale a compilar con las dependencias de Minecraft.

Compilar ambos módulos con Gradle 8.10 y JDK 21, usando las dependencias y versiones declaradas en el repositorio. El intento en el entorno de trabajo quedó bloqueado por falta de acceso de Gradle al repositorio Maven de Fabric Loom, antes de compilar Java. Por tanto no se ha generado ni instalado un JAR validado.

Antes de publicar, probar en una instancia aparte:
- Hero sin objetos regalados; conseguir arma por combate; prohibir intercambio indebido y salida con armas virtuales.
- Entrada, pisos 1–3, solo y grupo; muerte, reconexión, jefe no generado y cancelación.
- HUD de sala desconocida, activa y completada; posición y limpieza al salir.
- Cofres de todos los rangos; compra sin saldo; segundo cofre mediante llave; primer orbe eligiendo cofre distinto del gratis; reinicio antes y después del reclamo; RNG y componentes reales.
- Orbes y fabricación en progresión, incluyendo inventario lleno; validar economía.
- Resource pack activo, comprobar visualmente modelos, telégrafos, zonas seguras, rendimiento y accesibilidad de cada encuentro.
- Revisar los mapas y construcciones de los cuatro niveles dentro del juego.

No fusionar ni desplegar en producción hasta completar estas pruebas.

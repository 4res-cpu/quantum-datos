# Manual administrativo

Permiso: nivel 3, que corresponde a Admin, Manager y Owner por rango.

| Comando | Qué hace |
|---|---|
| `/dungeons admin reload` | Recarga la configuración, las clases y las salas, y muestra los errores de configuración |
| `/dungeons admin instances` | Instancias activas, cola, obras pendientes y tiempo de generación |
| `/dungeons admin stop <id>` | Detiene una expedición y devuelve a los jugadores |
| `/dungeons admin cleanup` | Cierra las instancias que no tienen nadie conectado |
| `/dungeons admin validate` | Comprueba especies, jefes, requisitos y salas |
| `/dungeons admin test <piso>` | Entra a cualquier piso saltándose los requisitos |
| `/dungeons admin spawn <especie>` | Crea un enemigo en tu sala para probar |
| `/dungeons admin boss <piso>` | Muestra las fases del jefe de un piso |
| `/dungeons admin give <pluma\|pocion\|mapa\|silbato>` | Da un objeto de mazmorra |
| `/dungeons admin room ...` | Editor de salas (ver el manual para builders) |
| `/dungeons admin setlevel <jugador> <nivel>` | Pone el nivel de mazmorra y desbloquea los pisos hasta ese nivel |
| `/dungeons builder ...` | Editor de salas para el rango Builder/Artista (mismos subcomandos que `admin room`) |

## Configuración (`config/quantumdungeons/`)
- `general.json`: instancias máximas, tamaño de grupo, dimensión, radio de aggro, partículas, penalización por muerte.
- `combat.json`: daño y vida base, escalado por nivel, recargas, fuerza de los Pokémon aliados.
- `classes.json`: números de las cinco clases (daño, reducción, crítico, robo de vida, recargas).
- `rewards.json`: comandos por rango y de primera vez. Variables: `{jugador}`, `{tokens}`, `{tokens2}`, `{tokens3}`, `{dinero}`, `{dinero2}`, `{dinero3}` y `{mitad}`.
- `floors/*.json`: pisos (enemigos y su rol, miniboss, guardián, oleadas, jefe, bloques, multiplicadores y modificadores `elites` y `curacion_reducida`).
- `bosses/*.json`: jefes. Cada fase define `hpBajo`, `ataques`, `intervalo`, `invocar`/`invocarN`, `clones` e `inmuneHastaInvocados`.
  - Ataques disponibles: `proyectil`, `circulo`, `lluvia`, `onda`, `embestida`, `laser`, `invocar`, `clones`, `invisible`, `curar`, `escudo`, `portales` (estilo Hoopa), `meteoro` y `vortice`. Con cualquier otro nombre, el jefe usa un movimiento real de su moveset.
- `data/`: perfiles, retornos pendientes y limpiezas pendientes, guardados con escritura atómica.


## Novedades de la versión de contenido 3
- **Dificultad general más alta:** `dificultadVida` 2.0, `dificultadDanio` 1.6, `enemigosExtra` 2 (se aplican solos al actualizar).
- **Celdas de 64 bloques** (`tamCelda`): caben las salas grandes del DungeonsPack 02 (hasta 62 de ancho y 44 de alto).
- **Salas importadas:** 23 salas `dp2_*` (Mr_Xay, DungeonsPack 02) además de los 11 módulos. Sin carteles; los cofres pasan a ser barriles secretos. Los duplicados del pack se descartaron.
- **Los pasillos se abren hasta el interior de la sala**, aunque la puerta del módulo no esté centrada.
- **Oleadas del Guardián por piso:** Horda, Élites, Cerco, Tormenta veloz y Relevos (se alternan por número de piso). La última oleada trae un **legendario** según el nivel del piso. El Guardián cambia por piso (Dusknoir, Banette, Gengar, Hoopa desatado, Darkrai, Giratina origen...).
- **Jefes:** +60 % de vida y +35 % de daño, una fase de *Portales* al 85 % y una fase final de *Furia desatada* al 15 % con meteoros, vórtice, portales y un legendario de apoyo.
- **IA:** los enemigos ya no huyen de la sala; los voladores bajan a la altura del jugador; si alguno se atasca se empuja hacia el objetivo y, si sigue atascado 5 s, aparece detrás del jugador.
- **Compañeros por rol:** cada Pokémon del jugador se clasifica al salir como Sanador (cura), Protector (Resistencia y absorción al grupo), Atacante a distancia o Cuerpo a cuerpo, según sus estadísticas y movimientos.
- **Pokémon prohibidos:** lista `prohibidos` en `general.json` (legendarios de caja y míticos muy fuertes). Si un jugador saca uno, vuelve a su Poké Ball.
- **Tamaño:** los Pokémon de más de `anchoMaximo` (2 bloques) se encogen dentro de la mazmorra y recuperan su tamaño al salir o al reconectar.
- **Puzles nuevos:** *Lámparas antiguas* (luces apagadas) y *Prueba de reflejos* (dianas). Total: 7 tipos.
- **Secretos nuevos:** botón escondido en una pared en el 70 % de las salas de combate y miniboss.
- **Ambiente:** ecos de cueva periódicos y música épica al empezar el jefe.
- **Comandos bloqueados** dentro de una expedición salvo `/dungeons`, mensajes y ayuda (el staff con nivel 3 puede usar todo).

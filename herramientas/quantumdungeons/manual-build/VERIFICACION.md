# Compilación alternativa Quantum Dungeons Alpha — 16/12/2026

**Fuentes verificadas:** `df98dac3039c58894b06879e41be24041eb73d70`. Se compararon los hashes Git de cada archivo de ambos módulos con los archivos locales. Los 79 archivos Java pasaron parseo y las 14 pruebas puras de AlphaSmoke pasaron.

**Compilación real completada:** JDK 21, javac contra Minecraft 1.21.1 fusionado y remapeado a Yarn 1.21.1+build.3, Fabric API 0.116.0, Cobblemon 1.8.4. Ambos módulos terminaron con código 0; el cliente reportó avisos de operaciones unchecked, no errores. Se remapearon las clases y las anotaciones Mixin a intermediary mediante Tiny Remapper 0.10.3. Se inspeccionaron los selectores remapeados de los cinco métodos de inyección. Gradle no logró conectarse a Maven en ese entorno, pero la descarga por Python/curl sí funcionó.

## Repetir la compilación sin GitHub Actions

Desde la raíz de esta rama, con Java y javac 21, Python 3, unzip, conexión a las fuentes oficiales de dependencias y 4+ GB libres:

```bash
bash herramientas/quantumdungeons/tests/check.sh
bash herramientas/quantumdungeons/manual-build/build.sh /ruta/qd-build
```

Los scripts guardados reconstruyen el método de compilación que funcionó; deben volver a ejecutarse en un entorno disponible. No contienen secretos ni activan despliegues. Los dos JAR standalone sirven para pruebas separadas; no instalar el server standalone junto al JAR agregado que ya contiene Quantum Dungeons.

## Parches sobre la versión vigente

La versión instalada se vincula a `srv-network` en `956c4bacf0496b64f31b7e8dc1e7808c3b922fdc`, JAR `mods/quantum-network-1.0.0.jar` blob Git `8fb3551a13e76b49db6d30a2e15a44f1eb5c46a4`. El launcher usa modpack `network-0.5.8`, SHA-1 `e08ab84746b7f5f4db4af7f975386daf12a3b737`. Extraer `overrides/mods/quantum-dungeons-cliente-1.0.0.jar` del mrpack.

Guardar esos JAR de base como `server-base.jar` y `client-base.jar` en el directorio de compilación, y volver a llamar `package.py` con la ruta absoluta del directorio herramientas. Los parches sustituyen exclusivamente clases del namespace de Dungeons, recursos de Dungeons y configuración de mixins; conservan las clases del Core, Rotom, arena y liga. La verificación local conservó byte por byte 580 entradas del JAR servidor y 99 del cliente.

En la sesión original quedaron generados dos JAR parcheados:
- Servidor: 3.264.461 bytes, SHA-256 `84f089ac286b3e9b36be5cebe5013f1358c1db7844927bbb62ce2fc673332224`.
- Cliente: 356.829 bytes, SHA-256 `a15eea2c62793ee80cf9db80d196483247dccb02d1063670af902581f617ce0d`.

Los hashes anteriores identifican los binarios de aquella sesión; los nuevos archivos ZIP pueden tener otros hashes por metadatos de fecha. No se confirmó que GitHub recibiera los binarios antes de desconectarse el entorno.

## Pendiente antes de publicar

La prueba de arranque aislada con Fabric Loader 0.20.1, Fabric API 0.116.18 y Cobblemon 1.8.4 alcanzó el inicio de Cobblemon, pero el entorno se desconectó antes de confirmar el final del arranque. Repetir hasta confirmar `Done`, comprobar registro de Quantum Dungeons, y probar comandos, cliente, los cuatro niveles y las recompensas. No publicar el manifest del launcher ni reiniciar producción sin superar estas comprobaciones. El usuario autorizó copia de seguridad y actualización/reinicio de Network solamente, condicionados a validar antes.

Para producción, conservar la rama `srv-network` y crear commit con solo los dos JAR actualizados, idealmente `[skip deploy]` hasta validar. La implementación de Wispbyte descarga la rama entera, que contiene configuraciones y archivos de mundo; en producción es más seguro respaldar y sustituir únicamente el JAR correspondiente. Publicar un nuevo mrpack a partir de 0.5.8 modificando solo el JAR cliente y versión, verificar tamaño y hashes y luego actualizar `quantum-datos/manifest.json`. Conservar el release anterior para rollback.

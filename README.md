# Mustang para Minecraft (NeoForge 1.21.1)

Mod con un Mustang 3D conducible. Usa la malla real del modelo (unos 52 mil triángulos), no bloques.

## Cómo conseguir el .jar sin instalar nada (GitHub)

1. Creá un repositorio nuevo en GitHub (puede ser privado).
2. Subí **todo el contenido** de esta carpeta (incluida la carpeta oculta `.github`).
3. Entrá a la pestaña **Actions**. Se ejecuta solo "Compilar mod" (si no, tocá *Run workflow*).
4. Cuando termine (unos 3 a 6 minutos), abrí la ejecución y bajá `mustangmod-jar` desde **Artifacts**.
5. Descomprimí ese zip, copiá el `.jar` a tu carpeta `mods` y abrí Minecraft 1.21.1 con NeoForge.

Si la ejecución sale en rojo, copiá el error del paso "Compilar" y pasámelo.

## Compilar en tu PC

Necesitás Java 21. En esta carpeta:

    ./gradlew build          (en Windows: gradlew.bat build)

El jar queda en `build/libs/`. Para probarlo directo: `./gradlew runClient`.

## Cómo se usa en el juego

- Crafteo: ` I ` / `IRI` / `BIB` con I = lingote de hierro, R = bloque de redstone, B = tinte negro.
  También está en el inventario creativo (pestaña Herramientas y utilidades).
- Usá el item sobre un bloque para dejar el auto.
- Clic derecho al auto para subirte. W/S acelerar y frenar, A/D girar, Shift para bajar.
- Clic derecho con un tinte para repintarlo. Pegarle lo rompe y devuelve el item.

## Ajustes rápidos

- Altura del asiento: `SEAT_HEIGHT` en `MustangEntity.java`.
- Velocidad y manejo: constantes `ACCEL`, `MAX_FORWARD`, `TURN_RATE` en `MustangEntity.java`.
- Si el renderizado falla o se ve raro: poné `USE_TRIANGLES = false` en `MustangRenderer.java`.
- Si Gradle no encuentra la versión de NeoForge: en `gradle.properties` probá `neo_version=21.1.+`.
- Más o menos detalle del modelo: `tools/export_mesh.py` (necesita el .obj original, Python, numpy, scipy y fast-simplification).

## Límites conocidos

- Las puertas no se abren: el modelo original trae las puertas pegadas a la carrocería.
- El modelo original no traía colores; se asignaron por nombre de material.
- La caja de colisión es un cuadrado de 2,4 bloques, así que la trompa puede entrar un poco en las paredes.

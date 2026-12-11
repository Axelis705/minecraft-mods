# Axelis Core — guía

Axelis Core (`axelis_core`) es la base de todos los mods **nuevos** de Axelis. Los mods anteriores (Mundos de Axelis, casino,
celular, cartas…) no lo usan.

- Versiones: **1.20.1** (Forge 47), **1.21.1** (Forge 52) y **26.3** (Forge 66). Un solo código: las diferencias van con marcas
  `//#if MC >= x` (ver `tools/mcver.py`) y los proyectos de 1.21.1 y 26.3 se generan con `tools/mkproject.py`.
- Nadie instala el Core aparte: cada mod lo lleva **dentro** (Jar-in-Jar, `tools/jarjar.py`). Si dos mods traen versiones
  distintas, Forge carga la más nueva. Por eso **nunca se quita ni se cambia** algo público: solo se agrega, y se sube
  `AxelisCore.API`.

> **¿Vas a hacer un mod nuevo? Empieza por [`RECETAS.md`](RECETAS.md)**: una página con lo que hay que copiar para cada cosa (ventana,
> personaje, jefe, arma, minijuego, efectos) y dónde está el ejemplo que ya funciona. Esta guía es el detalle.

## Hacer un mod nuevo (la Fábrica)

```
python3 tools/mkmod.py pesca "Pesca de colección" "Peces, récords y un libro de colección" Pesca
```

Crea la carpeta `pesca/` lista para compilar y probar: depende del Core, clase principal con su canal de red, registros, un
comando de prueba, el cliente con un escenario de fotos, idiomas (es_es, es_mx, en_us), `ci_commands.txt`, `real_commands.txt` y
la anota en `tools/mods_core.txt`. Al subirla, `mods-core.yml` la compila y la prueba en las tres versiones (servidor de
desarrollo, Jar-in-Jar y servidor Forge real) y deja los jars en las ramas `jar-<mod>-<versión>`.

Fotos del juego de verdad: `cliente-core.yml` con `mod=<mod>` (quedan en la rama `fotos-<mod>-<versión>`).

En el constructor del mod:

```java
AxelisCore.use(MODID);                 // el Core sabe quién lo usa (/axeliscore lo muestra)
AxelisCore.commands(d -> d.register(...));   // comandos, registrados bien en todas las versiones
AxelisCore.onLogin(jugador -> ...);          // algo al entrar un jugador (servidor)
AxelisCore.onBreak((jugador, mundo, pos, bloque) -> ...);  // un jugador rompe un bloque (solo si de verdad se rompe)
AxelisCore.onServerTick(servidor -> ...);    // al final de cada tick del servidor (20 por segundo)
```

Versión actual: **2.0.0 (API 18)**, el Core del estilo Axelis. Vive en la rama `core-2.0` hasta que Axelis diga que se junta con `main`. Un mod que necesita algo nuevo lo pide en su `mods.toml` (`versionRange="[1.7.0,)"`).

| API | Qué se agregó |
|---|---|
| 1 | Personajes, animación, interfaz, efectos, red, datos |
| 2 | Cuadros de información (`InfoCard`) y temas con marco, `CoreItem`, `ItemTag`, `Plat.give`, `onLogin`, `onBreak`, `onServerTick`, condiciones de modelos de objetos (`ItemModelProps`), bloques con datos y dibujo propio (`CoreBlock`, `CoreBlockEntity`, `CoreBER`), capas del HUD (`Hud`), `Ui.fit`, `ClientTest.waitFor` |
| 3 | Combate (`combat/`): estados (`Estados`, `Estado`), barras de vida y números de daño, ataques con aviso (`Aviso`), proyectiles (`Proyectil`, `ProyectilTipo`), jefes por fases (`Jefe`, `Fase`, `Ataque`, `JefeRenderer`), música de jefe, ayudas (`Combate`), renderizador sencillo (`CoreEntityRenderer`) |
| 4 | NPC (`npc/`): `NpcDef`, `Npc`, misiones (`Mision`, `Objetivo`, `Misiones`), tiendas (`Tienda`), amistad (`Amistad`), ventana del NPC, diario (tecla N) y rastreador; teclas propias (`Teclas`) |
| 5 | Estudio: `.bbmodel` directo (`BbModel`), carpeta `axelis_estudio` que recarga sola, editor de animaciones (`/axeliscore estudio`), curvas Bézier y `easingArgs`, mezcla por valor (`Layer.mezcla`), máscaras suaves, `Animator.query`, `anim.mc.Procedural` (resortes, mirar, ruido), `Huesos.posicion`; efectos por capas (`fx/Efectos`, `EfectosCliente`); interfaz pixel art (`Theme.fondo`, `Ui.boton`, `Ui.nueve`, `Ui.ranura`, `Ui.fondo`, `Ui.relieve`); `Ejemplos` |
| 6 | Vestuario (`vestir/`): ropa y accesorios encima del jugador |
| 7 | Formas (`forma/`): transformar a un jugador en otra criatura |
| 8 | `NpcCliente.nombrePropio` (el mod dibuja el nombre de sus NPC) |
| 10 | Minijuegos de habilidad (`juego/client/`: `BarraPunto`, `Ritmo`, `Aguja`, `Secuencia`), mareo/borrachera (`fx/Mareo`), poses del jugador desde animaciones (`anim/mc/PosesJugador`), cámara de cine (`cine/Cine`, `CamaraCine`) y asientos (`mundo/Asientos`) |
| 16 | Armas (`arma/`): `ArmaDef`, `Armas`, `ArmaItem`; primera persona animada con guantes, mira, recarga (tecla R), mejoras por jugador (`Armas.mejora`), proyectiles con daño y blancos propios (`Proyectil.con`), brillo `TRAZO`, `Hud.oculto()` |
| 17 | **Estilo Axelis** (`ui/Axelis`, `Theme.AXELIS`): la interfaz propia de los mods nuevos (cristal ahumado, guías, diamante, letras Fina y Negra, iconos), `Button.principal()`, `Fx.toastAxelis`, `InfoCard.axelis()`, `Ui.ancho`; barra de jefe y títulos de fase con el estilo (`Jefe.barraAxelis`, `Fase.nombre`, `Fx.titleAxelis`); jefes que empiezan dormidos (`Jefe.despertar`, `Despertar`, `dormido()`, `dormir`, `despertarAhora`) y el Coloso de cristal nuevo como receta |
| 18 | `Plat.efecto(entidad, "minecraft:speed", ticks, nivel)` (efectos de poción por id, igual en todas las versiones), moldes de ataques (`Moldes`), enemigos comunes (`Enemigo`, `Jefe.esJefe`, `marcas`, `Ataque.marca`, `Aviso.sinMarca`), arma de muestra y herramienta de armas, ajustes del jugador (F8) |

## Estilo Axelis: la interfaz de los mods nuevos (`ui/Axelis`, API 17)

**Lo primero en un mod nuevo:** en su constructor, junto a `AxelisCore.use(MODID)`, llamar **`AxelisCore.estiloAxelis(MODID)`**.
Con eso, lo que el Core dibuja solo para las cosas de ese mod sale con el estilo: el cuadro de "lo que miras" (criaturas y bloques),
la barra de vida chica de sus criaturas (negra, con un diamante en cada punta) y los números de daño (letra Negra con contorno).
Los mods que no lo llaman no cambian. Las ventanas se eligen aparte con `Theme.AXELIS` y los jefes con `barraAxelis()`.

Es **el estilo que Axelis eligió para todos sus mods nuevos** (9-dic-2026). Sale de su logo: paneles de **cristal ahumado** que dejan
ver el mundo, **guías punteadas** que se salen de las esquinas, el **diamante** como marca, dos **letras propias** y **iconos de pixel
art**. El marco es blanco y dorado; el color lo ponen los objetos, los iconos y las rarezas. Los mods anteriores no cambian: es opcional.

**En una pantalla** basta con el tema: `super(titulo, ancho, alto, Theme.AXELIS)` (o `Theme.axelis(0xFF7BD66A)` con otro acento). Todo
lo que el Core dibuja ahí cambia solo: panel con cabecera (logo + título en letra Negra + guía; `cabecera = 0` si la pantalla dibuja la
suya), botones (cristal con línea; con el mouse sale el diamante; `new Button(...).principal()` = dorado macizo, uno por pantalla),
pestañas (palabras espaciadas y una raya dorada con diamante que se desliza), listas (la fila elegida se aclara y un diamante la
señala), barras delgadas, deslizadores e interruptores con diamante, tarjetas (`CardGrid.slot`), cuadros de información y **toda la
letra** (dentro de la pantalla `g.drawString(Ui.font(), ...)` ya sale con la Fina, sin sombra). Al abrir, el cristal aparece suave y
las guías se dibujan hacia afuera; el mundo se queda a la vista con un velo ligero.

Reglas para que no se descuadre:
- **Medir siempre con `Ui.ancho(texto)`** (no con `Ui.font().width`): da el ancho con la letra que toca en cada estilo.
- Título de algo en **Negra** (`Axelis.negra`, solo mayúsculas y números, 10 px de alto); rótulos cortos como **etiqueta**
  (`Axelis.etiqueta`: mayúsculas con 2 px entre letras, como "AXELIS / STUDIO" del logo); lo demás en **Fina** (`Axelis.texto`).
- El **diamante** es la marca: cursor de la fila elegida, pestaña activa, "nuevo", fases, balas, rareza. `Axelis.diamante(g, cx, cy,
  radio, color, 1F)` (radios 1 a 4), `diamanteHueco` para lo apagado, `Axelis.gema(rareza)` para los tres tonos de una rareza.
- Colores listos: `Axelis.BLANCO`, `GRIS` (texto secundario), `TENUE`, `ORO` (acento), `ROJO`, `VERDE`, `ROSA`, `AZUL`, `MORADO`
  (con `_CLARO` / `_SOMBRA` los principales). No inventar otros: nada de colores de página web.
- Iconos: `Axelis.icono(g, x, y, Axelis.Icono.MONEDA, 1F)` (MONEDA, CORAZON, ESCUDO, BROTE, CANDADO, ESPADA, ESTRELLA, CALAVERA,
  PLUMA, RELOJ, PALOMITA, LOGO). Uno nuevo se dibuja en `herramientas/estilo_axelis.py` (9x9, con contorno `k`) y se agrega **al
  final** de `ICONOS` y del enum.

**En la pantalla de juego** (lo que un mod dibuja con `Hud.add`) se usan los pinceles directo; no hace falta `entrar()`:

```java
Axelis.panel(g, x, y, 140, 92, 17, 1F, 1F);                           // cristal; 17 = cabecera; opacidad; guías (0..1)
Axelis.etiqueta(g, "Granja de Axelis", x + 8, y + 6, Axelis.GRIS);
Axelis.icono(g, x + 8, y + 23, Axelis.Icono.CALAVERA, 1F);
Axelis.negra(g, "Oleada 5", x + 22, y + 23, Axelis.BLANCO);
Axelis.texto(g, "Cultivos", x + 20, y + 60, Axelis.GRIS);  Axelis.textoDer(g, "180", x + 132, y + 60, Axelis.BLANCO);
Axelis.barra(g, x + 8, y + 70, 124, 2, 1F, Axelis.VERDE);              // delgada; con h de 4 o 5 lleva luz y sombra
Axelis.contorno(g, Axelis.negra("Rey Cuervo"), cx, 12, Axelis.BLANCO, 1F);   // texto suelto encima del mundo: con contorno
```

Lo demás: `Axelis.guia` (línea con puntas), `puntos` ("Precio ..... 24"), `casilla`, `hueco`, `tecla` ("Shift"), `boton`/`cuerpo`,
`logo`. Avisos: `Fx.toastAxelis(jugador, objeto, titulo, texto, 0)` (o `Toasts.addAxelis` en el cliente). Cuadros de información fuera
de una pantalla con el estilo: `new InfoCard(...).axelis()`. Si un mod dibuja con piezas del Core fuera de una `UiScreen`, envuelve
con `Axelis.entrar(); try { ... } finally { Axelis.salir(); }`.

**Ejemplo completo de HUD** (barra de jefe con diamantes y fases, panel, monedas, personaje que habla, arma con un diamante por bala):
`test/AxelisScenario.muestra`. Fotos: escenario `axelis` de "Prueba del Core con el cliente" (con `sufijo=-axelis` quedan en la rama
`fotos-core-<versión>-axelis`).

**Las letras** son de mapa de bits (`assets/axelis_core/font/fina.json` y `negra.json`), dibujadas a mano en
`herramientas/estilo_axelis.py`: cada glifo son sus filas (`"..#..|.#.#.|#...#"`, `fila*3` repite). Traen acentos, ñ, ¿ ¡ y casi
todo el teclado; lo que no tienen lo pone la letra de Minecraft. La parte de arriba de las mayúsculas queda donde la de Minecraft
(los renglones de 9 o 10 px siguen sirviendo). Después de cambiar un glifo o un icono: `python3 axelis_core/herramientas/estilo_axelis.py`.

**Qué no hacer** (lo que Axelis rechazó): cajas planas con cuadritos de color en vez de dibujos, brillos y colores de página web,
bocetos en HTML. Las propuestas se enseñan en pixel art, al tamaño real del juego y encima de fotos reales.

## Personajes

| Clase | Qué es | Animaciones |
|---|---|---|
| `Persona` | Humano "Minecraft mejorado": proporciones del jugador (sirve cualquier piel 64x64), codos, rodillas, parpadeo, boca, mira con cabeza y pecho, objetos en las manos | idle, walk, run, talk, wave, point, laugh, nod, shake_head, think, sad, cheer, sit, dance, look_around, attack, hurt, death, fish_cast, fish_hold, fish_reel |
| `Bestia` | Cuadrúpedo (lobo de ceniza) | idle, walk, run, sit, sniff, howl, happy, attack, hurt, death |
| `Alado` | Ave que vuela y planea | idle, fly, glide, attack, hurt, death |
| `Gelatina` | Cuerpo blando que se estira y aplasta | idle, hop, jump, land, attack, hurt, death |
| `Coloso` | El jefe de muestra (la receta de los jefes nuevos): empieza dormido, tres fases que se ven, ataques sincronizados con la animación | sleep, awaken, idle, walk, roar, slam, sweep, stomp, phase, hurt, death |
| `Chispa` | Mascota pequeña | idle, walk, run, sit, beg, play, happy, sleep, hurt, death |

Todas heredan de `CoreMob`:

- `playAction("wave")` / `playAction("talk", 80)`: el servidor pide un gesto y todos los que miran lo ven.
- `showcase(clip, ticks)`: se queda quieta repitiendo un gesto (galerías y pruebas).
- `variant()` / `setVariant(n)`: piel o forma, guardada y sincronizada.
- Ayudas del cliente para el controlador de animación: `axMove` (caminar/correr a la velocidad real, sin pies que resbalan),
  `axLook`, `axActions`, `axHurt`, `axSwing`, `axDeath`.

Un personaje de otro mod con su propia piel:

```java
public class Pescador extends Persona { ... }                       // comportamiento propio
event.registerEntityRenderer(PESCADOR.get(), PersonaRenderer.with(Ids.rl("pesca", "textures/entity/nilo.png")));
```

## Motor de animación (`anim/`)

- Modelos y animaciones de **Blockbench** (formato Bedrock: `geo/*.geo.json`, `animations/*.animation.json`).
- Capas (`base`, `upper` con máscara desde un hueso, `full`, aditivas) con mezcla suave entre animaciones.
- Curvas de suavizado, expresiones tipo Molang sencillas (`math.sin(q.anim_time*90)*5`), eventos en tiempos de la animación (para
  sincronizar golpes y sonidos).
- Huesos que se doblan suave (codos, rodillas): `axelis_bends` en el geo. Partes que brillan en la oscuridad: `axelis_glow`.
- Renderer propio que funciona igual en las tres versiones (`GeoEntityRenderer`).
- Pruebas sin Minecraft: `axelis_core/tests/AnimTest.java` (corren en CI). Vista previa sin el juego:
  `axelis_core/herramientas/visor`.
- Los modelos y pieles de muestra se generan con `axelis_core/herramientas/*.py`.

### Al milímetro (API 5)

- **Proyectos de Blockbench tal cual** (`BbModel`): un `.bbmodel` (Blockbench 4 o 5) se lee sin exportar: grupos, cubos girados,
  UV de caja o por cara, animaciones con **Bézier** (manijas), catmullrom, paso y expresiones, sonidos, partículas y línea de
  tiempo, y las texturas que lleva dentro. Se comprobó contra el exportador del propio Blockbench (las pruebas sin Minecraft lo
  revisan en cada cambio).
- **Carpeta del estudio** (`.minecraft/axelis_estudio/`): `nombre.bbmodel`, `nombre.geo.json`, `nombre.animation.json`,
  `nombre.png` o `nombre.efecto.json` reemplazan al del mod con ese nombre y **se recargan solos al guardar** (sin reiniciar ni
  F3+T); los errores salen en el chat. Borrar el archivo vuelve a lo del mod.
- **Editor dentro del juego** (`/axeliscore estudio` mirando a una criatura del Core): huesos (se ven encima de la criatura),
  animaciones (nueva, en bucle, duración), línea de tiempo con los cuadros clave (giro dorado, posición celeste, escala verde),
  cuadro por cuadro, velocidad, poner y quitar cuadros, curva de llegada, ver con o sin el código del personaje y **mover los
  huesos con el mouse** (clic derecho y arrastrar; con Shift gira en z). Guarda `nombre.animation.json` en el estudio (se abre en
  Blockbench con Importar animaciones). Teclas: espacio, flechas, Supr, S.
  Con **✦ Efecto** se ponen efectos de partículas en el momento actual saliendo del hueso elegido (`particle_effects`, rombos
  morados en la línea de tiempo); al elegirlo se ve una vez.
- **Curvas**: las de GeckoLib/Blockbench (`easeInOutSine`, `easeOutBack`...) con `easingArgs` (cuánto se pasa o rebota, escalones);
  Bézier con manijas; `Ease.bezier(x1, y1, x2, y2)` para usarlas en código.
- **Capas**: `layer.peso(w)`, `tiempo(t)`, `velocidad(v)`; **máscara suave** con pesos por hueso
  (`mascara(geo, Map.of("chest", 0.5F, "right_arm", 1F))`); **mezcla por valor** con el paso sincronizado
  (`layer("base").mezcla(new Clip[]{walk, run}, new float[]{1.3F, 3.7F}).valor(velocidad)`); `animator.pausar`, `escala`
  (cámara lenta).
- **Lo que las animaciones pueden leer** (`q.X` en Blockbench): `ground_speed`, `vertical_speed`, `is_on_ground`, `is_in_water`,
  `is_sneaking`, `is_sprinting`, `health`, `max_health`, `hurt_time`, `yaw_speed`, `head_x_rotation`, `head_y_rotation`, además de
  `anim_time`, `life_time`, `anim_length` y las `v.X` que ponga el personaje (`animator.var`).
- **Movimiento por código** (`anim.mc.Procedural`, en `axPose`): `resorte(h, pose, "tail", entidad, rigidez, freno, fuerza)` y
  `cadena(...)` para colas, pelo, orejas y capas; `mirar(...)` con límites y suavizado repartido entre huesos; `ruido(...)` suave.
- **Dónde está un hueso en el mundo**: `Huesos.posicion(entidad, "right_hand", pt)` (cliente).
- **Texturas que se mueven por hueso** (en el geo, junto a `bones`):
  - `"axelis_frames": [{"bone": "eyes", "frames": 4, "fps": 8, "dv": 8}]`: la textura de ese hueso baja `dv` píxeles (o se
    corre `du`) en cada cuadro. Sirve para ojos que parpadean, fuego, agua o pantallas, sin tocar el código.
  - `"axelis_pulse": [{"bone": "crystal", "min": 0.6, "max": 1, "speed": 1.5}]`: el hueso late de brillo (de `min` a `max`, `speed`
    veces por segundo). Con `axelis_glow` queda un cristal o un núcleo que respira.
  - Por código, en `axPose`: `pose.tinte(geo.bone("crystal"), 0xFF66CCFF)` tiñe un hueso y `pose.uv(geo.bone("eyes"), 0, 8)` corre su
    textura (en píxeles).

## Interfaz (`ui/`)

- `UiScreen`: pantalla con panel animado y tema. Se agregan `Button`, `Tabs`, `ListView` (con desplazamiento), barras
  (`Ui.bar`), texto con saltos de línea (`Ui.text`), ayuda al pasar el ratón (`Button.help`).
- Temas: `Theme.NOCHE`, `Theme.PERGAMINO`, `Theme.MAR` o `Theme.of(fondo, acento)`.
- `Toasts`: avisos que entran por la derecha con el dibujo de un objeto.
- `Dialogs.show(jugador, quien, piel, texto, respuestas, tema, respuesta -> ...)`: diálogo con retrato y botones; la respuesta
  vuelve al servidor.
- Pantallas que abre el servidor: en el cliente `ScreenRegistry.register("pesca:libro", LibroScreen::new)`; en el servidor
  `CoreScreens.open(jugador, "pesca:libro")`.
- `Screens.open/close/current` (en `plat/client`): abrir y cerrar pantallas igual en todas las versiones.
- Más piezas: `CardGrid` (cuadrícula de tarjetas, con `CardGrid.slot` para dibujar la casilla), `IconButton`, `Toggle`,
  `Slider`. `Ui.fit(texto, ancho)` recorta con "…" lo que no cabe.
- Marcos con textura por tema: `Theme.MADERA`, `Theme.PIEDRA`, `Theme.PERGAMINO`, `Theme.MAR`, `Theme.NOCHE` o
  `tema.withFrame(...)`. Rarezas comunes a todos los mods: `Rareza.COMUN` … `Rareza.LEGENDARIO` (color, nombre y brillo).
- **Estilo "Minecraft pulido"** (API 5): cada tema trae un **fondo de pixel art** que se repite al doble como el fondo de tierra de
  Minecraft (`fondo_madera`: tablones; `fondo_piedra`: ladrillos con musgo; `fondo_pergamino`; `fondo_noche`: con **estrellas que
  titilan**; `fondo_mar`: **el agua se mueve**). Propio: `tema.withFondo(textura128, velo, animación)`. Los botones usan una textura
  de Minecraft teñida del color del tema (`Ui.boton`): al pasar el mouse sale el filo blanco y cruza un brillo, al apretar se
  hunden. Las pestañas tienen una marca que se desliza, los interruptores y deslizadores son de pixel art, las barras tienen
  marcas cada 10 %, las listas entran deslizándose renglón por renglón, los componentes suben al aparecer
  (`Widget.retraso` para escalonarlos), cada clic hace una onda y los avisos entran con rebote y un brillo. Piezas:
  `Ui.nueve` (textura en nueve partes), `Ui.ranura` (ranura de inventario), `Ui.fondo`, `Ui.relieve`. Las texturas se hacen con
  `herramientas/interfaz.py`.
- `UiScreen.panelPrincipal = false`: sin el panel del centro ni el fondo oscuro (para pantallas que dibujan sus propios paneles y
  dejan ver el mundo, como el editor de animaciones).

### Cuadros de información (`InfoCard`)

Un cuadro con título, rareza, ícono o dibujo, subtítulo, texto, barras, pares "dato: valor", estrellas, separadores y pistas:

```java
new InfoCard(stack.getHoverName()).rareza(Rareza.RARO).icon(stack).subtitle(...)
        .bar(texto, 0.7F, color, "70%").pair(texto, valor).stars(texto, 2, 3).divider().text(...).hint(...);
```

- **Objetos**: si el objeto extiende `CoreItem` y devuelve su cuadro en `card(stack, detalle)`, sale al pasar el ratón en
  cualquier pantalla (con Shift, el detalle). `tooltip(stack, add)` agrega líneas al texto normal y `onUse` maneja el clic
  derecho, igual en todas las versiones.
- **Al mirar**: los personajes del Core (y lo que implemente `InfoSource`) muestran su tarjeta al mirarlos un momento.
- **En pantallas del Core**: cada widget puede tener su cuadro (`Button.card(...)`, `ListView.cards`, `CardGrid`).
- Para otros objetos: `Tooltips.register(stack -> cuadro)`.

### Modelos de objetos que cambian (`item/client/ItemModelProps`)

Una condición propia (por ejemplo "la caña está lanzada") que funciona en las tres versiones:

```java
Net.onClient(() -> ItemModelProps.bool(MODID, "lanzada", (stack, quien) -> ...));   // en el constructor del mod
```

En 1.20.1 y 1.21.1 se usa en `"overrides"` del modelo (`"predicate": {"mod:lanzada": 1}`); en 1.21.4+ en
`assets/<mod>/items/<objeto>.json` con `"type": "minecraft:condition", "property": "mod:lanzada"`. Los dos archivos pueden
vivir juntos en el mod (cada versión lee el suyo).

## Bloques (`block/`)

- `CoreBlock`: clic derecho (`onUse`), vecinos (`onNeighbor`) y "un jugador lo rompe" (`onPlayerBreak`, para soltar lo que guarda)
  iguales en todas las versiones; gira bien con las plantillas.
- `CoreBlockEntity`: solo `writeData`/`readData` con un CompoundTag; guarda y manda a los clientes en cada versión. Después de
  cambiar algo, `changed()`. Objetos adentro: `Ser.item(stack)` / `Ser.item(tag)`.
- `CoreBER` (cliente): dibujar encima del bloque con `Draw` (cuadros con textura `cutout`/`translucent`/`glow`, texto, objetos);
  se registra con `e.registerBlockEntityRenderer(TIPO.get(), MiRenderer::new)`.
- Los bloques que no son cubos enteros llevan `noOcclusion()`. Para transparencias, mejor dibujarlas en el `CoreBER` que con
  `render_type` en el modelo.

## Efectos (`fx/Fx`)

Desde el servidor: `Fx.shake` / `Fx.shakeNear` (temblor de cámara), `Fx.flash` (destello), `Fx.vignette` (bordes de color),
`Fx.title` (título grande con franja de cine), `Fx.toast` (aviso con objeto).

En el cliente, `Hud.add((g, ancho, alto) -> ...)` dibuja cosas propias en la pantalla de juego (marcadores, temporizadores).

### Efectos de partículas por capas (`fx/Efectos`)

Un efecto es un JSON en `assets/<mod>/efectos/<nombre>.json` (o `axelis_estudio/<nombre>.efecto.json`, que se recarga solo) con
capas: partícula (`polvo` con `color` y `color2`, `brillo`, `chispa`, `fuego`, `magia`, `portal`, `totem`, `hoja`, `nieve`... o
cualquier `minecraft:...` sencilla), forma (`punto`, `esfera`, `anillo`, `disco`, `linea`, `cono`, `espiral`, `columna`), hacia dónde
salen (`afuera`, `adentro`, `arriba`, `abajo`, `dir`, `azar`), cuántas, tiempos (`retraso`, `duracion`, `repetir`, `cada`) y un
sonido. Servidor: `Efectos.lanzar(level, "mod:nombre", pos[, dir, escala])` o `Efectos.enEntidad(e, "mod:nombre", "hueso")`;
cliente: `EfectosCliente.lanzar(...)`. En Blockbench, un cuadro de **partícula** con efecto `axelis_core:chispas` y localizador
(hueso) sale de ese hueso al animar. Muestras: `chispas`, `explosion_magica`, `curacion`, `aparecer`, `fuego_circulo`, `hojas`,
`nevada`, `subir_nivel`, `golpe`, `portal` (`/axeliscore particulas <nombre>` para verlas).

### Luces, partículas que brillan y efectos de cine (API 11, Core 1.8)

- **Luces dinámicas** (`luz/Luces`): lo que alumbra se mueve con quien lo lleva. Automático: objetos de luz en la mano o tirados
  (antorchas, linternas, piedra luminosa, lava, vara de blaze... cualquier bloque que dé luz), lo que está en llamas, blazes, cubos
  de magma, calamares brillantes, bolas de fuego, cohetes, TNT encendida y relámpagos. Bajo el agua lo de fuego no alumbra. Funciona
  con una luz invisible (`axelis_core:luz`, bloque `LuzBlock` con `nivel` 1-15 y `waterlogged`) que el servidor mueve cada 2 ticks a
  la altura de los ojos; de día al aire libre no se pone (no se notaría). Se borra sola si se queda olvidada. API:
  `Luces.entidad(e, nivel)` (una luz que sigue a la entidad; 0 = quitar), `Luces.punto(level, pos, nivel, ticks)` (destello de luz),
  `Luces.objeto(item, nivel)`, `Luces.regla(e -> n)`, `Luces.nivelDe(e)`. Opciones en `config/axelis_core.json`
  (`luces_dinamicas`, `luces_maximo`, `luces_objetos`, `luces_fuego`, `luces_criaturas`) y `/axeliscore luces [encender|apagar|punto f t]`.
- **Partículas que brillan** (`fx/client/Brillos`): motor propio del Core que dibuja dentro del mundo (con profundidad) por una marca
  invisible que solo existe en el cliente (`fx/Escena`, renderizador `EscenaRenderer`). Tipos para los efectos JSON: `luz` (brillo
  suave con halo), `fuego_luz` (llama que sube y titila), `chispa_luz` (raya de luz que cae, rebota y se estira con la velocidad),
  `destello` (estrellita que gira), `onda` / `onda_suelo` (anillo que se abre), `rayo` (columna de luz) y `humo_suave` (toma la luz
  del lugar). Campos: `color`, `color2`, `tam`, `tam2` (en el rayo, el alto), `vida`, `gravedad`, `friccion`, `brillo`. Los 10
  efectos del Core se rehicieron con ellas y además alumbran de verdad al lanzarse (`Efectos.luz(id, fuerza, ticks)` para los tuyos).
- **Resplandor**: de noche o bajo tierra, lo que alumbra (antorcha en la mano, algo en llamas, un blaze) tiene un halo de su color
  (azul las de alma, naranja las de fuego, que titilan). También las luces puestas en el mundo cerca de la cámara (antorchas en la
  pared, faroles, piedra luminosa, velas...; busca con `findBlockLightSources` cada segundo, las 64 más cercanas, sin líquidos).
- **Efectos de pantalla**: temblor "de cine" (ruido suave, golpe al empezar; los largos retumban), destello que sube en un instante y
  se apaga como una luz de verdad con el centro más fuerte, viñeta con degradado que late un poquito, y **rayos de luz** desde un punto
  del mundo (`Fx.rayos(p, pos, argb, ticks)` / `Fx.rayosCerca(level, pos, radio, argb, ticks)`): se ven cuando el punto está a la vista
  y se apagan suave si algo lo tapa. `/axeliscore efecto rayos`.
- `Draw.luz(tex)`: pincel de luz que se suma **sin escribir profundidad** en todas las versiones (hasta 1.21.1 los "ojos"; desde 1.21.2
  los ojos ya no suman y el brillo del creeper cargado escribe profundidad, así que un cuadrito de luz tapaba lo de atrás: se usa
  `plat/client/LuzTipo`, en 26.x una copia del `RenderPipeline` del creeper con `DepthStencilState(..., false)`; dibuja las dos caras:
  `Draw.LUZ_DOS_CARAS`). En 26.3 de Forge `RenderTypes.eyes` devuelve el tipo del texto (`ForgeRenderTypes.getText`). Las texturas de luz son **opacas** y la fuerza va solo
  en el color (el pincel del creeper descarta lo casi transparente: con transparencia los halos salían más chicos); se generan con
  `herramientas/luces.py`. Las que se dibujan en la pantalla (viñeta, destello, rayos, `brillo_pantalla`) sí llevan transparencia.
- Los efectos (`EfectosCliente`), la música de los jefes y las partículas van con el **tick del cliente** (`CoreClientEvents.tickCliente`):
  antes los efectos iban con el dibujo de la interfaz y en 1.20.1 con F1 dejaban de salir. Lo que se dibuja en la pantalla (viñeta,
  destello, rayos) en 1.20.1 sí se esconde con F1, como todo el HUD.
- La red del Core subió a la versión 2 (mensaje nuevo de rayos).

## Ejemplos (`Ejemplos`)

Mara e Iker, la Persona de muestra, las criaturas, el Coloso, la galería y los comandos que los usan son **solo para probar la
librería**: en los mods que usan el Core no aparecen. Se activan solos en desarrollo (runClient, runServer), en las pruebas
automáticas, con `-Daxcore.ejemplos=true` o, en una instancia normal (CurseForge), con un archivo vacío
`config/axelis_core_ejemplos.txt` en la carpeta del juego (en el servidor y en el cliente a la vez; borrarlo los apaga).

## Datos (`data/`)

- `WorldStore.get(server, "pesca")`: datos guardados con el mundo, una parte general (`global()`) y una por jugador
  (`player(uuid)`); después de cambiar, `dirty()`.
- `PlayerStore.of(jugador, "pesca")` + `PlayerStore.save(jugador, "pesca")`: guarda y manda la copia al cliente.
  `PlayerStore.syncOnLogin("pesca")` la manda sola al entrar.
- En el cliente: `ClientData.player("pesca")`, `ClientData.get(clave)`, `ClientData.listen(clave, tag -> ...)` (se olvidan
  solos al cambiar de mundo).
- `Actions.on("pesca:reclamar", (jugador, datos) -> ...)` en el servidor y `ClientData.send("pesca:reclamar", datos)` en el
  cliente: botones que piden cosas al servidor sin hacer un mensaje de red propio. **El servidor siempre comprueba.**
- `Config.of("pesca")`: opciones en `config/pesca.json` con explicación al lado (`num`, `dec`, `bool`, `str`, `set`, `reload`).

## Red y plataforma (`plat/`, `net/`)

- `Net`: canal propio de cada mod (`register`, `toServer`, `toPlayer`, `toAll`, `toNear`), igual en las tres versiones.
- `Reg`: propiedades de bloques, objetos y entidades con su id (lo que pide 1.21.2+).
- `Ids` (identificadores), `Nbt` (leer datos sin los Optional de 1.21.5+), `Ser` (objetos y textos en mensajes), `Plat`
  (caminar con `walkTo`, empujar, dañar, mensajes, objetos por id…).
- Texto: `net/Txt` empaqueta textos traducibles para mandarlos al cliente.
- `Plat.give(jugador, objeto)` (al inventario o al suelo si no cabe), `Plat.server(entidad)`, `Plat.mainItems(inventario)` y
  `Plat.mainAndOffhand(inventario)` (el inventario cambió en 1.21.5). `ItemTag` lee y edita los datos propios de un objeto.

## Combate (`combat/`)

**Estados** (servidor): `Estados.aplicar(objetivo, Estados.QUEMADO, ticks[, nivel, fuente])`, `tiene`, `nivel`, `quitar`, `limpiar`,
`aturdido`. Los del Core: `ATURDIDO` (no camina ni ataca), `QUEMADO` (daño cada segundo, el agua lo apaga), `CONGELADO` (lento y con
escarcha), `MARCADO` (+25 % de daño por nivel), `SANGRADO` (pierde vida, más si se mueve). Uno propio:
`Estados.registrar(new Estado("mimod", "electrizado", 0x9FE8FF).icono(6).cada(20, (e, a) -> ...).lento(0.1F))` (íconos del Core: 0
aturdido, 1 fuego, 2 hielo, 3 marca, 4 gota, 5 escudo, 6 rayo; o `icono(textura16x16)`). Nombre: `estado.<mod>.<nombre>` en los lang.
Una criatura que los resiste implementa `Estados.Resiste`.

**Lo que se ve** (cliente, para todas las criaturas): barra de vida sobre las heridas (con la parte blanca que baja despacio), números
de daño (dorados y grandes en golpes fuertes, verdes al curarse, del color del estado si lo tiene), íconos de estados sobre la cabeza,
estrellas al estar aturdido, partículas y, en el propio jugador, sus estados con el tiempo arriba de los corazones. Se apagan en
`config/axelis_core.json` (`barras_vida`, `numeros_dano`). Se dibuja en el HUD pasando puntos del mundo a la pantalla (`Proyeccion`).

**Ataques con aviso**: `Aviso.circulo / anillo / linea / cono / cuadro(level, ...)` + `.color .dano(quien, n) .empuje .estado .sonido
.particulas .temblor .alto .seguir(entidad, fijarAntes) .soloA .alPegar .alTerminar` + `.lanzar()`. Se llena en el suelo y pega al
terminar (no a los aliados del que ataca; ver `Combate.aliados`).

**Proyectiles**: `ProyectilTipo.registrar(new ProyectilTipo(mod, nombre).orbe(color, tam) | .objeto("minecraft:...") | .modelo(geo, tex,
tam)` + `.estela .gravedad .arrastre .persigue .vida .dano .area .estado .impacto .alLanzar)`; se lanzan con `Proyectil.lanzar(...)` o
`Proyectil.hacia(level, tipo, dueño, desde, objetivo, rapidez)` (+ `.persiguiendo(e)`). Los escudos los paran. Muestras en
`CoreProyectiles` (FUEGO, ESCARCHA, FRAGMENTO, CRISTAL).

**Jefes**: `class MiJefe extends Jefe` con `fases()` (lista `static final` de `Fase`: desde qué vida, `.ataque(...)`, `.color`, `.titulo`,
`.entrada(clip, ticks)`, `.dano`, `.rapidez`, `.caminar`, `.aspecto`, `.musica("mod:musica.x")`, `.alEntrar`). Cada `Ataque`: `.clip .dura
.golpe .distancia .peso .espera .despues .alEmpezar .alGolpe .mientras`. El jefe trae barra, elige ataques por distancia y peso, no
recibe daño mientras entra a una fase, resiste estados y pone música a los que estén cerca (sounds.json con `"stream": true`).
Renderizador: `new JefeRenderer<>(ctx, mod, nombre, sombra, escala, aspectos)` (texturas `nombre.png`, `nombre_f2.png`...).
Ejemplo completo: `character/Coloso.java` (música hecha con `herramientas/musica.py`).

**Barra y títulos con el estilo Axelis** (Core 2.0): en la clase del jefe, `@Override public boolean barraAxelis() { return true; }`.
Entonces no usa la barra de Minecraft sino `combat/client/BarraJefe`: el nombre en letra Negra, la barra con un diamante en cada punta
y una marca donde cambia cada fase, y debajo un diamante por fase con "FASE 2 · nombre" (`new Fase(0.6F).nombre(texto corto)`). Se
llena al aparecer, lo recién perdido se queda un momento en blanco, late mientras el jefe entra a una fase y se desvanece al morir. El
color sale del `.color(...)` de la fase. Los títulos de fase (`.titulo`) salen en una franja CHICA debajo de la barra (entre dos
guías, con el diamante arriba; no tapan la pelea) (`Fx.titleAxelis` para usarlo suelto). El Coloso de muestra ya lo usa. **Todos los
jefes de los mods nuevos van así.**

**Jefe dormido que despierta** (Core 2.0, `combat/Despertar`): para que el jefe empiece como una estatua y despierte cuando un jugador
se acerca (o le pega):

```java
private static final Despertar DESPERTAR = new Despertar("sleep", "awaken", 64).distancia(9F)
        .titulo(Component.translatable("entity.mimod.mijefe"), Component.translatable("mimod.mijefe.lema"), 0x8FE3FF);

@Override protected Despertar despertar() { return DESPERTAR; }
```

Dormido no camina, no ataca, no recibe daño, no tiene barra ni música. Al despertar hace el clip `awaken` (esos ticks no recibe
daño), sale su nombre en la franja y aparece la barra llenándose. En el cliente, mientras `dormido()`, se repite el clip `sleep`, que
debe ser la MISMA postura con la que empieza `awaken` (ver `Coloso.axAnimate`). `dormir(false)` lo deja despierto sin animación (para
estructuras o pruebas) y `despertarAhora()` lo despierta con todo. Comandos de prueba: `/axeliscore combate jefe dormido` y
`/axeliscore combate despertar`. Se guarda con el mundo.

**Daño proporcional** (Core 2.0, `combat/Proporcional`): para que el jefe sea un reto aunque el jugador traiga armadura exagerada
o miles de corazones de otros mods. En el jefe: `@Override public Proporcional proporcional() { return REGLA; }` con
`static final Proporcional REGLA = new Proporcional();`. El daño de cada ataque (el número de siempre) se lee como una parte de la
vida del jugador (14 de 20 = 70 %); el equipo la baja, pero con tope (lo mejor posible deja el 30 % del golpe) y **nunca quita menos
que eso**, tenga 20 de vida o un millón. Con equipo normal se siente casi igual; solo es un piso. Solo cuentan armadura y dureza
(no encantamientos ni pociones); el escudo y esquivar siguen sirviendo. Y al revés: un solo golpe no le quita al jefe más del 10 %
de su vida (`maxGolpe`), así una espada de otro mod no lo mata de un golpe. Todo se ajusta (`tope`, `proteccion(...)`, `maxGolpe`).
Funciona con todo el daño que pasa por `Combate.danar` (avisos y proyectiles del jefe). El Coloso lo usa.

**Muerte completa:** Minecraft borra a la criatura 1 segundo después de morir. Si la animación `death` del jefe dura más, devolver su
duración en `ticksMuerte()` (el Coloso: 64). Con animación de morir, el rojo de "herido" solo dura el primer medio segundo.

**Diálogos del estilo:** `Dialogs.show(..., Dialogs.THEME_AXELIS, respuesta)`: una franja de cristal abajo (no tapa el mundo), nombre
en letra Negra, texto escribiéndose; clic, Espacio o Enter para seguir y 1, 2, 3... para responder. El **rastreador**, las **marcas
sobre los NPC** y el **diario** salen con el estilo cuando el NPC tiene `tema(Theme.AXELIS)`.

**Minijuegos del estilo:** `minijuego.tema(Theme.AXELIS)`: panel de cristal, nombre en letra Negra, avance como una línea con un
diamante, cuenta y letreros en Negra con contorno, teclas de cristal y la calificación en diamantes. **Estados del jugador** (las
fichas arriba de la barra de objetos): salen con el estilo si hay algún mod con `estiloAxelis` instalado.

**Arma de muestra y herramienta** (Core 2.0): `herramientas/armas.py` trae la clase `Arma` (cuerpo, tubos, manos, fogonazo; guarda el
modelo 3D, el de la mano, la textura y los modelos del objeto para 1.20.1 y 26.x) y `materiales.py` (madera, acero, latón, cuerda...).
Desde otro mod: `import armas; armas.configurar("mimod", carpeta_assets)`. La muestra es la **ballesta de cristal**
(`arma/CoreArmas`, objeto en `registry/CoreItems`; `/give @p axelis_core:ballesta_cristal` con los ejemplos prendidos). Al acertar,
las armas de un mod con el estilo dan un golpecito de cámara. Y en el inventario traen su **cuadro** solas (`ArmaItem.card`: daño y
cadencia en barras, cargador, recarga, teclas). Cualquier `CoreItem.card` de un mod con el estilo sale con el estilo sin pedirlo.

**Armas del estilo:** las armas (`ArmaDef`) de un mod con `estiloAxelis` sacan solas su mira (cuatro rayitas con un diamante hueco;
al pegar, la marca en diagonal, dorada con diamante si fue en la cabeza), la ficha de balas abajo a la derecha (nombre en etiqueta,
balas en letra Negra, un diamante por bala o una línea por tramos si el cargador es grande) y la recarga (una línea con un diamante
que la recorre). Para dibujarlas a mano: `ArmasCliente.miraAxelis(...)` y `ArmasCliente.municionAxelis(...)`.

**Personajes con modelo propio** (Core 2.0; los mods nuevos ya no usan pieles de jugador): cada personaje se describe en
`herramientas/personaje.py` (piel, pelo, peinado, ojos, ropa, accesorios) y de ahí salen `geo/personaje_<nombre>.geo.json`,
`textures/entity/personaje/<nombre>.png` y su retrato `<nombre>_cara.png` para las ventanas (`Ui.retrato`). Todos comparten esqueleto
y `animations/personaje.animation.json` (las de la Persona más respiración, peso del cuerpo, pelo y bufanda que cuelgan).
- NPC: `new NpcDef(mod, "herrera").personaje(mod, "herrera").voz(0.9F)`. Persona propia: `PersonaRenderer.personaje(mod, "herrera")`.
- **Emociones** (servidor): `personaje.emocion("contento")` o `emocion("triste", 60)` (se quita sola). Hay quince: contento, feliz,
  alegre, serio, aburrido, curioso, apenado, preocupado, pensativo, triste, enojado, sorprendido, asustado, dormido y "" = normal.
  La cara NO son dibujos fijos: la boca tiene comisuras que giran (de sonrisa leve a carcajada, o hacia abajo), un hueco que se
  estira al abrir, y los ojos tienen párpado de arriba y de abajo (la sonrisa de verdad se nota en los ojos: `mejilla`). Todo cambia
  suave. Más emociones: `Persona.cara("burlon", 0.6F, 0F, false, 12, 0.1F, 0.2F, 0.4F, 0.5F, false)` (sonrisa, abierta, dientes,
  giro y subida de cejas, párpado, mejilla, pupila, rubor). Para lo de todos los días usar **contento** (no «feliz»): es la que se ve
  natural. Los NPC ya reaccionan solos (aceptar: contento; entregar: alegre; comprar: contento o preocupado).
- Lo que se puede pedir en la descripción: `peinado` (corto, coleta, largo, mono, rizado), `barba`, `lentes`, `sombrero`, `gorro`,
  `mangas` (cortas/largas), `chaqueta`, `delantal`, `falda`, `botas`, `cinturon`, `panuelo`, `bufanda`, `mochila`. Muestras: Mara,
  Iker, Lu y Nilo (`/axeliscore npc poner axelis_core:lu`).
- **Gestos de este modelo** (clips nuevos, de la cintura para arriba): `talk`, `wave`, `think`, `laugh`, `sad`, `shrug`, `angry`,
  `surprised`, `scared`. Al poner una emoción el cuerpo hace solo su gesto (enojado, sorprendido, asustado, triste, pensativo).
  Para probar: `/axeliscore emocion feliz` (o `normal`) y `/axeliscore probar shrug`.
- **Voz**: al hablar suena una sílaba por cada vez que abre la boca, con el tono del personaje (`voz`: 0.75 grave, 1.3 agudo, 0 = muda),
  y un sonido al cambiar de emoción (risa, sorpresa, suspiro, gruñido). Se hacen con `herramientas/voces.py` (no se graba nada).

**Tamaño de la interfaz:** al abrir el juego el Core lo pone en 3 (para eso están hechas las interfaces). Se cambia en la
configuración del Core: `escala_interfaz` (0 = no tocar).

**Ajustes del jugador** (Core 2.0): tecla **F8** (`ui/AjustesScreen`, se cambia en Controles): barra de vida de las criaturas,
números de daño y «interfaz en tamaño 3». Se guardan en `config/axelis_core.json` (`barras_vida`, `numeros_dano`, `escala_interfaz`).

**Modo de pantalla** (`client/ModoPantalla`, 10-dic): Minecraft trae pantalla completa y ventana; el Core añade **pantalla completa
en ventana** (ventana sin bordes del tamaño del monitor) y la pone **de fábrica** al abrir el juego. Se cambia con el botón
«Pantalla» de los ajustes (F8) o con `modo_pantalla` en `config/axelis_core.json` (1 completa en ventana, 2 ventana, 3 pantalla
completa, 0 = el Core no toca la ventana). F11 sigue siendo de Minecraft. En las pruebas automáticas y al grabar no se aplica sola
(`axcore.autotest` / `axcore.grabar`); el escenario `axelis` la prueba al final y deja la ventana como estaba.
Hasta 1.21 lo hace el Core a mano con GLFW (`client/VentanaGlfw`). **Desde 26.1 Minecraft ya no usa GLFW** (por eso `org.lwjgl.glfw`
no compila ahí) y su pantalla completa ya es sin bordes salvo que se pida la «exclusiva»: en 26.x el Core solo enciende o apaga
la opción de pantalla completa de Minecraft (1 = encendida, 2 = apagada, 3 = encendida y exclusiva, que pide reiniciar).

### Moldes de ataques (`combat/Moldes`, Core 2.0)

Los ataques de jefe más usados ya hechos: cada molde devuelve un `Ataque` con su aviso en el suelo, daño, empujón y efectos; solo se
le ponen `distancia`, `peso` y `espera`. En todos: `clip` (animación), `dura` (ticks), `golpe` (el tick en que pega) y el daño base.

| Molde | Qué hace | Cómo se esquiva |
|---|---|---|
| `Moldes.circulo(id, clip, dura, golpe, radio, dano)` | Golpe alrededor del jefe | Alejarse |
| `Moldes.cono(id, clip, dura, golpe, radio, angulo, dano)` | Barrido al frente | Ponerse detrás o lejos |
| `Moldes.anillo(id, clip, dura, golpe, afuera, adentro, dano)` | Onda por el suelo | Saltar o pegarse al jefe |
| `Moldes.abanico(id, clip, dura, golpe, tipo, cuantos, grados, rapidez, altura)` | Proyectiles en abanico | Moverse de lado |
| `Moldes.lluvia(id, clip, dura, golpe, radio, ticksAviso, dano, maxJugadores)` | Un círculo persigue a cada jugador y cae | Salir del círculo cuando se fija |
| `Moldes.embestida(id, clip, dura, golpe, largo, ancho, dano)` | Marca una línea y se lanza por ella | Salirse de la línea |
| `Moldes.salto(id, clip, dura, despegue, golpe, radio, dano)` | Brinca hasta el objetivo y cae con un círculo | Salir del círculo |
| `Moldes.invocar(id, clip, dura, golpe, tipo, cuantos, maxVivos)` | Trae ayudantes (sin pasarse de `maxVivos`) | Matarlos |

```java
static final Ataque CARGA = Moldes.embestida("carga", "charge", 40, 16, 12F, 3F, 9F).peso(2).espera(120);
```

Verlos con el jefe de muestra: `/axeliscore combate molde <nombre>`. `/axeliscore combate moldes` los prueba todos solos (unos 30 s;
resultado `AXCORE_MOLDES ok=7/7` en el registro). La prueba de `combate prueba` ahora avisa sola en el registro en cuanto el blanco
recibe el golpe (`AXCORE_COMBATE_GOLPES ok`, por ticks del juego: no depende de lo rápida que sea la máquina).

### Enemigos comunes que pelean como jefes (`combat/Enemigo`, Core 2.0)

`Enemigo` es un `Jefe` en chico: persigue al jugador y usa los mismos `Ataque` y `Moldes` (con aviso en el suelo, se esquivan), pero
sin barra grande, sin música y sin letrero de jefe (`esJefe()` es false); lleva la barra de vida chica encima. **No marca sus
ataques en el suelo** (decisión de Axelis: un mob normal avisa con su animación, como en Minecraft; la marca roja es de jefes). Se
prende para un mini jefe con `protected boolean marcas() { return true; }` o en un solo ataque con `.marca(true)`; al revés, un
ataque de jefe puede ir sin marca con `.marca(false)`, y un aviso suelto con `Aviso...sinMarca()`. Solo pide la lista de
ataques; la animación ya viene (clips `idle`, `walk`, y si los tiene `run`, `hurt`, `death`):

```java
public class Acechador extends Enemigo {
    static final List<Ataque> ATAQUES = List.of(
            Moldes.cono("mordida", "attack", 14, 7, 2.8F, 110, 4F).distancia(0, 2.6F).peso(3).espera(20),
            Moldes.salto("brinco", "attack", 22, 2, 12, 2.2F, 5F).distancia(4, 9).peso(2).espera(80));
    protected List<Ataque> ataques() { return ATAQUES; }
}
```

Muestra: `character/Acechador` (`/summon axelis_core:acechador`; es el modelo de la bestia con otra textura, pintada con
`criaturas.acechador()`). No desaparece solo al alejarse (como los jefes); si el mod lo quiere, que sobrescriba `removeWhenFarAway`.

### El Coloso de cristal: la receta de un jefe que se ve bien

El jefe de muestra es **lo que hay que igualar** en cada jefe nuevo. Todo sale de un solo archivo, `herramientas/coloso.py` (modelo,
tres texturas y animaciones; se ve sin abrir el juego con `herramientas/visor`), y de `character/Coloso.java`. Lo que lo hace verse
bien (y lo que NO hay que hacer):

1. **Silueta antes que detalle.** Brazos enormes hasta las rodillas, piernas cortas, cabeza chica hundida entre hombros como rocas,
   joroba y una fila de cristales en la espalda. No es simétrico del todo (un hombro trae más cristales). *Mal: un cuerpo de cajas
   parecidas, todas del mismo tamaño.*
2. **Capas.** Encima de cada bloque grande hay placas, bandas, rodilleras, nudillos, orejeras y remates: unos 85 cubos (el viejo
   tenía 16). Los cristales tienen punta (dos cubos girados juntos: base gruesa y punta delgada).
3. **Textura pintada con reglas** (512x256, función `piedra`): cada cara más oscura hacia abajo, orilla clara arriba y oscura abajo
   (bisel), grietas seguidas, pocas picaduras y musgo que escurre desde arriba. *Mal: colores planos o ruido parejo.*
4. **Las fases se VEN.** Una textura por fase sobre el mismo modelo: las grietas oscuras de la fase 1 se encienden (rojo en la 2,
   hielo en la 3) y hay piezas que en la fase 1 son transparentes y aparecen después (`solo_desde`): fragmentos que flotan girando
   alrededor (fase 2) y cuchillas en los antebrazos (fase 3).
5. **Brillo, de dos clases.** `glow` (`axelis_glow` en el geo) es luz pura: para cosas chicas sobre el cuerpo (núcleo, ojos,
   grietas del pecho). Para piezas grandes como los cristales se usa `axelis_luz` (`[{"bone": "...", "fuerza": 0.45}]`): se dibujan
   sólidas con su color y ENCIMA se suma su luz, así de día no se ven blancas ni transparentes y de noche brillan. El núcleo y la
   espalda además laten (`axelis_pulse`).
6. **Animaciones con peso.** Cada golpe tiene cuatro tiempos: preparación (se echa atrás), golpe rápido (`easeInQuart`), rebote y
   recuperación. Las piezas van una tras otra: primero la cadera y el torso, luego el pecho, la cabeza, la quijada, los hombros y al
   final los cristales (`cristales(a, ...)` les da el mismo movimiento con un pequeño retraso). Siempre hay algo vivo
   (`vivos(a)`: respira, los fragmentos giran, el núcleo late). El momento del golpe de cada clip es el mismo número que usa el
   ataque en Java (`SLAM_HIT`, etc.).
7. **Efectos pegados a la animación.** Huesos vacíos en pies y puños (`foot_r`, `fist_r`...) y en el clip
   `a.particles(1.15, "axelis_core:golpe_suelo", "fist_r")`: el polvo y las esquirlas salen justo donde pega (efectos por capas en
   `assets/<mod>/efectos/`). Los sonidos también van en el clip.
8. **Entrada de cine.** Empieza dormido y despierta (arriba), con su nombre en la franja y la barra que aparece.

## Armas (`arma/`, API 16, Core 1.11.0)

Armas de fuego (y resorteras, arcos, ballestas, lanzacohetes...) que se ven y se sienten de verdad, iguales en 1.20.1 y 26.x:

```java
public static final ArmaDef REVOLVER = Armas.registrar(new ArmaDef(MODID, "revolver").agarre(Agarre.UNA_MANO).dano(8).cadencia(9)
        .cargador(6).recarga(46, Recarga.TAMBOR).critico(1.8F).sonidos("mod:arma.revolver", "mod:arma.revolver_recarga")
        .solo(e -> e instanceof MiPlaga).escalaMano(0.5F));
// el objeto: new ArmaItem(props, REVOLVER).modeloMano(geo_con_guantes).modelo3d(geo, textura)
```

- **Disparo**: el cliente lo ve y lo oye al instante (fogonazo, raya de la bala, casquillo, retroceso de la cámara y del arma) y el
  servidor lo comprueba (cadencia, balas, alcance). `.proyectil("mod:tipo", rapidez)` dispara un `ProyectilTipo` en vez de balas.
  `.perdigones(n)` para escopetas, `.atraviesa(n)`, `.alcance`, `.dispersion(cadera, apuntando)`, `.critico`, `.empuje`, `.automatica()`.
- **Solo a quien debe**: `.solo(predicado)`: las balas atraviesan a todo lo demás (no rompen el juego normal).
- **Al pegar** (Core 1.11.1): el que dispara ve una marca en la cruz (amarilla en la cabeza) y oye `.sonidoImpacto("mod:arma.impacto")`
  (si no se pone, solo la marca). Con balas al instante; con proyectiles (Core 2.0) cuando el servidor avisa que pegó.
- **Recarga** con R (o al quedarse sin balas): `Recarga.CARGADOR | TAMBOR | QUIEBRE | UNO_A_UNO | TENSAR | TUBO`.
- **Mejoras**: `Armas.mejora((jugador, def, que, valor) -> ...)` cambia `Armas.DANO`, `CADENCIA`, `CARGADOR`, `RECARGA`... por jugador.
- **Primera persona**: clic derecho apunta (`.zoom(fov, telescopica)`), `.enMano(x, y, z)`, `.apuntando(x, y, z)`, `.escalaMano(s)`,
  `.culatazo(atras, grados)`. Huesos del modelo que se mueven solos: `corredera`, `martillo`, `tambor`, `bomba`, `cerrojo`, `palanca`,
  `cargador`, `canones`, `cuerda`, `municion` (se esconde sin balas), `mano_izq`, `mano_der` y `fogonazo` (brilla). El "display" de
  primera persona del modelo del objeto va en cero (sin giro, sin mover, escala 1).
- **Modelos del objeto**: 1.20.1 `{"parent": "axelis_core:item/modelo_3d", "display": {...}}`; 26.x `items/N.json` tipo
  `minecraft:special` con `axelis_core:geo` (ver `harvest_crops/herramientas/armas.py`, que hace las 15 armas de Harvest Crops).
- **Pruebas**: `ArmasCliente.pruebaApuntar = true`, `ArmasCliente.pruebaDisparar()`, `ArmasCliente.teclaRecargar()`.

## NPC, misiones y tiendas (`npc/`)

**Un NPC** se define una vez al arrancar (igual en servidor y cliente) y se registra con `NpcDef.registrar(...)`:
`new NpcDef(mod, nombre).piel(textura64x64).tema(Theme.MADERA).saludos(claves...).tienda(...).mision(...).amistad(0, 10, 30, 60, 100)
.niveles(claves...).regalo(nivel, jugador -> ...).rutina(NORMAL | QUIETO | LIBRE)`. Se pone en el mundo con
`Npc.poner(level, def, pos)` (+ `.casa(pos)` y `.trabajo(pos)`), `/axeliscore npc poner mod:nombre` o
`/summon axelis_core:npc ~ ~ ~ {AxNpc:"mod:nombre"}`. No recibe daño (salvo en creativo), no desaparece y sigue su rutina: de día
cerca del trabajo, en la tarde a su casa y de noche se sienta. Nombre: `npc.<mod>.<nombre>`.

**Misiones**: `new Mision(mod, nombre).objetivo(...).premio(...)` + `.diaria() .repetible() .requiere(otraId) .nivel(amistad)
.amistad(puntos) .rareza(Rareza.RARO)`. Objetivos: `Objetivo.cazar("minecraft:zombie" | "*", n)`, `entregar(objeto, n)` (se los quedan),
`tener(objeto, n)`, `hablar(npcId)`, `llegar(x, z, radio)`, `evento("mod:clave", n)` (el mod avisa con `Misiones.evento(jugador, clave,
n)`), `.texto(clave)` para un texto propio. Premios: `Mision.Premio.objeto(id, n)`, `esmeraldas(n)`, `experiencia(n)`, `amistad(npc, n)`
o uno propio con `new Premio(icono, n, texto, jugador -> ...)`. Las de un NPC se aceptan y se entregan en su ventana; una suelta se
registra con `Misiones.registrar`, se da con `Misiones.aceptar(jugador, id)` y se entrega sola al completarse. Textos:
`mision.<mod>.<nombre>` y `.desc`. Servidor: `Misiones.estado / aceptar / entregar / abandonar / seguir / evento`.

**Tiendas**: `new Tienda().vende(objeto, n, precio[, existenciasPorDia, nivelAmistad]).compra(objeto, n, precio[, ...]).moneda(id)` (por
defecto esmeraldas). Las existencias son por jugador y se renuevan cada día del juego.

**Amistad**: sube al entregar misiones (5 por defecto) o con `Amistad.sumar(jugador, npc, n)`; al subir de nivel avisa y da el regalo
de ese nivel. Abre misiones (`.nivel(n)`) y cosas de la tienda.

**Lo que se ve**: "!" (misión nueva) o "?" (lista para entregar) sobre la cabeza y su nombre de cerca, la tarjeta al mirarlo (amistad),
su ventana (Hablar, Misiones, Tienda, Amistad, con su retrato y los colores de su tema), el diario de misiones (tecla **N**) y el
rastreador de la misión que se sigue a la derecha. Se apagan en `config/axelis_core.json` (`marcas_npc`, `rastreador_misiones`).
Todo se guarda con el jugador (`PlayerStore` del Core: `misiones`, `amistad`, `tiendas`). Ejemplos: `npc/CoreNpcs.java` (Mara e Iker).

**Teclas propias** (`ui/Teclas`): `Teclas.nueva(mod, "accion", 'J', () -> ...)` en el constructor del mod; salen en Controles
(`key.<mod>.accion`, categoría `key.categories.<mod>`) y funcionan igual en todas las versiones (en 26.3 cambiaron los códigos).

## Vestuario: ropa y accesorios encima del jugador (`vestir/`, API 6)
Ropa, uniformes, disfraces y accesorios que se dibujan **encima** de un jugador (o de un personaje del Core), sin tocar su skin y sin
ocupar la armadura. El servidor decide quién lleva qué; cada cliente lo dibuja con la prenda registrada con ese nombre.
```java
// servidor: ponerle algo a alguien (con datos que la prenda sepa leer)
CompoundTag d = new CompoundTag();
d.putString("numero", "07");
Vestuario.poner(server, jugador.getUUID(), Ids.rl("mimod", "uniforme"), d);
Vestuario.quitar(server, uuid, id);  Vestuario.quitarTodo(server, uuid);  Vestuario.quitarDeTodos(server, id);

// cliente (al iniciar): cómo se ve
VestuarioCliente.registrar(Ids.rl("mimod", "uniforme"), Prenda.piel(Ids.rl("mimod", "textures/prenda/uniforme.png"))
        .delgada(Ids.rl("mimod", "textures/prenda/uniforme_delgado.png"))   // brazos de 3 px (skin "Alex")
        .sin(Prenda.Parte.CABEZA)                                           // que se vea la cara
        .textura(c -> variantes[Math.floorMod(c.semilla(), 6)])            // una variante fija por persona
        .tinte(c -> 0xFFFFFFFF)                                             // color (con alfa: transparente)
        .decorar((c, l) -> l.texto(Prenda.Parte.CUERPO, c.datos().getString("numero"), 2F, 3.5F, -2.35F, 0.3F, 0xFF222222, false)));
VestuarioCliente.registrar(Ids.rl("mimod", "sombrero"), Prenda.modelo(Ids.rl("mimod", "geo/sombrero.geo.json"),
        Ids.rl("mimod", "textures/prenda/sombrero.png")));
```
- **Tipo piel:** una textura con el acomodo de una skin de 64x64 (puede ser al doble, 128x128); se dibuja un poco más grande que el cuerpo
  (`inflar`, 0.3 px tapa la segunda capa de la skin; la cabeza va 0.3 más). Lo transparente deja ver la skin (manos, cara, cuello).
  `segundaCapa()` también dibuja la segunda capa de la textura.
- **Tipo modelo:** un geo.json (o `.bbmodel` en la carpeta del estudio) hecho sobre la plantilla de jugador de Blockbench; cada grupo de
  arriba se llama como una parte (`cabeza/head`, `cuerpo/body`, `brazo_der/right_arm`, `brazo_izq/left_arm`, `pierna_der/right_leg`,
  `pierna_izq/left_leg`) y la sigue. Un grupo con otro nombre va con el cuerpo. Huesos que brillan, cubos girados y texturas del
  estudio funcionan igual que en los personajes.
- **Decorador / `Lienzo`:** dibuja encima en el espacio de una parte, en píxeles del modelo de jugador (y hacia abajo; en el cuerpo el
  pecho está en z = -2 y la espalda en z = 2; hombros y = 0, cintura y = 12). `texto(parte, s, x, y, z, escala, color, espalda)`, o
  `en(parte)` para dibujar lo que sea.
- Se ve sobre los jugadores (capa en los dos modelos), en la mano de primera persona (`sinPrimeraPersona()` lo apaga), en los
  personajes del Core (`PersonaRenderer`/`GeoEntityRenderer`) y donde un mod llame a `VestuarioCliente.dibujarJugador` (por ejemplo,
  un cuerpo en el suelo hecho con `PlayerModel`).
- **Tela que se mueve (API 15, Core 1.10.0):** `Prenda.piel(...).faldon(fin, alto, cuelga)` agrega el borde de la tela del torso en
  cuatro pedazos (enfrente, atrás, lados) colgados de arriba: `fin` = píxeles desde abajo del torso donde termina la tela pintada (3 si
  va metida en un pantalón de 3 px), `alto` = cuánto mide, `cuelga` = cuánto más abajo cuelga (tapa un poco el pantalón). Se mueven
  solos (`TelaCliente`): el muslo que va adelante empuja el de enfrente, el aire levanta el de atrás al correr y todos al caer, al frenar
  se va hacia adelante, al dar vuelta se abren los lados, y rebotan antes de quedarse quietos. En un modelo de Blockbench: huesos
  `faldon_frente/faldon_atras/faldon_der/faldon_izq` (o `tela_...`) colgados de su borde de arriba. `TelaCliente.activar(false)` los deja
  quietos.
- **Debajo de la armadura (Core 2.0):** `Prenda.modelo(...).bajoArmadura()`: con casco no se dibuja lo de la cabeza; con peto, lo del
  cuerpo y los brazos; con pantalón o botas, lo de las piernas (los élitros no cuentan). Para marcas pegadas al cuerpo.
- Se guarda con el mundo y les llega a todos al entrar. Probar: `/axeliscore vestir <quién> <prenda> [numero=07,otra=x]` y
  `/axeliscore desvestir <quién> [prenda]`. Muestras (solo en pruebas): `axelis_core:overol` y `axelis_core:sombrero`
  (`herramientas/prendas.py`).

## Formas: transformar a un jugador en otra cosa (`forma/`, API 7)
Un jugador se convierte en un monstruo, un animal o un personaje con su propio modelo de Blockbench y sus animaciones. El servidor
decide quién trae qué forma; todos los clientes lo ven igual. La forma cambia la caja del cuerpo (por dónde cabe) y la altura de los
ojos, y puede tocar gestos (una animación de una vez: rugir, comer...) que ven todos.
```java
// en los dos lados, al arrancar: el tamaño (ancho, alto y ojos, en bloques)
Formas.registrar(new Formas.Def(Ids.rl("mimod", "bestia"), 0.9F, 1.95F, 1.75F));
// servidor
Formas.poner(jugador, Ids.rl("mimod", "bestia"));   Formas.accion(jugador, "rugir");   Formas.quitar(jugador);
// cliente (al iniciar): cómo se dibuja
FormasCliente.registrar(Ids.rl("mimod", "bestia"), new FormaGeo(Ids.rl("mimod", "geo/bestia.geo.json"),
        Ids.rl("mimod", "textures/entity/bestia.png"), Ids.rl("mimod", "animations/bestia.animation.json")).escala(1.1F).rapidez(0.8F, 5.2F));
```
- `FormaGeo` toca `idle`, `walk` o `run` según qué tan rápido va el jugador (con `animaciones(...)` se cambian los nombres), gira con el
  cuerpo y la cabeza (`head`, o `cabeza("hueso")`) sigue a donde mira. Un gesto es el nombre corto de una animación del archivo; se
  toca encima (capa "gesto") y se quita solo al terminar. Los huesos que brillan (`axelis_glow`) brillan.
- Para algo más, extiende `FormaGeo` (`extra(...)` dibuja pegado a un hueso, `textura(p)` cambia la textura) o implementa
  `FormasCliente.Dibujo` desde cero.
- Transformado no se ven las manos en primera persona ni la etiqueta del nombre. Por ahora el dibujo y el tamaño solo están en 1.20.1
  (en las otras versiones el jugador se sigue viendo como jugador).
- Ejemplo: Cascabel, la mascota del Coleccionista (`coleccionista/herramientas/mascota.py` hace el modelo, la textura y las animaciones).

## Minijuegos de habilidad (`juego/client/`, API 10)

Pantallas cortas que se juegan con una tecla y dan de 1 a 5 estrellas. Todas comparten la base `Minijuego` (cuenta regresiva,
"¡Perfecto!/¡Bien!/Fallo", racha, sonidos, resultado con estrellas) y se arman encadenando:
```java
Minijuego.abrir(new BarraPunto().intentos(3).zonas(0.22F, 0.06F)        // detener una marca en la zona (la dorada es perfecta)
        .<BarraPunto>tema(Theme.MADERA).<BarraPunto>icono(stack).<BarraPunto>nombre(texto).<BarraPunto>ayuda(texto)
        .alTerminar(r -> ClientData.send("mimod:fin", ...)));            // r.estrellas(), r.puntaje(), r.perfectos(), r.salir()
```
- `Ritmo`: notas que bajan a una línea al ritmo (`bpm`, `golpes`, `patron`). `Aguja`: mantener una aguja en la zona con ESPACIO y
  "cortar" en momentos marcados (`cortes`, `etiquetas`). `Secuencia`: pasos con tecla y momento exactos (`paso(tecla, segundos,
  etiqueta)`), como un show.
- `alEvento(e -> ...)` avisa de cada golpe (para animar al jugador o sonar algo); `demo(true)` lo juega solo (para las fotos).

## Mareo y borrachera (`fx/Mareo`, API 10)

`Mareo.poner(jugador, nivel)` (0 a 1) desde el servidor: la cámara se balancea y se ladea, el campo de visión respira, la pantalla
se ve doble y borrosa (shader, hasta 1.21.1), el jugador camina solo y, con más nivel, los controles se invierten (primero izquierda y
derecha, luego adelante y atrás). `Mareo.hipo(jugador)` da un saltito de cámara y `Mareo.desmayo(jugador, ticks)` funde a negro.
Se puede apagar en la configuración del cliente (`mareo_pantalla`, `mareo_controles`).

## Poses del jugador, cámara de cine y asientos (API 10)

- `PosesJugador.tocar(jugador, Ids.rl("mimod", "animations/jugador.animation.json"), "brindis")` mueve brazos, cabeza, cuerpo y
  piernas del jugador con una animación de Blockbench (huesos `right_arm`, `left_arm`, `head`, `body`, `right_leg`, `left_leg`; grados
  como en Blockbench). Lo ven todos. En el cliente: `PosesJugadorCliente.extra(...)` dibuja algo pegado al cuerpo (una botella en la
  mano) y `ocultarMano(...)` esconde lo que tiene en la mano.
- `CamaraCine.orbitar(entidad, radio, altura, gradosPorSegundo, desde, segundos)`, `fija(desde, hacia, segundos)`,
  `viaje(...)` y `soltar()` toman la cámara con entrada y salida suaves (servidor: `Cine`).
- `Asientos.sentar(jugador, pos, altura)` sienta al jugador en un bloque (taburetes, sillas); se levanta con Shift.
- **Caminar y correr naturales (API 15, Core 1.10.0; 1.20.1 y 1.21.1):** `AndarCliente.activar(true)` en el cliente (o
  `-Daxcore.andar=si`). Para todos los jugadores que se ven: zancada y braceo según la velocidad (corriendo más largos, brazos más
  adelante y codos afuera), el torso gira un poco con cada paso, el cuerpo sube y baja, se inclina hacia adelante al correr y hacia
  adentro en las vueltas, piernas y brazos en el aire al saltar y un "aplastón" al caer; todo entra y sale suave. No toca los brazos con
  arco, ballesta, escudo, catalejo, etc.; nada montado, nadando, planeando o durmiendo; con un gesto de `PosesJugador` las piernas
  siguen caminando debajo. El nombre sobre la cabeza no se inclina. La ropa del Vestuario lo sigue sola. Antes y después en video:
  escenario `axcore_andar` del flujo "Grabar tomas".
  (1.10.1) Las poses y el caminar escuchan `RenderPlayerEvent.Pre` al final (`LOWEST`, sin cancelados): si otro mod cancela el dibujo
  de un jugador (disfraz, fantasma, escena), no queda nada empujado en el dibujo.

## Grabar videos: tomas en tercera persona (`video/client/`, API 14, Core 1.9.1, solo 1.20.1)
Para las tomas de los videos de redes (las graba Claude en la nube con el flujo "Grabar tomas"; solo se graba, la edición es aparte).
Todo vive en `video/client/` y solo existe en 1.20.1 (en 1.21.1 y 26.3 los archivos quedan vacíos: se graba en 1.20.1).
- **Grabadora** (`-Daxcore.grabar=si`): detiene el reloj del juego y lo adelanta un cuadro a la vez (60 por segundo; otro número con
  `-Daxcore.fps=30`), así el video sale fluido aunque la computadora dibuje despacio. Todo lo planeado arranca y frena suave
  (sin tirones: ni la velocidad ni la aceleración cambian de golpe). `Grabadora.grabar(script, new Grabadora.Toma("T-01", 8F, camara))` con `.conJugador()` (se ve el
  jugador propio), `.primeraPersona()`, `.conTextos()`, `.sinMano()`, `.sinAvisos()`, `.sinDestellos()` (sin fogonazos blancos),
  `.fov(50)`, `.seguida()` y `.en(seg, acción)`. Entre tomas el mundo queda detenido hasta `Grabadora.soltar()`. Con
  `-Daxcore.tomas=T-01,T-03` solo esas. Los sonidos se apuntan y `tools/grabar_audio.py` arma el audio.
- **Camarografo** (una `Grabadora.Camara`): sigue a alguien suave, como cámara de cine, sin atravesar bloques. Planos: `detras`,
  `hombro`, `frente`, `lado`, `orbita`, `arriba`, `grua` (de cerca hasta lo alto), `acercar`, `dos` (dos personas de frente),
  `dosDetras` y `tripode`. Ajustes: `distancia`, `altura`, `mira`, `adelante`, `angulo` (0 detrás, 180 de frente, 90 a su derecha),
  `lado`, `suave`, `suaveGiro`, `giro`, `mundo()`, `rumboFijo()`, `encuadre(-1..1)`, `temblor`, `hasta(dist, alto)`, `girarHasta`,
  `mirarHasta`, `durante`, `desde`, `sinChoques()`, `limites(min, max)` (solo sigue a la persona dentro de un cuarto: si sale, la
  cámara ve la puerta y no la pared). `tripode(lugar, uno, otro)` sigue a dos personas.
  Como un camarógrafo de verdad: va un poquito atrás de la persona (`retraso(seg)`, 0.15 por defecto), no brinca cuando la persona
  salta (`conSaltos()` si sí se quiere), las vueltas de `giro`/`orbita` arrancan y frenan suave (en total `grados/s × durante`) y los
  planos que siguen a alguien traen un balanceo de mano casi invisible (`temblor(0.016)`; `temblor(0)` lo quita; los trípodes no).
- **Pieles**: skins desde `<juego>/axelis_estudio/pieles/<Nombre>.png` (o una textura de un mod `"mod:textures/..."`); nota sola si
  son de brazos delgados. `Pieles.ponerJugador("Axelis705")` viste al jugador propio (en la nube es "Dev"); `-Daxcore.piel=Nombre`
  lo hace al entrar. En la nube (flujo "Grabar tomas") las skins salen de `tools/pieles/` (Axelis705, Odette y Rafa; Axelis dijo que
  pueden ser públicas) y, si hay, del secreto `PIELES` o de la entrada `pieles` (base64 de un .tgz con los .png).
- **Actor**: otro jugador que solo existe en esta computadora (modelo y animaciones de jugador, la skin que se le dé, ropa del
  Vestuario con `vestir`). `Actor.crear("P2", "Odette", lugar, giro)`, `Actor.quitarTodos()`.
- **Protagonista**: el jugador propio con guion (camina con sus piernas, choca, se oyen sus pasos) y además usa las cosas del mod:
  `usarEn(bloque, cara)`, `usar()`, `atacar(entidad)`, `comando("...")`. `Protagonista.soltar()` le regresa el teclado.
- **Papel** (lo que comparten actor y protagonista): `caminar`, `correr`, `ir`, `saltar(n)`, `correrYSaltar`, `esperar`, `esperarA`,
  `comer(cosa, seg)` (gesto, migajas, sonido y eructo), `mirar(punto|alguien)`, `mirarCamara`, `mirarAdelante`, `volteo`, `gesto`,
  `pararGesto`, `golpear`, `agacharse`, `sostener`, `puerta(lugar, abrir)` (abrir despacito o cerrar al salir), `ponerEn`, `cortar`.
  Los que tardan esperan su turno; los demás son al instante.
  Se mueven como jugadores de verdad (para que no parezca IA): buscan el camino con el buscador de los mobs (rodean muebles, suben
  escalones y abren solas las puertas de madera que hay en el camino), aceleran y frenan poco a poco (también al `cortar`), dan las
  vueltas en curva, siempre quedan a 1 bloque de los demás, voltean la cabeza en 0.3 a 0.5 s con un pulso leve, miran a los lados de
  vez en cuando, no ven al suelo de más, y cada orden nueva tiene un tiempo de reacción desfasado 0.2 a 0.6 s del de los demás.
  `exacto()` lo apaga (todo justo en el segundo pedido) y `natural()` lo regresa.
- **Gestos** (`animations/gestos.animation.json`): saludar, saludar_dos, aplaudir, festejar, senalar, senalar_arriba, encogerse,
  asentir, negar, pensar, mirar_lados, sorpresa, triste, bailar, comer, atrapar, cargar. Se generan con `herramientas/gestos.py` y se
  revisan sin abrir el juego con `herramientas/ver_gestos.py [skin.png] [hoja.png] [gesto...]` (dibuja el modelo de jugador con la
  skin en varios momentos de cada gesto).
- Gestos cortos y sutiles (encogerse, festejar, sorpresa, saludar con los dos brazos, triste); la cabeza nunca queda viendo al suelo
  o al cielo de más aunque se sume el gesto.
- Prueba: escenario `axcore_video` (dos jugadores saludan, corren y saltan, grúa, entran a un cuarto por la puerta rodeando los
  muebles, y una foto de cada gesto).

## Mejoras de cofres (`cofre/`, API 19, Core 2.0)

Calidad de vida para los cofres **de siempre** (no agrega bloques): sirve en cofres, cofres dobles, barriles, cofres de ender y cajas de
shulker. Lo ve el jugador sin que ningún mod haga nada; se apaga en los ajustes (F8, "Mejoras de cofres") o con `cofres` en la configuración.

- Los botones son **botoncitos de 11x11 con un dibujo** (al pasar el mouse dicen qué hacen), **pegados por fuera a la izquierda de
  la ventana, uno por fila de casillas**. Así los eligió Axelis después de probar también botones con palabras (grandes a la derecha
  y chicos a la izquierda: no le gustaron). Si la ventana del juego es tan chica que no caben a ese lado, van dentro, en los
  renglones de los títulos.
- **Junto a las filas del cofre**: *Ordenar* (junta pilas y acomoda en el orden del juego), *Guardar lo que ya hay* (pasa del
  inventario lo que el cofre ya tiene; con Shift, todo) y *Sacar todo*. **Junto a las del inventario**: *Ordenar mi inventario* y
  *Guardar en cofres cercanos*.
- **En el inventario**: los mismos dos, junto a sus filas (con el libro de recetas abierto pasan a la derecha). Cofres cercanos:
  cada cosa se va al cofre cercano que ya la tiene (`cofres_radio`, 6 bloques); el cofre que recibe se abre un momento, suena y
  suelta chispas.
- **Buscar**: la cajita arriba del cofre. Lo que coincide queda con marco dorado y lo demás se apaga; `@mod` busca por mod; clic
  derecho la borra; lo buscado se recuerda 45 s para ir de cofre en cofre.
- **Espacios bloqueados**: Alt + clic en un espacio del inventario le pone candado: ni guardar ni ordenar lo tocan.
- Reglas que no se rompen: la barra de abajo nunca se toca; lo que no se apila (herramientas, armaduras) nunca se guarda solo; no se
  abren cofres de botín sin tocar ni cofres tapados o con llave; antes de guardar en un cofre cercano se pregunta con el evento de
  clic derecho de Forge (los mods de protección de terrenos lo pueden negar).
- Todo lo hace el servidor (`Cofres`, acción `axelis_core:cofre`) sobre el contenedor que el jugador tiene abierto; el cliente
  (`cofre/client/CofresCliente`) solo dibuja con los eventos de Forge, sin tocar las pantallas de Minecraft.
- Un mod con su propio contenedor pide los mismos botones con `Cofres.permitir(MiMenu.class)` (sus casillas que no son del jugador se
  tratan como el cofre).
- Dibujos: `herramientas/cofres.py` → `textures/gui/cofres.png`. Prueba con fotos: escenario `cofres`.

## Cofres reforzados y placas (`cofre/`, API 20, Core 2.0)

Más espacio para el cofre **normal** sin cambiarlo por otro: se le pone una **placa de refuerzo** (`PlacaItem`: hierro, oro, diamante,
netherita) con clic derecho y queda reforzado, sin vaciarlo y conservando su nombre.

- **Filas por mitad**: normal 3 → hierro 4 → oro 5 → diamante 6 → netherita 8 (`CofreReforzadoBlock.filas`). Un doble guarda el doble.
- **Reglas** (`Refuerzo`): solo el cofre normal de Minecraft (ni trampa ni cobre) o un reforzado con placa peor; un **doble pide 2
  placas**; al poner una mejor **devuelve la anterior**; no se puede con el cofre abierto; un cofre de botín sin abrir se llena antes.
- **Al romperlo** suelta lo que guarda, un cofre normal y la placa (por código, en `CofreReforzadoBE.soltar`: sin tabla de botín, para que nunca se pierda nada). No tiene objeto
  propio: nace de un cofre normal. Se abre aunque tenga un bloque encima.
- **Recetas**: `M M / (tabla) / M M` con 4 lingotes (o diamantes) y una tabla al centro; la de netherita: placa de diamante + lingote.
- **Un solo bloque** (`axelis_core:cofre_reforzado`, propiedades `facing`, `type`, `nivel` 1-4, `waterlogged`). Cada mitad guarda lo
  suyo (`CofreReforzadoBE`, que es un `Container`: las tolvas le meten y le sacan, a cada mitad por separado).
- **Ventana**: la de cofres de Minecraft (`ChestMenu`), sin pantallas propias. Si tiene más de 6 filas, el jugador ve 6 y las recorre
  con la rueda o con la barrita de la derecha (`Ventana`: cada jugador recorre la suya; acción `fila`). Ordenar, guardar y repartir
  cuentan el cofre completo.
- **Se ve** como el cofre de siempre con herrajes del metal (modelo y texturas: `herramientas/cofre_reforzado.py`; se dibuja con
  `cofre/client/CofreRenderer`; el doble es un solo modelo que dibuja la mitad izquierda).
- **Etiqueta**: cada mitad muestra en su frente, chiquito, el objeto del que más guarda (`CofreReforzadoBE.etiquetar`, al cerrarlo).
- Pestaña de creativo «Axelis: calidad de vida» con las placas. Prueba con fotos: escenario `placas`.
- **Pendiente**: comparador de redstone, que los tubos de otros mods lo vean (capacidad de Forge), y arrastrar la barrita.

## Calidad de vida del jugador (`vida/`, API 21-24, Core 2.0.1)

Comodidades chicas que no agregan bloques ni objetos y que el jugador prende o apaga en F8, pestaña «Comodidades» (cada una con su
interruptor). Son ideas de mods conocidos, hechas a la manera del Core: discretas y sin estorbar.

- **Rellenar la mano** (`Vida`, en el servidor): al gastar lo último que llevas en la mano (el último bloque, la última comida) o
  romperse tu herramienta, pasa a tu mano otro igual de los 27 espacios de arriba (nunca de un espacio bloqueado con candado).
  Solo cuenta «gastar»: quedaba 1 (o era una herramienta con 3 usos o menos) **y el jugador lleva menos que antes**. Cambiar de
  espacio, pasar algo a la otra mano con F, moverlo a mano a otro espacio o sacar una pila completa no rellena nada. Las dos manos.
- **Avisos**: una vez, cuando a la herramienta de la mano o a una pieza de la armadura le queda la décima parte de sus usos (12 como
  mucho), y cuando el inventario se llena.
- **Dónde moriste**: al morir, las coordenadas y el mundo en el chat.
- **Brújula y reloj**: con una brújula en cualquier mano, las coordenadas arriba de la barra; con un reloj, el día y la hora; con
  los dos, todo. Sin nada nuevo en pantalla cuando no los llevas.
- **Puertas dobles**: al abrir o cerrar a mano una puerta, su pareja (misma orientación, bisagra del otro lado) hace lo mismo. Se
  mira un tick después del clic si la puerta de verdad cambió, así que respeta a los mods que lo impidan.
- **Hojas que caen pronto**: al romper un tronco, durante 15 s las hojas de alrededor que ya no tocan tronco (distancia 7, no
  puestas por un jugador) reciben su turno adelantado, unas 10 cada 4 ticks: se deshacen en segundos y sueltan lo de siempre.
- **Sentarse**: clic derecho con las dos manos vacías y sin agacharse en una escalera derecha o una losa de abajo con aire encima
  (usa `mundo/Asientos`). Shift para levantarse.
- **Datos de los objetos** (solo cliente, `VidaCliente.datos`): en la ayuda de un objeto, «Usos: 120 / 250» si se gasta (no se
  repite con F3 + H) y cuánto llena si es comida.
- **Receta**: 8 troncos en anillo → 4 cofres (`recipes/cofres_de_troncos.json`).
- **Cosechar con clic**: clic derecho (sin agacharse) en un cultivo maduro: suelta su cosecha y queda resembrado gastando una semilla
  (`CropBlock`, verruga del Nether y cacao; la herramienta de la mano cuenta para la fortuna). No dispara el evento de romper bloque.
- **Mascotas a salvo**: el dueño no lastima a su mascota (`TamableAnimal`) si no va agachado (`LivingAttackEvent`).
- **Tus cosas te esperan**: lo que suelta un jugador al morir dura una hora, es invulnerable (fuego, lava, cactus, explosiones) y
  brilla (un tick después de morir se dejan a salvo los objetos recién soltados junto al lugar). No hay bloque de tumba: nada nuevo que quede en el mundo.
- **Media losa** (API 25): al romper una losa doble solo se rompe la mitad que miras (agachado, las dos). Sin cancelar nada: un tick
  después de romperse se repone la otra mitad y se quita una de las dos losas que soltó.
- **A través de letreros y marcos** (API 25): clic derecho en el letrero de pared o en el marco (con objeto) pegado a algo que guarda
  cosas (cofre, barril, shulker, horno, tolva, cofre de ender) abre eso en vez de editar el letrero o girar el objeto. Agachado, o
  con un tinte, tinta o panal en la mano, es para el letrero como siempre; un marco vacío recibe su objeto como siempre. Se apaga en
  F8 → Comodidades («A través de letreros»). Hecho en el servidor: `Vida.atravesLetrero` (`RightClickBlock`) y `Vida.atravesMarco`
  (`EntityInteract`), que usan el bloque de atrás con `gameMode.useItemOn` (así respeta todo lo que respeta un clic normal).
- **No pisotear cultivos** (API 25): caer sobre tierra de cultivo no la estropea (jugadores que lo tengan prendido y mascotas
  domadas). `BlockEvent.FarmlandTrampleEvent` cancelado.
- **Ver la shulker** (API 25, solo cliente, `vida/client/VistaShulker`): al pasar el mouse por una caja de shulker con cosas, sus 27
  espacios se dibujan a la izquierda del cursor. `VistaShulker.contenido(objeto)` lo lee igual en todas las versiones.
- **Soportes con poses** (API 25): agachado y con la mano vacía, clic derecho a un soporte de armadura → le salen los brazos y pasa
  por ocho poses (`Vida.POSES`); la novena vuelta lo deja como estaba. Sin agacharte, el soporte funciona como siempre.
- **Encantamientos explicados** (solo cliente, `VidaCliente.explicar`): debajo de cada encantamiento, qué hace
  (`enchantment.<mod>.<nombre>.desc`; el Core trae los de Minecraft). En libros siempre; en lo demás, con Shift.
- **Acercar la vista**: tecla Z (se cambia en Controles), suave, 4 veces (`vida/client/VidaCliente`, solo cliente).
- Las preferencias son de cada jugador: su juego se las manda al servidor al entrar y al cambiarlas (acción `axelis_core:vida`,
  claves de `Vida.CLAVES`); mientras no llegue nada, están prendidas. Se guardan en `config/axelis_core.json` (`vida_<clave>`).
- Prueba con fotos: escenario `vida`.

## Comandos de prueba

`/axeliscore` (versión y quién lo usa), `galeria`, `criaturas`, `probar <animación>`, `ir x y z [velocidad]`,
`efecto <temblor|destello|vineta|rayos|titulo|aviso|dialogo|demo>`, `luces [encender|apagar|punto f t]`, `datos`, `combate <estados|estado nombre [s] [nivel]|limpiar|avisos|proyectiles|jefe|fase n|ataque nombre|prueba|revisar>`,
`npc <poner mod:nombre|casa|trabajo|lista|mision id|evento clave [n]|amistad npc puntos|reiniciar|prueba|revisar>`,
`estudio` (editor de animaciones), `particulas <efecto>`. Los de ejemplos (galeria, criaturas, combate estados/jefe/prueba, npc
prueba) solo con los ejemplos activos.

## Pruebas automáticas

- `core.yml`: marcas de versión, recursos, texturas, pruebas del motor, compilación, servidor de desarrollo con comandos,
  Jar-in-Jar y servidor Forge real, en las tres versiones.
- `cliente-core.yml`: abre el juego de verdad sin pantalla, corre el escenario (`test/ClientTest`, `test/CoreScenario`) y saca
  fotos. Termina con `AXCORE_AUTOTEST_FIN fotos=N fallos=M`. Pasos: `t.add` (esperar un tiempo), `t.waitFor` (esperar hasta que
  algo pase, con tiempo máximo), `t.photo`/`t.shot` (fotos), `t.check` (comprobar), `t.cmd` (comandos de consola) y
  `UiScreen.fakeMouse` (poner el ratón donde se quiera para fotografiar cuadros).
- `mods-core.yml`: lo mismo para cada mod de `tools/mods_core.txt`.

## Cosas a recordar de cada versión

- 26.x: eventos con `@SubscribeEvent(priority = Priority.LOWEST)` de `eventbus.api.listener`; romper bloques se decide con
  el resultado del evento (`DENY` = no se rompe). Los modelos de objetos usan `items/*.json` (desde 1.21.4).
- 26.x: `.moveTo(` se cambia solo a `.snapTo(`: escribir `this.moveTo(...)` (con el punto) y, para la navegación, que no debe
  cambiar, `getNavigation(). moveTo(` (con un espacio después del punto).
- 26.x: `ResourceLocation` → `Identifier`, `.moveTo(` → `.snapTo(` (por eso caminar va con `Plat.walkTo`), la pantalla vive en
  `Minecraft.gui` (26.2+), el golpe se lee con `getSwingAnimation` (26.3), no hay chunks de aparición (las pruebas del
  servidor usan `forceload`), la barra de jefe pide un UUID.
- 1.21.1: los comandos se registran a mano (en el mundo de un jugador el registro automático no llegaba).
- 1.20.1: es la versión principal para escribir y compilar rápido en la nube (`cac.sh`).
- 26.x: la hora del día es `level.getDefaultClockTime()` (no hay `getDayTime`); el tick del cliente es `TickEvent.ClientTickEvent.Post.BUS`.
- Desde 1.21.2 `RenderType.eyes` ya no suma la luz (se ve negro lo oscuro): para luz que se suma usar `Draw.luz`.

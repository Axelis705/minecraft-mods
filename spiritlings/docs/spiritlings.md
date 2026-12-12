# Spiritlings (Espiritines)

Compañeros elementales que nacen de una semilla: te siguen flotando, te ayudan, hacen un truco con una tecla y evolucionan.
Usa Axelis Core 2.0.1 (va dentro del jar). Versiones: 1.20.1 y 26.3.

## Cómo se juega

1. **Se cultivan en una maceta.** Haz una **maceta de espíritu** (maceta al centro, amatista arriba a los lados, ladrillo abajo) y una
   **semilla de espíritu** (semillas de trigo al centro, amatista arriba y abajo, polvo de piedra luminosa a los lados). Planta la
   semilla en la maceta y **riégala tres veces con lo suyo**; cada riego la hace crecer una etapa (brote → capullo chico → capullo
   grande → abre los ojos). Cuando tiene sed le sale encima un globito con el dibujo de lo que pide. **Lo primero que le des decide
   quién nace**:

   | Riégala con | Nace | Elemento | Te ayuda con | Truco (tecla V) |
   |---|---|---|---|---|
   | lava (o magma, carbón, polvo de blaze) | Brasa | Fuego | alumbra (joven: el fuego no te quema) | **Llamarada**: quema a los enemigos y cocina la comida tirada |
   | agua (o prismarina, algas; la lluvia también la riega) | Gota | Agua | respiras bajo el agua (joven: nadas rápido) | **Marea**: te cura y hace crecer los cultivos |
   | polvo de hueso (o musgo, un retoño) | Brote | Tierra | picas más rápido (joven: mucho más) | **Raíces**: atrae objetos y experiencia, enreda enemigos |
   | nieve o hielo (o una pluma) | Soplo | Aire | te atrapa al caer y bajas flotando, sin daño de caída (agachado caes normal; joven: saltas más) | **Ráfaga**: te lanza hacia donde miras |
   | polvo de piedra luminosa (o bayas brillantes, girasol) | Lucero | Luz | ves en la oscuridad (joven: delata monstruos) | **Destello**: delata, debilita y quema no muertos |

   Hay un **sexto, secreto**: Umbra (sombra), que nace si la riegas con lo más oscuro (perla de ender, obsidiana, sculk o arena de
   almas). No sale en la ayuda de la semilla ni en la ventana (ahí es "? ? ?" hasta descubrirlo). Agachado eres invisible; su truco
   **Velo** te vuelve invisible y veloz y hace que los monstruos te pierdan.

   Cada etapa tarda 40 segundos en crecer después de regarla (opción `segundos_por_etapa_en_maceta`). Cuando ya abrió los ojos, un
   clic y **nace y se va contigo**; la maceta queda vacía para otra semilla. Si rompes la maceta con algo creciendo, la semilla no
   se pierde.

2. Cada jugador puede tener **uno de cada elemento** y lo acompaña uno a la vez. No se puede lastimar ni perder: vive con el jugador.
3. **Lazo**: sube con el tiempo juntos, al matar criaturas, con caricias (agachado + clic derecho), con el truco y con **golosinas**
   (azúcar + bayas dulces + trigo = 2). Niveles del 1 al 20, y **tres edades que se notan**: **bebé** (una bolita con ojotes que cabe en tu hombro), **joven** en el
   nivel 10 (ya tiene cuerpo, cabeza con hocico, cuatro patas, alitas y púas; ayuda mejor y su truco vuelve en 20 s) y **adulto** en
   el nivel 20 (un dragoncito de su elemento: cuello, cuernos, garras, alas grandes, cola larga y su corona de gemas; una ayuda
   más, truco un tercio más fuerte y cada 15 s). Al crecer abre las alas y ruge.
4. Teclas (se cambian en los controles): **V** truco, **B** ventana de tus espiritines, **H** llamarlo o guardarlo.
5. **Farol de espíritus** (linterna al centro, amatista arriba y a los lados, losa de piedra lisa abajo): es su hogar. Los que no te
   acompañan salen a dar vueltas a su alrededor cuando andas cerca; de noche duermen pegados a su luz; ahí su lazo sigue creciendo
   (1 punto por minuto). Mientras estás a menos de 10 bloques, cada uno de los que descansan te da su bendición (fuego: no te quemas;
   agua: regeneración; tierra: prisa; aire: velocidad; luz: visión nocturna; sombra: resistencia) y, si descansa Brote, los
   cultivos a 6 bloques del farol crecen más rápido. Agachado + clic en uno y ese pasa a acompañarte. Un farol por jugador (poner otro muda el hogar).
6. **Carga lo que le des**: agachado + clic con un objeto en la mano y lo lleva en su manita (con la mano vacía te lo devuelve).
7. **Nueve logros** en su propia pestaña (primer amigo, golosina, regalo, sombrero con vida, hogar, evolución, nivel 20, los cinco y
   el secreto). **Opciones** en `config/spiritlings.json`.
8. Tiene vida propia: si te quedas quieto se te **sube a la cabeza**; se **esconde detrás de ti** si hay un creeper cerca; **baila** si
   suena un tocadiscos; **duerme** contigo; bajo la lluvia Brasa (de cría) se resguarda detrás de ti y Gota baila. Se le pone nombre con
   `/spiritlings nombre <nombre>` o con una **etiqueta** (name tag).
9. **No estorba**: solo se le puede hacer clic agachado (o con una golosina o etiqueta en la mano), las flechas lo atraviesan, no pisa
   placas y **no impide poner bloques** donde está flotando.

## Para quien programa

- `espiritu/Espiritus`: todo lo del servidor (datos en `PlayerStore`, nacer, llamar, lazo, niveles, evolución, ayudas de cada tick).
- `espiritu/Espiritin`: la criatura (una sola; `variant()` = elemento × 3 + forma: 0 cría, 1 evolucionado, 2 forma final). No se
  guarda en el mundo.
- `espiritu/Trucos`: los cinco trucos. `objeto/SemillaItem.elemento(...)`: qué nace en cada bloque.
- `client/`: dibujante (un modelo por forma, animaciones compartidas), ventana (`EspirituScreen`), HUD y escenario de fotos.
- Recursos generados con `herramientas/`: `espiritines.py` (18 modelos, texturas y 12 animaciones), `efectos.py` (33 efectos de
  partículas), `objetos.py` (objetos y farol), `logros.py`, `textos.py` (es_mx, es_es, en_us) y `retratos.sh` (retratos de la ventana con el visor del Core).
- `bloque/FarolBlock`: el farol (no guarda nada: el hogar se apunta en los datos del jugador y `Espiritus.jardin` pone a los que
  descansan).
- Logros: `herramientas/logros.py` los genera (condición "imposible") y `Espiritus.logro` los da con el comando del juego.
- Tomas de video: `client/VideoEspiritus` (flujo "Grabar tomas", escenario `spiritlings_video`, solo 1.20.1).
- Comandos de prueba (operador): `/spiritlings dar <elemento>`, `lazo <n>`, `truco`, `llamar`, `maceta poner|crecer|estado <elemento> <etapa> <sed>`, `tocar`, `hogar`,
  `galeria [quitar]`, `limpiar`, `ver`.
- Sonidos: la campana y las confirmaciones son grabaciones libres (Kenney, CC0); lo demás son sonidos del propio juego.

## Cómo se prueba
- `cliente-core.yml -f mod=spiritlings -f escenario=spiritlings`: 40 fotos del juego de verdad en 1.20.1 y 26.3. Usa **clics de
  verdad** (los mismos paquetes que manda el ratón) para la semilla, la golosina, darle un objeto, poner el farol y elegir a uno en el
  farol; lo demás con los comandos de prueba.
- `mods-core.yml -f mods="spiritlings divine_pacts harvest_crops" -f juntos=si`: compila, arranca cada uno en un servidor Forge de
  verdad y, al final, **los pone a todos juntos** en uno (con el jar de prueba del Core 2).
- La caída con Soplo: en 1.21 en adelante el daño de caída se quita con un atributo del jugador (`fall_damage_multiplier`, cambio que
  no se guarda); en 1.20.1, cancelando el golpe (`LivingAttackEvent`). En 26.x ese evento no avisa de las caídas del jugador.

## Etapas
- 11-dic-2026: primera versión completa (5 espiritines y uno secreto, evolución, trucos, ventana, HUD, efectos, sonidos, vida
  propia, cargar objetos, farol, logros, opciones, tomas de video).
- 11-dic-2026 (mediodía): Soplo te atrapa al caer (un soplo te frena y bajas flotando; agachado caes normal), el compañero no
  estorba para poner bloques, pruebas con clics de verdad y toma E-15 (la caída desde la torre).
- 12-dic-2026: **maceta de espíritu** (se planta la semilla y se cultiva regándola con lo suyo; ya no se usa la semilla sobre
  bloques) y **tres edades muy distintas** (bebé, joven y adulto con alas grandes), con animación de «creció». El bebé es el único
  que se sube a la cabeza; el adulto vuela a un lado y un poco atrás.
- 12-dic-2026 (más tarde): **los 18 modelos rehechos «a mano»** (`herramientas/modelado.py` y `formas.py`): el doble de píxeles,
  cabeza, cuerpo y muslos redondeados, hocico y mandíbula que abre, ojos que dan la vuelta a la esquina, cola en curva, y alas,
  aletas, hojas, llamas y orejas con silueta recortada. Cada elemento tiene piezas propias: Brasa (melena y cola de fuego, cuernos),
  Gota (branquias rosas, aleta en el lomo, cola de pez), Brote (musgo con flores, brote, astas con hojas, honguito, alas de hoja),
  Soplo (copete y collar de nube, alas de plumas), Lucero (orejas largas, estrella, halo, alas de hada) y Umbra (orejas y alas de
  murciélago, cuernos, púas, cola en pica, rayas que brillan). Comando de fotos: `/spiritlings galeria edades <elemento>`.
  Logo nuevo (`herramientas/logo.sh`).

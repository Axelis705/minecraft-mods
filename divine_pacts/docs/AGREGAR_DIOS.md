# Cómo agregar un dios a Divine Pacts

Guía para quien continúe el mod (persona u otro modelo). Un dios nuevo son **cuatro pasos** y ninguno necesita eventos de Forge ni
código distinto por versión. Antes de empezar: leer `axelis_core/docs/RECETAS.md`. El mod vive en la rama `core-2.0`.

**Estado: 25 de 25 dioses (completo).** Poseidón, Thor, Anubis, Quetzalcóatl, Lithara, Zeus, Hades, Odín, Ra, Nivara, Atenea,
Ares, Hermes, Loki, Hela y los inventados Morvek (hongos), Zumbra (enjambre), Oor (abismo), Resonna (eco), Aevum (tiempo), Ferrox
(máquinas), Mirelle (espejos), Sangrel (sangre), Nulo (vacío) e Ignar (magma). Esta guía queda para agregar más después.

## Lo que Axelis quiere (no cambiar sin preguntarle)
- Cada dios: **un don, un poder (tecla V), una carga** y cosas que **le agradan y le ofenden**. La marca del cuerpo va **de menos a
  más** en tres niveles (devoto, elegido, avatar): el nivel 1 es discreto y el 3 es espectacular.
- Marcas **pulidas, con modelos únicos**: cada dios debe tener algo que ningún otro tiene (el tridente a la espalda de Poseidón, los
  cuervos de Odín, el disco solar de Ra, las alas de hielo de Nivara).
- **Balance**: parejos en general, pero está bien que **uno que otro sea más fuerte** («le da más diversión»): compensarlo con más
  espera o una condición (la Tormenta de Zeus: 75 s y solo a cielo abierto).
- Los enemigos comunes no llevan marcas rojas en el suelo (eso es de jefes). Con armadura puesta la marca se tapa (ya lo hace el Core).
- La ventana es para 25: no agregar texto largo. **Don, poder y carga: 2 renglones (unas 88 letras). Agrada/ofende: unas 45 letras.**

## 1. La lógica: `src/main/java/com/divinepacts/pacto/Dioses.java`
```java
public static final Dios ARES = nuevo(new Dios("ares", 0xD8443A, "minecraft:iron_sword", 30, "", Dioses::ares, Dioses::furia));
//                                         id      color      emblema (objeto)     espera s  medidor  cada segundo  poder
private static void ares(ServerPlayer p, int nivel, Estado e) { ... }   // don, carga y favor; corre una vez por segundo
private static boolean furia(ServerPlayer p, int nivel) { ... return true; }   // false = no se pudo usar (no gasta la espera)
```
Piezas listas (todas iguales en 1.20.1 y 26.3):
- **Efectos**: `efecto(p, "strength", 0)` (dura 3 s y se renueva cada segundo; el nivel empieza en 0). Para otros o más tiempo:
  `Plat.efecto(entidad, "minecraft:slowness", ticks, nivel)`. Visión nocturna siempre con `LARGO` (si no, parpadea).
- **Dónde está**: `mojado(p)`, `nether(p)`, `superficie(p)`, `bajoCielo(p)`, `deDia(p)`, `suelo(p)` (id del bloque que pisa).
- **A quién le pega**: `mirado(p, distancia)`, `cerca(p, centro, radio)`, `golpe(p, e, daño)`, `Combate.empujarDesde`, `Plat.push`.
- **Favor**: `Pactos.favor(p, n)` (entero) y `Pactos.gota(p, e, fracción)` (lo que es por tiempo). Lo que hace el jugador se lee de
  sus estadísticas: `Pactos.subio(p, e, Stats.MOB_KILLS)` (cuánto subió desde el segundo anterior) y
  `Pactos.mato(p, e, Plat.tipo("minecraft:zombie"))`. Romper bloques: `Dioses.alRomper`.
- **Curar con el tiempo**: `sanar(p, e, cadaSegundos)`. OJO: el efecto de regeneración renovado cada segundo NUNCA cura (cura
  cuando a su cuenta le falta un múltiplo de 50 ticks, y renovándolo no pasa por ahí); por eso se cura a mano.
- **Quitar un efecto** (inmunidad al veneno): `limpiar(p, "poison")`. **Auras** (algo que afecta solo a enemigos de verdad, no a
  vacas ni aldeanos): filtrar con `hostil(p, x)`.
- **Partículas**: `Combate.particulas(mundo, "nombre", ...)` acepta los nombres cortos del Core y cualquier id de partícula simple del
  juego ("sculk_soul", "squid_ink", "note"...). Si el nombre no existe no sale nada y no avisa: revisar que esté bien escrito.
- **Marcas** (`herramientas/marcas.py`): `faro` (luz que también se ve en la estatua), `seta`, `aro8` (anillo redondo), `aro_v`
  (marco de pie), `brazo_curvo` (tentáculos), además de `capa`, `faldellin`, `ala_hombro` y `punta_arma`.
- **Sin ganchos de daño**: lo que depende de pegar o recibir golpes se hace cada segundo con las estadísticas
  (`Pactos.subio(p, e, Stats.DAMAGE_DEALT)` y `DAMAGE_TAKEN`, en décimas de punto de vida) y `p.getLastHurtByMob()`: así curan
  Sangrel (al pegar) y devuelve daño Mirelle.
- **Cosas que duran unos segundos en el mundo** (el doble de Mirelle): mapa `DOBLES` + `limpieza()`, que `Pactos.tick` llama cada segundo.
- **El poder es una obra "a tiempo"** (así lo pidió Axelis el 10-dic, tras probar la primera versión: "en foto bonito, jugando
  horrible"). Va en `poder/Actos.java` (una función por poder; `Dioses.java` solo la llama) y hay que sumar el dios a
  `Poderes.A_TIEMPO`. Reglas, que no se negocian:
  1. El daño ocurre **donde se ve** (bajo el martillo, en el frente de la ola, la púa que te toca). Nunca "en un círculo" con un
     modelo encima. Lo que marca el área en el modelo mide lo mismo que el área en el código (`THOR_RADIO`, `JUICIO_RADIO`...).
  2. Y **cuando se ve**: golpe, modelo, sonido y temblor en el mismo tick. Cada paso se programa con `Poderes.en(p, ticks, ...)`;
     los ticks son los segundos de la animación × 20, y los golpes van 1 tick después.
  3. Entrada, momento fuerte que se sostiene y salida (2.5 a 4 s). Que dé tiempo de ver qué es.
  4. Pensar en **primera persona**: lo que pasa a los lados o detrás del jugador no lo ve quien usa el poder.
  Los modelos son `Aparicion.poner(level, tipo, pos, giro, ticks, sigue, escala)` (hechos en `herramientas/poderes.py`; si traen
  `ciclo` e `irse` además de `aparecer`, se encadenan solos). Sonidos: `Actos.son(level, pos, id, vol, tono)` con **grabaciones
  de verdad** (a Axelis los fabricados le "suenan a IA"): las del propio juego y las **libres de Kenney** (CC0, bajadas de
  GitHub; son los sonidos `divine_pacts:k.<grupo>`, 42 grupos: impactos de metal, vidrio, campana, tela, cuchillos, campos de
  fuerza, explosiones... la lista está en `KENNEY` de `herramientas/sonidos.py`), mezcladas y cada una en su momento.
  **Los 25 dioses están hechos así** (10-dic). La forma vieja (`Poderes.mostrar`, un sonido fabricado por dios) ya no se usa:
  un dios nuevo se hace a tiempo desde el principio.
  5. **Claves de animación**: en el motor una clave `'step'` AGUANTA su valor hasta la clave siguiente y ahí salta. Para que algo
     aparezca en un momento y desde ahí crezca o se mueva hace falta un *salto* (hasta ese momento vale lo de antes, ahí cambia y
     sigue hacia la clave siguiente). En `poderes.py`, los modelos cuyo nombre está en `CON_SALTOS` lo hacen solos: una clave
     `'step'` con un valor que se ve (no todo ceros) se escribe como salto. Un dios nuevo: añadir su nombre a `CON_SALTOS`.
  6. **Lo que mueve a alguien** (arrastrar, traer, llevar): no con un empujón "a ojo" (se pasa de largo o se queda corto), sino
     dándole cada tick la velocidad que falta para llegar a tiempo (ver el arrastre de Oor en `Actos.tentaculos`). Lo que
     **persigue** a alguien (el enjambre, la lanza de Sangrel) es una `Aparicion` a la que se le hace `setPos` cada tick.
  7. Nada grande encima de quien usa el poder ni a la altura de sus ojos: ni partículas, ni aros que nacen en él con barras altas,
     ni un doble en su mismo sitio (el de Mirelle sale 1.4 bloques por delante).
- **Revisar el poder JUGANDO, no en una foto**: añadirlo a `client/VideoPoderes.java` y grabarlo en el juego con
  `gh workflow run grabar.yml --ref core-2.0 -f mod=divine_pacts -f escenario=divine_pacts_video -f bioma=plains -f piso=grass_block
  -f naturaleza=no -f comandos=no -f fps=20 -f tomas="<dios>_1,<dios>_3"` (primera persona y desde atrás; ~8 min). Mirar la toma
  cuadro a cuadro (rama `tomas-divine_pacts_video-...`; `<toma>.sonidos.txt` dice qué sonó en cada cuadro) antes de entregar.
  En las tomas `_1` la cámara solo coloca al jugador al empezar y luego lo deja libre: lo que lo mueve (gancho, retorno, paso del
  vacío, empujones) se ve como jugando.
  Ojo en primera persona: las partículas que nacen a la altura de sus ojos le tapan la pantalla, y lo que queda a su espalda no lo ve.
- **Vida máxima del pacto**: `.vida(14)` al final del `new Dios(...)` (20 = normal; Hermes 14, Hela 16).
- **Compañeros** (su equipo, o todos si nadie tiene equipo): `companeros(p, radio)`. **Mover a alguien de lugar**: con el comando
  `execute as <uuid> at @s run tp @s x y z` (ver `trueque`).
- **Contadores propios**: `e.mas("clave", 1)`, `e.ver`, `e.poner`. **Medidor** en pantalla (0 a 1): `e.medidor` y su texto en el `Dios`.
- **Efectos visuales y sonido**: `Combate.particulas(level, "flame", pos, cuántas, dx, dy, dz, vel)`, `Combate.sonido(level, pos, id, vol,
  tono)`, `Efectos.lanzar`, `Fx.shake`.

**No usar** (no existen igual en 26.3): constantes `EntityType.X` (usar `Plat.tipo("minecraft:x")`), `hurtMarked` (usar `Plat.push`),
`ProjectileUtil`, `MobEffects.X` (usar los ids), `getMobType`, `Minecraft.screen` (usar `Screens.current()`), `setSecondsOnFire` (usar
`setRemainingFireTicks`).

## 2. La marca: `herramientas/marcas.py`
Una función por dios que recibe el nivel (1, 2 o 3) y **agrega** piezas (cada nivel incluye el anterior); al final, a la lista `DIOSES`.
```python
def ares(n):
    m = Marca('ares', n)
    m.par('right_arm', [-8.3, 12.4, -2.3], [4.6, 4, 4.6], metal(acero))   # lo mismo en los dos brazos
    if n >= 2: ...
    if n >= 3: ...
    m.guardar()
```
- Huesos: `head`, `body`, `right_arm`, `left_arm`, `right_leg`, `left_leg`. Medidas del jugador en el encabezado del archivo.
- `m.caja` (una pieza), `m.par` (en espejo), `m.luz` (brilla), `punta_arma` (pico de dos piezas: cristales, llamas, carámbanos),
  `capa` (capa que se mueve sola), `faldellin` (tela al frente), `ala_hombro` (plumas en capas).
- Pinturas: `metal`, `bisel`, `tela_p`, `rayas`, `escamas`, `punta`, `pluma`, `liso`.
- Giro en Z: **positivo inclina hacia el centro en el lado derecho** (x negativa). Para abrir hacia afuera, negativo.
- **Mirar antes de subir**: `herramientas/vista_previa.sh ares` (deja `/tmp/mq/hoja.png`) (o `MANIQUI=/tmp/mq python3 marcas.py` y el visor del Core) hace la hoja con los 3
  niveles de frente y el 3 de espalda. El visor **no enseña lo que brilla**.
- `python3 herramientas/marcas.py estatuas` rehace marcas, **estatuas y bustos de la ventana** (hay que correrlo siempre al cambiar
  una marca; necesita el visor).

## 3. Los textos: `assets/divine_pacts/lang/{es_mx,es_es,en_us}.json`
`divine_pacts.dios.<id>` (nombre), `.titulo`, `.don`, `.poder.nombre`, `.poder`, `.carga`, `.agrada`, `.ofende`. En los tres archivos.

## 4. Probar
- `python3 tools/mcver.py --check divine_pacts`, subir a `core-2.0` y lanzar:
  `gh workflow run mods-core.yml --ref core-2.0 -f mods="divine_pacts"` y
  `gh workflow run cliente-core.yml --ref core-2.0 -f versiones="1.20.1 26.3" -f escenario=divine_pacts -f mod=divine_pacts -f comandos=no`.
- La prueba recorre **todos** los dioses sola (`client/Escenario.java`): ventana (en 1.20.1 en español) comprobando que nada se salga,
  marca de devoto y avatar, y el poder. Fotos en las ramas `fotos-divine_pacts-<versión>`; **hay que mirarlas**.
- Jars probados: ramas `jar-divine_pacts-<versión>-core2`. En las instancias de prueba van junto con el jar de prueba del Core del
  **mismo commit** (`jar-core2_prueba-<versión>`).
- En el juego: `/divine_pacts dios <id>`, `/divine_pacts favor 100`, `/divine_pacts poder`, tecla G (ventana), V (poder).

## Pendientes del mod
Altar como bloque (hoy se cambia de dios desde la ventana: 30 niveles, se pierde el favor, 3 días de espera), prueba automática de ese
cambio, balance en pelea entre jugadores, sonidos propios.

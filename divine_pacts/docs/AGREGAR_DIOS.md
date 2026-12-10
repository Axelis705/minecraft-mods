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
- **Sonido y efecto propios del poder** (obligatorio para cada dios): una función con el nombre del dios en
  `herramientas/sonidos.py` (lista `PODERES`; hace `sounds/poder/<dios>.ogg` por síntesis) y otra en `herramientas/efectos.py` (lista
  `DIOSES`; hace `efectos/<dios>.json`, `_frente`, `_blanco` y `_llegada`). `Pactos.poder` los lanza solo al usarse el poder: no hay
  que llamarlos desde el poder. Los poderes NO llevan sonidos del juego (Axelis reconoció el del Warden y pidió sonidos únicos).
  Un efecto extra en otro punto: `fx(p, "zeus_rayo", pos)`. Después de cambiar: `python3 herramientas/sonidos.py` y `efectos.py`.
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

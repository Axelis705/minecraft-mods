# Recetas del Core 2.0

Guía corta para hacer un mod nuevo con Axelis Core 2.0. Cada receta dice **qué copiar** y **dónde está el ejemplo que ya funciona**.
El detalle de cada cosa está en `GUIA.md` (misma carpeta). Regla general: **no inventar**; primero abrir el ejemplo y copiarlo.

Versiones: Minecraft 1.20.1 (Forge 47.4.10, Java 17) y 26.3. Un solo código con marcas `//#if MC >= ...`
(`python3 tools/mcver.py --check <mod>` antes de subir).

## 0. Empezar

```
python3 tools/mkmod.py mimod "Mi mod" "Qué hace" MiMod
```

Sale la carpeta `mimod/` lista, ya con el **estilo Axelis prendido** (`AxelisCore.estiloAxelis(MODID)`). Con eso el Core dibuja
solo, con el estilo, todo lo de ese mod: cuadro de "lo que miras", barras de vida, números de daño, mira y balas de sus armas.
Los ejemplos del Core se ven en el juego creando el archivo vacío `config/axelis_core_ejemplos.txt`.

Probar sin abrir el juego: `cliente-core.yml` (fotos del juego de verdad) y `mods-core.yml` (compila y prueba en las tres versiones).

## 1. Una ventana

```java
public class MiPantalla extends UiScreen {
    public MiPantalla() { super(Component.translatable("mimod.titulo"), 240, 160, Theme.AXELIS); }
}
```

Botones, pestañas, listas, barras y letras salen con el estilo solos. Medir texto siempre con `Ui.ancho(...)`.
Ejemplo: `ui/DemoScreen.java`. Pinceles sueltos (HUD): `ui/Axelis.java` (`panel`, `negra`, `etiqueta`, `texto`, `diamante`, `icono`).

## 2. Avisos, títulos y diálogos (desde el servidor)

```java
Fx.toastAxelis(jugador, new ItemStack(Items.EMERALD), titulo, texto, 0);       // aviso arriba a la derecha
Fx.titleAxelis(jugador, titulo, subtitulo, 0xF2C14E);                           // franja con título
Dialogs.show(jugador, quienHabla, piel, texto, List.of(opcion1, opcion2), Dialogs.THEME_AXELIS, elegida -> { ... });
```

## 3. Un personaje con cara (NPC)

1. Aspecto: en `herramientas/personaje.py` copiar uno de los cuatro (`MARA`, `IKER`, `LU`, `NILO`), cambiar piel, pelo, peinado, ropa
   y correr el archivo. Salen el modelo, la textura y el retrato.
2. Registro (ver `npc/CoreNpcs.java`):

```java
NpcDef.registrar(new NpcDef(MODID, "lu").tema(Theme.AXELIS).personaje(MODID, "lu").voz(1.3F)
        .saludos("npc.mimod.lu.hola1", "npc.mimod.lu.hola2").tienda(new Tienda().vende(...)).mision(new Mision(...)));
Npc.poner(level, def, pos);
```

3. Emociones: `npc.emocion("contento", 80)`. Hay 15: contento, feliz, alegre, serio, aburrido, curioso, apenado, preocupado,
   pensativo, triste, enojado, sorprendido, asustado, dormido, normal. Para el día a día usar **contento** (la sonrisa grande es
   `feliz`/`alegre`, solo para momentos especiales). En el juego: `/axeliscore emocion <nombre>` mirando al personaje.
4. Voz: `.voz(tono)` (más alto = más aguda). Habla sola por sílabas al abrir su ventana.

**Cuidado con las caras** (ya nos pasó): nada oscuro y grueso junto a la nariz, se lee como bigote. Revisar siempre la cara de
frente y de cerca en una foto del juego antes de enseñarla.

## 4. Un jefe

Copiar `character/Coloso.java` y `herramientas/coloso.py` (modelo, 3 texturas, animaciones). Lo mínimo que debe tener:

```java
public class MiJefe extends Jefe {
    static final Ataque GOLPE = new Ataque("golpe").clip("slam").dura(40).golpe(23).distancia(0, 4.5F).peso(3).espera(50)...;
    static final List<Fase> FASES = List.of(new Fase(1F).nombre(...), new Fase(0.5F).nombre(...));
    protected List<Fase> fases() { return FASES; }
    public boolean barraAxelis() { return true; }                 // barra con el estilo
    protected Despertar despertar() { return DESPERTAR; }         // empieza dormido y despierta con su entrada
    public Proporcional proporcional() { return new Proporcional(); }   // daño por porcentaje (abajo)
    protected int ticksMuerte() { return 64; }                    // lo que dura su animación de muerte
}
```

- **Daño proporcional**: cada golpe quita una parte de la vida del jugador, sin importar cuánta vida o qué armadura de otros mods
  traiga; la armadura solo la reduce hasta un tope (70 %). Además ningún golpe le quita al jefe más del 10 % de su vida.
- Las 8 reglas para que un jefe se vea bien están en `GUIA.md`, "El Coloso de cristal: la receta". Las fases **se tienen que ver**.
- **Ataques ya hechos** (`combat/Moldes`): no escribir cada ataque a mano. Hay círculo, cono, anillo, abanico de proyectiles,
  lluvia, **embestida**, **salto** e **invocar ayudantes**:
  `static final Ataque CARGA = Moldes.embestida("carga", "charge", 40, 16, 12F, 3F, 9F).peso(2).espera(120);`
  Un jefe bueno mezcla de los tres tipos: de cerca (círculo, cono), de lejos (abanico, lluvia) y de movimiento (embestida, salto).
- **Con varios jugadores cambia de objetivo solo** (`Turnos`, desde el Core 2.1.4): al acabar cada ataque va contra el que lleva más tiempo sin que le
  toque, y cuenta quién le pega más y quién está cerca. Para un ataque contra varios: `j.turnos().para(o, 3, 30)` al empezar y `j.turnos().turno(1, o)`
  durante el ataque. Si el jefe lleva sus propios turnos, `reparte()` false.
- Probar: `/axeliscore combate jefe`, `combate jefe dormido`, `combate despertar`, `combate molde <nombre>`.

## 5. Un enemigo común

Copiar `character/Acechador.java`: hereda de `Enemigo`, que pelea como los jefes (mismos ataques con aviso, se esquivan) pero sin
barra grande ni música, y **sin marcas rojas en el suelo** (eso es de jefes; para un mini jefe `marcas()` true, para un solo
ataque `.marca(true)`). Solo se le da la lista de ataques (con `Moldes`) y sus atributos. Probar: `/summon axelis_core:acechador`.

## 5b. Una criatura pacífica o mascota

`Bestia` (cuatro patas), `Alado` (vuela), `Gelatina` (blanda), `Chispa` (mascota), `Persona` (humano). Heredar y registrar el
dibujante con el modelo propio. Modelos y animaciones salen de `herramientas/criaturas.py` (clase `Creature` y `Anim` de `geo.py`).
Ver un modelo sin abrir el juego: el visor (`herramientas/visor`).

## 6. Un arma

1. Modelo: en `herramientas/armas.py` copiar `ballesta_cristal()` (cuerpo en el hueso `arma`; lo que se mueve en su hueso: `cuerda`,
   `municion`, `corredera`, `tambor`...; las dos manos al final). Desde otro mod: `armas.configurar("mimod", carpeta_assets)`.
2. Números (`arma/CoreArmas.java`) y objeto (`registry/CoreItems.java`):

```java
ArmaDef BALLESTA = Armas.registrar(new ArmaDef(MODID, "ballesta").agarre(Agarre.RIFLE).dano(9).cadencia(10).cargador(1)
        .recarga(26, Recarga.TENSAR).proyectil(MODID + ":virote", 2.8F).sonidos(disparo, recarga));
new ArmaItem(Reg.item(MODID, "ballesta"), BALLESTA).modeloMano(geoConManos).modelo3d(geo, textura);
```

La mira, las balas y la barra de recarga salen solas con el estilo. Probar: `/give @p axelis_core:ballesta_cristal`.

## 7. Un minijuego

```java
Minijuego.abrir(new BarraPunto().intentos(3).zonas(0.22F, 0.06F).<BarraPunto>tema(Theme.AXELIS)
        .<BarraPunto>nombre(texto).alTerminar(r -> ...));          // r.estrellas(), r.puntaje()
```

Hay cuatro: `BarraPunto`, `Ritmo`, `Aguja`, `Secuencia` (`juego/client/`).

## 8. Efectos

- Partículas por capas: un JSON en `assets/mimod/efectos/nombre.json` y `Efectos.lanzar(level, "mimod:nombre", pos)` o
  `Efectos.enEntidad(e, "mimod:nombre", "hueso")`. Copiar uno de `assets/axelis_core/efectos/`.
- Pantalla: `Fx.shake`, `Fx.flash`, `Fx.vignette`, `Fx.rayos`. Luz que se mueve: `Luces.entidad(e, nivel)`, `Luces.punto(...)`.
- Brillo en un modelo: `glow` para piezas chicas (ojos, núcleo); `axelis_luz` para piezas grandes (cristales), que no se ven
  blancas de día.

## 9. Cámara, poses y ropa

`CamaraCine.orbitar / fija / viaje / soltar` (cámara de cine), `PosesJugador.tocar(...)` (gestos del jugador),
`Asientos.sentar(...)`, vestuario (`vestir/`) para ropa encima del jugador. Detalle en `GUIA.md`.

## Antes de decir "listo"

1. `python3 tools/mcver.py --check <mod>` y que compile en 1.20.1 **y** 26.3.
2. Fotos del juego de verdad (`cliente-core.yml`) y **mirarlas**: caras de frente, textos que no se corten, nada encimado.
3. No cambiar el aspecto de los mods viejos: el estilo solo se prende en los nuevos.
4. Interfaz del juego en tamaño 3 (el Core ya lo pone solo; `escala_interfaz` en su configuración, 0 = no tocar).

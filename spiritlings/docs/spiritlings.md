# Spiritlings (Espiritines)

Compañeros elementales que nacen de una semilla: te siguen flotando, te ayudan, hacen un truco con una tecla y evolucionan.
Usa Axelis Core 2.0.1 (va dentro del jar). Versiones: 1.20.1 y 26.3.

## Cómo se juega

1. **Semilla de espíritu** (receta: semillas de trigo al centro, fragmento de amatista arriba y abajo, polvo de piedra luminosa a los
   lados). Se usa sobre un bloque y **el lugar decide quién nace**:

   | Elemento | Nace en | Nombre | Te ayuda con | Truco (tecla V) |
   |---|---|---|---|---|
   | Fuego | fogata, magma, horno | Brasa | alumbra (evolucionado: el fuego no te quema) | **Llamarada**: quema a los enemigos y cocina la comida tirada |
   | Agua | agua, hielo, prismarina | Gota | respiras bajo el agua (evo: nadas rápido) | **Marea**: te cura y hace crecer los cultivos |
   | Tierra | pasto, tierra, hojas, musgo | Brote | picas más rápido (evo: mucho más) | **Raíces**: atrae objetos y experiencia, enreda enemigos |
   | Aire | lana, nieve o muy alto (Y 150+) | Soplo | no hay daño de caída (evo: saltas más) | **Ráfaga**: te lanza hacia donde miras |
   | Luz | piedra luminosa, linterna, antorcha | Lucero | ves en la oscuridad (evo: delata monstruos) | **Destello**: delata, debilita y quema no muertos |

2. Cada jugador puede tener **uno de cada elemento** y lo acompaña uno a la vez. No se puede lastimar ni perder: vive con el jugador.
3. **Lazo**: sube con el tiempo juntos, al matar criaturas, con caricias (agachado + clic derecho), con el truco y con **golosinas**
   (azúcar + bayas dulces + trigo = 2). Niveles del 1 al 20; **en el 10 evoluciona** (más grande, con alas, ayuda mejor y su truco
   vuelve en 20 s en vez de 30).
4. Teclas (se cambian en los controles): **V** truco, **B** ventana de tus espiritines, **H** llamarlo o guardarlo.
5. Tiene vida propia: si te quedas quieto se te **sube a la cabeza**; se **esconde detrás de ti** si hay un creeper cerca; **baila** si
   suena un tocadiscos; **duerme** contigo. Con una **etiqueta** (name tag) se le pone nombre.

## Para quien programa

- `espiritu/Espiritus`: todo lo del servidor (datos en `PlayerStore`, nacer, llamar, lazo, niveles, evolución, ayudas de cada tick).
- `espiritu/Espiritin`: la criatura (una sola; `variant()` = elemento × 2 + evolucionado). No se guarda en el mundo.
- `espiritu/Trucos`: los cinco trucos. `objeto/SemillaItem.elemento(...)`: qué nace en cada bloque.
- `client/`: dibujante (un modelo por forma, animaciones compartidas), ventana (`EspirituScreen`), HUD y escenario de fotos.
- Recursos generados con `herramientas/`: `espiritines.py` (10 modelos, texturas y 12 animaciones), `efectos.py` (27 efectos de
  partículas), `objetos.py`, `textos.py` (es_mx, es_es, en_us) y `retratos.sh` (retratos de la ventana con el visor del Core).
- Comandos de prueba (operador): `/spiritlings dar <elemento>`, `lazo <n>`, `truco`, `llamar`, `sembrar`, `galeria [quitar]`,
  `limpiar`, `ver`.
- Sonidos: la campana y las confirmaciones son grabaciones libres (Kenney, CC0); lo demás son sonidos del propio juego.

## Etapas
- 11-dic-2026: primera versión completa (5 espiritines, evolución, trucos, ventana, HUD, efectos, sonidos, vida propia).

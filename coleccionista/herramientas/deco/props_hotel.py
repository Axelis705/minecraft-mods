#!/usr/bin/env python3
"""Adornos y piezas del hotel del Coleccionista (el minijuego del principio del capítulo 1) y de su sala de espera.

Mismas reglas del kit: el modelo mira al NORTE (z = 0 es el frente); los de pared tienen la espalda en z = 16; los altos ponen sus cajas
en dos partes ('lower' y 'upper', cada una de 0 a 16).

  piano_pared     piano vertical viejo (el salón de baile)
  tubo_suelo      un tubo oxidado tirado en el piso, con cinta amarilla y negra: se puede agarrar (para las ratas)
  puas            una tabla con clavos para arriba (lastima al pisarla)
  botiquin        botiquín de pared (cura una vez) y botiquin_vacio (ya lo usaron)
  boca_tobogan    una esquina de la boca del tobogán (el clóset de la salida): cuatro forman el hoyo de colores
  colchon_brinco  colchón de rayas de colores donde se cae al salir del tobogán (rebota)
  monitor         tele vieja de la sala de espera (la imagen la dibuja el juego)
"""
import numpy as np

import kit
from kit import Prop, Ramp, solid
from props_celdas import pintado, tela as tela_vieja, luz, apagado
from props_mansion import nogal, oro, hierro


def _colores(P, eje, paso, cols, mezcla=0.0, seed=0):
    """Rayas de colores a lo largo de un eje del modelo ('X', 'Y' o 'Z'), con un poco de ruido para que no se vea de plástico."""
    v = P[eje]
    i = (np.floor(v / paso).astype(int)) % len(cols)
    out = np.zeros(v.shape + (4,), np.float32)
    for k, c in enumerate(cols):
        out[i == k, :3] = kit.hexc(c)
    n = kit.fbm(P['X'], P['Y'], P['Z'], 3.0, seed)
    out[..., :3] *= (0.86 + 0.2 * n)[..., None]
    out[..., 3] = 255
    return out


ARCOIRIS = ['#c8242a', '#f2b81c', '#2f9a3c', '#2457b8']


def piano_pared():
    """Piano vertical: caja de nogal con molduras, teclado amarillento (con teclas que faltan), candeleros de latón y partituras."""
    p = Prop('piano_pared', 'Piano viejo', 'Old upright piano', kind='floor', sound='wood', seed=700, tall=True,
             shape=[[0, 0, 4, 16, 16, 16]], shape_upper=[[0, 0, 7, 16, 9, 16]])
    m = nogal(700)
    o = oro(701)
    marfil = kit.stone(Ramp('#b8ad8a', '#c9bf9c', '#d6ccab', '#e2d9ba'), scale=1.2, seed=702)
    negro = solid('#141110')
    papel = kit.parchment(ink=0.35, seed=703)
    p.at('lower')
    p.box(0, 0, 6, 16, 1.5, 16, m)                             # zócalo
    p.box(0.5, 1.5, 7, 15.5, 10, 16, m)                         # la caja de abajo
    p.box(1.5, 2.5, 6.6, 7.5, 9, 7, m, bevel=0.15)             # tableros
    p.box(8.5, 2.5, 6.6, 14.5, 9, 7, m, bevel=0.15)
    p.box(0, 1.5, 4, 1.2, 12, 7, m)                             # los costados que sostienen el teclado
    p.box(14.8, 1.5, 4, 16, 12, 7, m)
    p.box(1.2, 10, 4, 14.8, 11, 7, m)                           # el apoyo del teclado
    p.box(1.2, 11, 4.2, 14.8, 11.8, 7, marfil)                  # teclas blancas
    for i in range(12):
        x = 1.9 + i * 1.08
        if i % 7 in (2, 6):
            continue
        p.box(x, 11.8, 5.6, x + 0.55, 12.4, 7, negro)           # teclas negras
    p.box(5.2, 11.2, 4.1, 6.2, 11.85, 5.5, negro)               # un hueco (falta una tecla)
    p.box(0.5, 11.8, 7, 15.5, 16, 16, m)                        # el cuerpo de arriba
    p.box(1, 12.6, 6.2, 15, 15.6, 7, m, bevel=0.2)              # la tapa del atril
    p.box(3.2, 13.2, 5.6, 12.8, 16, 6.2, papel)                 # partitura
    p.box(4.6, 3.4, 6.2, 5.6, 4.4, 6.6, o)                      # pedales
    p.box(10.4, 3.4, 6.2, 11.4, 4.4, 6.6, o)
    p.at('upper')
    p.box(0.5, 0, 7, 15.5, 7, 16, m)
    p.box(0, 7, 6.6, 16, 8.4, 16, m)                            # cornisa
    p.box(3.2, 0, 5.6, 12.8, 2, 6.2, papel)
    for x0 in (1.0, 13.0):
        p.box(x0, 2.5, 5.8, x0 + 2, 3.2, 7, o)                  # candeleros
        p.box(x0 + 0.6, 3.2, 6.2, x0 + 1.4, 5.8, 6.8, solid('#d8d0b8'))
    return p


def tubo_suelo():
    """Un tubo de fierro tirado, oxidado, con dos vueltas de cinta amarilla y negra que brilla un poco (para que se note que se agarra)."""
    p = Prop('tubo_suelo', 'Tubo suelto', 'Loose pipe', kind='floor', sound='metal', seed=710, collide=False,
             shape=[[1, 0, 6, 15, 3, 10]])
    fierro = kit.metal(Ramp('#3b2a20', '#5a3a26', '#6e5040', '#7c6a5c', '#8a8880'), streak=0.7, seed=710, sparkle=0.02)

    def cinta(P):
        out = _colores(P, 'X', 0.75, ['#f2c414', '#1a1a1a'], seed=711)
        return out
    cinta.emit = True
    p.box(1, 0, 7, 15, 2.4, 9.4, fierro)
    p.box(0.6, -0.1, 6.6, 1.8, 2.8, 9.8, fierro)                # las roscas de las puntas
    p.box(14.2, -0.1, 6.6, 15.4, 2.8, 9.8, fierro)
    p.box(4, -0.15, 6.8, 6, 2.6, 9.6, cinta, emit=True)
    p.box(10, -0.15, 6.8, 12, 2.6, 9.6, cinta, emit=True)
    return p


def puas():
    """Dos tablones gruesos y claros, clavados en cruz, con clavos largos y brillantes para arriba (se ven de lejos: no hay que pisarlos)
    y manchas de sangre."""
    p = Prop('puas', 'Tabla con clavos', 'Nail board', kind='floor', sound='wood', seed=720, collide=False,
             shape=[[0, 0, 0, 16, 7, 16]])
    tabla = kit.wood(Ramp('#5a4026', '#6e5030', '#82603c', '#94704a'), grain=2.6, seams=3, seed=720)
    clavo = kit.metal(Ramp('#6a6460', '#8a8480', '#aaa49e', '#cfcac4'), seed=721, sparkle=0.08)
    sangre = solid('#6a0a0c')
    p.box(0.5, 0, 3, 15.5, 2.2, 7.5, tabla)                     # dos tablones anchos
    p.box(0.5, 0, 8.5, 15.5, 2.2, 13, tabla)
    p.box(3, 2.2, 0.5, 6, 3.2, 15.5, tabla)                     # el travesaño que los une
    p.box(10, 2.2, 0.5, 13, 3.2, 15.5, tabla)
    p.box(4, 2.25, 4, 9, 2.3, 7, sangre)
    p.box(8, 2.25, 9, 12, 2.3, 12.5, sangre)
    r = np.random.RandomState(720)
    for i in range(5):
        for j in range(2):
            x = 1.6 + i * 2.9 + r.uniform(-0.3, 0.3)
            z = (4.5 if j == 0 else 10) + r.uniform(-0.8, 0.8)
            h = r.uniform(4.2, 5.6)
            p.box(x, 2.2, z, x + 0.9, 2.2 + h, z + 0.9, clavo)          # clavos gruesos
            p.box(x + 0.25, 2.2 + h, z + 0.25, x + 0.65, 2.6 + h, z + 0.65, clavo)
    return p


def _fierro_viejo(seed):
    return kit.metal(Ramp('#3b2a20', '#5a3a26', '#6e5040', '#7c6a5c', '#8a8880'), streak=0.7, seed=seed, sparkle=0.02)


def _cinta(P):
    return _colores(P, 'X', 0.75, ['#f2c414', '#1a1a1a'], seed=741)


_cinta.emit = True


def _ganchos(p, fierro):
    """Dos ganchos de fierro atornillados a la pared (en z 16), en forma de L, a la altura del pecho."""
    for x0 in (2.5, 12.0):
        p.box(x0, 6.5, 14.6, x0 + 1.5, 12.5, 16, fierro)            # la placa contra la pared
        p.box(x0, 6.5, 10.5, x0 + 1.5, 7.6, 14.6, fierro)            # el brazo que sale
        p.box(x0, 7.6, 10.5, x0 + 1.5, 9.2, 11.4, fierro)            # la punta que detiene el tubo
        p.box(x0 + 0.4, 10.6, 15.6, x0 + 1.1, 11.3, 15.9, solid('#2a2422'))   # el tornillo


def tubo_pared():
    """Una tubería de fierro colgada en dos ganchos de la pared: el mango enrollado con cinta adhesiva gris y, en la otra punta, un CODO
    (la curva de 90 grados, con sus anillos de cople) que apunta hacia arriba. Brilla un poquito para que se vea desde el ascensor.
    Clic derecho: te la llevas (y quedan los ganchos)."""
    p = Prop('tubo_pared', 'Tubería', 'Pipe', kind='wall', sound='metal', seed=740, collide=False, light=2,
             shape=[[0.5, 6.5, 10.5, 15.5, 15, 16]])
    fierro = _fierro_viejo(740)
    acero = kit.metal(Ramp('#3e4246', '#565c62', '#6c7378', '#868d92', '#a3aaae'), streak=0.8, seed=743, sparkle=0.06)
    oscuro = kit.metal(Ramp('#2a2c2e', '#3a3d40', '#4a4e52', '#5a5f63'), streak=0.5, seed=744)

    def cinta_gris(P):
        out = _colores(P, 'X', 0.55, ['#b9bcc0', '#a6a9ad', '#cfd2d6', '#8e9195'], seed=745)
        return out
    _ganchos(p, fierro)
    # el mango con cinta adhesiva (un poco más grueso que el tubo) y su punta suelta
    p.box(0.6, 7.3, 11.0, 5.8, 10.9, 14.8, cinta_gris)
    p.box(0.6, 7.6, 11.3, 5.8, 10.6, 14.5, cinta_gris)
    p.box(5.8, 7.2, 11.0, 6.6, 8.2, 14.8, cinta_gris)                  # la punta de la cinta que cuelga
    p.box(0.3, 7.9, 11.6, 0.6, 10.3, 14.2, solid('#1c1c1e'))          # la punta del mango, tapada
    # el tubo: dos cajas cruzadas para que se vea redondo
    p.box(5.8, 7.9, 11.4, 12.2, 10.3, 14.4, acero)
    p.box(5.8, 7.6, 11.7, 12.2, 10.6, 14.1, acero)
    # el codo: cople (anillo), la curva y el tramo que sube
    p.box(12.2, 7.3, 11.1, 13.2, 10.9, 14.7, oscuro)                  # anillo de abajo
    p.box(13.2, 7.6, 11.4, 15.6, 10.6, 14.4, acero)                   # la vuelta
    p.box(12.9, 10.6, 11.4, 15.6, 11.4, 14.4, acero)
    p.box(12.6, 11.4, 11.1, 15.9, 12.4, 14.7, oscuro)                 # anillo de arriba
    p.box(13.2, 12.4, 11.4, 15.6, 14.8, 14.4, acero)                  # el tramo que sube
    p.box(13.5, 14.8, 11.7, 15.3, 14.9, 14.1, solid('#141414'))       # el hueco de arriba
    return p


def _tubo_techo(pid, es, en, llave):
    """La tubería del techo de los pasillos del hotel (2-dic, Axelis: "el tubo no está conectado al techo"): pegada al plafón con su
    abrazadera. {@code llave}: None (solo el tubo), 'bien' (una llave de paso entera) o 'rota' (la de la trampa: el volante roto y
    chueco, óxido y una gota que cae de vez en cuando; se nota solo si te fijas)."""
    rota = llave == 'rota'
    p = Prop(pid, es, en, kind='hang', sound='metal', seed=790, collide=False, shape=[[0, 9, 5, 16, 16, 11]],
             particles=[{'type': 'minecraft:dripping_water', 'pos': [6.2, 7.6, 8.6], 'rate': 0.035}] if rota else None)
    acero = kit.metal(Ramp('#3a3d3a', '#4d5249', '#5f655b', '#727a6e', '#8a9186'), streak=0.8, seed=791, sparkle=0.03)
    oscuro = kit.metal(Ramp('#25272a', '#33363a', '#43474b', '#53585c'), streak=0.5, seed=792)
    fierro = _fierro_viejo(793)
    # el tubo (dos cajas cruzadas: se ve redondo) pegado al techo
    p.box(0, 11, 6, 16, 14, 10, acero)
    p.box(0, 10.5, 6.5, 16, 14.5, 9.5, acero)
    # el cople en la unión de cada tramo
    p.box(0, 10.2, 5.7, 1.2, 14.8, 10.3, oscuro)
    # la abrazadera: una cinta de fierro que abraza el tubo y se atornilla al techo
    p.box(10.5, 14.5, 5.4, 11.7, 16, 10.6, fierro)
    p.box(10.5, 10.1, 5.4, 11.7, 10.5, 10.6, fierro)
    p.box(10.5, 10.1, 5.4, 11.7, 14.5, 5.8, fierro)
    p.box(10.5, 10.1, 10.2, 11.7, 14.5, 10.6, fierro)
    p.box(9.8, 15.6, 4.6, 12.4, 16, 11.4, fierro)
    if llave is None:
        return p
    # la llave de paso: el cuerpo abajo del tubo, el vástago y el volante
    p.box(4.8, 9.2, 6.6, 7.6, 10.6, 9.4, oscuro)
    p.box(5.8, 7.6, 7.6, 6.6, 9.2, 8.4, fierro)
    rojo = pintado('#7a1c16', oxido=0.55 if rota else 0.3, seed=794)
    if not rota:
        p.box(3.7, 7.0, 5.5, 8.7, 7.6, 6.1, rojo)                  # el volante (un aro de cuatro lados y su cruz)
        p.box(3.7, 7.0, 9.9, 8.7, 7.6, 10.5, rojo)
        p.box(3.7, 7.0, 6.1, 4.3, 7.6, 9.9, rojo)
        p.box(8.1, 7.0, 6.1, 8.7, 7.6, 9.9, rojo)
        p.box(4.3, 7.1, 7.7, 8.1, 7.5, 8.3, rojo)
        p.box(5.9, 7.1, 6.1, 6.5, 7.5, 9.9, rojo)
        return p
    # rota: al volante le falta un pedazo y lo que queda está chueco (más bajo de un lado); óxido alrededor de la llave
    p.box(3.7, 6.6, 5.5, 8.7, 7.2, 6.1, rojo)
    p.box(3.7, 6.2, 6.1, 4.3, 6.8, 9.9, rojo)
    p.box(4.3, 6.5, 7.7, 6.2, 6.9, 8.3, rojo)
    p.box(8.1, 7.0, 6.1, 8.7, 7.6, 7.4, rojo)                      # la punta rota que quedó
    oxido = pintado('#6a3a1c', oxido=0.9, seed=795)
    p.box(4.4, 9.0, 6.4, 8.0, 9.2, 9.6, oxido)                     # la mancha de óxido bajo la llave
    p.box(5.9, 10.4, 9.5, 7.3, 13.0, 9.7, oxido)                   # el chorrito seco por un lado del tubo
    return p


def tubo_techo():
    return _tubo_techo('tubo_techo', 'Tubería del techo', 'Ceiling pipe', None)


def tubo_techo_llave():
    return _tubo_techo('tubo_techo_llave', 'Tubería con llave', 'Ceiling pipe with valve', 'bien')


def tubo_techo_rota():
    return _tubo_techo('tubo_techo_rota', 'Tubería con llave rota', 'Ceiling pipe with broken valve', 'rota')


def ganchos():
    """Los dos ganchos vacíos (alguien ya se llevó la tubería)."""
    p = Prop('ganchos', 'Ganchos vacíos', 'Empty hooks', kind='wall', sound='metal', seed=742, collide=False,
             shape=[[2, 6.5, 10.5, 14, 12.5, 16]])
    _ganchos(p, _fierro_viejo(742))
    return p


def _botiquin(vacio):
    pid = 'botiquin_vacio' if vacio else 'botiquin'
    es, en = ('Botiquín vacío', 'Empty first aid kit') if vacio else ('Botiquín', 'First aid kit')
    p = Prop(pid, es, en, kind='wall', sound='metal', seed=730, collide=False, light=0 if vacio else 4)
    caja = pintado('#d8d4c8', oxido=0.25, seed=730)
    rojo = solid('#b81c22')
    adentro = solid('#2a2622')
    p.box(3, 3, 12, 13, 13, 16, caja)                           # la caja pegada a la pared
    if vacio:
        p.box(3.2, 3.2, 12.2, 12.8, 12.8, 12.6, adentro)       # se ve el fondo
        p.box(2.2, 3, 4.2, 3, 13, 12, caja)                    # la tapa abierta de lado
        p.box(2.1, 6.5, 7, 2.2, 9.5, 9.5, rojo)
        p.box(4, 4, 12.6, 8, 4.6, 15, solid('#8a8478'))        # una venda que quedó tirada
    else:
        p.box(2.8, 2.8, 11.6, 13.2, 13.2, 12.2, caja)          # la tapa
        def cruz(P):
            out = np.zeros(P['X'].shape + (4,), np.float32)
            x, y = P['X'], P['Y']
            en = ((np.abs(x - 8) < 1.3) & (np.abs(y - 8) < 3.6)) | ((np.abs(y - 8) < 1.3) & (np.abs(x - 8) < 3.6))
            out[..., :3] = np.where(en[..., None], kit.hexc('#d4141c'), kit.hexc('#e8e4da'))
            out[..., 3] = 255
            return out
        cruz.emit = True
        p.box(3.4, 3.4, 11.5, 12.6, 12.6, 11.6, cruz, emit=True)
        p.box(6.5, 12.6, 11, 9.5, 13.6, 13, kit.metal(Ramp('#5a5a5e', '#7a7a80', '#9a9aa0'), seed=731))   # el asa
    return p


def botiquin():
    return _botiquin(False)


def botiquin_vacio():
    return _botiquin(True)


def boca_tobogan():
    """Una esquina de la boca del tobogán: el hoyo del clóset de la salida es de 2 x 2; esta esquina tiene muro al norte y al oeste (las
    otras tres se ponen giradas). Por dentro, anillos de colores que se van a lo negro, como un tubo muy largo visto desde arriba."""
    p = Prop('boca_tobogan', 'Boca del tobogán', 'Slide opening', kind='floor', sound='metal', seed=740,
             shape=[[0, 0, 0, 16, 1, 16]])

    def fondo(P):
        # el centro del hoyo es la esquina sureste de esta pieza (x 16, z 16)
        x, z = P['X'] - 16, P['Z'] - 16
        r = np.sqrt(x * x + z * z)
        out = np.zeros(x.shape + (4,), np.float32)
        anillo = (np.floor(r / 3.2).astype(int)) % 4
        for k, c in enumerate(ARCOIRIS):
            out[anillo == k, :3] = kit.hexc(c)
        # más oscuro hacia el centro (es muy hondo)
        osc = np.clip((r - 2) / 22, 0, 1) ** 1.6
        out[..., :3] *= osc[..., None]
        out[..., 3] = 255
        return out

    def pared(P):
        return _colores(P, 'Y', 2, ARCOIRIS, seed=741)
    borde = kit.metal(Ramp('#5a5a5e', '#7a7a80', '#a0a0a6', '#c0c0c6'), seed=742)
    p.box(0, 0, 0, 16, 0.5, 16, fondo, shade=False)
    p.box(0, 0.5, 0, 16, 15, 2, pared)
    p.box(0, 0.5, 2, 2, 15, 16, pared)
    p.box(0, 15, 0, 16, 16, 2.5, borde)                         # el borde de lámina
    p.box(0, 15, 2.5, 2.5, 16, 16, borde)
    return p


def colchon_brinco():
    """Colchón gordo de rayas de colores (como de brincolín), con costuras y botones."""
    p = Prop('colchon_brinco', 'Colchón de brincolín', 'Bouncy mattress', kind='floor', sound='wool', seed=750,
             shape=[[0, 0, 0, 16, 9, 16]])

    def rayas(P):
        out = _colores(P, 'X', 4, ARCOIRIS, seed=750)
        if P['face'] == 'up':
            x, z = P['X'] % 8, P['Z'] % 8
            boton = (np.abs(x - 4) < 0.7) & (np.abs(z - 4) < 0.7)
            out[boton, :3] *= 0.6
        return out
    p.box(0, 0, 0, 16, 8, 16, rayas, bevel=0.25)
    p.box(0.5, 8, 0.5, 15.5, 9, 15.5, rayas)
    return p


def monitor():
    """Tele vieja de bulbo (de las de vigilancia), gris, con su perilla y la luz roja de "en vivo"; la imagen la dibuja el juego."""
    p = Prop('monitor', 'Monitor', 'Monitor', kind='floor', sound='metal', seed=760, light=3,
             shape=[[1, 0, 2, 15, 13, 16]])
    caja = pintado('#4a4a46', oxido=0.15, seed=760)
    marco = pintado('#2a2a28', oxido=0.1, seed=761)
    vidrio = solid('#0a1410')
    p.box(1, 0, 2, 15, 13, 13, caja, bevel=0.2)
    p.box(3, 2, 13, 13, 11, 16, caja)                           # la parte de atrás (el bulbo)
    p.box(1.6, 2.4, 1.6, 12.4, 11.6, 2.1, marco)
    p.box(2.2, 3, 1.4, 11.8, 11, 1.7, vidrio)
    p.box(13, 8.5, 1.7, 14.2, 9.7, 2.1, solid('#9a9a90'))      # perillas
    p.box(13, 6, 1.7, 14.2, 7.2, 2.1, solid('#9a9a90'))
    luz = solid('#ff2a1a')
    luz.emit = True
    p.box(13.2, 3.2, 1.7, 14, 4, 2, luz, emit=True)
    p.box(1, 13, 7, 15, 13.4, 9, solid('#1a1a1a'))              # la antena de conejo (base)
    return p


def aplique(on=True):
    """Aplique de pared del hotel: placa de latón, un brazo curvo y una pantalla de tela color crema (con su foco) que brilla cálido."""
    pid = 'aplique' if on else 'aplique_apagado'
    p = Prop(pid, 'Aplique de pared', 'Wall sconce', kind='wall', sound='lantern', seed=770, collide=False, light=11)
    o = oro(770)
    p.box(6.5, 3, 15, 9.5, 9, 16, o)                            # la placa de la pared
    p.box(7.5, 5, 12, 8.5, 6, 15, o)                            # el brazo
    p.box(7.5, 6, 11.5, 8.5, 8, 12.5, o)
    p.box(7, 8, 11, 9, 8.6, 13, o)                              # el portafoco
    if on:
        pantalla = luz('#f2d7a0', seed=771)
        foco = luz('#fff4d8', seed=772)
    else:
        pantalla = apagado('#8a7a5c', seed=771)
        foco = apagado('#5a5040', seed=772)
    p.box(5.5, 8.6, 9.5, 10.5, 12.5, 14.5, pantalla)            # la pantalla (de tela)
    p.box(6.2, 12.5, 10.2, 9.8, 13, 13.8, pantalla)
    p.box(7.3, 8.6, 11.3, 8.7, 10.2, 12.7, foco)
    return p


def plafon(on=True):
    """Lámpara de techo vieja: una cadenita y un tazón de vidrio lechoso con orilla de latón (cuelga del techo)."""
    pid = 'plafon' if on else 'plafon_apagado'
    p = Prop(pid, 'Lámpara de techo', 'Ceiling lamp', kind='hang', sound='glass', seed=780, collide=False, light=12)
    o = oro(780)
    cad = pintado('#4a3a20', oxido=0.4, seed=781)
    p.box(7.6, 13, 7.6, 8.4, 16, 8.4, cad)                      # la cadenita
    p.box(6.5, 15.4, 6.5, 9.5, 16, 9.5, o)                      # el rosetón
    p.box(5, 11, 5, 11, 13, 11, o)                              # el aro de latón
    vidrio = luz('#f4ead2', seed=782) if on else apagado('#9a9484', seed=782)
    p.box(4.5, 9, 4.5, 11.5, 11, 11.5, vidrio)                  # el tazón de vidrio
    p.box(5.5, 8, 5.5, 10.5, 9, 10.5, vidrio)
    p.box(7.3, 7.4, 7.3, 8.7, 8, 8.7, o)                        # la bolita de abajo
    return p


def caja_madera():
    """Caja de madera de embarque, de un bloque completo (29-nov-2026): para apilar (los cajones de 9 px se veían flotando uno encima de
    otro) y para el almacén del hotel. Tablas con marco en las orillas; se puede abrir (cajón)."""
    p = Prop('caja_madera', 'Caja de madera', 'Wooden crate', kind='floor', sound='wood', seed=61)
    tabla = kit.wood(Ramp('#5a4026', '#6b4c2d', '#7c5935', '#8c6740'), axis='h', grain=2.0, seams=4, seed=61)
    marco = kit.wood(Ramp('#3f2b18', '#4a331d', '#563c22', '#634528'), axis='v', grain=2.4, seed=62)
    p.box(1, 0, 1, 15, 16, 15, tabla)
    # el marco: las aristas verticales y las de arriba y abajo, salidas medio pixel
    for x0, z0 in ((0, 0), (14, 0), (0, 14), (14, 14)):
        p.box(x0, 0, z0, x0 + 2, 16, z0 + 2, marco)
    for y0 in (0, 14):
        p.box(0, y0, 0, 16, y0 + 2, 2, marco)
        p.box(0, y0, 14, 16, y0 + 2, 16, marco)
        p.box(0, y0, 2, 2, y0 + 2, 14, marco)
        p.box(14, y0, 2, 16, y0 + 2, 14, marco)
    # la tabla en diagonal del frente (refuerzo) y un letrero quemado
    p.box(2, 7, 0.4, 14, 9, 1, marco)
    p.box(5, 10.5, 0.6, 11, 12.5, 1, solid('#2b1d10'))
    return p


def caja_carton():
    """Caja de cartón vieja, de un bloque completo (para el almacén): cinta café encima y una etiqueta."""
    p = Prop('caja_carton', 'Caja de cartón', 'Cardboard box', kind='floor', sound='wool', seed=63)
    carton = kit.cloth('#9c7a4c', weave=0.05, seed=63, fold=0.15)
    p.box(0.5, 0, 0.5, 15.5, 16, 15.5, carton)              # de 16 px: lo de encima se apoya
    p.box(0.3, 15.6, 6.5, 15.7, 16.1, 9.5, solid('#7a5a32'))   # la cinta de arriba
    p.box(0.3, 9, 6.5, 0.5, 15.5, 9.5, solid('#7a5a32'))
    p.box(15.5, 9, 6.5, 15.7, 15.5, 9.5, solid('#7a5a32'))
    p.box(4, 5, 0.3, 12, 9, 0.5, solid('#e8e0cc'))             # etiqueta
    p.box(5, 7.5, 0.2, 11, 8, 0.3, solid('#3a3a3a'))
    p.box(5, 6, 0.2, 9, 6.5, 0.3, solid('#3a3a3a'))
    return p


def todos():
    return [piano_pared(), tubo_suelo(), puas(), botiquin(), botiquin_vacio(), boca_tobogan(), colchon_brinco(), monitor(), tubo_pared(),
            ganchos(), tubo_techo(), tubo_techo_llave(), tubo_techo_rota()]


def puerta_cuarto(lado):
    """La puerta de los cuartos del hotel (29-nov-2026, "que todas sean puertas tuyas"): madera oscura barnizada con seis tableros en
    relieve, perilla de latón con su placa, mirilla y la chapa de latón de abajo. Las dos caras iguales (por fuera y por dentro). Cerrada
    queda como la de Minecraft (z 13..16 mirando al norte); el lado es "i" (bisagra a la izquierda, en x 0) o "d" (en x 16): la perilla
    va del otro lado. La anima el juego girando sobre la bisagra."""
    p = Prop('puerta_cuarto_' + lado, 'Puerta de cuarto', 'Hotel room door', kind='floor', tall=True, sound='wood', seed=470)
    m, o = nogal(470), oro(472)
    # la moldura más oscura y el tablero un poco más claro (para que se lean los seis tableros)
    mo = kit.wood(Ramp('#1c100a', '#24150c', '#2d1a0e', '#372012'), axis='v', grain=2.6, seed=473)
    t = kit.wood(Ramp('#3a2212', '#462a16', '#54331b', '#623d21'), axis='v', grain=2.2, seed=471)
    z0, z1 = 13, 16
    px = 13.6 if lado == 'i' else 2.4

    def caras(x0, y0, x1, y1, mat, h=0.35):
        p.box(x0, y0, z0 - h, x1, y1, z0, mat)
        p.box(x0, y0, z1, x1, y1, z1 + h, mat)

    def tablero(x0, y0, x1, y1):
        # el marco del tablero (moldura) y el tablero en relieve adentro
        caras(x0, y0, x1, y0 + 0.6, mo, 0.3)
        caras(x0, y1 - 0.6, x1, y1, mo, 0.3)
        caras(x0, y0, x0 + 0.6, y1, mo, 0.3)
        caras(x1 - 0.6, y0, x1, y1, mo, 0.3)
        caras(x0 + 1.1, y0 + 1.1, x1 - 1.1, y1 - 1.1, t, 0.25)

    p.at('lower')
    p.box(0, 0, z0, 16, 16, z1, m)
    tablero(2.2, 3.2, 7.4, 15.6)
    tablero(8.6, 3.2, 13.8, 15.6)
    caras(1, 0.4, 15, 2.4, o, 0.2)                              # la chapa de latón de abajo
    # la perilla (un poco abajo de la orilla de arriba de esta mitad) con su placa
    caras(px - 0.6, 12.2, px + 0.6, 15.8, o, 0.15)
    p.box(px - 0.7, 13.3, z0 - 1.3, px + 0.7, 14.7, z0 - 0.15, o)
    p.box(px - 0.7, 13.3, z1 + 0.15, px + 0.7, 14.7, z1 + 1.3, o)
    p.at('upper')
    p.box(0, 0, z0, 16, 16, z1, m)
    tablero(2.2, 0.4, 7.4, 9.2)
    tablero(8.6, 0.4, 13.8, 9.2)
    tablero(2.2, 10.4, 13.8, 14.6)
    caras(7.5, 9.5, 8.5, 10.3, o, 0.2)                          # la mirilla
    return p

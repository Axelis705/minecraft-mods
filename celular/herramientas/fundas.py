#!/usr/bin/env python3
"""Fundas del celular, marcos de la cámara y fondos cálidos. Los dibujos son SVG (se ven lisos a cualquier tamaño).
Lo usa assets.py (python3 celular/herramientas/assets.py)."""
import io
import json
import math
import os
import random

import cairosvg
from PIL import Image, ImageDraw, ImageFilter

BW, BH = 304, 584                 # espalda: 7.6 × 14.6 unidades del modelo, 40 px por unidad

# id, clave, color del borde. Las primeras 6 son de Navidad; de la 13 en adelante son las personalizadas (dos colores a elegir)
FUNDAS = [(1, "santa", "#c8202f"), (2, "reno", "#7a4a2b"), (3, "nieve", "#eef4fb"), (4, "baston", "#e23b45"), (5, "pino", "#1f6b45"),
          (6, "foquitos", "#1b2547"), (7, "transparente", "#dfe3ea"), (8, "creeper", "#4aa84a"), (9, "zorrito", "#e8823a"),
          (10, "atardecer", "#f2a07a"), (11, "flores", "#f6ead8"), (12, "galaxia", "#3b2a78"),
          (13, "p_lisa", None), (14, "p_corazones", None), (15, "p_estrellas", None), (16, "p_rayas", None), (17, "p_puntos", None),
          (18, "p_copos", None), (19, "p_cuadros", None), (20, "p_huellas", None)]


def svg(body, w, h, defs="", out_w=None, out_h=None):
    s = f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}"><defs>{defs}</defs>{body}</svg>'
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=s.encode(), output_width=out_w or w, output_height=out_h or h))).convert("RGBA")


def lin(i, a, b, x2=0, y2=1):
    return f'<linearGradient id="{i}" x1="0" y1="0" x2="{x2}" y2="{y2}"><stop offset="0" stop-color="{a}"/><stop offset="1" stop-color="{b}"/></linearGradient>'


def rad(i, a, b, op=1):
    return f'<radialGradient id="{i}"><stop offset="0" stop-color="{a}" stop-opacity="{op}"/><stop offset="1" stop-color="{b}" stop-opacity="0"/></radialGradient>'


def R(fill):
    return f'<rect width="{BW}" height="{BH}" fill="{fill}"/>'


def C(x, y, r, f, o=1):
    return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{f}" opacity="{o}"/>'


def heart(x, y, s, f):
    return f'<path transform="translate({x},{y}) scale({s})" fill="{f}" d="M0 8 C-14 -4 -9 -14 -3.5 -12 C-1 -11 0 -9 0 -7.5 C0 -9 1 -11 3.5 -12 C9 -14 14 -4 0 8Z"/>'


def star(x, y, r, f, k=0.45, n=5, rot=0):
    p = " ".join(f"{x + math.sin(math.radians(rot) + i * math.pi / n) * (r if i % 2 == 0 else r * k):.1f},"
                 f"{y - math.cos(math.radians(rot) + i * math.pi / n) * (r if i % 2 == 0 else r * k):.1f}" for i in range(2 * n))
    return f'<polygon points="{p}" fill="{f}" stroke="{f}" stroke-width="{r * .18:.1f}" stroke-linejoin="round"/>'


def flake(x, y, r, f, w=None, rot=0, o=1):
    w = w or r * 0.16
    s = f'<g transform="translate({x},{y}) rotate({rot})" stroke="{f}" stroke-width="{w:.1f}" stroke-linecap="round" fill="none" opacity="{o}">'
    for i in range(6):
        s += (f'<g transform="rotate({i * 60})"><path d="M0 0V{-r} M0 {-r * .62:.1f}L{r * .26:.1f} {-r * .88:.1f} M0 {-r * .62:.1f}L{-r * .26:.1f} {-r * .88:.1f}'
              f' M0 {-r * .34:.1f}L{r * .18:.1f} {-r * .52:.1f} M0 {-r * .34:.1f}L{-r * .18:.1f} {-r * .52:.1f}"/></g>')
    return s + "</g>"


def fluff(y, h, w=BW, x0=0, seed=1, f="#ffffff"):
    r = random.Random(seed)
    s = f'<rect x="{x0}" y="{y}" width="{w}" height="{h}" fill="{f}"/>'
    x = x0
    while x <= x0 + w:
        q = r.uniform(13, 20)
        s += C(round(x, 1), y + 2, round(q, 1), f) + C(round(x + 6, 1), y + h - 2, round(q * .9, 1), f)
        x += 18
    return s


def bulb(x, y, c, s=1.0, rot=0):
    return (f'<circle cx="{x}" cy="{y + 9 * s}" r="{30 * s}" fill="{c}" opacity=".22"/><circle cx="{x}" cy="{y + 9 * s}" r="{19 * s}" fill="{c}" opacity=".25"/>'
            f'<g transform="translate({x},{y}) rotate({rot}) scale({s})"><rect x="-4.5" y="-7" width="9" height="8" rx="2" fill="#2e5a3c"/>'
            f'<path d="M0 26C-11 17 -10 2 0 0C10 2 11 17 0 26Z" fill="{c}"/><path d="M-3.5 6C-5.5 10 -5 15 -3 18" stroke="#fff" stroke-width="2.4" stroke-linecap="round" fill="none" opacity=".75"/></g>')


LUCES = ["#ff4d4d", "#ffd23f", "#4ade80", "#5bb8ff", "#ff8ad4"]


def espalda(k):
    """El dibujo de la espalda de cada funda."""
    r = random.Random(7)
    if k == "santa":
        d = lin("a", "#e23342", "#b3162a")
        b = R("url(#a)") + fluff(0, 584, 62, 121, 3) + C(152, 215, 13, "#24191a") + C(152, 290, 13, "#24191a") + C(148, 211, 4, "#fff", .5) + C(148, 286, 4, "#fff", .5)
        b += '<rect y="368" width="304" height="62" fill="#241a1b"/><rect y="368" width="304" height="8" fill="#fff" opacity=".10"/>'
        b += '<rect x="106" y="354" width="92" height="90" rx="14" fill="#f7c548"/><rect x="106" y="354" width="92" height="40" rx="14" fill="#ffe08a" opacity=".6"/><rect x="126" y="374" width="52" height="50" rx="6" fill="#241a1b"/><rect x="146" y="392" width="44" height="13" rx="6" fill="#f7c548"/>'
        b += fluff(546, 60, BW, 0, 5)
        return svg(b, BW, BH, d)
    if k == "reno":
        d = lin("a", "#a8703f", "#7a4a2b") + rad("m", "#f3d9b5", "#f3d9b5")
        b = R("url(#a)")
        b += '<g stroke="#4c2c17" stroke-width="17" stroke-linecap="round" stroke-linejoin="round" fill="none"><path d="M178 262C196 214 232 206 236 150M214 208C240 210 262 196 266 168M205 226C196 206 190 190 194 168"/><path d="M126 262C108 214 100 220 82 196M104 224C80 232 58 222 46 200"/></g>'
        b += '<ellipse cx="50" cy="318" rx="44" ry="21" fill="#8a5530" transform="rotate(20 50 318)"/><ellipse cx="254" cy="318" rx="44" ry="21" fill="#8a5530" transform="rotate(-20 254 318)"/><ellipse cx="52" cy="319" rx="27" ry="11" fill="#e9b48c" transform="rotate(20 52 319)"/><ellipse cx="252" cy="319" rx="27" ry="11" fill="#e9b48c" transform="rotate(-20 252 319)"/>'
        b += '<ellipse cx="152" cy="378" rx="104" ry="122" fill="#b97f4c"/><ellipse cx="152" cy="438" rx="78" ry="64" fill="#f0d3ab"/>'
        b += C(108, 358, 19, "#2a1a12") + C(196, 358, 19, "#2a1a12") + C(115, 351, 7, "#fff") + C(203, 351, 7, "#fff") + C(82, 400, 15, "#ef8d7a", .45) + C(222, 400, 15, "#ef8d7a", .45)
        b += C(152, 416, 46, "#ff3b30", .18) + C(152, 416, 32, "#e8252c") + C(142, 404, 10, "#fff", .75)
        b += '<path d="M122 464Q152 490 182 464" stroke="#6b3d20" stroke-width="7" stroke-linecap="round" fill="none"/>'
        return svg(b, BW, BH, d)
    if k == "nieve":
        d = lin("a", "#ffffff", "#dbe7f5")
        b = R("url(#a)") + "".join(flake(r.randint(20, 284), y, r.randint(9, 15), "#b6cdea", rot=r.randint(0, 50), o=.7) for y in (180, 205, 470, 512, 548, 30))
        b += C(100, 252, 17, "#28303f") + C(204, 252, 17, "#28303f") + C(106, 246, 6, "#fff") + C(210, 246, 6, "#fff") + C(74, 296, 17, "#ffb3b3", .6) + C(230, 296, 17, "#ffb3b3", .6)
        b += '<path d="M146 274L238 300Q242 304 236 306L150 306Q134 290 146 274Z" fill="#ff8c33"/><path d="M146 274L238 300L160 288Z" fill="#ffb066"/>'
        b += "".join(C(152 + dx, 338 + dy, 6.5, "#28303f") for dx, dy in ((-48, -10), (-26, 3), (0, 8), (26, 3), (48, -10)))
        b += '<path d="M0 384Q152 424 304 384V436Q152 476 0 436Z" fill="#dc3340"/>' + "".join(f'<path d="M{x} {394 + 16 * math.sin((x) / 304 * math.pi):.0f}l12 2v48l-12 -2z" fill="#fff" opacity=".85"/>' for x in (24, 74, 126, 180, 232, 278))
        b += '<path d="M196 438L250 430L262 540L206 546Z" fill="#c22734"/><path d="M203 514L259 508L262 540L206 546Z" fill="#fff" opacity=".85"/>'
        b += C(118, 498, 12, "#28303f") + C(118, 548, 12, "#28303f")
        return svg(b, BW, BH, d)
    if k == "baston":
        b = R("#fffaf6") + '<g transform="rotate(-38 152 292)">'
        for y in range(-260, 900, 104):
            b += f'<rect x="-300" y="{y}" width="900" height="44" fill="#e2323f"/><rect x="-300" y="{y + 58}" width="900" height="9" fill="#e2323f"/><rect x="-300" y="{y + 76}" width="900" height="9" fill="#2f9a61"/>'
        b += "</g>"
        b += '<g transform="translate(152,400)"><ellipse cx="-38" cy="0" rx="42" ry="27" fill="#2f9a61" transform="rotate(14)"/><ellipse cx="38" cy="0" rx="42" ry="27" fill="#2f9a61" transform="rotate(-14)"/><path d="M-6 10L-34 84L-12 74L4 88Z" fill="#27855a"/><path d="M6 10L34 84L12 74L-4 88Z" fill="#27855a"/><ellipse cx="-40" cy="0" rx="22" ry="12" fill="#1f6b45" transform="rotate(14)"/><ellipse cx="40" cy="0" rx="22" ry="12" fill="#1f6b45" transform="rotate(-14)"/><circle r="18" fill="#3fb578"/></g>'
        return svg(b, BW, BH)
    if k == "pino":
        d = lin("a", "#2b7d55", "#124a35") + rad("g", "#ffe9a8", "#ffe9a8", .55)
        b = R("url(#a)") + "".join(C(r.randint(10, 294), r.randint(10, 480), r.choice((3, 4, 5)), "#fff", .55) for _ in range(38))
        b += '<circle cx="152" cy="196" r="96" fill="url(#g)"/><rect x="136" y="470" width="32" height="50" rx="5" fill="#7a4a2b"/>'
        for y, w, c in ((350, 116, "#e9f5ec"), (276, 92, "#f4faf5"), (208, 66, "#ffffff")):
            b += f'<path d="M152 {y - 40}Q{152 + w * .5} {y + 60} {152 + w} {y + 122}Q152 {y + 150} {152 - w} {y + 122}Q{152 - w * .5} {y + 60} 152 {y - 40}Z" fill="{c}" stroke="#bfe0cb" stroke-width="4" stroke-linejoin="round"/>'
        for i, (x, y) in enumerate(((120, 300), (178, 290), (150, 340), (100, 384), (200, 380), (152, 412), (72, 456), (120, 462), (180, 460), (232, 452))):
            b += C(x, y, 11, LUCES[i % 5]) + C(x - 3, y - 4, 3.4, "#fff", .85)
        b += star(152, 172, 32, "#ffd23f") + '<path d="M0 520Q80 494 160 514T304 506V584H0Z" fill="#fff"/><path d="M0 548Q90 526 190 546T304 540V584H0Z" fill="#dcebf7"/>'
        return svg(b, BW, BH, d)
    if k == "foquitos":
        d = lin("a", "#2a3a72", "#131a38")
        b = R("url(#a)") + "".join(C(r.randint(6, 298), r.randint(6, 578), r.choice((2, 3, 4)), "#fff", .45) for _ in range(46))
        b += flake(236, 82, 30, "#dfe9ff", 4, 12, .8) + flake(60, 540, 24, "#dfe9ff", 3.6, 0, .6)
        n = 0
        for y0, dip in ((196, 52), (300, 60), (412, 52)):
            b += f'<path d="M-10 {y0}Q152 {y0 + dip * 2} 314 {y0}" stroke="#0c2a1c" stroke-width="6" fill="none"/>'
            for x in (22, 87, 152, 217, 282):
                q = (x + 10) / 324
                b += bulb(x, y0 + 4 * dip * q * (1 - q) + 5, LUCES[n % 5], 1.25)
                n += 1
        return svg(b, BW, BH, d)
    if k == "transparente":
        d = lin("a", "#f4f6fa", "#cfd6e1", .6, 1)
        b = R("url(#a)") + '<circle cx="152" cy="316" r="82" fill="none" stroke="#fff" stroke-width="17"/><rect x="142" y="416" width="20" height="52" rx="10" fill="#fff"/>'
        b += '<path d="M-20 420L230 0H300L20 470Z" fill="#fff" opacity=".35"/>' + star(152, 316, 30, "#aeb8c8", .3, 4)
        return svg(b, BW, BH, d)
    if k == "creeper":
        b = R("#5fc05b")
        for y in range(0, BH, 38):
            for x in range(0, BW, 38):
                b += f'<rect x="{x}" y="{y}" width="38" height="38" fill="{r.choice(("#5fc05b", "#6fd06a", "#52b150", "#7bdc75", "#5fc05b"))}"/>'
        for (x, y, w, h) in ((2, 6.5, 2, 2), (5, 6.5, 2, 2), (3.5, 8.5, 2, 3), (2.75, 9.5, .75, 3), (5.5, 9.5, .75, 3)):
            b += f'<rect x="{x * 34 - 1}" y="{y * 34}" width="{w * 34}" height="{h * 34}" rx="5" fill="#173a1c"/>'
        return svg(b, BW, BH)
    if k == "zorrito":
        d = lin("a", "#f79a4b", "#e06f27")
        b = R("url(#a)") + '<path d="M44 300L56 172Q60 160 72 168L142 236Z" fill="#c9581b"/><path d="M260 300L248 172Q244 160 232 168L162 236Z" fill="#c9581b"/><path d="M66 260L74 200L112 238Z" fill="#ffd9b8"/><path d="M238 260L230 200L192 238Z" fill="#ffd9b8"/>'
        b += '<path d="M152 214C232 214 274 278 262 344C250 410 184 456 152 470C120 456 54 410 42 344C30 278 72 214 152 214Z" fill="#f28a3a"/><path d="M42 342C76 330 112 352 128 392L152 470C112 454 52 408 42 342Z" fill="#fff6ec"/><path d="M262 342C228 330 192 352 176 392L152 470C192 454 252 408 262 342Z" fill="#fff6ec"/><path d="M128 392Q152 380 176 392L152 470Z" fill="#fff6ec"/>'
        b += C(102, 330, 15, "#2b1a12") + C(202, 330, 15, "#2b1a12") + C(107, 325, 5, "#fff") + C(207, 325, 5, "#fff") + '<ellipse cx="152" cy="452" rx="19" ry="14" fill="#2b1a12"/>'
        return svg(b, BW, BH, d)
    if k == "atardecer":
        d = '<linearGradient id="a" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#8f7fd6"/><stop offset=".45" stop-color="#f6a58c"/><stop offset=".75" stop-color="#ffd29a"/><stop offset="1" stop-color="#ffe9c4"/></linearGradient>' + rad("g", "#fff3d0", "#fff3d0", .9)
        b = R("url(#a)") + '<circle cx="152" cy="330" r="130" fill="url(#g)"/>' + C(152, 330, 62, "#fff4d6")
        b += '<path d="M0 392Q76 336 150 384T304 356V584H0Z" fill="#d9738a"/><path d="M0 446Q96 392 176 440T304 418V584H0Z" fill="#a34f80"/><path d="M0 512Q110 460 200 506T304 492V584H0Z" fill="#5f3468"/>'
        return svg(b, BW, BH, d)
    if k == "flores":
        b = R("#fbf1e2")
        for (x, y, z, c) in ((230, 78, 1.25, "#fff"), (70, 220, 1.5, "#ffc2cf"), (212, 246, 1.05, "#fff"), (140, 344, 1.35, "#ffd98a"), (258, 384, 1.35, "#ffc2cf"), (48, 408, 1.1, "#fff"), (158, 486, 1.45, "#fff"), (270, 530, 1.0, "#ffd98a"), (52, 540, 1.3, "#ffc2cf"), (160, 180, .75, "#ffd98a")):
            b += f'<g transform="translate({x},{y}) scale({z})">' + "".join(f'<ellipse cx="0" cy="-19" rx="11" ry="17" fill="{c}" stroke="#e8d6bd" stroke-width="1.5" transform="rotate({i * 60 + x})"/>' for i in range(6)) + C(0, 0, 11, "#f2a43a") + "</g>"
        b += "".join(f'<ellipse cx="{x}" cy="{y}" rx="8" ry="17" fill="#8fb98a" transform="rotate({q} {x} {y})"/>' for x, y, q in ((140, 260, 40), (190, 300, -50), (90, 330, 20), (210, 440, 60), (100, 480, -30), (240, 160, 30), (30, 320, 70), (220, 330, 10)))
        return svg(b, BW, BH)
    if k == "galaxia":
        d = lin("a", "#5a3fb0", "#17103d", .5, 1) + rad("g", "#ff7bd5", "#ff7bd5", .55) + rad("h", "#58c7ff", "#58c7ff", .5)
        b = R("url(#a)") + '<ellipse cx="230" cy="190" rx="170" ry="120" fill="url(#g)"/><ellipse cx="60" cy="440" rx="170" ry="140" fill="url(#h)"/>'
        b += "".join(C(r.randint(4, 300), r.randint(4, 580), r.choice((1.6, 2.2, 3)), "#fff", r.choice((.5, .8, 1))) for _ in range(90))
        b += C(168, 336, 60, "#ffb35c") + '<path d="M112 316Q168 346 226 318L228 334Q168 364 109 334Z" fill="#ff8a4c" opacity=".75"/><ellipse cx="168" cy="336" rx="104" ry="24" fill="none" stroke="#ffe3b0" stroke-width="9" transform="rotate(-16 168 336)" opacity=".95"/><path d="M108 336A60 60 0 0 1 228 336Q168 312 108 336Z" fill="#ffb35c"/>'
        b += star(246, 96, 17, "#fff", .25, 4) + star(60, 236, 13, "#fff", .25, 4) + star(236, 500, 15, "#fff", .25, 4) + C(64, 520, 24, "#8fe3ff") + C(56, 513, 7, "#fff", .5)
        return svg(b, BW, BH, d)
    # ---- personalizadas: solo el dibujo, en blanco (el juego le pone el color)
    b = ""
    W = "#ffffff"
    if k in ("p_corazones", "p_estrellas", "p_puntos", "p_copos", "p_huellas"):
        for j, y in enumerate(range(36, BH + 40, 74)):
            for i, x in enumerate(range(0 if j % 2 else 44, BW + 40, 88)):
                if k == "p_corazones":
                    b += heart(x, y, 1.75 if (i + j) % 2 else 1.25, W)
                elif k == "p_estrellas":
                    b += star(x, y, 20 if (i + j) % 2 else 13, W, rot=(i * 17 + j * 11) % 40 - 20)
                elif k == "p_puntos":
                    b += C(x, y, 15, W)
                elif k == "p_copos":
                    b += flake(x, y, 27 if (i + j) % 2 else 18, W, rot=(i * 13 + j * 7) % 60)
                else:
                    q = (i * 31 + j * 17) % 50 - 25
                    b += f'<g transform="translate({x},{y}) rotate({q})"><ellipse cy="7" rx="13" ry="11" fill="{W}"/>' + "".join(f'<ellipse cx="{a}" cy="{c}" rx="5" ry="7" fill="{W}"/>' for a, c in ((-15, -4), (-5.5, -13), (5.5, -13), (15, -4))) + "</g>"
    elif k == "p_rayas":
        b = '<g transform="rotate(-35 152 292)">' + "".join(f'<rect x="-300" y="{y}" width="900" height="26" fill="{W}"/>' for y in range(-300, 900, 64)) + "</g>"
    elif k == "p_cuadros":
        b = "".join(f'<rect x="{x}" y="{y}" width="38" height="38" fill="{W}"/>' for y in range(0, BH, 38) for x in range((y // 38 % 2) * 38, BW, 76))
    return svg(b, BW, BH)


# ------------------------------------------------------------------ el marco que se ve alrededor del celular abierto
FM = 60                          # margen alrededor (el celular mide 490 × 1000 en este dibujo)
FW, FH = 490 + 2 * FM, 1000 + 2 * FM


def borde(fill, extra=""):
    """Aro de la funda alrededor del celular (hueco en medio)."""
    o, i = FM - 13, FM + 9
    return (f'<path fill-rule="evenodd" fill="{fill}" d="{caja(o, o, FW - 2 * o, FH - 2 * o, 84)} {caja(i, i, FW - 2 * i, FH - 2 * i, 64)}"/>{extra}')


def caja(x, y, w, h, r):
    return f"M{x + r} {y}H{x + w - r}A{r} {r} 0 0 1 {x + w} {y + r}V{y + h - r}A{r} {r} 0 0 1 {x + w - r} {y + h}H{x + r}A{r} {r} 0 0 1 {x} {y + h - r}V{y + r}A{r} {r} 0 0 1 {x + r} {y}Z"


def nieve_en(x0, x1, y, seed, alto=16):
    r = random.Random(seed)
    s, x = "", x0
    while x < x1:
        q = r.uniform(alto * .7, alto * 1.2) * min(1, .45 + min(x - x0, x1 - x) / 70)
        s += f'<ellipse cx="{x:.0f}" cy="{y:.0f}" rx="{q * 1.5:.1f}" ry="{q:.1f}" fill="#fff"/>'
        x += 15
    return s


def marco(k):
    x0, x1, y0, y1 = FM - 3, FW - FM + 3, FM - 3, FH - FM + 3
    brillo = f'<path fill="none" stroke="#fff" stroke-opacity=".28" stroke-width="3" d="{caja(FM - 10, FM - 10, FW - 2 * FM + 20, FH - 2 * FM + 20, 81)}"/>'
    if k == "santa":
        b = borde("url(#a)", brillo)
        # borla de peluche abajo y gorrito en la esquina
        b += "".join(C(x, y1 + 3 + (x // 24 % 2) * 3, 17, "#fff") for x in range(int(x0) + 48, int(x1) - 40, 22))
        b += '<g transform="translate(486,74) rotate(24)"><path d="M-66 6Q-40 -62 22 -58Q64 -52 76 -6Q56 -26 38 -20Q52 -4 54 8Z" fill="#dd2c3b"/><path d="M-66 6Q-40 -62 22 -58Q-10 -44 -22 6Z" fill="#fff" opacity=".12"/>' + "".join(C(x, 10, 15, "#fff") for x in range(-66, 62, 16)) + C(77, 2, 19, "#fff") + "</g>"
        return svg(b, FW, FH, lin("a", "#e23342", "#b3162a"))
    if k == "reno":
        b = '<g stroke="#5b371f" stroke-width="15" stroke-linecap="round" stroke-linejoin="round" fill="none"><path d="M196 58C190 34 168 34 156 12M178 34C160 40 140 36 128 24"/><path d="M414 58C420 34 442 34 454 12M432 34C450 40 470 36 482 24"/></g>'
        b += '<ellipse cx="90" cy="62" rx="44" ry="19" fill="#8a5530" transform="rotate(-38 90 62)"/><ellipse cx="520" cy="62" rx="44" ry="19" fill="#8a5530" transform="rotate(38 520 62)"/><ellipse cx="90" cy="62" rx="26" ry="9" fill="#eab993" transform="rotate(-38 90 62)"/><ellipse cx="520" cy="62" rx="26" ry="9" fill="#eab993" transform="rotate(38 520 62)"/>'
        return svg(b + borde("url(#a)", brillo), FW, FH, lin("a", "#a8703f", "#7a4a2b"))
    if k == "nieve":
        b = borde("url(#a)") + nieve_en(x0 + 46, x1 - 40, y0 - 2, 4, 19)
        b += f'<path d="M{x0 - 9} 700h20v150h-20z M{x1 - 11} 700h20v150h-20z" fill="#dc3340"/>' + "".join(f'<rect x="{x}" y="{y}" width="20" height="16" fill="#fff"/>' for x in (x0 - 9, x1 - 11) for y in (724, 768, 812))
        return svg(b, FW, FH, lin("a", "#ffffff", "#c9d9ec"))
    if k == "baston":
        rayas = "".join(f'<rect x="-400" y="{y}" width="1500" height="34" fill="#e2323f"/>' for y in range(-500, 1700, 68))
        im = svg(f'<rect width="{FW}" height="{FH}" fill="#fffaf6"/><g transform="rotate(-40 305 560)">{rayas}</g>', FW, FH)
        im.putalpha(svg(borde("#fff"), FW, FH).getchannel("A"))          # solo el aro
        b = brillo
        b += '<g transform="translate(305,46) scale(.78)"><ellipse cx="-40" cy="0" rx="42" ry="25" fill="#2f9a61" transform="rotate(12)"/><ellipse cx="40" cy="0" rx="42" ry="25" fill="#2f9a61" transform="rotate(-12)"/><ellipse cx="-42" cy="0" rx="22" ry="11" fill="#1f6b45" transform="rotate(12)"/><ellipse cx="42" cy="0" rx="22" ry="11" fill="#1f6b45" transform="rotate(-12)"/><circle r="18" fill="#3fb578"/></g>'
        return Image.alpha_composite(im, svg(b, FW, FH))
    if k == "pino":
        r = random.Random(3)
        b = borde("#1f6b45")
        pts = perimetro(26)
        for i, (x, y, a) in enumerate(pts):
            for j in range(4):
                q = a + r.uniform(-70, 70)
                b += f'<path d="M{x:.0f} {y:.0f}l{math.cos(math.radians(q)) * 25:.0f} {math.sin(math.radians(q)) * 25:.0f}" stroke="{r.choice(("#2f8f5c", "#257a4d", "#3aa86d", "#1c5c3b"))}" stroke-width="7" stroke-linecap="round"/>'
        for i, (x, y, a) in enumerate(perimetro(118)):
            b += C(round(x), round(y), 15, ("#e2323f", "#f7c548", "#e2323f", "#ffffff")[i % 4]) + C(round(x) - 5, round(y) - 5, 4, "#fff", .8)
        return svg(b + star(305, 44, 36, "#ffd23f") + star(305, 44, 20, "#ffe88a"), FW, FH)
    if k == "foquitos":
        b = borde("#1b2547", brillo)
        for i, (x, y, a) in enumerate(perimetro(92)):
            b += bulb(round(x), round(y) - 8, LUCES[i % 5], .95, a - 90)
        return svg(b, FW, FH)
    return None


def perimetro(paso):
    """Puntos (x, y, ángulo hacia afuera) repartidos por el borde de la funda."""
    r, x0, y0, x1, y1 = 76, FM - 3, FM - 3, FW - FM + 3, FH - FM + 3
    arc = math.pi * r / 2
    lados = [x1 - x0 - 2 * r, arc, y1 - y0 - 2 * r, arc, x1 - x0 - 2 * r, arc, y1 - y0 - 2 * r, arc]
    tot = sum(lados)
    n = round(tot / paso)
    out = []
    for i in range(n):
        d = i * tot / n
        k = 0
        while d > lados[k]:
            d -= lados[k]
            k += 1
        if k == 0:
            out.append((x0 + r + d, y0, -90))
        elif k == 2:
            out.append((x1, y0 + r + d, 0))
        elif k == 4:
            out.append((x1 - r - d, y1, 90))
        elif k == 6:
            out.append((x0, y1 - r - d, 180))
        else:
            a = -90 + (k - 1) / 2 * 90 + d / arc * 90
            cx, cy = (x1 - r, y0 + r) if k == 1 else (x1 - r, y1 - r) if k == 3 else (x0 + r, y1 - r) if k == 5 else (x0 + r, y0 + r)
            out.append((cx + math.cos(math.radians(a)) * r, cy + math.sin(math.radians(a)) * r, a))
    return out


# ------------------------------------------------------------------ marcos de la cámara (cuadrados, se guardan en la foto)
def marco_foto(k):
    N = 576
    r = random.Random(11)
    if k == "navidad":
        b = ""
        for lado in range(4):
            b += f'<g transform="rotate({lado * 90} {N / 2} {N / 2})">'
            for x in range(-6, N + 12, 11):
                for j in range(4):
                    q = r.uniform(20, 160)
                    b += f'<path d="M{x} {r.randint(2, 12)}l{math.cos(math.radians(q)) * 24:.0f} {math.sin(math.radians(q)) * 24:.0f}" stroke="{r.choice(("#2f8f5c", "#257a4d", "#3aa86d", "#1c5c3b"))}" stroke-width="5" stroke-linecap="round"/>'
            for i, x in enumerate(range(96, N - 60, 96)):
                b += C(x, 20, 12, ("#e2323f", "#f7c548", "#ffffff")[(i + lado) % 3]) + C(x - 4, 16, 3.4, "#fff", .8)
            b += "</g>"
        for (x, y) in ((44, 44), (N - 44, 44)):
            b += f'<g transform="translate({x},{y})"><path d="M-6 8L-28 60L-10 52L2 64Z" fill="#b51f2d"/><path d="M6 8L28 60L10 52L-2 64Z" fill="#b51f2d"/><ellipse cx="-30" cy="0" rx="31" ry="20" fill="#dc3340" transform="rotate(14)"/><ellipse cx="30" cy="0" rx="31" ry="20" fill="#dc3340" transform="rotate(-14)"/><ellipse cx="-31" cy="0" rx="15" ry="8" fill="#9e1624" transform="rotate(14)"/><ellipse cx="31" cy="0" rx="15" ry="8" fill="#9e1624" transform="rotate(-14)"/><circle r="13" fill="#ef5560"/></g>'
        return svg(b, N, N)
    if k == "nevada":
        b = f'<rect width="{N}" height="{N}" fill="url(#v)"/>'
        for _ in range(26):
            x, y = r.randint(0, N), r.randint(0, N)
            if min(x, y, N - x, N - y) < 120:
                b += flake(x, y, r.randint(11, 27), "#fff", rot=r.randint(0, 59), o=r.choice((.7, .9, 1)))
        b += "".join(C(r.randint(0, N), r.randint(0, N), r.choice((3, 4, 6)), "#fff", .75) for _ in range(50))
        b += f'<path d="M0 {N - 46}Q90 {N - 92} 190 {N - 56}T390 {N - 60}T{N} {N - 74}V{N}H0Z" fill="#fff"/><path d="M0 {N - 18}Q140 {N - 50} 300 {N - 24}T{N} {N - 32}V{N}H0Z" fill="#dbe9f7"/>'
        return svg(b, N, N, '<radialGradient id="v" r=".75"><stop offset=".62" stop-color="#eaf4ff" stop-opacity="0"/><stop offset="1" stop-color="#eaf4ff" stop-opacity=".85"/></radialGradient>')
    b, n = "", 0
    for y0, dip, xs in ((-4, 34, range(24, N, 66)),):
        for a in range(0, N, 288):
            b += f'<path d="M{a} {y0 + 8}Q{a + 144} {y0 + dip * 2.4} {a + 288} {y0 + 8}" stroke="#123a27" stroke-width="5" fill="none"/>'
            for i in range(5):
                q = (i + .5) / 5
                b += bulb(round(a + 288 * q), round(y0 + 8 + 4 * dip * 1.05 * q * (1 - q)), LUCES[n % 5], 1.15)
                n += 1
    for lado in (0, 1):
        for i, y in enumerate(range(118, N - 30, 74)):
            x = 10 if lado == 0 else N - 10
            b += bulb(x, y, LUCES[(i + lado * 2) % 5], 1.0, -90 if lado == 0 else 90)
    b += f'<rect width="{N}" height="{N}" fill="url(#v)"/>'
    return svg(b, N, N, '<radialGradient id="v" r=".78"><stop offset=".6" stop-color="#ffb35c" stop-opacity="0"/><stop offset="1" stop-color="#ff9a3c" stop-opacity=".35"/></radialGradient>')


# ------------------------------------------------------------------ fondos nuevos (360 × 780, suaves)
def fondo(k):
    w, h = 360, 780

    def manchas(base, lista, blur=70):
        im = Image.new("RGB", (w, h), base)
        for (x, y, rx, ry, c) in lista:
            capa = Image.new("RGBA", (w, h), hexa(c)[:3] + (0,))
            ImageDraw.Draw(capa).ellipse((x - rx, y - ry, x + rx, y + ry), fill=c)
            capa = capa.filter(ImageFilter.GaussianBlur(blur))
            im.paste(capa, (0, 0), capa)
        return im

    if k == "calido":
        return manchas("#f7c9a4", [(60, 90, 230, 190, "#ff9d7a"), (330, 260, 200, 210, "#ffd59e"), (40, 480, 230, 200, "#f2869a"), (320, 640, 240, 200, "#b58be0"), (150, 780, 220, 120, "#7f8fe8")])
    if k == "durazno":
        return manchas("#fdeee0", [(300, 80, 220, 180, "#ffd9c2"), (40, 330, 200, 200, "#ffe7c7"), (330, 560, 220, 200, "#f7c3cf"), (60, 740, 230, 150, "#cfd8f7")])
    r = random.Random(5)
    if k == "navidad":
        im = manchas("#3a1420", [(180, 60, 280, 200, "#7a1f2e"), (60, 420, 220, 220, "#5a1a35"), (320, 640, 260, 200, "#1f4a3a"), (180, 300, 180, 150, "#a83a32")]).convert("RGBA")
        for (n, a, rr) in ((26, 70, (16, 34)), (34, 120, (6, 14))):      # luces desenfocadas
            capa = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            d = ImageDraw.Draw(capa)
            for _ in range(n):
                x, y, q = r.randint(0, w), r.randint(0, h), r.randint(*rr)
                c = r.choice(((255, 205, 120), (255, 170, 90), (255, 120, 100), (255, 235, 180), (150, 230, 170)))
                d.ellipse((x - q, y - q, x + q, y + q), fill=c + (a,), outline=c + (min(255, a + 40),), width=2)
            im = Image.alpha_composite(im, capa.filter(ImageFilter.GaussianBlur(1.6)))
        return im.convert("RGB")
    im = manchas("#27406e", [(180, 80, 300, 200, "#1b2b57"), (300, 330, 180, 160, "#5b7fc0"), (60, 520, 220, 170, "#8fb2dd"), (240, 700, 280, 140, "#e8f0fb")]).convert("RGBA")
    b = "".join(flake(r.randint(0, w), r.randint(0, h), r.randint(7, 19), "#fff", rot=r.randint(0, 59), o=r.choice((.35, .55, .8))) for _ in range(46))
    b += "".join(C(r.randint(0, w), r.randint(0, h), r.choice((1.5, 2.5, 3.5)), "#fff", .7) for _ in range(90))
    b += f'<path d="M0 690Q90 646 190 684T360 660V780H0Z" fill="#fff" opacity=".95"/><path d="M0 734Q130 700 230 728T360 716V780H0Z" fill="#dbe8f6"/>'
    return Image.alpha_composite(im, svg(b, w, h)).convert("RGB")


# ------------------------------------------------------------------ textura y modelo 3D de cada funda
def hexa(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def textura3d(k, color, esp):
    """128 × 128 (8 px por unidad): la espalda a la izquierda; a la derecha el borde, el frente negro y colores para los adornos."""
    t = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    e = esp.resize((61, 117), Image.LANCZOS)
    if color is None:                          # personalizada: el dibujo va en su propia capa
        e = Image.merge("RGBA", [Image.new("L", e.size, 255)] * 3 + [e.getchannel("A").point(lambda v: 255 if v > 110 else 0)])
        c = (255, 255, 255, 255)
    else:
        c = hexa(color)
    t.paste(e, (0, 0))
    d = ImageDraw.Draw(t)
    d.rectangle((64, 0, 127, 63), fill=c)
    if k == "baston":
        for y in range(64):
            for x in range(64):
                if ((x + y) // 5) % 2:
                    t.putpixel((64 + x, y), hexa("#fffaf6"))
    d.rectangle((64, 64, 79, 79), fill=(8, 8, 10, 255))        # negro
    for i, q in enumerate(("#ffffff", "#e2323f", "#5b371f", "#ff8c33", "#ffd23f", "#4ade80", "#5bb8ff", "#ff8ad4")):
        d.rectangle((80 + (i % 4) * 8, 64 + (i // 4) * 8, 87 + (i % 4) * 8, 71 + (i // 4) * 8), fill=hexa(q))
    return t


BLANCO, ROJO, CAFE, NARANJA, ORO, VERDE, AZUL, ROSA = range(8)


def modelo3d(k, color, base):
    """El modelo base con la funda puesta (mismos «display»)."""
    ti = {} if color else {"tintindex": 0}

    def cub(a, b, uv, caras="north south east west up down", **kw):
        return {"from": a, "to": b, "faces": {c: dict({"uv": uv, "texture": "#funda"}, **kw) for c in caras.split()}}

    def ad(a, b, n, luz=False):
        x, y = 10 + (n % 4), 8 + (n // 4)
        e = cub(a, b, [x + .2, y + .2, x + .8, y + .8])
        if luz:
            e["forge_data"] = {"block_light": 15, "sky_light": 15}
            e["light_emission"] = 15
        return e

    borde_uv = [8, 0, 9, 7.9]
    cuerpo = {"name": "funda", "from": [4.2, 0.7, 7.2], "to": [11.8, 15.3, 8.7],
              "faces": {"north": dict({"uv": [0, 0, 7.6, 14.6] if color else [8.5, .5, 15.5, 7.5], "texture": "#funda"}, **ti)}}
    for c in ("east", "west", "up", "down"):
        cuerpo["faces"][c] = dict({"uv": borde_uv, "texture": "#funda"}, **ti)
    el = [cuerpo]
    if not color:
        el.append({"name": "dibujo", "from": [4.2, 0.7, 7.18], "to": [11.8, 15.3, 7.18],
                   "faces": {"north": {"uv": [0, 0, 7.6, 14.6], "texture": "#funda", "tintindex": 1}}})
    # labio alrededor de la pantalla y el cristal negro
    for a, b in (([4.2, .7, 8.7], [4.55, 15.3, 8.95]), ([11.45, .7, 8.7], [11.8, 15.3, 8.95]), ([4.55, .7, 8.7], [11.45, 1.05, 8.95]), ([4.55, 14.95, 8.7], [11.45, 15.3, 8.95])):
        el.append(cub(a, b, borde_uv, "south east west up down", **ti))
    el.append(cub([4.55, 1.05, 8.74], [11.45, 14.95, 8.74], [8.2, 8.2, 9.8, 9.8], "south"))
    for e in base["elements"]:
        if e.get("name") == "pantalla":
            p = json.loads(json.dumps(e))
            el.append(p)
        if e.get("name") == "camara":
            p = json.loads(json.dumps(e))
            p["from"][2], p["to"][2] = 6.95, 7.2
            el.append(p)
    if k == "santa":
        el += [ad([4.0, .5, 7.0], [12.0, 1.5, 9.05], BLANCO), ad([9.4, 15.1, 7.0], [12.0, 15.8, 8.9], BLANCO), ad([9.7, 15.8, 7.2], [11.7, 16.7, 8.7], ROJO),
               ad([10.6, 16.7, 7.4], [12.0, 17.4, 8.5], ROJO), ad([11.8, 16.5, 7.4], [12.9, 17.6, 8.5], BLANCO)]
    elif k == "reno":
        for s in (-1, 1):
            x = 8 + s * 2.2
            el += [ad(sorted_box(x - .3, 15.3, 7.6)[0], [x + .3, 17.6, 8.2], CAFE), ad([min(x, x + s * 1.5), 16.3, 7.6], [max(x, x + s * 1.5), 16.9, 8.2], CAFE),
                   ad([min(x + s * 1.1, x + s * 1.7), 16.9, 7.6], [max(x + s * 1.1, x + s * 1.7), 17.9, 8.2], CAFE)]
        el.append(ad([7.3, 4.2, 6.2], [8.7, 5.6, 7.2], ROJO, True))
    elif k == "nieve":
        el += [ad([5.0, 15.2, 6.9], [11.0, 15.8, 8.9], BLANCO), ad([6.4, 15.8, 7.2], [9.6, 16.2, 8.6], BLANCO), ad([7.5, 7.5, 5.7], [8.2, 8.2, 7.2], NARANJA),
               ad([4.0, 4.3, 7.0], [12.0, 5.5, 8.9], ROJO)]
    elif k == "pino":
        el += [ad([7.4, 15.3, 7.6], [8.6, 17.3, 8.2], ORO, True), ad([6.9, 15.9, 7.6], [9.1, 16.7, 8.2], ORO, True)]
    elif k == "foquitos":
        n = 0
        for (x, y) in ((4.0, 3), (4.0, 6.2), (4.0, 9.4), (4.0, 12.6), (12.0, 3), (12.0, 6.2), (12.0, 9.4), (12.0, 12.6), (6, 15.5), (8, 15.5), (10, 15.5), (6, .5), (8, .5), (10, .5)):
            el.append(ad([x - .28, y - .28, 7.55], [x + .28, y + .28, 8.15], (ROJO, ORO, VERDE, AZUL, ROSA)[n % 5], True))
            n += 1
    return el


def sorted_box(x, y, z):
    return [[x, y, z]]


def generar(TEX, ROOT, CASES, SCREENS, base, ear, lit):
    """Escribe texturas, modelos y los números (custom_model_data = 100 × funda + pantalla) en los modelos y «items» del celular."""
    models, items = os.path.join(ROOT, "models", "item"), os.path.join(ROOT, "items")
    gui, t3 = os.path.join(TEX, "gui", "fundas"), os.path.join(TEX, "item", "phone3d", "funda")
    for d in (gui, t3, os.path.join(models, "funda")):
        os.makedirs(d, exist_ok=True)
    nums = []
    for (i, k, color) in FUNDAS:
        esp = espalda(k)
        if color:
            esp.quantize(200, method=Image.FASTOCTREE).save(os.path.join(gui, k + ".png"))
        elif k != "p_lisa":                        # la lisa no lleva dibujo
            esp.save(os.path.join(gui, k + ".png"), optimize=True)
        m = marco(k)
        if m:
            m.quantize(220, method=Image.FASTOCTREE).save(os.path.join(gui, "marco_" + k + ".png"))
        textura3d(k, color, esp).save(os.path.join(t3, k + ".png"), optimize=True)
        for nombre, b in (("base", base), ("ear", ear), ("lit", lit)):
            piezas = modelo3d(k, color, b)
            for e in piezas:                       # un poquito hacia atrás: si no, la mano se asoma por el dibujo
                e["from"][2] = round(e["from"][2] - 0.5, 3)
                e["to"][2] = round(e["to"][2] - 0.5, 3)
            out = {"texture_size": [128, 128], "textures": {"particle": "#funda", "funda": f"celular:item/phone3d/funda/{k}", "screen": "celular:item/phone3d/screen/lock",
                                                              "case": "celular:item/phone3d/phone"},
                   "elements": piezas, "display": b["display"]}
            with open(os.path.join(models, "funda", f"{k}_{nombre}.json"), "w") as fh:
                json.dump(out, fh, separators=(",", ":"))
        for s, n in enumerate(["lock"] + SCREENS):
            # el 0 es apagado (bloqueo)
            p = "ear" if n == "ear" else "base" if n == "lock" else "lit"
            with open(os.path.join(models, "funda", f"{k}__{s}.json"), "w") as fh:
                json.dump({"parent": f"celular:item/funda/{k}_{p}", "textures": {"screen": f"celular:item/phone3d/screen/{n}"}}, fh, separators=(",", ":"))
            nums.append((100 * i + s, f"celular:item/funda/{k}__{s}", color is None))
    for case in CASES:
        p = os.path.join(models, case + ".json")
        j = json.load(open(p))
        j["overrides"] += [{"predicate": {"custom_model_data": n}, "model": m} for n, m, _ in nums]
        json.dump(j, open(p, "w"), separators=(",", ":"))
        p = os.path.join(items, case + ".json")
        j = json.load(open(p))
        for n, m, tinte in nums:
            e = {"type": "minecraft:model", "model": m}
            if tinte:
                e["tints"] = [{"type": "minecraft:custom_model_data", "index": q, "default": -1} for q in (0, 1)]
            j["model"]["entries"].append({"threshold": n, "model": e})
        json.dump(j, open(p, "w"), separators=(",", ":"))
    for k in ("navidad", "nevada", "luces"):
        marco_foto(k).save(os.path.join(TEX, "gui", f"marco_foto_{k}.png"), optimize=True)


if __name__ == "__main__":
    # muestra rápida para revisar los dibujos
    S = Image.new("RGB", (12 * 160, 2 * 320 + 420), (236, 230, 222))
    for n, (i, k, c) in enumerate(FUNDAS):
        e = espalda(k)
        if c is None:
            f = Image.new("RGBA", e.size, "#e58aa5")
            e = Image.alpha_composite(f, e)
        m = Image.new("L", e.size, 0)
        ImageDraw.Draw(m).rounded_rectangle((0, 0, BW - 1, BH - 1), 46, fill=255)
        e = e.resize((150, 288), Image.LANCZOS)
        S.paste(e, ((n % 12) * 160 + 5, (n // 12) * 310 + 10), m.resize((150, 288), Image.LANCZOS))
    x = 8 * 160 + 5
    for k in ("navidad", "nevada", "luces"):
        f = marco_foto(k).resize((200, 200), Image.LANCZOS)
        S.paste((120, 170, 110), (x, 330, x + 200, 530))
        S.paste(f, (x, 330), f)
        x += 210
    x = 5
    for k in ("santa", "reno", "nieve", "baston", "pino", "foquitos"):
        f = marco(k).resize((220, 404), Image.LANCZOS)
        S.paste(f, (x, 640), f)
        x += 225
    for k in ("calido", "durazno", "navidad", "nevada"):
        S.paste(fondo(k).resize((140, 303)), (x, 690))
        x += 143
    S.save("/tmp/fundas.png")

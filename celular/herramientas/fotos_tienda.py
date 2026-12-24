"""Fotos de cada app para Appcraft: recorta la pantalla del celular de las fotos de la prueba automática (1280 × 720).
Uso: python3 fotos_tienda.py <carpeta fotos en español> <carpeta fotos en inglés>"""
import sys
from pathlib import Path
from PIL import Image

OUT = Path(__file__).parent / "../src/main/resources/assets/celular/textures/gui/tienda_apps"
FOTO = {"doodle": "b_doodle_app", "boom": "d_boom_app", "draft": "e_draft_app", "pet": "6_pet_vestido", "mobdex": "8_mobdex_lista", "xcraft": "9_xcraft_muro", "shop": "5_shop_inicio",
        "map": "2_app_map", "compass": "2_app_compass", "weather": "2_app_weather", "sleep": "2_app_sleep", "activity": "9_actividad_hoy", "cases": "0_fundas_navidad",
        "music": "9_musica_letra", "flash": "2_app_flash", "calc": "2_app_calc", "settings": "2_app_settings", "gallery": "2_app_gallery", "insta": "c_insta",
        "notes": "c_notas", "camera": "0_camara_7_navidad"}
OUT.mkdir(parents=True, exist_ok=True)
for lang, d in (("es", sys.argv[1]), ("en", sys.argv[2])):
    for app, f in FOTO.items():
        p = Path(d) / f"celular_{f}.png"
        if not p.exists():
            print("falta", lang, app)
            continue
        im = Image.open(p).convert("RGB")
        im = im.crop((495, 51, 783, 669) if app == "cases" else (489, 36, 792, 684)).resize((160, 342), Image.LANCZOS)
        im.quantize(160, dither=Image.Dither.NONE).save(OUT / f"{app}_{lang}.png", optimize=True)
print("listo", sum(q.stat().st_size for q in OUT.glob("*.png")) // 1024, "KB")

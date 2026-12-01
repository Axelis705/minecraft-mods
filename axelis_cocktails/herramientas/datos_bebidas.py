"""Lee las bebidas del código Java (Licor.java y Tragos.java) para que las texturas, modelos y textos siempre coincidan con el mod."""
import os
import re

JAVA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "axeliscocktails")


def licores():
    src = open(os.path.join(JAVA, "bebida", "Licor.java"), encoding="utf-8").read()
    out = []
    for m in re.finditer(r'^\s+([A-Z_]+)\("([a-z_]+)", Tipo\.([A-Z]+), 0x([0-9A-Fa-f]{8}), (\d+), (null|"[a-z_]+"), (null|"[a-z_]+")', src, re.M):
        nombre, id_, tipo, col, alc, vaso, forma = m.groups()
        out.append({
            "enum": nombre, "id": id_, "tipo": tipo, "color": "#" + col[2:].lower(), "alcohol": int(alc),
            "vaso": None if vaso == "null" else vaso.strip('"'), "forma": None if forma == "null" else forma.strip('"'),
            "item": ("botella_" + id_) if tipo == "LICOR" else id_,
        })
    return out


def adorno_solo(enum):
    return {"TEQUILA_BLANCO": "limon", "TEQUILA_REPOSADO": "limon", "MEZCAL": "limon", "WHISKY": "hielo", "RON_ANEJO": "hielo",
            "GINEBRA": "hielo", "CERVEZA": "espuma", "SIDRA": "espuma"}.get(enum, "ninguno")


def tragos():
    """Los tragos solos y los cócteles: id, vaso, color, alcohol, adorno, receta (dict o None)."""
    out = []
    for l in licores():
        if l["tipo"] == "LICOR" and l["vaso"]:
            out.append({"id": "trago_" + l["id"], "vaso": l["vaso"], "color": l["color"], "alcohol": l["alcohol"],
                        "adorno": adorno_solo(l["enum"]), "receta": None, "base": l["id"]})
    src = open(os.path.join(JAVA, "bebida", "Tragos.java"), encoding="utf-8").read()
    for m in re.finditer(r'coctel\((?:RARA|"([a-z_]+)"), "([a-z_]+)", 0x([0-9A-Fa-f]{8}), (\d+), "([a-z_]+)",\s*r\(([^)]*)\)', src):
        id_, vaso, col, alc, adorno, receta = m.groups()
        if id_ is None:
            id_ = "mezcla_rara"
        partes = [p.strip() for p in receta.split(",") if p.strip()]
        rec = {}
        for i in range(0, len(partes), 2):
            rec[partes[i].strip('"')] = int(partes[i + 1])
        out.append({"id": id_, "vaso": vaso, "color": "#" + col[2:].lower(), "alcohol": int(alc), "adorno": adorno, "receta": rec,
                    "base": None})
    return out


VASOS = ["copa_vino", "copa_flauta", "copa_coctel", "copa_margarita", "vaso_corto", "vaso_alto", "caballito", "tarro", "copa_huracan",
         "copa_balon"]

if __name__ == "__main__":
    for l in licores():
        print(l)
    for t in tragos():
        print(t["id"], t["vaso"], t["adorno"], t["receta"])
    print(len(licores()), len(tragos()))

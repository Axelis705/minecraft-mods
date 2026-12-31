#!/usr/bin/env python3
"""
Crea el proyecto de Fabric de un mod a partir del mismo código que se usa en Forge.

    python3 tools/mkfabric.py celular 1.21.1 gen/celular-fabric-1.21.1

1) mcver.py genera el código de esa versión con la marca FABRIC prendida (//#if FABRIC).
2) Las clases de Forge que usa el mod (eventos, registros, carpetas) se cambian por las de com.celular.fab, que hacen lo mismo con Fabric.
3) Se copia encima <mod>/src/fabric (lo que solo existe en Fabric: arranque, mixins, red, fabric.mod.json).
"""
import os
import re
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import mcver  # noqa: E402
import mkproject  # noqa: E402

V = {"1.21.1": dict(loader="0.16.14", api="0.116.13+1.21.1", loom="1.11-SNAPSHOT", gradle="8.14.3", java=21)}

# archivos de Forge que en Fabric los reemplaza src/fabric (o no hacen falta)
FUERA = {"celular": ["java/com/celular/Celular.java", "java/com/celular/plat/Net.java", "resources/META-INF/mods.toml"]}

# cambios chicos en un archivo (cada uno tiene que encontrarse una vez o más: si el código cambia, esto avisa)
CAMBIOS = {"celular": {
    "client/PhonePoses.java": [("HumanoidModel.ArmPose", "com.celular.fab.Pose")],
    # en Fabric los nombres de Minecraft cambian al compilar: nada de buscar métodos por su nombre
    "xcraft/XcraftEvents.java": [
        ('Boolean.TRUE.equals(call(d, "shouldAnnounceChat", "announceChat"))', "d.shouldAnnounceChat()"),
        ('(Component) call(d, "getTitle", "title")', "d.getTitle()"), ('call(d, "getIcon", "icon")', "d.getIcon()")],
    # Minecraft sin Forge no tiene "contextos" de teclas: con apretarlas basta
    "client/Caminar.java": [
        ("    private static IKeyConflictContext[] antes;\n", ""), ("        antes = new IKeyConflictContext[teclas.length];\n", ""),
        ("import net.minecraftforge.client.settings.IKeyConflictContext;\n", ""),
        ("import net.minecraftforge.client.settings.KeyConflictContext;\n", ""),
        ("            antes[i] = teclas[i].getKeyConflictContext();\n            teclas[i].setKeyConflictContext(KeyConflictContext.UNIVERSAL);\n", ""),
        ("            teclas[i].setKeyConflictContext(antes[i]);\n", "")],
    "client/BolsilloSlot.java": [("s.getGuiLeft()", "s.leftPos"), ("s.getGuiTop()", "s.topPos")],
    "client/SafeKey.java": [("import net.minecraftforge.client.settings.KeyModifier;\n", "")],
    "voice/VoicePlugin.java": [("@ForgeVoicechatPlugin\n", ""), ("import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;\n", "")],
}}


def main(mod, mc, out):
    cfg = V[mc]
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
    base = os.path.join(root, mod)
    p = mkproject.props(base)
    mcver.FABRIC = True
    mcver.gen(mod, mc, out)
    dst = os.path.join(out, "src", "main")
    for f in FUERA.get(mod, []):
        os.remove(os.path.join(dst, f))
    for f, pairs in CAMBIOS.get(mod, {}).items():
        ruta = os.path.join(dst, "java", "com", mod, f)
        with open(ruta, encoding="utf-8") as fh:
            t = fh.read()
        for a, b in pairs:
            if a not in t:
                sys.exit(f"mkfabric: ya no está en {f}: {a!r}")
            t = t.replace(a, b)
        with open(ruta, "w", encoding="utf-8") as fh:
            fh.write(t)
    # quita las líneas de otras versiones y pasa los nombres de Forge a los nuestros
    for d, _, fs in os.walk(os.path.join(dst, "java")):
        for f in fs:
            if f.endswith(".java"):
                ruta = os.path.join(d, f)
                with open(ruta, encoding="utf-8") as fh:
                    t = fh.read()
                t = "".join(l for l in t.splitlines(True) if not re.match(r"\s*//(\$\$|#(if|elif|else|endif))", l))
                t = re.sub(r"\bnet\.minecraftforge\.(?:[a-z_]+\.)+(?=[A-Z])", f"com.{mod}.fab.", t)
                t = t.replace("import javax.annotation.Nullable;", "import org.jetbrains.annotations.Nullable;")
                with open(ruta, "w", encoding="utf-8") as fh:
                    fh.write(t)
    shutil.copytree(os.path.join(base, "src", "fabric"), dst, dirs_exist_ok=True)
    ver = p["mod_version"] + "+" + mc
    fmj = os.path.join(dst, "resources", "fabric.mod.json")
    with open(fmj, encoding="utf-8") as fh:
        t = fh.read().replace("@VERSION@", ver).replace("@MC@", mc)
    with open(fmj, "w", encoding="utf-8") as fh:
        fh.write(t)
    # Gradle
    tpl = os.path.join(os.path.dirname(os.path.abspath(__file__)), "plantilla-fg7")
    shutil.copytree(os.path.join(tpl, "gradle"), os.path.join(out, "gradle"), dirs_exist_ok=True)
    for f in ("gradlew", "gradlew.bat"):
        shutil.copy(os.path.join(tpl, f), os.path.join(out, f))
    os.chmod(os.path.join(out, "gradlew"), 0o755)
    with open(os.path.join(out, "gradle", "wrapper", "gradle-wrapper.properties"), "w") as fh:
        fh.write("distributionBase=GRADLE_USER_HOME\ndistributionPath=wrapper/dists\n"
                 f"distributionUrl=https\\://services.gradle.org/distributions/gradle-{cfg['gradle']}-bin.zip\n"
                 "zipStoreBase=GRADLE_USER_HOME\nzipStorePath=wrapper/dists\n")
    with open(os.path.join(tpl, "..", "plantilla-fabric", "build.gradle"), encoding="utf-8") as fh:
        t = fh.read()
    repos = "\n".join(f"    maven {{ url = '{u.strip()}' }}" for u in p.get("extra_maven", "").split(",") if u.strip())
    deps = "\n".join(f"    compileOnly '{d.strip()}'" for d in p.get("extra_compile_only", "").split(",") if d.strip())
    for a, b in {"@LOOM@": cfg["loom"], "@MC@": mc, "@LOADER@": cfg["loader"], "@API@": cfg["api"], "@JAVA@": str(cfg["java"]), "@VERSION@": ver,
                 "@GROUP@": p["mod_group_id"], "@MODID@": p["mod_id"], "@REPOS@": repos, "@DEPS@": deps}.items():
        t = t.replace(a, b)
    with open(os.path.join(out, "build.gradle"), "w", encoding="utf-8") as fh:
        fh.write(t)
    with open(os.path.join(out, "settings.gradle"), "w") as fh:
        fh.write("pluginManagement {\n    repositories {\n        maven { url = 'https://maven.fabricmc.net/' }\n        gradlePluginPortal()\n    }\n}\n"
                 f"rootProject.name = '{p['mod_id']}-fabric'\n")
    with open(os.path.join(out, "gradle.properties"), "w") as fh:
        fh.write("org.gradle.jvmargs=-Xmx3G\norg.gradle.daemon=false\n")
    if os.path.exists(os.path.join(base, "ci_commands.txt")):
        shutil.copy(os.path.join(base, "ci_commands.txt"), os.path.join(out, "ci_commands.txt"))
    print("proyecto de Fabric listo:", out)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3])

"""Prepare local game resources from pinned upstream sources, without unpacking a source tree."""
from hashlib import sha256
from io import BytesIO
import json
from pathlib import Path
import shutil
from urllib.request import urlopen
from zipfile import ZipFile

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / ".local"


def read_assets(offline):
    manifest = json.loads(Path(__file__).with_name("assets.json").read_bytes())
    for project, info in manifest.items():
        revision = info["commit"]
        archive = CACHE / f"{project}-{revision}.zip"
        if not archive.is_file():
            if offline:
                raise SystemExit(f"Missing {archive.name}; run once without --offline.")
            print(f"Fetching MayaqqDev/{project} @ {revision}", flush=True)
            url = f"https://codeload.github.com/MayaqqDev/{project}/zip/{revision}"
            partial = archive.with_suffix(".part")
            with urlopen(url, timeout=90) as response, partial.open("wb") as out:
                shutil.copyfileobj(response, out)
            with ZipFile(partial) as z:
                if z.testzip() is not None:
                    raise SystemExit(f"Corrupt archive: {project}")
            partial.replace(archive)
        with ZipFile(archive) as z:
            prefix = z.namelist()[0].split("/")[0]
            for source, (target, digest) in info["files"].items():
                data = z.read(f"{prefix}/src/main/resources/{source}")
                if sha256(data).hexdigest() != digest:
                    raise SystemExit(f"Unexpected upstream content: {project}/{source}")
                yield target, data


def leggings(layers):
    # Remap the two original layers to vanilla's leggings UV layout.
    image = Image.new("RGBA", (64, 32))
    for part in ("base", "stripes"):
        texture = Image.open(BytesIO(layers[part])).convert("RGBA")
        if part == "stripes":
            texture = Image.merge("RGBA", tuple(
                c.point(lambda x: int(x * factor)) for c, factor in zip(texture.split(), (1, .54, .72, 1))
            ))
        for box, position in [((16, 4, 32, 12), (0, 24)), ((20, 12, 24, 16), (8, 16)), ((0, 5, 16, 7), (0, 22))]:
            image.alpha_composite(texture.crop(box), position)
    return image


def prepare(offline):
    CACHE.mkdir(exist_ok=True)
    resources = CACHE / "resources"
    files = dict(read_assets(offline))
    layers = {name: files.pop("layer:" + name) for name in ("base", "stripes")}
    for target, data in files.items():
        if target.endswith(("/centrifuge/cog.json", "/centrifuge/item.json")):
            model = json.loads(data)
            textures = model["textures"]
            textures["particle"] = textures["2" if "2" in textures else "7"]
            data = json.dumps(model, ensure_ascii=False, indent=2).encode("utf-8")
        out = resources / target
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_bytes(data)
    out = resources / "addon/assets/estrogen/textures/entity/equipment/humanoid_leggings/thigh_highs.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    leggings(layers).save(out)
    print(f"Verified upstream files: {len(files) + len(layers)}", flush=True)

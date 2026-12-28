"""Fetch the 100 classic puzzle images for Jigsaw World.

Source: Wikimedia Commons, from curated "Quality images" and "Featured
pictures" categories. Only CC0, public domain, CC BY and CC BY-SA files are
accepted (no NC, no ND). Every image keeps its license record in the catalog.

Output:
  app/src/main/assets/classic/<collection>/<nn>.jpg   900x675 puzzle images
  app/src/main/assets/classic/<collection>/cover.jpg  480x360 cover
  app/src/main/assets/catalog.json                    versioned manifest
  Jigsaw_World_Documentation/ASSET_LICENSES.md        license table

Candidates are cached in tools/.cache/<slug>.json, so a re-run does not repeat
API calls. Run from the project root:
  python tools/fetch_classic_images.py
"""

import hashlib
import html
import io
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

from PIL import Image, ImageOps

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets", "classic")
CATALOG = os.path.join(ROOT, "app", "src", "main", "assets", "catalog.json")
LICENSES = os.path.join(ROOT, "Jigsaw_World_Documentation", "ASSET_LICENSES.md")
CACHE = os.path.join(ROOT, "tools", ".cache")

USER_AGENT = "JigsawWorldContentBuilder/1.0 (offline jigsaw game build; contact: local)"
API = "https://commons.wikimedia.org/w/api.php"

OUT_WIDTH, OUT_HEIGHT = 900, 675
COVER_WIDTH, COVER_HEIGHT = 480, 360

ALLOWED_LICENSE_MARKERS = ("cc0", "public domain", "cc by", "pd-")

COLLECTIONS = [
    ("nature", "Nature & Landscapes", "Green fields, forests and quiet paths.",
     ["Quality images of landscapes"]),
    ("animals", "Animals", "Birds and animals from around the world.",
     ["Quality images of birds", "Featured pictures of birds", "Quality images of mammals"]),
    ("ocean", "Ocean & Water", "Coastlines, waves and blue water.",
     ["Quality images of seas"]),
    ("cities", "Cities & Travel", "Streets, landmarks and travel views.",
     ["Quality images of streets"]),
    ("food", "Food & Treats", "Bright food, fruit and sweet treats.",
     ["Quality images of food"]),
    ("flowers", "Flowers & Gardens", "Blooms, gardens and soft colors.",
     ["Quality images of flowers"]),
    ("mountains", "Mountains & Snow", "Peaks, clouds and wide horizons.",
     ["Quality images of mountains"]),
    ("patterns", "Art & Patterns", "Paintings, color and texture.",
     ["Quality images of paintings"]),
    ("sky", "Sky & Sunsets", "Warm light, clouds and evening skies.",
     ["Quality images of sunsets"]),
    ("cozy", "Cozy Home", "Furniture, warm rooms and small comforts.",
     ["Quality images of furniture"]),
]


def piece_count(level_number: int) -> int:
    """Piece count by global level number (1..100), from DESIGN.md progression."""
    if level_number <= 5:
        return 12
    if level_number <= 15:
        return 24
    if level_number <= 30:
        return 36
    if level_number <= 45:
        return 48
    if level_number <= 65:
        return 72
    if level_number <= 85:
        return 100
    return 144


def grid_for(count: int, aspect: float = 4.0 / 3.0):
    best = None
    for rows in range(1, count + 1):
        if count % rows:
            continue
        columns = count // rows
        score = (abs(columns / rows - aspect), rows)
        if best is None or score < best[0]:
            best = (score, rows, columns)
    return best[1], best[2]


BAD_TITLE_WORDS = (
    "diagram", "scheme", "chart", "graph", "plot", "map", "anatomy", "cross section",
    "cross-section", "drawing", "sketch", "logo", "coat of arms", "flag", "stamp",
    "screenshot", "micrograph", "microscope", "histolog", "sem image", "tem image",
    "illustration", "infographic", "plan ", "section", "3d render", "blender",
)


def repair_text(value: str) -> str:
    """Fixes UTF-8 text that was decoded as Latin-1 by the API client."""
    if not value:
        return value
    try:
        return value.encode("latin-1").decode("utf-8")
    except (UnicodeEncodeError, UnicodeDecodeError):
        return value


def pretty_title(raw: str, fallback: str) -> str:
    """Turns a Commons file name into a short display title."""
    title = repair_text(raw or "").replace("_", " ")
    title = re.sub(r"^File:\s*", "", title)
    title = re.sub(r"^\d{4}\s*[-\u2013\u2014,]?\s*", "", title)
    title = re.sub(r"\s*\([^)]*\)\s*$", "", title)
    title = re.sub(r"\s+", " ", title).strip(" ,-\u2013\u2014")
    if len(title) > 48:
        title = title[:48].rsplit(" ", 1)[0].strip()
    return title or fallback


def usable_title(title: str) -> bool:
    lowered = title.lower()
    return not any(word in lowered for word in BAD_TITLE_WORDS)


def strip_html(value: str) -> str:
    text = re.sub(r"<[^>]+>", "", value or "")
    return re.sub(r"\s+", " ", html.unescape(text)).strip()


def license_ok(name: str) -> bool:
    lowered = name.lower()
    if not any(marker in lowered for marker in ALLOWED_LICENSE_MARKERS):
        return False
    head = lowered.split("cc by")[0] if "cc by" in lowered else lowered
    for blocked in ("-nc", "-nd", " nc", " nd"):
        if blocked in lowered.replace(head, ""):
            return False
    return True


def api_get(params: dict):
    url = API + "?" + urllib.parse.urlencode({**params, "format": "json", "formatversion": "2"})
    for attempt in range(6):
        request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                raw = response.read().decode("utf-8")
            data = json.loads(raw)
            if "error" in data:
                raise RuntimeError(data["error"].get("code", "api error"))
            return data
        except urllib.error.HTTPError as error:
            wait = 10 * (attempt + 1)
            if error.code == 429:
                wait = 20 * (attempt + 1)
            print(f"  api retry {attempt + 1} (HTTP {error.code}), wait {wait}s", flush=True)
            time.sleep(wait)
        except Exception as error:  # noqa: BLE001 - log and retry
            print(f"  api retry {attempt + 1}: {error}", flush=True)
            time.sleep(8 * (attempt + 1))
    raise RuntimeError(f"API failed: {url}")


def category_files(category: str):
    titles = []
    cont = None
    while len(titles) < 200:
        params = {
            "action": "query",
            "list": "categorymembers",
            "cmtitle": "Category:" + category,
            "cmtype": "file",
            "cmlimit": "100",
        }
        if cont:
            params["cmcontinue"] = cont
        data = api_get(params)
        members = data.get("query", {}).get("categorymembers", [])
        titles.extend(member["title"] for member in members)
        cont = data.get("continue", {}).get("cmcontinue")
        if not cont:
            break
        time.sleep(3)
    time.sleep(3)
    return titles


def image_info(titles):
    pages = []
    for start in range(0, len(titles), 20):
        batch = titles[start : start + 20]
        data = api_get(
            {
                "action": "query",
                "titles": "|".join(batch),
                "prop": "imageinfo",
                "iiprop": "url|extmetadata|size",
                "iiurlwidth": "1100",
            }
        )
        pages.extend(data.get("query", {}).get("pages", []))
        time.sleep(2.5)
    return pages


def collect_candidates(categories, wanted: int):
    titles = []
    for category in categories:
        titles.extend(category_files(category))
        if len(titles) >= wanted * 12:
            break

    items = []
    seen = set()
    for page in image_info(titles):
        if len(items) >= wanted * 3:
            break
        infos = (page.get("imageinfo") or [None])[0]
        if not infos:
            continue
        meta = infos.get("extmetadata") or {}
        license_name = strip_html(meta.get("LicenseShortName", {}).get("value", ""))
        if not license_ok(license_name):
            continue
        width = infos.get("width") or 0
        height = infos.get("height") or 0
        if width < 1000 or height < 750:
            continue
        url = infos.get("thumburl") or infos.get("url")
        if not url:
            continue
        title = page.get("title", "")
        if title in seen:
            continue
        seen.add(title)
        clean_title = repair_text(re.sub(r"^File:", "", title).rsplit(".", 1)[0].replace("_", " "))
        if not usable_title(clean_title):
            continue
        items.append(
            {
                "id": str(page.get("pageid")),
                "title": pretty_title(clean_title, "Puzzle"),
                "rawTitle": title,
                "url": url,
                "width": width,
                "height": height,
                "creator": strip_html(meta.get("Artist", {}).get("value", ""))[:80] or "Unknown",
                "license": license_name,
                "licenseUrl": meta.get("LicenseUrl", {}).get("value", ""),
                "source": infos.get("descriptionurl") or "",
            }
        )
    return items


def cached_candidates(slug: str, categories, wanted: int):
    os.makedirs(CACHE, exist_ok=True)
    path = os.path.join(CACHE, slug + ".json")
    if os.path.isfile(path):
        with open(path, encoding="utf-8") as handle:
            items = [item for item in json.load(handle) if usable_title(item.get("title", ""))]
        if len(items) >= wanted:
            print(f"  cache: {len(items)} candidates", flush=True)
            return items
    items = collect_candidates(categories, wanted)
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(items, handle, indent=1, ensure_ascii=False)
    return items


def download(url: str) -> bytes:
    for attempt in range(4):
        request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
        try:
            with urllib.request.urlopen(request, timeout=90) as response:
                return response.read()
        except Exception as error:  # noqa: BLE001 - log and retry
            print(f"  download retry {attempt + 1}: {error}", flush=True)
            time.sleep(5 * (attempt + 1))
    raise RuntimeError("download failed")


def normalize(raw: bytes, width: int, height: int, quality: int) -> bytes:
    image = Image.open(io.BytesIO(raw))
    image = ImageOps.exif_transpose(image).convert("RGB")
    if image.width < width or image.height < height:
        raise ValueError(f"image too small: {image.width}x{image.height}")
    image = ImageOps.fit(image, (width, height), method=Image.LANCZOS, centering=(0.5, 0.5))
    out = io.BytesIO()
    image.save(out, format="JPEG", quality=quality, optimize=True, progressive=True)
    return out.getvalue()


def main() -> int:
    os.makedirs(ASSETS, exist_ok=True)
    catalog = {"catalogVersion": 1, "generatedBy": "tools/fetch_classic_images.py", "collections": []}
    license_rows = []
    level_number = 0
    used_ids = set()

    for collection_index, (slug, title, description, categories) in enumerate(COLLECTIONS):
        folder = os.path.join(ASSETS, slug)
        os.makedirs(folder, exist_ok=True)
        print(f"[{slug}] pool: {', '.join(categories)}", flush=True)
        candidates = cached_candidates(slug, categories, 10)

        levels = []
        cover_done = False
        local_index = 0
        for item in candidates:
            if local_index >= 10:
                break
            if item["id"] in used_ids:
                continue
            try:
                raw = download(item["url"])
                full = normalize(raw, OUT_WIDTH, OUT_HEIGHT, 82)
                if not cover_done:
                    cover = normalize(raw, COVER_WIDTH, COVER_HEIGHT, 80)
                    with open(os.path.join(folder, "cover.jpg"), "wb") as handle:
                        handle.write(cover)
                    cover_done = True
            except Exception as error:  # noqa: BLE001 - skip bad images
                print(f"  skip {item.get('title')}: {error}", flush=True)
                continue

            used_ids.add(item["id"])
            local_index += 1
            level_number += 1
            count = piece_count(level_number)
            rows, columns = grid_for(count)
            file_name = f"{local_index:02d}.jpg"
            with open(os.path.join(folder, file_name), "wb") as handle:
                handle.write(full)
            levels.append(
                {
                    "id": f"{slug}-{local_index:02d}",
                    "number": level_number,
                    "title": item.get("title") or f"Level {level_number}",
                    "image": f"classic/{slug}/{file_name}",
                    "pieceCount": count,
                    "rows": rows,
                    "columns": columns,
                    "license": {
                        "title": item.get("title") or "",
                        "creator": item.get("creator") or "Unknown",
                        "license": item.get("license") or "",
                        "licenseUrl": item.get("licenseUrl") or "",
                        "source": item.get("source") or "",
                    },
                    "checksum": hashlib.sha256(full).hexdigest(),
                }
            )
            license_rows.append(
                (
                    f"{slug}-{local_index:02d}",
                    item.get("title") or "",
                    item.get("creator") or "",
                    item.get("license") or "",
                    item.get("source") or "",
                )
            )
            print(f"  {file_name} level {level_number} ({count} pieces) ok", flush=True)
            time.sleep(0.4)

        if levels and not cover_done:
            raise RuntimeError(f"no cover for {slug}")
        catalog["collections"].append(
            {
                "id": slug,
                "title": title,
                "description": description,
                "cover": f"classic/{slug}/cover.jpg",
                "sortOrder": collection_index,
                "levels": levels,
            }
        )
        print(f"[{slug}] {len(levels)} levels", flush=True)

    with open(CATALOG, "w", encoding="utf-8") as handle:
        json.dump(catalog, handle, indent=1, ensure_ascii=False)

    with open(LICENSES, "w", encoding="utf-8") as handle:
        handle.write("# ASSET_LICENSES.md - Classic Level Image Licenses\n\n")
        handle.write("All images come from Wikimedia Commons under CC0, public domain, CC BY or CC BY-SA. ")
        handle.write("Generated by `tools/fetch_classic_images.py`; `catalog.json` keeps the same records.\n\n")
        handle.write("| Level | Title | Author | License | Source |\n")
        handle.write("| --- | --- | --- | --- | --- |\n")
        for row in license_rows:
            handle.write("| " + " | ".join(value.replace("|", "/") for value in row) + " |\n")

    total = sum(len(collection["levels"]) for collection in catalog["collections"])
    print(f"done: {total} levels, {len(catalog['collections'])} collections", flush=True)
    return 0 if total == 100 else 1


if __name__ == "__main__":
    sys.exit(main())

"""Generate the vanilla advancement tab for the approved Wayfarer Journal (#251)."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUTPUT = Path("data/riftstrata/advancements/guide")
FONT_OUTPUT = Path("assets/riftstrata/font/wayfarer_title.json")
MANIFEST = Path(__file__).with_name("wayfarer_journal.json")


def definitions():
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    rows, icons = manifest["rows"], manifest["icons"]
    assert len(rows) == 4 and all(len(row) == 3 for row in rows)
    ids = ["start"] + [chapter for row in rows for chapter in row]
    assert len(set(ids)) == 13 and set(ids) == icons.keys()
    parents = {chapter: parent for row in rows for parent, chapter in zip(["start", *row], row)}
    result = {}
    for chapter in ids:
        key = f"advancement.riftstrata.guide.{chapter}"
        display = {
            "icon": {"item": icons[chapter]},
            "title": {"translate": key},
            "description": {"translate": key + ".desc"},
            "frame": "task",
            "show_toast": False,
            "announce_to_chat": False,
            "hidden": False,
        }
        if chapter == "start":
            display["title"]["font"] = "riftstrata:wayfarer_title"
            display["background"] = "minecraft:textures/block/deepslate.png"
        definition = {}
        if chapter in parents:
            definition["parent"] = "riftstrata:guide/" + parents[chapter]
        definition["display"] = display
        definition["criteria"] = {"open": {"trigger": "minecraft:impossible"}}
        result[chapter] = definition
    return result


def overview_font():
    # The vanilla advancement tooltip hard-clips *titles* at 163 logical pixels.
    # Use the vanilla ASCII atlas one pixel smaller for the overview only;
    # other characters, including CJK and the em dash, use the normal font.
    chars = "".join(chr(code) if 33 <= code <= 126 else "\0" for code in range(256))
    return {"providers": [
        {"type": "bitmap", "file": "minecraft:font/ascii.png", "height": 7, "ascent": 7,
         "chars": [chars[row:row + 16] for row in range(0, 256, 16)]},
        {"type": "reference", "id": "minecraft:default"},
    ]}


def run():
    folder = ROOT / "src/main/resources" / OUTPUT
    folder.mkdir(parents=True, exist_ok=True)
    font = ROOT / "src/main/resources" / FONT_OUTPUT
    font.parent.mkdir(parents=True, exist_ok=True)
    font.write_text(json.dumps(overview_font(), indent=2) + "\n",
                    encoding="utf-8", newline="\n")
    for chapter, definition in definitions().items():
        (folder / f"{chapter}.json").write_text(
            json.dumps(definition, indent=2) + "\n", encoding="utf-8", newline="\n"
        )


if __name__ == "__main__":
    run()

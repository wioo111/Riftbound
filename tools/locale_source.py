"""Read the tracked locale maps before merging generator-owned translations."""
import json
from pathlib import Path

LANGUAGES = ("zh_cn", "en_us")


def read_locales(assets):
    """Require both flat string maps; never silently rebuild a missing locale."""
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError(f"duplicate translation key {key!r}")
            result[key] = value
        return result

    texts = {}
    for language in LANGUAGES:
        path = assets / "lang" / (language + ".json")
        try:
            table = json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)
            if not isinstance(table, dict) or any(not isinstance(v, str) for v in table.values()):
                raise ValueError("expected a JSON object of string translations")
        except (OSError, ValueError) as exc:
            raise ValueError(f"{path}: {exc}") from exc
        texts[language] = table
    return texts


def apply_contextual_copy(table, language):
    """Apply the bilingual copy source after each owning generator's updates."""
    path = Path(__file__).with_name("contextual_copy.json")
    pairs = json.loads(path.read_text(encoding="utf-8"))
    for key, pair in pairs.items():
        if not isinstance(pair, list) or len(pair) != 2 or not all(isinstance(x, str) for x in pair):
            raise ValueError(f"{path}: expected two translations for {key!r}")
        table[key] = pair[LANGUAGES.index(language)]


def write_locale(assets, language, table):
    """Keep language resources byte-stable on Linux and Windows."""
    path = assets / "lang" / (language + ".json")
    path.write_text(json.dumps(table, ensure_ascii=False, indent=2) + "\n",
                    encoding="utf-8", newline="\n")

"""Read the tracked locale maps before merging generator-owned translations."""
import json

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

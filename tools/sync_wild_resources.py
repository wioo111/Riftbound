from pathlib import Path
import json

from locale_source import LANGUAGES, read_locales, write_locale

ROOT = Path(__file__).resolve().parents[1]
TOOLS = ROOT / "tools"
ASSETS = ROOT / "src/main/resources/assets/riftstrata"

def load(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError(f"{path}: duplicate key {key}")
            result[key] = value
        return result
    return json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)

def append(dst, source, ownership, reserved=()):
    for key, value in source.items():
        if key in ownership or key in reserved:
            raise ValueError(f"conflicting wilderness source key: {key}")
        ownership.add(key)
        dst[key] = value

def main():
    locales = read_locales(ASSETS)
    protected = load(TOOLS / "contextual_copy.json")
    relic = load(TOOLS / "wild_relics_locales.json")
    sounds_path = ASSETS / "sounds.json"
    sounds = load(sounds_path)
    wildlife = TOOLS / "wildlife"
    story_path = TOOLS / "wild_story_sound_fragment.json"
    story = load(story_path) if story_path.is_file() else {}
    ambience = load(TOOLS / "long_night_h_ambience.json")
    magic = ROOT / "art/magic_cast_presentation"
    all_keys = []
    for language in LANGUAGES:
        keys = set()
        fragments = [
            load(wildlife / (language + ".json")),
            load(TOOLS / "long_night_creatures" / (language + ".json")),
            load(TOOLS / "long_night_trail_translations.json")[language],
            load(TOOLS / "long_night_e_locales.json")[language],
            load(TOOLS / "long_night_f_locales.json")[language],
            load(ROOT / "art/wayfinding" / (language + ".json")),
            relic[language],
            load(ROOT / "art/wild_weapons" / (language + ".json")),
            story.get(language, {}),
            ambience[language],
        ]
        if (magic / (language + ".json")).is_file():
            fragments.append(load(magic / (language + ".json")))
        for fragment in fragments:
            if any(not isinstance(value, str) or not value.strip() for value in fragment.values()):
                raise ValueError(f"invalid {language} wilderness copy")
            append(locales[language], fragment, keys, protected)
        all_keys.append(keys)
    if all_keys[0] != all_keys[1]:
        raise ValueError("Chinese and English wilderness keys differ")
    soundkeys = set()
    append(sounds, load(wildlife / "sounds.json"), soundkeys)
    append(sounds, load(TOOLS / "long_night_creatures" / "sounds.json"), soundkeys)
    append(sounds, load(TOOLS / "long_night_e_sounds.json"), soundkeys)
    append(sounds, story.get("sounds", {}), soundkeys)
    append(sounds, ambience["sounds"], soundkeys)
    missing = {sounds[key].get("subtitle") for key in soundkeys} - all_keys[0]
    if missing:
        raise ValueError(f"untranslated wilderness sound subtitles: {sorted(missing)}")
    for language in LANGUAGES:
        write_locale(ASSETS, language, locales[language])
    sounds_path.write_text(json.dumps(sounds, ensure_ascii=False, indent=2) + "\n",
                           encoding="utf-8", newline="\n")
    print(f"Wilderness: {len(all_keys[0])} bilingual keys, {len(soundkeys)} sound definitions")

if __name__ == "__main__":
    main()


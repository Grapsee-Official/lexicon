"""Shared, source-faithful Wiktextract record normalization for ETL and validation.

The English Wiktionary extractor writes JSONL with word/lang_code/pos,
senses[].glosses, sounds[].ipa and structured translation objects.
Legacy nested lang_codes fixtures are also accepted.
https://github.com/tatuylonen/wiktextract#word-senses
"""
from __future__ import annotations

import gzip
import hashlib
import json
import unicodedata
from dataclasses import dataclass, field
from html.parser import HTMLParser
from typing import Iterator

# Exactly the 36 translation targets already declared in both native apps,
# plus the English source dictionary. Norwegian variants and Mandarin are
# retained in the source_language field even when grouped into one pack.
SUPPORTED_LANGUAGES = {
    "en": "English",
    "fr": "French", "de": "German", "es": "Spanish", "it": "Italian",
    "pt": "Portuguese", "nl": "Dutch", "sv": "Swedish", "no": "Norwegian",
    "da": "Danish", "fi": "Finnish", "is": "Icelandic", "ga": "Irish",
    "cy": "Welsh", "gd": "Scottish Gaelic", "pl": "Polish", "cs": "Czech",
    "hu": "Hungarian", "ro": "Romanian", "el": "Greek", "tr": "Turkish",
    "ru": "Russian", "uk": "Ukrainian", "ar": "Arabic", "fa": "Persian",
    "hi": "Hindi", "bn": "Bengali", "ur": "Urdu", "ta": "Tamil",
    "ja": "Japanese", "ko": "Korean", "zh": "Mandarin Chinese",
    "vi": "Vietnamese", "th": "Thai", "id": "Indonesian",
    "sw": "Swahili", "la": "Latin",
}
LANGUAGE_ALIASES = {"nb": "no", "nn": "no", "cmn": "zh"}

def normalize_nfc(value) -> str:
    return unicodedata.normalize("NFC", value).strip() if isinstance(value, str) else ""

def pack_code(value) -> str:
    code = normalize_nfc(value).lower()
    return LANGUAGE_ALIASES.get(code, code)

def word_id(word: str, code: str, pos: str) -> str:
    return hashlib.sha256(f"{normalize_nfc(word)}:{code}:{pos}".encode("utf-8")).hexdigest()[:16]

def unique(items):
    return list(dict.fromkeys(items))

def strings(value, *keys: str) -> list[str]:
    if isinstance(value, (str, dict)):
        value = [value]
    if not isinstance(value, list):
        return []
    result = []
    for item in value:
        if isinstance(item, str):
            text = normalize_nfc(item)
        elif isinstance(item, dict):
            text = next((normalize_nfc(item.get(key)) for key in keys if normalize_nfc(item.get(key))), "")
        else:
            text = ""
        if text:
            result.append(text)
    return unique(result)

def objects(value):
    return [item for item in value if isinstance(item, dict)] if isinstance(value, list) else []

def iter_records(path: str) -> Iterator[dict]:
    opener = gzip.open if str(path).endswith(".gz") else open
    with opener(path, "rt", encoding="utf-8-sig") as stream:
        first = ""
        while not first.strip():
            first = stream.readline()
            if not first:
                return
        if first.lstrip().startswith("["):
            # Legacy JSON array input is intended for small fixtures.
            records = json.loads(first + stream.read())
            if not isinstance(records, list):
                raise ValueError("Expected a JSON array")
            for item in records:
                if isinstance(item, dict):
                    yield item
        else:
            from itertools import chain
            for line in chain([first], stream):
                if line.strip():
                    record = json.loads(line)
                    if not isinstance(record, dict):
                        raise ValueError("Expected a JSON object on each line")
                    yield record

@dataclass(frozen=True)
class Translation:
    code: str
    source_language: str
    word: str
    roman: str = ""
    sense: str = ""

@dataclass
class WordEntry:
    id: str = ""
    word: str = ""
    code: str = ""
    source_language: str = ""
    phonetic: str = ""
    part_of_speech: str = ""
    definitions: list[str] = field(default_factory=list)
    etymology: str = ""
    synonyms: list[str] = field(default_factory=list)
    antonyms: list[str] = field(default_factory=list)
    examples: list[str] = field(default_factory=list)
    translations: list[Translation] = field(default_factory=list)
    language: str = ""
    source_title: str = ""

    def to_dict(self):
        from dataclasses import asdict
        return asdict(self)

def read_translations(items, source_code: str, sense: str = "") -> list[Translation]:
    output = []
    for item in objects(items):
        original_code = normalize_nfc(item.get("lang_code") or item.get("code")).lower()
        code = pack_code(original_code)
        word = normalize_nfc(item.get("word"))
        if code not in SUPPORTED_LANGUAGES or not word or code == source_code:
            continue
        output.append(Translation(code, original_code, word,
                                  normalize_nfc(item.get("roman")),
                                  normalize_nfc(item.get("sense")) or sense))
    return unique(output)

def iter_entries(path: str) -> Iterator[WordEntry]:
    for record in iter_records(path):
        word = normalize_nfc(record.get("word"))
        if not word:
            continue
        legacy = objects(record.get("lang_codes"))
        for entry in legacy or [record]:
            original_code = normalize_nfc(entry.get("lang_code") or entry.get("lang")).lower()
            code = pack_code(original_code)
            if code not in SUPPORTED_LANGUAGES:
                continue
            senses = objects(entry.get("senses"))
            definitions = strings(entry.get("definitions"), "text", "gloss")
            synonyms = strings(entry.get("synonyms"), "word", "text")
            antonyms = strings(entry.get("antonyms"), "word", "text")
            examples = strings(entry.get("examples"), "text")
            translations = read_translations(entry.get("translations"), code)
            for sense in senses:
                glosses = strings(sense.get("glosses") or sense.get("raw_glosses"))
                definitions.extend(glosses)
                synonyms.extend(strings(sense.get("synonyms"), "word", "text"))
                antonyms.extend(strings(sense.get("antonyms"), "word", "text"))
                examples.extend(strings(sense.get("examples"), "text"))
                translations.extend(read_translations(sense.get("translations"), code, "; ".join(glosses)))
            ipas = strings(entry.get("sounds"), "ipa")
            pronunciation = entry.get("pronunciation")
            if isinstance(pronunciation, dict):
                ipas.extend(strings(pronunciation.get("ipa")))
            pos = normalize_nfc(entry.get("pos"))
            yield WordEntry(
                id=word_id(word, code, pos), word=word, code=code,
                source_language=original_code, phonetic=" · ".join(unique(ipas)),
                part_of_speech=pos, definitions=unique(definitions),
                etymology=normalize_nfc(entry.get("etymology_text") or entry.get("etymology")),
                synonyms=unique(synonyms), antonyms=unique(antonyms),
                examples=unique(examples), translations=unique(translations),
                language=SUPPORTED_LANGUAGES[code],
                source_title=normalize_nfc(record.get("original_title")) or word,
            )

class Markup(HTMLParser):
    void = {"area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr"}

    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.stack = []
        self.invalid = False
        self.text = []

    def handle_starttag(self, tag, attrs):
        if tag not in self.void:
            self.stack.append(tag)
        elif tag in {"br", "hr"}:
            self.text.append(" ")

    def handle_endtag(self, tag):
        if tag in self.void:
            return
        if not self.stack or self.stack[-1] != tag:
            self.invalid = True
        else:
            self.stack.pop()

    def handle_startendtag(self, tag, attrs):
        if tag in {"br", "hr"}:
            self.text.append(" ")

    def handle_data(self, data):
        self.text.append(data)

def clean_markup(text: str) -> str:
    parser = Markup()
    parser.feed(text)
    parser.close()
    if parser.invalid or parser.stack:
        raise ValueError("unclosed_html")
    return normalize_nfc("".join(parser.text))

def clean_entry(entry: WordEntry) -> WordEntry:
    """Reject malformed content; never turn a translation into a fabricated gloss."""
    for name in ("definitions", "synonyms", "antonyms", "examples"):
        setattr(entry, name, unique(text for text in map(clean_markup, getattr(entry, name)) if text))
    for name in ("word", "phonetic", "etymology"):
        setattr(entry, name, clean_markup(getattr(entry, name)))
    translations = []
    for item in entry.translations:
        word = clean_markup(item.word)
        if word:
            translations.append(Translation(item.code, item.source_language, word,
                                            clean_markup(item.roman), clean_markup(item.sense)))
    entry.translations = unique(translations)
    if not entry.word or not entry.id:
        raise ValueError("missing_word")
    if not entry.definitions and not entry.translations:
        raise ValueError("missing_definition")
    return entry

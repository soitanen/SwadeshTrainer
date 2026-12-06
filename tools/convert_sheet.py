# -*- coding: utf-8 -*-
"""Конвертер таблицы слов: XLSX -> assets/swadesh.json.

Ожидаемые заголовки первой строки:
Number, Russian, Spanish, Portugese, French, Italian, English, Deutsch,
Swed, Tatar, Turkish, Finnish, Greek.

Пустые ячейки -> null (такие слова не попадают в занятия для пары с этим
языком). Языки, у которых заполнены слова 208–302, получают extended=true;
заполненные 303–1121 — full=true.

Запуск:  python3 tools/convert_sheet.py tools/swadesh-full.xlsx
"""
import json
import sys

from openpyxl import load_workbook

CLASSIC_LAST = 207
EXT_LAST = 302

# code, nameRu, native, колонка в таблице (0-based после Number)
LANGS = [
    ("ru", "Русский", "Русский", "Russian"),
    ("es", "Испанский", "Español", "Spanish"),
    ("pt", "Португальский", "Português", "Portugese"),
    ("fr", "Французский", "Français", "French"),
    ("it", "Итальянский", "Italiano", "Italian"),
    ("en", "Английский", "English", "English"),
    ("de", "Немецкий", "Deutsch", "Deutsch"),
    ("sv", "Шведский", "Svenska", "Swed"),
    ("tt", "Татарский", "Татарча", "Tatar"),
    ("tr", "Турецкий", "Türkçe", "Turkish"),
    ("fi", "Финский", "Suomi", "Finnish"),
    ("el", "Греческий", "Ελληνικά", "Greek"),
]

ITEM_FIELDS = ["ru", "es", "pt", "fr", "it", "en", "de", "sv", "tt", "tr", "fi", "el"]


def convert(path):
    wb = load_workbook(path, read_only=True, data_only=True)
    ws = wb.active
    rows = list(ws.iter_rows(values_only=True))
    header = [str(c or "").strip() for c in rows[0]]
    col_by_header = {h: i for i, h in enumerate(header)}

    def col_of(table_header):
        i = col_by_header.get(table_header)
        if i is None:
            sys.exit("в таблице нет колонки %r; заголовки: %s" % (table_header, header))
        return i

    lang_cols = {code: col_of(h) for code, _, _, h in LANGS}
    num_col = col_of("Number")

    items = []
    for row in rows[1:]:
        n = row[num_col]
        if n is None:
            continue
        item = {"n": int(n)}
        for code, field in zip((l[0] for l in LANGS), ITEM_FIELDS):
            v = row[lang_cols[code]]
            if v is None or str(v).strip() == "":
                item[field] = None
            else:
                item[field] = str(v).strip()
        items.append(item)

    languages = []
    for code, name_ru, native, _ in LANGS:
        has_ext = all(i.get(code) for i in items if CLASSIC_LAST < i["n"] <= EXT_LAST)
        has_full = all(i.get(code) for i in items if i["n"] > EXT_LAST)
        languages.append({
            "code": code,
            "nameRu": name_ru,
            "native": native,
            "extended": has_ext,
            "full": has_full,
        })

    max_n = max(i["n"] for i in items)
    db = {
        "classicLast": min(CLASSIC_LAST, max_n),
        "languages": languages,
        "items": sorted(items, key=lambda i: i["n"]),
    }
    out = path.rsplit(".", 1)[0] + ".json"
    with open(out, "w", encoding="utf-8") as f:
        json.dump(db, f, ensure_ascii=False, indent=1)
    print("items:", len(items), "->", out)
    print("languages:", [(l["code"], l["extended"], l["full"]) for l in languages])


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("использование: python3 convert_sheet.py <файл.xlsx>")
    convert(sys.argv[1])

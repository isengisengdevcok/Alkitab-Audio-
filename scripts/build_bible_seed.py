#!/usr/bin/env python3
"""
Builds `app/src/main/assets/bible_seed.json.gz` containing all 66 books (1,189 chapters)
of the Indonesian Bible (Terjemahan Baru - TB) parsed verbatim from alkitab.mobi
using Python's standard library HTMLParser (zero external packages required).
"""

from __future__ import annotations

import concurrent.futures
import gzip
import html as html_lib
import json
import re
import sys
import time
import urllib.request
from html.parser import HTMLParser
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
CATALOG_KT = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "example" / "domain" / "BibleCatalog.kt"
OUT_PATH = REPO_ROOT / "app" / "src" / "main" / "assets" / "bible_seed.json.gz"


def load_books_from_catalog() -> list[tuple[int, str, str, int]]:
    text = CATALOG_KT.read_text(encoding="utf-8")
    pattern = re.compile(r'BibleBook\(\s*(\d+),\s*"([^"]+)",\s*"([^"]+)",\s*(\d+),')
    books = [(int(idx), name, abbr, int(ch)) for idx, name, abbr, ch in pattern.findall(text)]
    assert len(books) == 66, f"Expected 66 books, got {len(books)}"
    assert sum(b[3] for b in books) == 1189, "Expected 1189 total chapters"
    return books


class _AlkitabParagraphParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self.in_passage = False
        self.passage_div_depth = 0
        self.in_p = False
        self.p_classes: str = ""
        self.current_verse = 1

        self.in_ref = False
        self.ref_buf: list[str] = []

        self.in_title = False
        self.title_buf: list[str] = []

        self.in_data_begin = False
        self.data_begin_buf: list[str] = []

        self.p_has_ref = False
        self.p_has_index_link = False
        self.p_has_any_link = False
        self.p_plain_buf: list[str] = []

        self.results: list[dict] = []
        self.fallback_data_begin: list[str] = []

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        attr_map = dict(attrs)
        cls = (attr_map.get("class") or "").strip()

        if tag == "div":
            if attr_map.get("id") == "passage-text" or "passage" in cls.split():
                self.in_passage = True
                self.passage_div_depth = 1
                return
            elif self.in_passage:
                self.passage_div_depth += 1

        if tag == "p":
            self.in_p = True
            self.p_classes = cls
            self.p_has_ref = False
            self.p_has_index_link = False
            self.p_has_any_link = False
            self.p_plain_buf.clear()
            return

        if not self.in_p:
            if tag == "span" and "data-begin" in attr_map:
                self.in_data_begin = True
                self.data_begin_buf.clear()
            return

        if tag == "a":
            self.p_has_any_link = True
            href = attr_map.get("href") or ""
            if "index.php" in href:
                self.p_has_index_link = True

        if tag == "span":
            cls_tokens = cls.split()
            if "reftext" in cls_tokens or "reftxt" in cls_tokens:
                self.in_ref = True
                self.ref_buf.clear()
                self.p_has_ref = True
                return
            if "paragraphtitle" in cls_tokens or "style1" in cls_tokens:
                self.in_title = True
                self.title_buf.clear()
                return
            if "data-begin" in attr_map:
                self.in_data_begin = True
                self.data_begin_buf.clear()
                return

        if tag == "b":
            self.in_title = True
            self.title_buf.clear()

    def handle_endtag(self, tag: str) -> None:
        if tag == "div" and self.in_passage:
            self.passage_div_depth -= 1
            if self.passage_div_depth <= 0:
                self.in_passage = False
                self.passage_div_depth = 0
            return

        if tag == "span":
            if self.in_ref:
                self.in_ref = False
                digits = "".join(ch for ch in "".join(self.ref_buf) if ch.isdigit())
                if digits and int(digits) > 0:
                    self.current_verse = int(digits)
                return
            if self.in_title:
                self.in_title = False
                title_text = re.sub(r"\s+", " ", "".join(self.title_buf)).strip()
                if title_text and self._is_valid_title(title_text):
                    self.results.append({
                        "verse": self.current_verse,
                        "type": "title",
                        "content": title_text,
                    })
                return
            if self.in_data_begin:
                self.in_data_begin = False
                text = re.sub(r"\s+", " ", "".join(self.data_begin_buf)).strip()
                if text:
                    self.fallback_data_begin.append(text)
                    if self.in_p and self.p_has_ref:
                        cleaned = re.sub(r"^\s*\d+\s*", "", text).strip()
                        if cleaned:
                            self.results.append({
                                "verse": self.current_verse,
                                "type": "content",
                                "content": cleaned,
                            })
                            self.p_plain_buf.clear()
                            self.p_has_ref = False
                return

        if tag == "b" and self.in_title:
            self.in_title = False
            title_text = re.sub(r"\s+", " ", "".join(self.title_buf)).strip()
            if title_text and self._is_valid_title(title_text) and not self.p_has_any_link:
                self.results.append({
                    "verse": self.current_verse,
                    "type": "title",
                    "content": title_text,
                })
            return

        if tag == "p" and self.in_p:
            self.in_p = False
            cls_tokens = self.p_classes.split()
            if "nav" in cls_tokens or "footer" in cls_tokens or self.p_has_index_link:
                return
            if self.p_has_ref:
                text = re.sub(r"\s+", " ", "".join(self.p_plain_buf)).strip()
                text = re.sub(r"^\s*\d+\s*", "", text).strip()
                if text:
                    self.results.append({
                        "verse": self.current_verse,
                        "type": "content",
                        "content": text,
                    })

    def handle_data(self, data: str) -> None:
        if self.in_ref:
            self.ref_buf.append(data)
            return
        if self.in_title:
            self.title_buf.append(data)
            return
        if self.in_data_begin:
            self.data_begin_buf.append(data)
            return
        if self.in_p:
            self.p_plain_buf.append(data)

    @staticmethod
    def _is_valid_title(text: str) -> bool:
        low = text.lower()
        return (
            3 <= len(text) <= 140
            and "sabda" not in low
            and "alkitab.mobi" not in low
            and "©" not in text
            and not low.startswith("pasal")
        )


def parse_alkitab_mobi_html(raw_html: str) -> list[dict]:
    parser = _AlkitabParagraphParser()
    parser.feed(html_lib.unescape(raw_html))
    parser.close()
    results = parser.results
    if not any(v["type"] == "content" for v in results):
        for idx, text in enumerate(parser.fallback_data_begin, start=1):
            results.append({"verse": idx, "type": "content", "content": text})
    return results


def fetch_chapter(task: tuple[int, str, str, int]) -> tuple[int, str, int, list[dict]]:
    book_idx, book_name, abbr, chapter = task
    url = f"https://alkitab.mobi/tb/{abbr}/{chapter}/"
    last_err: Exception | None = None
    for attempt in range(1, 5):
        try:
            req = urllib.request.Request(
                url,
                headers={
                    "User-Agent": "Mozilla/5.0 (Linux; Android 14) GendevAudioBible/1.0",
                    "Accept": "text/html,application/xhtml+xml",
                },
            )
            with urllib.request.urlopen(req, timeout=20) as resp:
                raw_html = resp.read().decode("utf-8", errors="replace")
            verses = parse_alkitab_mobi_html(raw_html)
            if not any(v["type"] == "content" for v in verses):
                raise ValueError(f"No content verses parsed for {book_name} {chapter}")
            return (book_idx, abbr, chapter, verses)
        except Exception as exc:
            last_err = exc
            time.sleep(0.6 * attempt)
    raise RuntimeError(f"Failed {book_name} {chapter} ({url}): {last_err}")


def main() -> int:
    books = load_books_from_catalog()
    tasks = [
        (idx, name, abbr, ch)
        for idx, name, abbr, total_ch in books
        for ch in range(1, total_ch + 1)
    ]
    print(f"Fetching {len(tasks)} chapters across 66 books (tb)...", flush=True)

    results_map: dict[tuple[int, int], tuple[str, int, list[dict]]] = {}
    failed: list[str] = []

    with concurrent.futures.ThreadPoolExecutor(max_workers=14) as pool:
        futures = {pool.submit(fetch_chapter, t): t for t in tasks}
        done = 0
        for fut in concurrent.futures.as_completed(futures):
            done += 1
            try:
                book_idx, abbr, ch, verses = fut.result()
                results_map[(book_idx, ch)] = (abbr, ch, verses)
            except Exception as exc:
                failed.append(str(exc))
            if done % 100 == 0 or done == len(tasks):
                print(f"Progress: {done}/{len(tasks)} chapters (failures: {len(failed)})", flush=True)

    if failed:
        print("ERRORS encountered:", file=sys.stderr)
        for err in failed[:10]:
            print(f"  - {err}", file=sys.stderr)
        return 1

    ordered_chapters = []
    total_verses = 0
    for idx, _name, abbr, total_ch in books:
        for ch in range(1, total_ch + 1):
            b_abbr, ch_num, verses = results_map[(idx, ch)]
            total_verses += sum(1 for v in verses if v["type"] == "content")
            ordered_chapters.append({
                "bookAbbr": b_abbr,
                "chapter": ch_num,
                "verses": verses,
            })

    payload = {
        "translation": "tb",
        "sourceName": "Terjemahan Baru (TB) • Tertanam Otomatis (LAI 1974 / SABDA)",
        "chapters": ordered_chapters,
    }

    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    raw_json_bytes = json.dumps(payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    with gzip.open(OUT_PATH, "wb", compresslevel=9) as gz:
        gz.write(raw_json_bytes)

    gz_mb = OUT_PATH.stat().st_size / (1024 * 1024)
    raw_mb = len(raw_json_bytes) / (1024 * 1024)
    print(f"[OK] Saved {len(ordered_chapters)} chapters ({total_verses} verses) -> {OUT_PATH.relative_to(REPO_ROOT)}")
    print(f"[OK] Size: {gz_mb:.2f} MB gzipped (from {raw_mb:.2f} MB JSON)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

#!/usr/bin/env python3
"""Phase 1 only: reproducible reservoir samples of actual enwiktionary data.
No full-language completeness claim; no production packaging or publication.
"""
import argparse
import collections
import gzip
import hashlib
import json
import math
import os
import platform
import random
import re
import resource
import shutil
import sqlite3
import subprocess
import sys
import time
import unicodedata
import urllib.request
import urllib.parse
from html.parser import HTMLParser
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "native/etl/scripts"))
from etl_pipeline import run_pipeline, digest
from stage_native_packs import build_catalog
from wiktextract_records import pack_code, iter_entries, clean_entry
from package_native_catalog import validate_catalog
import zstandard as zstd

CODES = ("en", "bn", "ar", "zh", "th")
PAGE = "https://kaikki.org/dictionary/rawdata.html"
LICENSE = "Wiktionary contributors, CC BY-SA/GFDL; https://en.wiktionary.org/wiki/Wiktionary:Copyrights"
def write_json(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

class Links(HTMLParser):
    def __init__(self):
        super().__init__()
        self.links = []
    def handle_starttag(self, tag, attrs):
        if tag == "a":
            self.links.append(dict(attrs).get("href", ""))

def acquire(raw, evidence):
    with urllib.request.urlopen(PAGE, timeout=60) as response:
        html = response.read().decode("utf-8")
    links = Links()
    links.feed(html)
    urls = [urllib.parse.urljoin(PAGE, h) for h in links.links if h.endswith(".jsonl.gz")]
    urls = [u for u in urls if urllib.parse.urlparse(u).hostname == "kaikki.org"]
    if not urls:
        raise RuntimeError("No raw Wiktextract gzip link available")
    url = urls[0]
    dates = re.findall(r"dump dated\s+(\d{4}-\d{2}-\d{2})", re.sub(r"<[^>]+>", "", html))
    metadata = {"upstream_page": PAGE, "url": url, "snapshot_date": dates[0] if dates else "",
                "license": LICENSE, "retrieved_at_utc": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())}
    write_json(evidence / "upstream.json", metadata)
    subprocess.run(["curl", "--fail", "--location", "--retry", "3", "--connect-timeout", "30",
                    "--max-time", "2700", "--output", str(raw), url], check=True)
    metadata["raw_bytes"] = raw.stat().st_size
    metadata["raw_sha256"] = digest(raw)
    write_json(evidence / "upstream.json", metadata)
    return metadata

def sample(raw, output, count, seed, arabic_count):
    # Uniform reservoir across the entire stream, not just first N records.
    reservoirs = {code: [] for code in CODES}
    counts = collections.Counter()
    limits = {code: count for code in CODES}
    limits['ar'] = arabic_count
    rng = {code: random.Random(f'{seed}:{code}') for code in CODES}
    with gzip.open(raw, "rb") as stream:
        for number, line in enumerate(stream, 1):
            obj = json.loads(line)
            code = pack_code(obj.get("lang_code"))
            if code not in reservoirs:
                continue
            if not obj.get("word"):
                continue
            counts[code] += 1
            buf = reservoirs[code]
            if len(buf) < limits[code]:
                buf.append(line)
            else:
                pos = rng[code].randrange(counts[code])
                if pos < limits[code]:
                    buf[pos] = line
            if number % 1000000 == 0:
                print("sample stream", number, dict(counts), flush=True)
    with output.open("wb") as out:
        for code in CODES:
            for line in reservoirs[code]:
                out.write(line.rstrip(b"\r\n") + b"\n")
    return {"method": "uniform record reservoir per language over complete source stream",
            "seed": seed, "target_records": limits, "source_records": dict(counts),
            "sampled_records": {code: len(reservoirs[code]) for code in CODES},
            "raw_senses": {code: sum(len(json.loads(row).get("senses", [])) for row in reservoirs[code])
                           for code in CODES},
            "sample_sha256": digest(output)}

def stats(values):
    v = sorted(values)
    return {"n": len(v), **{f"p{p}_ms": v[max(0, math.ceil(len(v)*p/100)-1)] for p in (50, 95, 99)}}

def timed(fn, repeats):
    values = []
    for i in range(repeats):
        start = time.perf_counter_ns()
        fn(i)
        values.append((time.perf_counter_ns()-start)/1e6)
    return stats(values)

def inspect_pack(path, item, out):
    code = item["language_code"]
    unpacked = out / f"lexicon_{code}.db"
    t = time.perf_counter()
    with path.open("rb") as src, unpacked.open("wb") as dst:
        zstd.ZstdDecompressor().copy_stream(src, dst)
    decompress_ms = (time.perf_counter()-t)*1000
    if digest(path) != item["sha256"] or unpacked.stat().st_size != item["uncompressed_size_bytes"]:
        raise RuntimeError("pack manifest mismatch")
    with sqlite3.connect(f"file:{unpacked}?mode=ro", uri=True) as db:
        assert db.execute("PRAGMA integrity_check").fetchone() == ("ok",)
        assert not db.execute("PRAGMA foreign_key_check").fetchall()
        rows = db.execute("SELECT id,word,definitions,part_of_speech,phonetic,synonyms,antonyms,examples,etymology FROM words").fetchall()
        ids = {r[0] for r in rows}
        assert len(ids) == len(rows) == item["word_count"]
        translated = db.execute("SELECT count(*) FROM translations").fetchone()[0]
        assert translated == item["translation_count"]
        translated_ids = {r[0] for r in db.execute("SELECT DISTINCT word_id FROM translations")}
        sources = db.execute("SELECT count(DISTINCT word_id) FROM word_sources").fetchone()[0]
        assert sources == len(rows)
        fields = ("definitions","part_of_speech","phonetic","synonyms","antonyms","examples","etymology")
        missing = collections.Counter()
        pos = collections.Counter()
        definitions = 0
        for row in rows:
            values = list(row[2:])
            for i in (0,3,4,5):
                values[i] = json.loads(values[i] or "[]")
            definitions += len(values[0])
            pos[values[1] or "<missing>"] += 1
            for field, value in zip(fields, values):
                missing[field] += not bool(value)
        missing["translations"] = len(rows)-len(translated_ids)
        try:
            index_bytes = db.execute("SELECT coalesce(sum(pgsize),0) FROM dbstat WHERE name LIKE 'words_fts_%'").fetchone()[0]
        except sqlite3.OperationalError:
            index_bytes = None
        words = [r[1] for r in rows]
        rng = random.Random(122)
        queries = rng.sample(words, min(len(words), 500))
        n = len(queries)
        def exact(i):
            word = unicodedata.normalize("NFC", queries[i])
            found = db.execute("SELECT id FROM words WHERE word_nfc=? LIMIT 1",(word,)).fetchone()
            if found is None: raise RuntimeError("exact lookup failed")
        def prefix(i):
            p = unicodedata.normalize("NFC", queries[i])[:2]
            db.execute("SELECT id FROM words WHERE word_nfc>=? AND word_nfc<? ORDER BY word_nfc LIMIT 20",(p,p+"\U0010ffff")).fetchall()
        def fts(i):
            q = '"' + queries[i].replace('"','""') + '"'
            db.execute("SELECT rowid FROM words_fts WHERE words_fts MATCH ? LIMIT 20",(q,)).fetchall()
        for i in range(min(25,n)): exact(i)
        latency = {"exact_warm": timed(exact,n), "prefix_warm": timed(prefix,n), "fts_warm": timed(fts,n)}
        def reopened(i):
            # New SQLite connection; OS filesystem cache is NOT flushed.
            with sqlite3.connect(f"file:{unpacked}?mode=ro", uri=True) as conn:
                conn.execute("SELECT id FROM words WHERE word_nfc=? LIMIT 1",(unicodedata.normalize("NFC",queries[i]),)).fetchone()
        latency["reopened_connection_not_disk_cold"] = timed(reopened,min(n,100))
    # Compression throughput on the same real database, not an application launch metric.
    recompressed = out / f"recompressed_{code}.zst"
    t = time.perf_counter()
    with unpacked.open("rb") as src, recompressed.open("wb") as dst:
        zstd.ZstdCompressor(level=19,threads=-1).copy_stream(src,dst)
    compression_ms = (time.perf_counter()-t)*1000
    with recompressed.open("rb") as f:
        with zstd.ZstdDecompressor().stream_reader(f) as reader:
            h=hashlib.sha256()
            while chunk:=reader.read(1024*1024): h.update(chunk)
    assert h.hexdigest() == digest(unpacked)
    recompressed.unlink()
    return {"entries": len(rows),"definitions_flattened": definitions,"parts_of_speech": dict(pos),
            "missing_percent": {f: round(100*missing[f]/len(rows),3) for f in (*fields,"translations")},
            "translations": translated,"source_attributed_entries": sources,
            "compressed_bytes": path.stat().st_size,"sqlite_bytes": unpacked.stat().st_size,
            "fts_shadow_table_bytes": index_bytes,"decompress_ms": decompress_ms,
            "compression_ms": compression_ms, "integrity": "PASS",
            "round_trip": "PASS", "latency": latency}

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--out", type=Path, required=True)
    p.add_argument("--raw", type=Path, required=True)
    p.add_argument("--records", type=int, default=3000)
    p.add_argument("--arabic-records", type=int, default=12000)
    p.add_argument("--minimum-entries", type=int, default=1000)
    args=p.parse_args()
    out=args.out.resolve();out.mkdir(parents=True,exist_ok=True)
    metadata=acquire(args.raw,out)
    sample_path=out/"sample.jsonl"
    sampled=sample(args.raw,sample_path,args.records,20261203,args.arabic_records)
    write_json(out/"sampling.json",sampled)
    args.raw.unlink() # do not retain entire 2.9GB source in Actions artifacts
    valid = collections.Counter()
    rejected = {code: collections.Counter() for code in CODES}
    ids = {code: set() for code in CODES}
    for entry in iter_entries(str(sample_path)):
        try:
            entry = clean_entry(entry)
        except ValueError as exc:
            rejected[entry.code][str(exc)] += 1
            continue
        valid[entry.code] += 1
        ids[entry.code].add(entry.id)
    quality = {code: {'valid_records': valid[code], 'duplicate_valid_records': valid[code]-len(ids[code]), 'rejected_by_reason': dict(rejected[code])} for code in CODES}
    write_json(out/'record_quality.json', quality)
    pack_dir=out/"packs"
    started=time.perf_counter()
    manifest=run_pipeline(str(sample_path),str(pack_dir),minimum_words=args.minimum_entries,
                          source_url=metadata["url"],source_date=metadata["snapshot_date"])
    elapsed=time.perf_counter()-started
    results={}
    for item in manifest["languages"]:
        code=item["language_code"]
        results[code]=inspect_pack(pack_dir/item["file"],item,out)
        results[code]["sample_records_minus_merged_entries"] = sampled["sampled_records"][code]-item["word_count"]
        results[code].update(quality[code])
        assert len(ids[code]) == item["word_count"], "dedup count mismatch"
    report={"environment":{"platform":platform.platform(),"python":sys.version,
                           "sqlite":sqlite3.sqlite_version,"cpu":platform.processor(),"logical_cpus":os.cpu_count(),
                           "peak_process_rss_kib_linux":resource.getrusage(resource.RUSAGE_SELF).ru_maxrss},
            "etl_seconds":elapsed,"sample":sampled,"packs":results,
            "notice":"CI-host preliminary measurements, not Moto G. Record counts are a sample, not language completeness. Raw senses vs flattened definitions differ by design."}
    write_json(out/"report.json",report)
    print(json.dumps(report,ensure_ascii=False,indent=2),flush=True)
    if set(results)!=set(CODES) or any(r["entries"]<args.minimum_entries for r in results.values()):
        raise RuntimeError("five-language sample coverage gate failed")
    catalog=build_catalog(pack_dir,out/"native_catalog",allow_partial=True)
    assert catalog["development_only"] and not catalog["coverage_gate_passed"]
    validate_catalog(out/"native_catalog", allow_development=True)
    try:
        validate_catalog(out/"native_catalog", allow_development=False)
    except ValueError as exc:
        print("Production eligibility rejected as expected:", exc, flush=True)
    else:
        raise RuntimeError("Partial catalog incorrectly accepted for production")

if __name__ == "__main__": main()

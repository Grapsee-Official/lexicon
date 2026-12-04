#!/usr/bin/env python3
"""Bounded compositional RBMT proof, not a general translator.
Finite lexical/inflection tables, grammar analysis, a semantic frame and generation.
Unsupported or multiply analysed inputs abstain; no source-word copying fallback.
"""
import argparse
import csv
import json
import re
import unicodedata as ud
from dataclasses import asdict, dataclass
from pathlib import Path

PAIRS = {("es","pt"), ("pt","es"), ("en","bn"), ("bn","en")}
SUBJECTS = ("i","he","she","we","they")
PRONOUNS = {
    "en": ("i","he","she","we","they"), "es": ("yo","él","ella","nosotros","ellos"),
    "pt": ("eu","ele","ela","nós","eles"), "bn": ("আমি","সে","সে","আমরা","তারা"),
}
# Four conjugation classes per verb: first singular, third singular, first plural, third plural.
PERSON = {"i":0,"he":1,"she":1,"we":2,"they":3}
# Three finite tense paradigms per lemma; explicitly bounded, no guessing.
TABLE = {
 "es": {
   "eat":("como come comemos comen","comí comió comimos comieron","comeré comerá comeremos comerán"),
   "read":("leo lee leemos leen","leí leyó leímos leyeron","leeré leerá leeremos leerán"),
   "buy":("compro compra compramos compran","compré compró compramos compraron","compraré comprará compraremos comprarán"),
   "see":("veo ve vemos ven","vi vio vimos vieron","veré verá veremos verán")},
 "pt": {
   "eat":("como come comemos comem","comi comeu comemos comeram","comerei comerá comeremos comerão"),
   "read":("leio lê lemos leem","li leu lemos leram","lerei lerá leremos lerão"),
   "buy":("compro compra compramos compram","comprei comprou compramos compraram","comprarei comprará compraremos comprarão"),
   "see":("vejo vê vemos veem","vi viu vimos viram","verei verá veremos verão")},
 "bn": {
   "eat":("খাই খায় খাই খায়","খেলাম খেল খেলাম খেল","খাব খাবে খাব খাবে"),
   "read":("পড়ি পড়ে পড়ি পড়ে","পড়লাম পড়ল পড়লাম পড়ল","পড়ব পড়বে পড়ব পড়বে"),
   "buy":("কিনি কেনে কিনি কেনে","কিনলাম কিনল কিনলাম কিনল","কিনব কিনবে কিনব কিনবে"),
   "see":("দেখি দেখে দেখি দেখে","দেখলাম দেখল দেখলাম দেখল","দেখব দেখবে দেখব দেখবে")},
}
ENGLISH = {"eat":("eat","eats","ate"),"read":("read","reads","read"),
           "buy":("buy","buys","bought"),"see":("see","sees","saw")}
TENSES=("present","past","future")
# Concept identifiers, not word-for-word output: noun gender and countability are language specific.
NOUNS = {
 "bread": {"en":"bread","es":"pan","pt":"pão","bn":"রুটি","gender":("m","m"),"count":False},
 "rice":  {"en":"rice","es":"arroz","pt":"arroz","bn":"ভাত","gender":("m","m"),"count":False},
 "food":  {"en":"food","es":"comida","pt":"comida","bn":"খাবার","gender":("f","f"),"count":False},
 "book":  {"en":"book","es":"libro","pt":"livro","bn":"বই","gender":("m","m"),"count":True},
 "letter":{"en":"letter","es":"carta","pt":"carta","bn":"চিঠি","gender":("f","f"),"count":True},
 "house": {"en":"house","es":"casa","pt":"casa","bn":"বাড়ি","gender":("f","f"),"count":True},
 "flower":{"en":"flower","es":"flor","pt":"flor","bn":"ফুল","gender":("f","f"),"count":True},
}
IDIOMS = {
 ("es","pt"): {"tengo hambre":"Estou com fome."},
 ("pt","es"): {"estou com fome":"Tengo hambre."},
 ("en","bn"): {"it is raining cats and dogs":"মুষলধারে বৃষ্টি হচ্ছে।"},
 ("bn","en"): {"মুষলধারে বৃষ্টি হচ্ছে":"It is raining cats and dogs."},
}

def nfc(x):
    return ud.normalize("NFC", x)
def words(text):
    return tuple(nfc(text).casefold().split())
def tokenize(text):
    text=nfc(text.strip())
    if not text or len(text)>512 or any(c in text for c in "?!¿¡"):
        return None
    return words(text.rstrip(".।"))

@dataclass(frozen=True)
class Frame:
    subject: str
    verb: str
    object: str
    determiner: str
    tense: str
    negated: bool

def noun_phrase(lang, concept, det):
    row=NOUNS[concept]; noun=row[lang]
    if det != "bare" and not row["count"]:
        return None  # explicit restriction of this grammar
    if det=="bare" and row["count"]:
        return None  # count singular must have explicit determiner in this POC
    if det=="bare": return words(noun)
    if lang=="en": return words(("the" if det=="def" else "a")+" "+noun)
    if lang=="bn": return words(noun+"টি" if det=="def" else "একটি "+noun)
    gender=row["gender"][0 if lang=="es" else 1]
    if lang=="es": article=("el" if gender=="m" else "la") if det=="def" else ("un" if gender=="m" else "una")
    else: article=("o" if gender=="m" else "a") if det=="def" else ("um" if gender=="m" else "uma")
    return words(article+" "+noun)

def verb_phrase(lang, lemma, subject, tense, neg):
    if lang=="en":
        root,third,past=ENGLISH[lemma]
        if tense=="future": return ("will",)+( ("not",) if neg else () )+(root,)
        if neg:
            aux="did" if tense=="past" else "does" if PERSON[subject]==1 else "do"
            return (aux,"not",root)
        return (past if tense=="past" else third if PERSON[subject]==1 else root,)
    inflected=words(TABLE[lang][lemma][TENSES.index(tense)])[PERSON[subject]]
    if lang=="bn":
        if neg and tense=="past": return None # Bengali negative perfect morphology not covered
        return (inflected,"না") if neg else (inflected,)
    negative="no" if lang=="es" else "não"
    return (negative,inflected) if neg else (inflected,)

def parse(lang, tokens):
    if not tokens: return [],[]
    warnings=[]
    subjects=[s for s,p in zip(SUBJECTS,PRONOUNS[lang]) if words(p)==tokens[:1]]
    if lang=="bn" and len(subjects)==2:
        # Bengali third-person pronoun does not encode gender. Refuse to invent it.
        return [],["ambiguous Bengali third-person singular gender"]
    matches=set()
    for subject in subjects:
        for lemma in ENGLISH:
            for tense in TENSES:
                for neg in (False,True):
                    vp=verb_phrase(lang,lemma,subject,tense,neg)
                    if vp is None: continue
                    remaining=tokens[1:]
                    if lang=="bn":
                        if remaining[-len(vp):]!=vp: continue
                        np=remaining[:-len(vp)]
                    else:
                        if remaining[:len(vp)]!=vp: continue
                        np=remaining[len(vp):]
                    for concept in NOUNS:
                        for det in ("bare","def","indef"):
                            if noun_phrase(lang,concept,det)==np:
                                matches.add(Frame(subject,lemma,concept,det,tense,neg))
    return list(matches),warnings

def generate(lang, frame):
    p=words(PRONOUNS[lang][SUBJECTS.index(frame.subject)])
    vp=verb_phrase(lang,frame.verb,frame.subject,frame.tense,frame.negated)
    np=noun_phrase(lang,frame.object,frame.determiner)
    if vp is None or np is None: return None
    tokens=p+np+vp if lang=="bn" else p+vp+np
    sentence=" ".join(tokens)
    return nfc(sentence+"।" if lang=="bn" else sentence[0].upper()+sentence[1:]+".")

def translate(source,target,text):
    if (source,target) not in PAIRS: raise ValueError("unsupported pair")
    tokens=tokenize(text)
    if not tokens: return {"status":"unsupported","reason":"unsupported punctuation, empty or overlong input"}
    phrase=" ".join(tokens)
    if phrase in IDIOMS[(source,target)]:
        return {"status":"phrase_rule","output":nfc(IDIOMS[(source,target)][phrase])}
    frames,warnings=parse(source,tokens)
    if len(frames)!=1:
        return {"status":"unsupported","reason":warnings[0] if warnings else
                ("ambiguous morphological analyses" if frames else "outside lexical/grammar coverage")}
    output=generate(target,frames[0])
    if output is None: return {"status":"unsupported","reason":"target generation unavailable"}
    return {"status":"structural","output":output,"frame":asdict(frames[0])}

def evaluate(fixtures,out):
    out.mkdir(parents=True,exist_ok=True)
    cases=json.loads(fixtures.read_text(encoding="utf-8"))
    results=[]
    for case in cases:
        got=translate(case["source"],case["target"],case["input"])
        passed=got["status"]==case["expected_status"] and (
            "expected" not in case or nfc(got.get("output",""))==nfc(case["expected"]))
        results.append({**case,"result":got,"mechanical_assertion_passed":passed})
    summary={"cases":len(results),"mechanical_passed":sum(r["mechanical_assertion_passed"] for r in results),
             "structural_outputs":sum(r["result"]["status"]=="structural" for r in results),
             "phrase_rule_outputs":sum(r["result"]["status"]=="phrase_rule" for r in results),
             "abstentions":sum(r["result"]["status"]=="unsupported" for r in results),
             "human_quality":"UNKNOWN","note":"Authored fixtures check transfer mechanics and explicit abstention, not independent linguistic accuracy."}
    (out/"translation_results.json").write_text(json.dumps({"summary":summary,"cases":results},ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    with (out/"human_review.csv").open("w",encoding="utf-8-sig",newline="") as f:
        fields=["id","source","target","input","reference","output","status","reviewer","adequacy_1_to_5","grammar_1_to_5","naturalness_1_to_5","tense_agreement","negation","notes"]
        writer=csv.DictWriter(f,fieldnames=fields);writer.writeheader()
        for r in results:
            writer.writerow({"id":r["id"],"source":r["source"],"target":r["target"],"input":r["input"],
                             "reference":r.get("expected",""),"output":r["result"].get("output",""),
                             "status":r["result"]["status"]})
    print(json.dumps(summary,ensure_ascii=False))
    for r in results:
        if not r["mechanical_assertion_passed"]: print("FAIL",r["id"],r["result"])
    return 0 if summary["cases"]==summary["mechanical_passed"] else 1

if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--fixtures",type=Path,default=Path(__file__).with_name("translation_cases.json"))
    p.add_argument("--out",type=Path,required=True);args=p.parse_args()
    raise SystemExit(evaluate(args.fixtures,args.out))

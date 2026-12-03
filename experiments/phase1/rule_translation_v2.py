#!/usr/bin/env python3
"""Compositional grammar extension of v1. No ML, network, or word-copy fallback.
Scope: bounded finite morphology for intransitives and present-state predicates,
explicit tense markers and yes/no questions. Source ambiguity abstains.
"""
from dataclasses import dataclass
from functools import lru_cache
from rule_translation import (translate as v1, nfc, words, PAIRS, PRONOUNS,
                              SUBJECTS, PERSON, TENSES)
# Explicit pronouns. Gender-neutral Bengali 'সে' is intentionally ambiguous
# when mapped to he/she; no default gender is fabricated.
PRONS = {lang: dict(zip(SUBJECTS, forms)) for lang, forms in PRONOUNS.items()}
# Four persons used by v1: I, he/she, we, they. A second-person system needs
# explicit register mapping; it is still outside this experiment.
VERBS = {
 "sleep": {
   "en":("sleep","sleeps","slept"),
   "es":("duermo duerme dormimos duermen","dormí durmió dormimos durmieron","dormiré dormirá dormiremos dormirán"),
   "pt":("durmo dorme dormimos dormem","dormi dormiu dormimos dormiram","dormirei dormirá dormiremos dormirão"),
   "bn":("ঘুমাই ঘুমায় ঘুমাই ঘুমায়","ঘুমালাম ঘুমাল ঘুমালাম ঘুমাল","ঘুমাব ঘুমাবে ঘুমাব ঘুমাবে")},
 "work": {
   "en":("work","works","worked"),
   "es":("trabajo trabaja trabajamos trabajan","trabajé trabajó trabajamos trabajaron","trabajaré trabajará trabajaremos trabajarán"),
   "pt":("trabalho trabalha trabalhamos trabalham","trabalhei trabalhou trabalhamos trabalharam","trabalharei trabalhará trabalharemos trabalharão"),
   "bn":("কাজ করি|কাজ করে|কাজ করি|কাজ করে","কাজ করলাম|কাজ করল|কাজ করলাম|কাজ করল","কাজ করব|কাজ করবে|কাজ করব|কাজ করবে")},
 "come": {
   "en":("come","comes","came"),
   "es":("vengo viene venimos vienen","vine vino vinimos vinieron","vendré vendrá vendremos vendrán"),
   "pt":("venho vem vimos vêm","vim veio viemos vieram","virei virá viremos virão"),
   "bn":("আসি আসে আসি আসে","এলাম এল এলাম এল","আসব আসবে আসব আসবে")},
 "go": {
   "en":("go","goes","went"),
   "es":("voy va vamos van","fui fue fuimos fueron","iré irá iremos irán"),
   "pt":("vou vai vamos vão","fui foi fomos foram","irei irá iremos irão"),
   "bn":("যাই যায় যাই যায়","গেলাম গেল গেলাম গেল","যাব যাবে যাব যাবে")},
 "run": {
   "en":("run","runs","ran"),
   "es":("corro corre corremos corren","corrí corrió corrimos corrieron","correré correrá correremos correrán"),
   "pt":("corro corre corremos correm","corri correu corremos correram","correrei correrá correremos correrão"),
   "bn":("দৌড়াই দৌড়ায় দৌড়াই দৌড়ায়","দৌড়ালাম দৌড়াল দৌড়ালাম দৌড়াল","দৌড়াব দৌড়াবে দৌড়াব দৌড়াবে")},
 "swim": {
   "en":("swim","swims","swam"),
   "es":("nado nada nadamos nadan","nadé nadó nadamos nadaron","nadaré nadará nadaremos nadarán"),
   "pt":("nado nada nadamos nadam","nadei nadou nadamos nadaram","nadarei nadará nadaremos nadarão"),
   "bn":("সাঁতার কাটি|সাঁতার কাটে|সাঁতার কাটি|সাঁতার কাটে","সাঁতার কাটলাম|সাঁতার কাটল|সাঁতার কাটলাম|সাঁতার কাটল","সাঁতার কাটব|সাঁতার কাটবে|সাঁতার কাটব|সাঁতার কাটবে")},
 "smile": {
   "en":("smile","smiles","smiled"),
   "es":("sonrío sonríe sonreímos sonríen","sonreí sonrió sonreímos sonrieron","sonreiré sonreirá sonreiremos sonreirán"),
   "pt":("sorrio sorri sorrimos sorriem","sorri sorriu sorrimos sorriram","sorrirei sorrirá sorriremos sorrirão"),
   "bn":("হাসি হাসে হাসি হাসে","হাসলাম হাসল হাসলাম হাসল","হাসব হাসবে হাসব হাসবে")},
}
# Gender/number agreement on temporary-state adjectives. First person and 'we'
# do not encode gender in EN/BN: use invariant adjectives or abstain if target
# Romance generation would otherwise choose an unjustified gender.
STATES={
 "happy":{"en":"happy","bn":"খুশি","es":("feliz","feliz","felices","felices"),"pt":("feliz","feliz","felizes","felizes")},
 "sad":{"en":"sad","bn":"দুঃখিত","es":("triste","triste","tristes","tristes"),"pt":("triste","triste","tristes","tristes")},
 "tired":{"en":"tired","bn":"ক্লান্ত","es":("cansado","cansada","cansados","cansadas"),"pt":("cansado","cansada","cansados","cansadas")},
 "sick":{"en":"sick","bn":"অসুস্থ","es":("enfermo","enferma","enfermos","enfermas"),"pt":("doente","doente","doentes","doentes")},
 "ready":{"en":"ready","bn":"প্রস্তুত","es":("listo","lista","listos","listas"),"pt":("pronto","pronta","prontos","prontas")},
 "here":{"en":"here","bn":"এখানে","es":("aquí",)*4,"pt":("aqui",)*4},
}
TIME={"today":{"en":"today","es":"hoy","pt":"hoje","bn":"আজ"},
      "yesterday":{"en":"yesterday","es":"ayer","pt":"ontem","bn":"গতকাল"},
      "tomorrow":{"en":"tomorrow","es":"mañana","pt":"amanhã","bn":"আগামীকাল"}}
TENSE_FOR_TIME={"yesterday":"past","tomorrow":"future","today":"present"}
COPULA={"es":"estoy está estamos están","pt":"estou está estamos estão"}
@dataclass(frozen=True)
class Frame:
    subject:str
    predicate:str
    kind:str
    tense:str
    negative:bool=False
    question:bool=False
    time:str=""
    gender:str=""

def verb_form(lang,lemma,subject,tense,negative):
    person=PERSON[subject]
    if lang=="en":
        root,third,past=VERBS[lemma][lang]
        if tense=="future":return ("will",)+(("not",) if negative else ())+(root,)
        if negative:return ("did" if tense=="past" else "does" if person==1 else "do","not",root)
        return (past if tense=="past" else third if person==1 else root,)
    forms=VERBS[lemma][lang][TENSES.index(tense)]
    inflected=words((forms.split("|") if "|" in forms else forms.split())[person])
    if lang=="bn":
        if negative and tense=="past":return None
        return inflected+(("না",) if negative else ())
    return ((("no" if lang=="es" else "não"),) if negative else ())+inflected

def state_form(lang,frame):
    p=PERSON[frame.subject]; r=STATES[frame.predicate][lang]
    if lang=="en":return (("am","is","are","are")[p],)+(("not",) if frame.negative else ())+(r,)
    if lang=="bn":return (r,)+(("নই" if frame.subject=="i" else "নয়",) if frame.negative else ())
    g=frame.gender or ("m" if frame.subject in ("he","they") else "f" if frame.subject=="she" else "")
    plural=frame.subject in ("we","they")
    a,b=r[2:4] if plural else r[:2]
    if not g and a!=b:return None
    adjective=b if g=="f" else a
    return ((("no" if lang=="es" else "não"),) if frame.negative else ())+ (COPULA[lang].split()[p],adjective)

def tokens(lang,frame):
    pron=words(PRONS[lang][frame.subject])
    if frame.kind=="verb":
        vp=verb_form(lang,frame.predicate,frame.subject,frame.tense,frame.negative)
    else:vp=state_form(lang,frame)
    if vp is None:return None
    time=words(TIME[frame.time][lang]) if frame.time else ()
    if frame.question:
        if lang=="en":
            if frame.kind=="state":out=vp[:1]+pron+vp[1:]
            elif frame.tense=="future":out=("will",)+pron+vp[1:]
            else:
                aux="did" if frame.tense=="past" else "does" if PERSON[frame.subject]==1 else "do"
                out=(aux,)+pron+(("not",) if frame.negative else ())+(VERBS[frame.predicate]["en"][0],)
            return out+time
        if lang=="bn":return pron+("কি",)+time+vp
        # Romance explicit-subject interrogatives use intonation/punctuation.
        return pron+vp+time
    if lang=="bn":return pron+time+vp
    return pron+vp+time

def rendered(lang,frame):
    seq=tokens(lang,frame)
    if seq is None:return None
    text=" ".join("I" if lang=="en" and token=="i" else token for token in seq)
    if lang=="bn":return nfc(text+("?" if frame.question else "।"))
    return nfc(("¿" if lang=="es" and frame.question else "")+text[0].upper()+text[1:]+("?" if frame.question else "."))

@lru_cache(maxsize=4)
def grammar_index(lang):
    # Index of *composed grammatical forms* with retained features, not
    # hard-coded bilingual sentence pairs. Multiple analyses are preserved.
    result={}
    def add(frame):
        seq=tokens(lang,frame)
        if seq is not None:result.setdefault((seq,frame.question),set()).add(frame)
    for s in SUBJECTS:
      for verb in VERBS:
        for tense in TENSES:
          for negative in (False,True):
            for question in (False,True):
              for time in ("",*TIME):
                if time and TENSE_FOR_TIME[time]!=tense:continue
                add(Frame(s,verb,"verb",tense,negative,question,time))
      for state in STATES:
        genders=("m","f") if lang in ("es","pt") and s in ("i","we") else ("",)
        for gender in genders:
          for negative in (False,True):
            # Bengali first/plural negative copula distinctions are out of
            # scope except I/he/she; do not generalize the negation blindly.
            if negative and lang=="bn" and s in ("we","they"):continue
            for question in (False,True):
              for time in ("","today"):
                add(Frame(s,state,"state","present",negative,question,time,gender))
    return result

def translate(source,target,text):
    if (source,target) not in PAIRS:raise ValueError("unsupported pair")
    old=v1(source,target,text)
    if old["status"]!="unsupported":return {**old,"grammar":"v1"}
    normalized=nfc(text.strip())
    if not normalized or len(normalized)>512:return old
    question=normalized.endswith("?")
    if "?" in normalized.rstrip("?") or "!" in normalized or "¡" in normalized:return old
    seq=words(normalized.removeprefix("¿").rstrip(".।?"))
    candidates=grammar_index(source).get((seq,question),set())
    if not candidates:return old
    if source=="bn" and any(x.subject in ("he","she") for x in candidates):
        return {"status":"unsupported","reason":"Bengali singular gender unspecified"}
    if target=="bn" and any(x.kind=="state" and x.negative and x.subject in ("we","they") for x in candidates):
        return {"status":"unsupported","reason":"plural Bengali negative copula not covered"}
    # Require the same tense/semantics across analyses. Gender variants
    # only collapse if target surface and other semantic features agree.
    semantics={(x.subject,x.predicate,x.kind,x.tense,x.negative,x.question,x.time) for x in candidates}
    outputs={rendered(target,x) for x in candidates}
    if len(semantics)!=1 or len(outputs)!=1 or None in outputs:
        return {"status":"unsupported","reason":"ambiguous source or target agreement unavailable"}
    return {"status":"structural","output":next(iter(outputs)),"grammar":"v2","frame":dict(zip(("subject","predicate","kind","tense","negated","question","time"),next(iter(semantics))))}

"""Bounded progressive and explicit nominal-subject transfer, four directions.

Retains v1-v3 results. No learned tagger, retrieval, corpus fitting or source-word
copying. Progressive forms and nominal subjects are explicit grammatical features.
Brazilian Portuguese estar + gerund is the supported progressive variant.
Bengali genderless pronouns remain ambiguous; explicit lexical subjects resolve it.
"""
from dataclasses import dataclass,asdict
from functools import lru_cache
from rule_translation import nfc,words,PAIRS,PERSON,SUBJECTS,PRONOUNS
import rule_translation_v3 as v3
from rule_translation_v2 import TIME
# Each subject carries a grammatical agreement class; actual noun is preserved.
# Definite forms only; no inference of gender from a proper name.
SUB={
 "boy":("he","the boy","el niño","o menino","ছেলেটি"),
 "girl":("she","the girl","la niña","a menina","মেয়েটি"),
 "man":("he","the man","el hombre","o homem","লোকটি"),
 "woman":("she","the woman","la mujer","a mulher","মহিলাটি"),
 "boys":("they","the boys","los niños","os meninos","ছেলেরা"),
 "girls":("they","the girls","las niñas","as meninas","মেয়েরা"),
 "men":("they","the men","los hombres","os homens","পুরুষেরা"),
 "women":("they","the women","las mujeres","as mulheres","মহিলারা"),
}
LANG=("en","es","pt","bn")
PRESENT_BE={"en":("am","is","are","are"),"es":("estoy","está","estamos","están"),"pt":("estou","está","estamos","estão")}
# English gerund, Spanish gerund, Portuguese gerund, Bengali four person forms.
PROG={
 "eat":("eating","comiendo","comendo","খাচ্ছি|খাচ্ছে|খাচ্ছি|খাচ্ছে"),
 "read":("reading","leyendo","lendo","পড়ছি|পড়ছে|পড়ছি|পড়ছে"),
 "buy":("buying","comprando","comprando","কিনছি|কিনছে|কিনছি|কিনছে"),
 "see":("seeing","viendo","vendo","দেখছি|দেখছে|দেখছি|দেখছে"),
 "write":("writing","escribiendo","escrevendo","লিখছি|লিখছে|লিখছি|লিখছে"),
 "drink":("drinking","bebiendo","bebendo","পান করছি|পান করছে|পান করছি|পান করছে"),
 "open":("opening","abriendo","abrindo","খুলছি|খুলছে|খুলছি|খুলছে"),
 "close":("closing","cerrando","fechando","বন্ধ করছি|বন্ধ করছে|বন্ধ করছি|বন্ধ করছে"),
 "sleep":("sleeping","durmiendo","dormindo","ঘুমাচ্ছি|ঘুমাচ্ছে|ঘুমাচ্ছি|ঘুমাচ্ছে"),
 "work":("working","trabajando","trabalhando","কাজ করছি|কাজ করছে|কাজ করছি|কাজ করছে"),
 "come":("coming","viniendo","vindo","আসছি|আসছে|আসছি|আসছে"),
 "go":("going","yendo","indo","যাচ্ছি|যাচ্ছে|যাচ্ছি|যাচ্ছে"),
 "run":("running","corriendo","correndo","দৌড়াচ্ছি|দৌড়াচ্ছে|দৌড়াচ্ছি|দৌড়াচ্ছে"),
 "swim":("swimming","nadando","nadando","সাঁতার কাটছি|সাঁতার কাটছে|সাঁতার কাটছি|সাঁতার কাটছে"),
}
# English 'seeing' often has a meeting/dating sense, do not extend that lemma.
PROG.pop("see")
INTRANSITIVE=set(PROG)-set(v3.V)
CONTRACTIONS={**v3.CONTRACTIONS,"i'm":("i","am"),"he's":("he","is"),"she's":("she","is"),"we're":("we","are"),"they're":("they","are"),"isn't":("is","not"),"aren't":("are","not")}
@dataclass(frozen=True)
class Clause:
    subject:str
    nominal:str
    verb:str
    object:v3.Object|None
    negative:bool
    question:bool

def subject_tokens(lang,subject,nominal):
    if nominal:return words(SUB[nominal][1+LANG.index(lang)])
    return v3.pron(lang,subject)

def vp(lang,f):
    row=PROG[f.verb];p=PERSON[f.subject]
    if lang=="bn":
        return words(row[3].split("|")[p])+(("না",) if f.negative else ())
    ger=words(row[LANG.index(lang)])
    be=(PRESENT_BE[lang][p],)
    if lang=="en":return be+(("not",) if f.negative else ())+ger
    return (("no" if lang=="es" else "não",) if f.negative else ())+be+ger

def surface(lang,f):
    subj=subject_tokens(lang,f.subject,f.nominal);v=vp(lang,f)
    obj=v3.np(lang,f.object) if f.object else ()
    if obj is None:return None
    if lang=="bn":return subj+(("কি",) if f.question else ())+obj+v
    if lang=="en" and f.question:return v[:1]+subj+v[1:]+obj
    return subj+v+obj

@lru_cache(maxsize=4)
def patterns(lang):
    result=[]
    subjects=[(s,"") for s in SUBJECTS]+[(v[0],k) for k,v in SUB.items()]
    for s,n in subjects:
      for verb in PROG:
       for neg in (False,True):
        for q in (False,True):
         f=Clause(s,n,verb,None,neg,q)
         tokens=surface(lang,f)
         if lang=="bn":
            tail=vp(lang,f);prefix=tokens[:-len(tail)]
         else:prefix=tokens;tail=()
         result.append((prefix,tail,f))
    return result

def parse_progressive(lang,tokens,question):
    matches=set()
    for pre,suf,f in patterns(lang):
        if f.question!=question or tokens[:len(pre)]!=pre or (suf and tokens[-len(suf):]!=suf):continue
        obj=tokens[len(pre):(-len(suf) if suf else None)]
        if f.verb in INTRANSITIVE:
            if not obj:matches.add(f)
        else:
            for noun in v3.noun_index(lang).get(obj,()):
                if noun.noun in v3.ALLOWED[f.verb]:
                    matches.add(Clause(f.subject,f.nominal,f.verb,noun,f.negative,f.question))
    return matches

def finish(lang,tokens,q):
    text=" ".join("I" if lang=="en" and t=="i" else t for t in tokens)
    if lang=="bn":return nfc(text+("?" if q else "।"))
    return nfc(("¿" if lang=="es" and q else "")+text[0].upper()+text[1:]+("?" if q else "."))

def nominal_transitive(source,target,tokens,q):
    # Replace only the parsed subject slot by its agreement-class pronoun
    # for v3 analysis. Render with the original lexical subject, not a pronoun.
    candidates=set()
    for key,data in SUB.items():
        subj=data[0];np=subject_tokens(source,subj,key)
        # English interrogative auxiliary comes before the subject; all other
        # supported forms have a subject at the beginning. Temporal-leading
        # nominal sentences are not part of this extension.
        offset=1 if source=="en" and q else 0
        if tokens[offset:offset+len(np)]!=np:continue
        substituted=tokens[:offset]+v3.pron(source,subj)+tokens[offset+len(np):]
        for f in v3.parse(source,substituted,q):
            if f.subject==subj:candidates.add((key,f))
    if len(candidates)!=1:return None
    key,f=next(iter(candidates))
    verb=v3.vp(target,f.verb,f.subject,f.tense,f.negative,f.question)
    obj=v3.np(target,f.object)
    if verb is None or obj is None:return None
    subj=subject_tokens(target,f.subject,key)
    time=words(TIME[f.time][target]) if f.time else ()
    if target=="bn":seq=subj+(("কি",) if q else ())+time+obj+verb
    elif target=="en" and q:seq=verb[:1]+subj+verb[1:]+obj+time
    else:seq=subj+verb+obj+time
    return {"status":"structural","grammar":"v4-nominal","output":finish(target,seq,q),"frame":{**asdict(f),"nominal_subject":key}}

def translate(source,target,text):
    if (source,target) not in PAIRS:raise ValueError("unsupported pair")
    old=v3.translate(source,target,text)
    if old["status"]!="unsupported":return old
    text=nfc(text.strip())
    if not text or len(text)>512:return old
    q=text.endswith("?")
    clean=text.removeprefix("¿").rstrip(".।?")
    if any(c in clean for c in "?!¿¡,;:।."):return old
    tokens=words(clean.replace("’","'"))
    if source=="en":tokens=tuple(t for x in tokens for t in CONTRACTIONS.get(x,(x,)))
    frames=parse_progressive(source,tokens,q)
    if len(frames)==1:
        f=next(iter(frames));seq=surface(target,f)
        if seq is not None:return {"status":"structural","grammar":"v4-progressive","output":finish(target,seq,q),"frame":asdict(f)}
    if len(frames)>1:return {"status":"unsupported","reason":"ambiguous progressive analysis"}
    return nominal_transitive(source,target,tokens,q) or old

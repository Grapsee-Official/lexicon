"""Phase 1 bounded, compositional transitive transfer.

No learned models, retrieval of sentence pairs, word-copy fallback or adaptation
to the held-out corpus. English contractions are expanded; the source grammar
extracts subject, finite tense, polarity, object agreement, time and question.
Bengali singular gender and unspecified second-person register abstain.
"""
from dataclasses import dataclass
from functools import lru_cache
from rule_translation import nfc, words, PAIRS, SUBJECTS, PERSON, PRONOUNS, TENSES
from rule_translation_v2 import translate as v2, TIME, TENSE_FOR_TIME

# Explicit inflection paradigms, not source/target sentence pairs.
V={
"eat":(("eat","eats","ate"),("como come comemos comen","comí comió comimos comieron","comeré comerá comeremos comerán"),("como come comemos comem","comi comeu comemos comeram","comerei comerá comeremos comerão"),("খাই|খায়|খাই|খায়","খেলাম|খেল|খেলাম|খেল","খাব|খাবে|খাব|খাবে")),
"read":(("read","reads","read"),("leo lee leemos leen","leí leyó leímos leyeron","leeré leerá leeremos leerán"),("leio lê lemos leem","li leu lemos leram","lerei lerá leremos lerão"),("পড়ি|পড়ে|পড়ি|পড়ে","পড়লাম|পড়ল|পড়লাম|পড়ল","পড়ব|পড়বে|পড়ব|পড়বে")),
"buy":(("buy","buys","bought"),("compro compra compramos compran","compré compró compramos compraron","compraré comprará compraremos comprarán"),("compro compra compramos compram","comprei comprou compramos compraram","comprarei comprará compraremos comprarão"),("কিনি|কেনে|কিনি|কেনে","কিনলাম|কিনল|কিনলাম|কিনল","কিনব|কিনবে|কিনব|কিনবে")),
"see":(("see","sees","saw"),("veo ve vemos ven","vi vio vimos vieron","veré verá veremos verán"),("vejo vê vemos veem","vi viu vimos viram","verei verá veremos verão"),("দেখি|দেখে|দেখি|দেখে","দেখলাম|দেখল|দেখলাম|দেখল","দেখব|দেখবে|দেখব|দেখবে")),
"write":(("write","writes","wrote"),("escribo escribe escribimos escriben","escribí escribió escribimos escribieron","escribiré escribirá escribiremos escribirán"),("escrevo escreve escrevemos escrevem","escrevi escreveu escrevemos escreveram","escreverei escreverá escreveremos escreverão"),("লিখি|লেখে|লিখি|লেখে","লিখলাম|লিখল|লিখলাম|লিখল","লিখব|লিখবে|লিখব|লিখবে")),
"drink":(("drink","drinks","drank"),("bebo bebe bebemos beben","bebí bebió bebimos bebieron","beberé beberá beberemos beberán"),("bebo bebe bebemos bebem","bebi bebeu bebemos beberam","beberei beberá beberemos beberão"),("পান করি|পান করে|পান করি|পান করে","পান করলাম|পান করল|পান করলাম|পান করল","পান করব|পান করবে|পান করব|পান করবে")),
"open":(("open","opens","opened"),("abro abre abrimos abren","abrí abrió abrimos abrieron","abriré abrirá abriremos abrirán"),("abro abre abrimos abrem","abri abriu abrimos abriram","abrirei abrirá abriremos abrirão"),("খুলি|খোলে|খুলি|খোলে","খুললাম|খুলল|খুললাম|খুলল","খুলব|খুলবে|খুলব|খুলবে")),
"close":(("close","closes","closed"),("cierro cierra cerramos cierran","cerré cerró cerramos cerraron","cerraré cerrará cerraremos cerrarán"),("fecho fecha fechamos fecham","fechei fechou fechamos fecharam","fecharei fechará fecharemos fecharão"),("বন্ধ করি|বন্ধ করে|বন্ধ করি|বন্ধ করে","বন্ধ করলাম|বন্ধ করল|বন্ধ করলাম|বন্ধ করল","বন্ধ করব|বন্ধ করবে|বন্ধ করব|বন্ধ করবে")),
"find":(("find","finds","found"),("encuentro encuentra encontramos encuentran","encontré encontró encontramos encontraron","encontraré encontrará encontraremos encontrarán"),("encontro encontra encontramos encontram","encontrei encontrou encontramos encontraram","encontrarei encontrará encontraremos encontrarão"),("খুঁজে পাই|খুঁজে পায়|খুঁজে পাই|খুঁজে পায়","খুঁজে পেলাম|খুঁজে পেল|খুঁজে পেলাম|খুঁজে পেল","খুঁজে পাব|খুঁজে পাবে|খুঁজে পাব|খুঁজে পাবে")),
"want":(("want","wants","wanted"),("quiero quiere queremos quieren","quise quiso quisimos quisieron","querré querrá querremos querrán"),("quero quer queremos querem","quis quis quisemos quiseram","quererei quererá quereremos quererão"),("চাই|চায়|চাই|চায়","চাইলাম|চাইল|চাইলাম|চাইল","চাইব|চাইবে|চাইব|চাইবে")),
"like":(("like","likes","liked"),None,None,("পছন্দ করি|পছন্দ করে|পছন্দ করি|পছন্দ করে","পছন্দ করলাম|পছন্দ করল|পছন্দ করলাম|পছন্দ করল","পছন্দ করব|পছন্দ করবে|পছন্দ করব|পছন্দ করবে")),
}
LANG=("en","es","pt","bn")
# English singular/plural, Spanish singular/plural/gender, Portuguese ditto,
# Bengali stem. No arbitrary automatic plural or gender guessing.
N={
"book":("book","books","libro","libros","m","livro","livros","m","বই"),
"letter":("letter","letters","carta","cartas","f","carta","cartas","f","চিঠি"),
"house":("house","houses","casa","casas","f","casa","casas","f","বাড়ি"),
"flower":("flower","flowers","flor","flores","f","flor","flores","f","ফুল"),
"door":("door","doors","puerta","puertas","f","porta","portas","f","দরজা"),
"window":("window","windows","ventana","ventanas","f","janela","janelas","f","জানালা"),
"apple":("apple","apples","manzana","manzanas","f","maçã","maçãs","f","আপেল"),
"car":("car","cars","coche","coches","m","carro","carros","m","গাড়ি"),
"key":("key","keys","llave","llaves","f","chave","chaves","f","চাবি"),
"water":("water",None,"agua",None,"f","água",None,"f","পানি"),
"milk":("milk",None,"leche",None,"f","leite",None,"m","দুধ"),
"tea":("tea",None,"té",None,"m","chá",None,"m","চা"),
"bread":("bread",None,"pan",None,"m","pão",None,"m","রুটি"),
"rice":("rice",None,"arroz",None,"m","arroz",None,"m","ভাত"),
"food":("food",None,"comida",None,"f","comida",None,"f","খাবার"),
}
A={
"red":("red",("rojo","roja","rojos","rojas"),("vermelho","vermelha","vermelhos","vermelhas"),"লাল"),
"white":("white",("blanco","blanca","blancos","blancas"),("branco","branca","brancos","brancas"),"সাদা"),
"black":("black",("negro","negra","negros","negras"),("preto","preta","pretos","pretas"),"কালো"),
"new":("new",("nuevo","nueva","nuevos","nuevas"),("novo","nova","novos","novas"),"নতুন"),
"small":("small",("pequeño","pequeña","pequeños","pequeñas"),("pequeno","pequena","pequenos","pequenas"),"ছোট"),
"large":("large",("grande","grande","grandes","grandes"),("grande","grande","grandes","grandes"),"বড়"),
}
ALLOWED={
"eat":{"apple","bread","rice","food"},"drink":{"water","milk","tea"},
"read":{"book","letter"},"write":{"book","letter"},
"open":{"book","letter","door","window"},"close":{"book","door","window"},
"find":set(N),"see":set(N),"buy":set(N),"want":set(N),"like":set(N),
}
@dataclass(frozen=True)
class Object:
    noun:str
    determiner:str
    plural:bool=False
    adjective:str=""
@dataclass(frozen=True)
class Frame:
    subject:str
    verb:str
    object:Object
    tense:str
    negative:bool
    question:bool
    time:str

def np(lang,obj):
    row=N[obj.noun]; pl=obj.plural; det=obj.determiner
    count=row[1] is not None
    if pl and (not count or det not in ("def","some")):return None
    if not count and (det!="bare" or obj.adjective):return None
    if count and det=="bare":return None
    if not pl and det=="some":return None
    if lang=="en":
        noun=row[int(pl)]
        adj=A[obj.adjective][0]+" " if obj.adjective else ""
        article={"def":"the ","some":"some ","bare":"","indef":"an " if (adj+noun)[0] in "aeiou" else "a "}[det]
        return words(article+adj+noun)
    if lang=="bn":
        adj=A[obj.adjective][3]+" " if obj.adjective else ""
        stem=adj+row[8]
        return words(stem+"গুলো" if pl and det=="def" else "কয়েকটি "+stem if pl else stem+"টি" if det=="def" else "একটি "+stem if det=="indef" else stem)
    off=2 if lang=="es" else 5; noun=row[off+int(pl)]; female=row[off+2]=="f"
    adj=(" "+A[obj.adjective][1 if lang=="es" else 2][2*int(pl)+int(female)]) if obj.adjective else ""
    if det=="bare":article=""
    elif lang=="es":article=(("las" if female else "los") if pl else ("la" if female else "el")) if det=="def" else (("unas" if female else "unos") if pl else ("una" if female else "un"))
    else:article=(("as" if female else "os") if pl else ("a" if female else "o")) if det=="def" else (("umas" if female else "uns") if pl else ("uma" if female else "um"))
    return words((article+" " if article else "")+noun+adj)

@lru_cache(maxsize=4)
def noun_index(lang):
    result={}
    for noun in N:
        for plural,det in ((False,"bare"),(False,"def"),(False,"indef"),(True,"def"),(True,"some")):
            for adj in ("",*A):
                obj=Object(noun,det,plural,adj)
                key=np(lang,obj)
                if key:result.setdefault(key,set()).add(obj)
    return result

def vp(lang,lemma,subject,tense,negative,question):
    forms=V[lemma][LANG.index(lang)]
    if forms is None:return None
    p=PERSON[subject]
    if lang=="en":
        root,third,past=forms
        if tense=="future":return ("will",)+(("not",) if negative else ())+(root,)
        if negative or question:
            aux="did" if tense=="past" else "does" if p==1 else "do"
            return (aux,)+(("not",) if negative else ())+(root,)
        return (past if tense=="past" else third if p==1 else root,)
    inf=forms[TENSES.index(tense)]
    inflected=words((inf.split("|") if "|" in inf else inf.split())[p])
    if lang=="bn":
        if negative and tense=="past":return None
        return inflected+(("না",) if negative else ())
    return (("no" if lang=="es" else "não",) if negative else ())+inflected

def pron(lang,s):return words(PRONOUNS[lang][SUBJECTS.index(s)])
def pred(lang,s,verb,tense,neg,q):
    v=vp(lang,verb,s,tense,neg,q)
    if v is None:return None
    p=pron(lang,s)
    if lang=="en" and q:return v[:1]+p+v[1:]
    return p+v

@lru_cache(maxsize=4)
def patterns(lang):
    # Source finite predicates indexed by surface form. Objects parsed separately.
    index=[]
    for s in SUBJECTS:
      for lemma in V:
       for tense in TENSES:
        for neg in (False,True):
         for q in (False,True):
          v=vp(lang,lemma,s,tense,neg,q)
          if v is None:continue
          if lang=="bn":
            prefix=pron(lang,s)+(("কি",) if q else ())
            suffix=v
          else:
            prefix=pred(lang,s,lemma,tense,neg,q);suffix=()
          index.append((prefix,suffix,s,lemma,tense,neg,q))
    return index

def parse(lang,seq,q):
    forms=[(seq,"")]
    for time,entry in TIME.items():
        marker=words(entry[lang])
        # Temporal adverbs may precede a sentence or follow the object.
        if lang=="bn":
            for s in SUBJECTS:
                p=pron(lang,s)+(("কি",) if q else ())
                if seq[:len(p)+len(marker)]==p+marker:
                    forms.append((p+seq[len(p)+len(marker):],time))
        else:
            if seq[-len(marker):]==marker:forms.append((seq[:-len(marker)],time))
            if seq[:len(marker)]==marker:forms.append((seq[len(marker):],time))
    matches=set()
    for surface,time in forms:
        for pre,suf,s,verb,tense,neg,question in patterns(lang):
            if question!=q or (time and TENSE_FOR_TIME[time]!=tense):continue
            if surface[:len(pre)]!=pre or (suf and surface[-len(suf):]!=suf):continue
            rest=surface[len(pre):(-len(suf) if suf else None)]
            for obj in noun_index(lang).get(rest,()):
                if obj.noun in ALLOWED[verb]:matches.add(Frame(s,verb,obj,tense,neg,q,time))
    return matches

def render(lang,f):
    v=vp(lang,f.verb,f.subject,f.tense,f.negative,f.question)
    obj=np(lang,f.object)
    if v is None or obj is None:return None
    time=words(TIME[f.time][lang]) if f.time else ()
    if lang=="bn":
        seq=pron(lang,f.subject)+(("কি",) if f.question else ())+time+obj+v
        return nfc(" ".join(seq)+("?" if f.question else "।"))
    seq=pred(lang,f.subject,f.verb,f.tense,f.negative,f.question)+obj+time
    text=" ".join("I" if lang=="en" and s=="i" else s for s in seq)
    return nfc(("¿" if lang=="es" and f.question else "")+text[0].upper()+text[1:]+("?" if f.question else "."))

CONTRACTIONS={"don't":("do","not"),"doesn't":("does","not"),"didn't":("did","not"),"won't":("will","not"),
              "i'll":("i","will"),"he'll":("he","will"),"she'll":("she","will"),"we'll":("we","will"),"they'll":("they","will")}
def translate(source,target,text):
    if (source,target) not in PAIRS:raise ValueError("unsupported pair")
    old=v2(source,target,text)
    if old["status"]!="unsupported":return old
    text=nfc(text.strip())
    if not text or len(text)>512:return old
    question=text.endswith("?")
    clean=text.removeprefix("¿").rstrip(".।?")
    if any(c in clean for c in "?!¿¡,;:।."):return old
    seq=words(clean.replace("’","'"))
    if source=="en":
        seq=tuple(t for s in seq for t in CONTRACTIONS.get(s,(s,)))
    frames=parse(source,seq,question)
    if len(frames)!=1:return {"status":"unsupported","reason":"ambiguous transfer frame" if frames else "outside supported finite transitive grammar"}
    frame=next(iter(frames))
    output=render(target,frame)
    if output is None:return {"status":"unsupported","reason":"target grammar unavailable"}
    from dataclasses import asdict
    return {"status":"structural","output":output,"grammar":"v3","frame":asdict(frame)}

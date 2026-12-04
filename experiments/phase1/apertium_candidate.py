"""Isolated offline rule-engine adapter for Phase 1 Iberian pairs.

This is an external, installed deterministic engine, NOT Lexora's own engine.
No network calls, neural models, shell execution or production integration.
Default Apertium unknown/generation markers must remain enabled. Its output is
withheld when markers occur; their absence does NOT prove a good translation.
"""
import re, shutil, subprocess, unicodedata
from dataclasses import dataclass
MODES={("es","pt"):("es-pt","spa-por"),("pt","es"):("pt-es","por-spa")}
@dataclass(frozen=True)
class Outcome:
    status:str
    output:str=""
    reason:str=""

def nfc(text):return unicodedata.normalize("NFC",text)
def classify(text):
    text=nfc(text.strip())
    if not text:return Outcome("unsupported",reason="empty engine output")
    # Conservative even for literal *, #, @ in user content.
    if any(c in text for c in "*#@"):return Outcome("unsupported",reason="unknown/generation marker")
    if "\n" in text or "\r" in text or "\0" in text:return Outcome("unsupported",reason="unexpected output shape")
    return Outcome("candidate",text)

class OfflineCandidate:
    def __init__(self):
        exe=shutil.which("apertium")
        if not exe:raise RuntimeError("local Apertium executable unavailable")
        self.exe=exe
        r=subprocess.run([exe,"-l"],capture_output=True,text=True,check=True,timeout=20)
        installed=set(r.stdout.split())
        self.modes={}
        for pair,options in MODES.items():
            mode=next((m for m in options if m in installed),None)
            if not mode:raise RuntimeError("missing installed pair "+str(pair))
            self.modes[pair]=mode
    def translate_batch(self,source,target,inputs):
        pair=(source,target)
        if pair not in self.modes:raise ValueError("unsupported pair")
        results=[Outcome("unsupported",reason="invalid or overlong input") for _ in inputs]
        valid=[]
        for i,text in enumerate(inputs):
            text=nfc(text.strip())
            if text and len(text)<=4096 and not any(c in text for c in "\r\n\0*#@"):
                valid.append((i,text))
        # Keep bounded batches, preserve line alignment, and fail closed rather
        # than assigning a translated output to the wrong input.
        for offset in range(0,len(valid),128):
            batch=valid[offset:offset+128]
            data="\n".join(text for _,text in batch)+"\n"
            r=subprocess.run([self.exe,"-f","txt",self.modes[pair]],input=data,text=True,capture_output=True,timeout=90,check=True)
            lines=r.stdout.splitlines()
            if len(lines)!=len(batch):raise RuntimeError("Apertium line alignment failure")
            for (i,_),line in zip(batch,lines):results[i]=classify(line)
        return results

def self_test():
    assert classify("*unknown").status=="unsupported"
    assert classify("#generation").status=="unsupported"
    assert classify("@unresolved").status=="unsupported"
    assert classify(" ").status=="unsupported"
    assert classify("Olá.").output=="Olá."
    engine=OfflineCandidate()
    es=engine.translate_batch("es","pt",["Yo leo un libro.","","a\nb","x"*4097])
    assert es[0].status=="candidate" and es[0].output
    assert all(r.status=="unsupported" for r in es[1:])
    pt=engine.translate_batch("pt","es",["Eu leio um livro."])
    assert pt[0].status=="candidate" and pt[0].output
    # Assert known injected nonce is not emitted, not just presence of markers.
    for pair in MODES:
        assert engine.translate_batch(*pair,["qzxvbnmzzqqxxw"])[0].status=="unsupported"
    print("OFFLINE_CANDIDATE self-test PASS")
if __name__=="__main__":self_test()

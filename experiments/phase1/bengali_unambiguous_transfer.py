"""Research-only deterministic transfer using pinned external finite-state rules.

No probabilistic tagger, trained model, remote translation, or fallback copying.
Do not distribute the compiled upstream resources as Lexora assets. Even a
single morphological reading can have lexical or semantic ambiguity.
"""
import argparse,csv,hashlib,json,random,re,subprocess,tarfile,zipfile
from pathlib import Path
from collections import Counter
from translation_metrics import exact_scores
class Abstain(Exception):pass
class ToolFailure(Exception):
 def __init__(self,args,text,returncode,stderr,stdout=""):
  self.detail={"command":[str(x) for x in args],"stage":str(args[0]),"stage_input":text,
               "returncode":returncode,"stderr":stderr,"partial_stdout":stdout}
  super().__init__(f"{args[0]} exit {returncode}")
def invoke(args,text):
 try:r=subprocess.run([str(x) for x in args],input=text,text=True,capture_output=True,timeout=30)
 except subprocess.TimeoutExpired as e:
  raise ToolFailure(args,text,"timeout",str(e)) from e
 except OSError as e:
  raise ToolFailure(args,text,"launch_error",str(e)) from e
 if r.returncode:raise ToolFailure(args,text,r.returncode,r.stderr,r.stdout)
 return r.stdout
def fields(unit):
 parts=[""];escaped=False
 for c in unit:
  if escaped:parts[-1]+=c;escaped=False;continue
  if c=="\\":parts[-1]+=c;escaped=True
  elif c=="/":parts.append("")
  else:parts[-1]+=c
 if escaped:raise Abstain("malformed_escape")
 return parts
def select_unique(stream):
 # Preserve escaped characters and formatting blanks; refuse unanalysed
 # alphabetic content, unknowns and multiple distinct readings.
 out=[];i=0;n=0
 while i<len(stream):
  ch=stream[i]
  if ch=="\\":
   if i+1>=len(stream):raise Abstain("malformed_escape")
   out.append(stream[i:i+2]);i+=2;continue
  if ch=="[":
   j=i+1
   while j<len(stream):
    if stream[j]=="\\":j+=2;continue
    if stream[j]=="]":break
    j+=1
   if j==len(stream):raise Abstain("malformed_blank")
   if any(c.isalpha() for c in stream[i+1:j]):raise Abstain("unanalysed_text")
   out.append(stream[i:j+1]);i=j+1;continue
  if ch!="^":
   if ch.isalpha():raise Abstain("unanalysed_text")
   out.append(ch);i+=1;continue
  j=i+1
  while j<len(stream):
   if stream[j]=="\\":j+=2;continue
   if stream[j]=="$":break
   j+=1
  if j>=len(stream):raise Abstain("malformed_unit")
  parts=fields(stream[i+1:j])
  if len(parts)<2:raise Abstain("missing_analysis")
  readings=set(parts[1:])
  if any(not r or r.startswith(("*","#","@")) for r in readings):raise Abstain("unknown_analysis")
  if len(readings)!=1:raise Abstain("ambiguous_analysis")
  out.append("^"+next(iter(readings))+"$");n+=1;i=j+1
 if not n:raise Abstain("no_lexical_units")
 return "".join(out)

def validate_transfer_stream(stream):
 # Validate reserved transfer syntax before another native processor sees it.
 # This is a deliberately conservative gate, NOT a complete Apertium parser
 # or a linguistic disambiguator. Fail closed on unresolved alternatives,
 # unknown lexemes and broken angle-tag / chunk / lexical-unit boundaries.
 stack=[];i=0
 while i<len(stream):
  ch=stream[i]
  if ch=="\\":
   if i+1>=len(stream):raise Abstain("transfer_malformed_escape")
   i+=2;continue
  if ch=="[":
   if stack:raise Abstain("transfer_unexpected_blank")
   j=i+1
   while j<len(stream):
    if stream[j]=="\\":j+=2;continue
    if stream[j]=="]":break
    j+=1
   if j>=len(stream):raise Abstain("transfer_malformed_blank")
   i=j+1;continue
  if ch=="^":
   if stack and (stack[-1]["tag"] or not stack[-1]["chunk"]):
    raise Abstain("transfer_malformed_unit")
   stack.append({"tag":False,"chunk":False,"start":i+1})
  elif ch=="$":
   if not stack or stack[-1]["tag"] or stack[-1]["chunk"]:
    raise Abstain("transfer_malformed_unit")
   stack.pop()
  elif stack:
   state=stack[-1]
   if ch=="<":
    if state["tag"]:raise Abstain("transfer_malformed_tag")
    state["tag"]=True
   elif ch==">":
    if not state["tag"]:raise Abstain("transfer_malformed_tag")
    state["tag"]=False
   elif ch=="{":
    if state["tag"] or state["chunk"]:raise Abstain("transfer_malformed_chunk")
    state["chunk"]=True
   elif ch=="}":
    if state["tag"] or not state["chunk"]:raise Abstain("transfer_malformed_chunk")
    state["chunk"]=False
   elif ch=="/":
    raise Abstain("transfer_unresolved_alternative")
   elif i==state["start"] and ch in "*@#":
    raise Abstain("transfer_unresolved_lexeme")
  elif ch in "{}<>]":
   raise Abstain("transfer_unbalanced_boundary")
  elif ch.isalpha():
   raise Abstain("transfer_unanalysed_text")
  i+=1
 if stack:raise Abstain("transfer_malformed_unit")
 return stream

def self_test():
 assert select_unique("^books/book<n><pl>$ ^./.<sent>$")=="^book<n><pl>$ ^.<sent>$"
 assert select_unique("^book/book<n><sg>/book<n><sg>$")=="^book<n><sg>$"
 for value,reason in [("^book/book<n>/book<v>$","ambiguous_analysis"),("^x/*x$","unknown_analysis"),("unanalysed","unanalysed_text")]:
  try:select_unique(value)
  except Abstain as e:assert str(e)==reason
  else:raise AssertionError("must abstain")
def translate(src,tgt,text,root,upstream,trace=None):
 # Observational only: never substitute diagnostic results into translation.
 def observe(stage,value):
  if trace is not None:trace[stage]=value
  return value
 text=text.strip()
 if not text or len(text)>4096 or any(c in text for c in "\r\n\0^$[]\\/*#@"):return "", "invalid_input"
 direction=src+"-"+tgt
 try:
  encoded=observe("deformat",invoke(["apertium-destxt"],text+"\n"))
  analyzed=observe("morphology",invoke(["lt-proc",root/(direction+".automorf.bin")],encoded))
  unique=observe("unique_morphology",select_unique(analyzed))
  stream=observe("pretransfer",invoke(["apertium-pretransfer"],unique))
  for stage,tool in (("t1x","apertium-transfer"),("t2x","apertium-interchunk"),("t3x","apertium-postchunk")):
   args=[tool,upstream/f"apertium-bn-en.{direction}.{stage}",root/f"{direction}.{stage}.bin"]
   if stage=="t1x":args.append(root/f"{direction}.autobil.bin")
   stream=validate_transfer_stream(observe(stage,invoke(args,stream)))
  generated=observe("generation",invoke(["lt-proc","-g",root/f"{direction}.autogen.bin"],stream))
  if any(c in generated for c in "*#@"):raise Abstain("transfer_or_generation_marker")
  out=observe("reformat",invoke(["apertium-retxt"],generated)).strip()
  if not out or out.casefold()==text.casefold():raise Abstain("empty_or_unchanged")
  if any(c in out for c in "\r\n\0*#@"):raise Abstain("unexpected_output_shape")
  if tgt=="bn" and not any("\u0980"<=c<="\u09ff" for c in out):raise Abstain("target_script_missing")
  if tgt=="en" and any("\u0980"<=c<="\u09ff" for c in out):raise Abstain("source_script_retained")
  return out,"candidate"
 except Abstain as e:return "",str(e)
def read_corpora(flores,short):
 with tarfile.open(flores,"r:gz") as tar:
  data={l:tar.extractfile(next(m for m in tar.getmembers() if m.isfile() and Path(m.name).name==tag+".devtest")).read().decode().splitlines() for l,tag in (("bn","ben_Beng"),("en","eng_Latn"))}
 assert len(data["bn"])==len(data["en"])==1012
 with zipfile.ZipFile(short) as z:
  left,right=([line for line in z.read(next(n for n in z.namelist() if n.endswith("."+lang))).decode().splitlines()] for lang in ("bn","en"))
 assert len(left)==len(right)
 pairs=list(dict.fromkeys((l,r) for l,r in zip(left,right) if 1<=len(l.split())<=12 and 1<=len(r.split())<=12))
 random.Random(20261203).shuffle(pairs);pairs=pairs[:1000];assert len(pairs)==1000
 return {"flores":list(zip(data["bn"],data["en"])),"short-tatoeba":pairs}
def main():
 p=argparse.ArgumentParser();p.add_argument("--fst",type=Path,required=True);p.add_argument("--upstream",type=Path,required=True);p.add_argument("--flores",type=Path,required=True);p.add_argument("--short",type=Path,required=True);p.add_argument("--out",type=Path,required=True);a=p.parse_args()
 self_test();a.out.mkdir(parents=True,exist_ok=True)
 report={};failures=Counter();reproducers=[]
 trace_path=a.out/"stage-traces.jsonl"
 with (a.out/"outputs.csv").open("w",encoding="utf-8-sig",newline="") as file, trace_path.open("w",encoding="utf-8") as trace_file:
  w=csv.writer(file);w.writerow(["dataset","direction","row","source","reference","candidate","status","reviewer","adequacy","naturalness"])
  for name,pairs in read_corpora(a.flores,a.short).items():
   report[name]={}
   for src,tgt,ps in (("bn","en",pairs),("en","bn",[(r,l) for l,r in pairs])):
    counts=Counter()
    for i,(text,ref) in enumerate(ps,1):
     trace={}
     try:
      output,status=translate(src,tgt,text,a.fst,a.upstream,trace)
     except ToolFailure as e:
      # External engine failure is NOT a linguistic abstention. Withhold
      # partial output, preserve its exact stage input, continue independent rows.
      output,status="","engine_error:"+e.detail["stage"]
      failures[status]+=1
      key=(src,tgt,e.detail["stage"],str(e.detail["returncode"]))
      # Keep the first three complete reproducers per direction/stage/exit.
      if sum(r["key"]==list(key) for r in reproducers)<3:
       record={"key":list(key),"dataset":name,"direction":src+"-"+tgt,
               "row":i,"source":text,**e.detail}
       reproducers.append(record)
       (a.out/"engine-error-reproducers.json").write_text(json.dumps(reproducers,ensure_ascii=False,indent=2)+"\n")
       print("TRANSFER_ENGINE_ERROR",json.dumps({k:v for k,v in record.items() if k not in ("stage_input","partial_stdout")},ensure_ascii=False),flush=True)
     counts[status]+=1
     trace_file.write(json.dumps({"dataset":name,"direction":src+"-"+tgt,"row":i,"source":text,"status":status,"stages":trace},ensure_ascii=False)+"\n")
     literal,boundary=exact_scores(output,ref);counts["literal_exact"]+=literal;counts["boundary_exact"]+=boundary
     w.writerow([name,src+"-"+tgt,i,text,ref,output,status,"","",""])
    report[name][src+"-"+tgt]={"total":len(ps),"counts":dict(counts),"candidate_coverage":counts["candidate"]/len(ps),"engine_errors":sum(v for k,v in counts.items() if k.startswith("engine_error:"))}
    print("TRANSFER_RESULT",name,src,tgt,json.dumps(report[name][src+"-"+tgt]),flush=True)
 result={"upstream_commit":"f61cc8e19daf538a74736880308a7957604878dc","results":report,"engine_error_counts":dict(failures),"engine_gate":"FAIL" if failures else "PASS (execution only)","human_review":"NOT RUN","note":"External rule transfer with strict unique morphological analysis. No trained tagger. Single reading does not establish correct lexical sense, grammatical adequacy or translation quality."}
 (a.out/"report.json").write_text(json.dumps(result,ensure_ascii=False,indent=2)+"\n")
 # Preserve hard failure for crashes; complete evaluation is diagnostic, not acceptance.
 assert sum(r["total"] for d in report.values() for r in d.values())==4024
 return 1 if failures else 0
if __name__=="__main__":raise SystemExit(main())

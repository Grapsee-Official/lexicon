"""Summarize matched simulator runs without censoring tail observations."""
import argparse,json,math,re
from pathlib import Path
from collections import defaultdict
p=argparse.ArgumentParser();p.add_argument("--out",type=Path,required=True);p.add_argument("logs",nargs="+",type=Path);a=p.parse_args()
def stats(xs):
 xs=sorted(xs);assert xs
 return {"n":len(xs),**{f"p{p}_ms":xs[math.ceil(len(xs)*p/100)-1] for p in (50,95,99,100)}}
report={}
for path in a.logs:
 text=path.read_text(errors="replace")
 match=re.search(r"LATENCY_JSON_BEGIN\s*(\{.*?\})\s*LATENCY_JSON_END",text,re.S)
 if not match:raise ValueError("missing complete latency JSON in "+str(path))
 obj=json.loads(match.group(1));groups=defaultdict(list)
 for row in obj["samples"]:groups[row["phase"]].append(row)
 r={"clock_control":stats(obj["clock_control_ms"]),"phases":{}}
 for phase,rows in groups.items():
  assert len(rows)>=500
  tails=sorted(rows,key=lambda x:x["wall_ms"],reverse=True)[:10]
  r["phases"][phase]={"wall":stats([x["wall_ms"] for x in rows]),
    "thread_cpu":stats([x["thread_cpu_ms"] for x in rows]),
    "free":stats([x["free_ms"] for x in rows]),
    "over_20ms":sum(x["wall_ms"]>20 for x in rows),
    "over_100ms":sum(x["wall_ms"]>100 for x in rows),
    "tails":tails,
    "over_20ms_cpu_fraction_lt_half":sum(x["wall_ms"]>20 and x["thread_cpu_ms"]<x["wall_ms"]/2 for x in rows)}
  # Report the combined loop as well as separated stages, retaining all tails.
  if all("combined_wall_ms" in x for x in rows):
   phase_report=r["phases"][phase]
   for field in ("free_cpu_ms","validation_and_clock_ms","validation_and_clock_cpu_ms","combined_wall_ms","combined_cpu_ms"):
    phase_report[field]=stats([x[field] for x in rows])
   phase_report["combined_tails"]=sorted(rows,key=lambda x:x["combined_wall_ms"],reverse=True)[:10]
   phase_report["combined_over_20ms"]=sum(x["combined_wall_ms"]>20 for x in rows)
   phase_report["combined_over_100ms"]=sum(x["combined_wall_ms"]>100 for x in rows)
 report[path.stem]=r
a.out.write_text(json.dumps(report,indent=2)+"\n")
print(json.dumps(report))

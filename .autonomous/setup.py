#!/usr/bin/env python3
"""Copy the trusted executable/config out of the writable agent checkout."""
import json,os,shutil,sys
from pathlib import Path
src=Path(__file__).resolve().parent; root=src.parent
out=Path(sys.argv[1] if len(sys.argv)>1 else '~/.local/state/lexora-autonomous').expanduser().resolve()
if root==out or root in out.parents: raise SystemExit('Choose a trusted directory outside repository')
out.mkdir(mode=0o700,parents=True,exist_ok=True); os.chmod(out,0o700)
names=('controller.py','verify.py','discover.py','diagnostics.py')
if any((out/n).exists() for n in names+('config.json',)): raise SystemExit('Existing installation; inspect before replacing')
for name in names:
    dst=out/name
    if dst.exists(): raise SystemExit('Existing installation: inspect before replacing '+str(dst))
    shutil.copy2(src/name,dst); os.chmod(dst,0o700)
config={'agent_command':['codex','exec','--json','--sandbox','workspace-write','-'],'agent_preflight_command':['codex','login','status'],'concurrency':1,'required_branch':'main','verification_profiles':{x:[sys.executable,str(out/'verify.py')] for x in ('native_page','repo_diagnostics')},'discovery_command':[sys.executable,str(out/'discover.py')],'trusted_files':[str(out/'verify.py'),str(out/'discover.py'),str(out/'diagnostics.py')],'limits':{'duration_seconds':21600,'session_seconds':1800,'verification_seconds':120,'idle_seconds':1200,'max_sessions':200,'max_retries':3,'cpu_seconds':1800,'memory_bytes':0,'max_tokens':None,'max_cost_usd':None}}
(out/'config.json').write_text(json.dumps(config,indent=2)+'\n'); os.chmod(out/'config.json',0o600)
(out/'reviews').mkdir(exist_ok=True,mode=0o700)
print('Run: python3 '+str(out/'controller.py')+' run --root '+str(root)+' --state-dir '+str(out/'runtime')+' --config '+str(out/'config.json'))

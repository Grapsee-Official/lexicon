#!/usr/bin/env python3
"""Foreground, single-writer orchestration. POSIX Python 3.10+; no third-party packages."""
import argparse, datetime, fcntl, hashlib, json, os, re, resource, selectors, shutil, signal, subprocess, tempfile, time
from pathlib import Path

RECORDS = ('OBJECTIVES.md','AGENTS.md','MEMORY.md','DECISIONS.md','RESEARCH.md','ERRORS.md','VERIFICATION.md','CHECKPOINT.md')
STOP = False

def utc(): return datetime.datetime.now(datetime.timezone.utc).isoformat()
def atomic(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp = tempfile.mkstemp(dir=path.parent, prefix='.state-')
    try:
        with os.fdopen(fd,'w',encoding='utf-8') as f:
            f.write(value); f.flush(); os.fsync(f.fileno())
        os.replace(tmp,path)
        d = os.open(path.parent,os.O_DIRECTORY)
        try: os.fsync(d)
        finally: os.close(d)
    finally:
        if os.path.exists(tmp): os.unlink(tmp)
def dump(path, obj): atomic(path,json.dumps(obj,ensure_ascii=False,indent=2)+'\n')
def load(path): return json.loads(path.read_text(encoding='utf-8'))
def append(path, line):
    with path.open('a',encoding='utf-8') as f: f.write(f'\n{utc()} {line}\n'); f.flush(); os.fsync(f.fileno())
def digest(path): return hashlib.sha256(path.read_bytes()).hexdigest()
def pg_alive(pid):
    try: os.killpg(pid,0); return True
    except ProcessLookupError: return False
    except PermissionError: return True

def stop_signal(*_):
    global STOP
    STOP = True

class Controller:
    def __init__(self, root, work, config):
        self.root, self.work, self.config_path = root, work, config
        self.cfg = load(config); self.cfg_hash = digest(config)
        if self.cfg.get('concurrency',1)!=1: raise ValueError('Only one concurrent session is supported')
        if root == work or root in work.parents: raise ValueError('Runtime state must be outside the agent workspace')
        if root == config or root in config.parents: raise ValueError('Trusted config must be outside the agent workspace')
        work.mkdir(parents=True,exist_ok=True,mode=0o700); os.chmod(work,0o700)
        (work/'logs').mkdir(exist_ok=True,mode=0o700)
        self.secrets = [v for k,v in os.environ.items() if re.search(r'KEY|TOKEN|SECRET|PASSWORD|AUTH',k,re.I) and len(v)>5]
        self.state_path=work/'STATE.json'; self.tasks_path=work/'TASKS.json'
        self.lock=(work/'controller.lock').open('a+')
        fcntl.flock(self.lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        # Also lock the project path across different runtime directories for this OS user.
        lockdir=Path.home()/'.local/state/autonomous-locks'; lockdir.mkdir(parents=True,exist_ok=True,mode=0o700)
        self.project_lock=(lockdir/(hashlib.sha256(str(root).encode()).hexdigest()+'.lock')).open('a+')
        fcntl.flock(self.project_lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
        for n in RECORDS:
            p=work/n
            if not p.exists(): atomic(p,(root/'.autonomous'/n).read_text() if (root/'.autonomous'/n).exists() else '# '+n+'\n')
        if self.state_path.exists():
            self.s=load(self.state_path)
            if self.s['config_hash']!=self.cfg_hash: raise ValueError('Config changed; explicitly create a new runtime or reconcile it as operator')
            if self.s['root']!=str(root): raise ValueError('Runtime belongs to a different project')
        else:
            self.s={'schema':1,'root':str(root),'config_hash':self.cfg_hash,'deadline':None,'sessions':0,'tokens':0,'cost_usd':0.0,'active_pid':None,'status':'ready','unreconciled_usage':False,'tasks':[]}
            for t in load(root/'.autonomous/TASKS.json'): self.add(t)
            self.save()
        if self.s.get('active_pid'):
            if pg_alive(self.s['active_pid']): raise RuntimeError('Previous process group still exists; inspect and stop it before resuming')
            self.s['active_pid']=None; append(work/'ERRORS.md','Recovered interrupted subprocess checkpoint'); self.save()
        self.cfg['limits']['duration_seconds']=float(self.cfg['limits']['duration_seconds'])
        if self.cfg['limits']['duration_seconds']<=0 or any(self.cfg['limits'].get(k,0)<=0 for k in ('session_seconds','max_sessions','max_retries')): raise ValueError('Invalid execution limits')
        if self.cfg['limits'].get('max_cost_usd') is not None and not all(k in self.cfg['limits'] for k in ('input_usd_per_million','output_usd_per_million')): raise ValueError('Set explicit current token rates or use provider-side spending limits')
        self.verifiers={p.resolve():digest(p.resolve()) for p in [Path(x) for x in self.cfg.get('trusted_files',[])]}
        if any(root==p or root in p.parents for p in self.verifiers): raise ValueError('Trusted verifiers must be outside workspace')
        pins={str(p):h for p,h in self.verifiers.items()}
        if 'verifier_hashes' in self.s and self.s['verifier_hashes']!=pins: raise ValueError('Trusted verifier changed since checkpoint')
        self.s['verifier_hashes']=pins; self.save()
        self.check_branch()
    def clean(self,text):
        for v in self.secrets: text=text.replace(v,'[redacted]')
        return re.sub(r'(?i)(bearer\s+|(?:api[_-]?key|token|password|secret)\s*[:=]\s*)[^\s,;"\']+',r'\1[redacted]',text)
    def save(self):
        dump(self.state_path,self.s); dump(self.tasks_path,self.s['tasks'])
    def add(self,t):
        id=t['id']; profile=t['profile']
        if not re.fullmatch(r'[A-Za-z0-9_.-]{1,80}',id) or profile not in self.cfg['verification_profiles']: raise ValueError('Invalid task or verification profile')
        if any(x['id']==id for x in self.s['tasks']): return
        self.s['tasks'].append({'id':id,'title':str(t['title'])[:300],'requirements':str(t['requirements'])[:12000],'profile':profile,'priority':int(t.get('priority',100)),'depends_on':list(t.get('depends_on',[])),'status':'pending','attempts':0,'failures':[]})
    def remaining(self): return max(0,self.s['deadline']-time.time()) if self.s['deadline'] else self.cfg['limits']['duration_seconds']
    def reason(self):
        l=self.cfg['limits']
        if STOP or (self.work/'STOP').exists(): return 'stopped'
        if self.s.get('unreconciled_usage'): return 'usage_reconciliation_required'
        if self.remaining()<=0: return 'budget_exhausted'
        if l.get('max_tokens') is not None and self.s['tokens']>=l['max_tokens']: return 'token_budget_exhausted'
        if l.get('max_cost_usd') is not None and self.s['cost_usd']>=l['max_cost_usd']: return 'cost_budget_exhausted'
        return None
    def check_branch(self):
        branch=self.cfg.get('required_branch')
        if branch:
            p=subprocess.run(['git','branch','--show-current'],cwd=self.root,capture_output=True,text=True,timeout=10)
            if p.returncode or p.stdout.strip()!=branch: raise RuntimeError('Unexpected Git branch; refusing execution')
    def check_trust(self):
        self.check_branch()
        if digest(self.config_path)!=self.cfg_hash or any(digest(p)!=h for p,h in self.verifiers.items()): raise RuntimeError('Trusted configuration or verifier changed')
    def subprocess(self,cmd,label,prompt='',agent=False,task=None):
        self.check_trust(); l=self.cfg['limits']; remaining=self.remaining()
        if self.reason(): return 125,'budget or stop before launch',False
        limit=min(remaining,float(l['session_seconds'] if agent else l.get('verification_seconds',120)))
        def bounds():
            for k,kind in [('cpu_seconds',resource.RLIMIT_CPU),('memory_bytes',resource.RLIMIT_AS)]:
                if l.get(k):
                    value=int(l[k]); resource.setrlimit(kind,(value,value))
        env=os.environ.copy(); env['AUTONOMOUS_ROOT']=str(self.root)
        if task: env['AUTONOMOUS_TASK']=json.dumps(task)
        if agent: env['AUTONOMOUS_REMAINING_SECONDS']=str(int(remaining))
        name=f'{time.time_ns()}-{label}.log'; path=self.work/'logs'/name
        fd=os.open(path,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600)
        out=[]; count=0; usage_seen=False; timed=False; buf=b''; last=time.monotonic(); started=last
        with os.fdopen(fd,'w',encoding='utf-8') as log, tempfile.TemporaryFile() as inp:
            inp.write(prompt.encode()); inp.seek(0)
            try: p=subprocess.Popen(cmd,cwd=self.root,env=env,stdin=inp,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,start_new_session=True,preexec_fn=bounds,pass_fds=(self.lock.fileno(),self.project_lock.fileno()))
            except OSError as e: return 127,self.clean(str(e)),False
            self.s['active_pid']=p.pid; self.save()
            sel=selectors.DefaultSelector(); sel.register(p.stdout,selectors.EVENT_READ)
            def line(raw):
                nonlocal count,usage_seen
                text=raw.decode('utf-8','replace'); safe=self.clean(text)
                if count<262144:
                    chunk=safe[:262144-count]; log.write(chunk+'\n'); count+=len(chunk)+1
                if len(out)<1500: out.append(safe[:4096])
                if agent:
                    try: event=json.loads(text)
                    except ValueError: return
                    if isinstance(event,dict) and event.get('type')=='turn.completed' and isinstance(event.get('usage'),dict):
                        u=event['usage']
                        try: a=int(u['input_tokens']); b=int(u['output_tokens'])
                        except (KeyError,TypeError,ValueError): return
                        if min(a,b)<0: return
                        usage_seen=True; self.s['tokens']+=a+b
                        self.s['cost_usd']+=(a*l.get('input_usd_per_million',0)+b*l.get('output_usd_per_million',0))/1_000_000
                        self.save()
            try:
                while True:
                    now=time.monotonic()
                    if self.reason() or now-started>=limit or (agent and l.get('idle_seconds') and now-last>=l['idle_seconds']):
                        timed=True; break
                    for key,_ in sel.select(timeout=0.2):
                        data=os.read(key.fd,65536)
                        if not data: sel.unregister(key.fileobj); continue
                        last=now; buf+=data
                        while b'\n' in buf:
                            raw,buf=buf.split(b'\n',1); line(raw)
                        if len(buf)>1048576: line(buf[:65536]); buf=b''
                    if p.poll() is not None and not sel.get_map(): break
                if buf: line(buf)
            finally:
                if pg_alive(p.pid):
                    try: os.killpg(p.pid,signal.SIGTERM)
                    except ProcessLookupError: pass
                    end=time.monotonic()+2
                    while pg_alive(p.pid) and time.monotonic()<end: p.poll(); time.sleep(.05)
                    if pg_alive(p.pid):
                        try: os.killpg(p.pid,signal.SIGKILL)
                        except ProcessLookupError: pass
                p.wait(); sel.close(); p.stdout.close()
                self.s['active_pid']=None; self.save()
        return (124 if timed else p.returncode),'\n'.join(out)[-200000:],usage_seen
    def checkpoint(self,t=None):
        text=f'# Checkpoint\nStatus: {self.s["status"]}\nRemaining seconds: {int(self.remaining())}\n'
        text+='\n'+ '\n'.join(f'- {x["id"]} [{x["status"]}] {x["title"]} (attempts {x["attempts"]})' for x in self.s['tasks'])
        if t: text+='\n\nNext action: '+t['id']+' '+t['requirements']+'\n'
        atomic(self.work/'CHECKPOINT.md',text+'\n')
    def prompt(self,t):
        try: git=subprocess.run(['git','status','--short','--branch'],cwd=self.root,text=True,capture_output=True,timeout=10); repo_status=git.stdout
        except (OSError,subprocess.TimeoutExpired): repo_status='Git status unavailable'
        records='\n\n'.join(n+'\n'+self.clean((self.work/n).read_text()[-12000:]) for n in RECORDS)
        return ('Resume actual engineering; do not repeat planning. Do not edit controller, verification policy, trusted records or credentials. Respect sandbox and approvals. No destructive operations, no CI or remote push unless explicitly authorized separately. Write a bounded JSON report at .autonomous/inbox/<task-id>.json with memory, decisions, research (with sources), errors, and next string fields. Record discovered work; do not declare success without evidence.\n'+records+'\nRepository status:\n'+self.clean(repo_status[:10000])+'\nSelected task:\n'+json.dumps(t,ensure_ascii=False)+'\n')
    def import_notes(self,t):
        path=(self.root/'.autonomous/inbox'/f'{t["id"]}.json').resolve()
        if self.root not in path.parents or not path.is_file() or path.stat().st_size>65536: return
        key=digest(path); imported=self.s.setdefault('imported_notes',[])
        if key in imported: return
        try:
            data=load(path)
            for field,record in [('memory','MEMORY.md'),('decisions','DECISIONS.md'),('research','RESEARCH.md'),('errors','ERRORS.md'),('next','MEMORY.md')]:
                if isinstance(data.get(field),str): append(self.work/record,'Agent report (not independently verified), '+t['id']+': '+self.clean(data[field][:10000]))
            imported.append(key); self.save()
        except (OSError,ValueError,TypeError,AttributeError) as e: append(self.work/'ERRORS.md','Invalid agent notes: '+str(e))
    def verify(self,t):
        code,output,_=self.subprocess(self.cfg['verification_profiles'][t['profile']], 'verify-'+t['id'],task=t)
        append(self.work/'VERIFICATION.md',f'{t["id"]}: exit={code}; {output[-2000:]}')
        return code,output
    def discover(self):
        cmd=self.cfg.get('discovery_command')
        if not cmd or self.reason(): return
        code,out,_=self.subprocess(cmd,'discovery')
        if code==0:
            try:
                rows=json.loads(out)
                if not isinstance(rows,list) or len(rows)>100: raise ValueError('Expected at most 100 tasks')
                for row in rows: self.add(row)
                self.save()
            except (ValueError,KeyError,TypeError) as e: append(self.work/'ERRORS.md','Discovery rejected: '+str(e))
        else: append(self.work/'ERRORS.md','Discovery failed: '+out[-1000:])
    def run(self):
        cmd=self.cfg['agent_command']; l=self.cfg['limits']
        if not shutil.which(cmd[0]): self.s['status']='agent_unavailable'; self.save(); self.checkpoint(); return 3
        if self.s['deadline'] is None: self.s['deadline']=time.time()+l['duration_seconds']
        self.s['status']='running'; self.save(); self.checkpoint()
        for t in self.s['tasks']:
            if t['status']=='awaiting_review' and not self.reason():
                code,_=self.verify(t)
                if code==0: t['status']='verified'
                elif code!=78 and t['attempts']<l['max_retries']: t['status']='pending'
        self.save()
        if self.cfg.get('agent_preflight_command') and not self.reason():
            code,out,_=self.subprocess(self.cfg['agent_preflight_command'],'agent-preflight')
            if code!=0:
                self.s['status']=self.reason() or 'agent_preflight_failed'; append(self.work/'ERRORS.md',out[-1000:]); self.save(); self.checkpoint(); return 3
        while not self.reason():
            self.discover()
            if self.reason(): break
            tasks=self.s['tasks']; done={t['id'] for t in tasks if t['status']=='verified'}
            todo=sorted((t for t in tasks if t['status']=='pending' and set(t['depends_on'])<=done),key=lambda t:(t['priority'],t['id']))
            if not todo:
                if tasks and all(t['status']=='verified' for t in tasks):
                    for item in tasks:
                        if self.reason(): break
                        code,_=self.verify(item)
                        if code!=0: item['status']='awaiting_review' if code==78 else ('pending' if item['attempts']<l['max_retries'] else 'blocked')
                    self.save()
                    if not self.reason() and all(x['status']=='verified' for x in tasks): self.s['status']='complete'; break
                    continue
                self.s['status']='awaiting_independent_review' if any(t['status']=='awaiting_review' for t in tasks) else 'no_actionable_work'; break
            t=todo[0]; self.checkpoint(t)
            verdict,_=self.verify(t)
            if verdict in (0,78): t['status']='verified' if verdict==0 else 'awaiting_review'; self.save(); continue
            if self.reason(): break
            if self.s['sessions']>=l['max_sessions']: self.s['status']='session_budget_exhausted'; break
            if t['attempts']>=l['max_retries']: t['status']='blocked'; self.save(); continue
            t['attempts']+=1; self.s['sessions']+=1; self.save()
            code,out,usage=self.subprocess(cmd,'agent-'+t['id'],prompt=self.prompt(t),agent=True,task=t)
            self.import_notes(t)
            if self.reason():
                if not usage and (l.get('max_tokens') is not None or l.get('max_cost_usd') is not None):
                    append(self.work/'ERRORS.md','Interrupted metered session may have unreported usage; reconcile provider totals before extending budget')
                    if self.remaining()>0: self.s['unreconciled_usage']=True
                break
            if (l.get('max_tokens') is not None or l.get('max_cost_usd') is not None) and not usage:
                self.s['status']='usage_unavailable'; self.s['unreconciled_usage']=True; append(self.work/'ERRORS.md','No usage telemetry; refusing further metered sessions'); self.save(); self.checkpoint(); return 4
            if self.reason(): break
            if code==127 or (code!=0 and re.search(r'(?i)(unauthorized|invalid api key|authentication failed|not logged in)',out)):
                self.s['status']='agent_authorization_failed'; append(self.work/'ERRORS.md',out[-1500:]); break
            verdict,feedback=self.verify(t)
            if verdict in (0,78): t['status']='verified' if verdict==0 else 'awaiting_review'
            else:
                signature=hashlib.sha256((str(code)+'\n'+feedback[-4000:]).encode()).hexdigest()
                t['failures'].append(signature)
                append(self.work/'ERRORS.md',f'{t["id"]}: agent exit={code}; verifier rejected. {out[-1500:]} {feedback[-1500:]}')
                if t['attempts']>=l['max_retries'] or t['failures'].count(signature)>=2: t['status']='blocked'
                else:
                    until=time.monotonic()+min(2**t['attempts'],10)
                    while time.monotonic()<until and not self.reason(): time.sleep(.1)
            self.save(); self.checkpoint()
        self.s['status']=self.reason() or self.s['status']; self.save(); self.checkpoint()
        return 0 if self.s['status']=='complete' else 2

def main():
    ap=argparse.ArgumentParser(); ap.add_argument('action',choices=['run','resume','stop','status']); ap.add_argument('--root',type=Path,default=Path.cwd()); ap.add_argument('--state-dir',type=Path,required=True); ap.add_argument('--config',type=Path); args=ap.parse_args(); work=args.state_dir.resolve()
    if args.action=='stop': work.mkdir(parents=True,exist_ok=True,mode=0o700); atomic(work/'STOP','stop\n'); return 0
    if args.action=='status': print((work/'STATE.json').read_text()); return 0
    if args.config is None: ap.error('--config required for run/resume')
    signal.signal(signal.SIGINT,stop_signal); signal.signal(signal.SIGTERM,stop_signal)
    c=Controller(args.root.resolve(),work,args.config.resolve())
    if args.action=='resume': (work/'STOP').unlink(missing_ok=True)
    return c.run()
if __name__=='__main__': raise SystemExit(main())

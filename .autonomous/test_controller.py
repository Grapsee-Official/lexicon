"""Controller mechanics exercised with real fixture subprocesses, NOT an LLM."""
import json, os, pathlib, subprocess, sys, tempfile, unittest, time
C=pathlib.Path(__file__).with_name('controller.py').resolve()
class Test(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(); self.addCleanup(self.temp.cleanup)
        self.base=pathlib.Path(self.temp.name); self.root=self.base/'repo'; self.root.mkdir(); (self.root/'.autonomous').mkdir(); self.work=self.base/'runtime'
        self.agent=self.base/'agent.py'; self.verify=self.base/'verify.py'; self.cfg=self.base/'config.json'
        self.agent.write_text('''import os,json,pathlib\nt=json.loads(os.environ['AUTONOMOUS_TASK']); p=pathlib.Path(t['id']+'.count'); n=int(p.read_text())+1 if p.exists() else 1; p.write_text(str(n))\nprint('done',flush=True)\nif t['id']=='slow':\n import time; time.sleep(20)\nif t['id']!='false' and (t['id']!='retry' or n>=2): pathlib.Path(t['id']+'.verified').write_text('evidence')\nprint(json.dumps({'type':'turn.completed','usage':{'input_tokens':10,'output_tokens':5}}),flush=True)\n''')
        self.verify.write_text("import os,json,pathlib,sys\nt=json.loads(os.environ['AUTONOMOUS_TASK']); p=pathlib.Path(t['id']+'.verified'); sys.exit(0 if p.exists() and p.read_text()=='evidence' else 1)\n")
    def config(self,ids,seconds=30,**extra):
        (self.root/'.autonomous/TASKS.json').write_text(json.dumps([dict(id=x,title=x,requirements=x,profile='fixture',priority=i) for i,x in enumerate(ids)]))
        c={'agent_command':[sys.executable,str(self.agent)],'verification_profiles':{'fixture':[sys.executable,str(self.verify)]},'trusted_files':[str(self.verify)],'limits':{'duration_seconds':seconds,'session_seconds':10,'max_sessions':20,'max_retries':3,'max_tokens':1000},**extra}
        self.cfg.write_text(json.dumps(c)); return c
    def run_c(self,action='run'):
        return subprocess.run([sys.executable,str(C),action,'--root',str(self.root),'--state-dir',str(self.work),'--config',str(self.cfg)],capture_output=True,text=True,timeout=40)
    def state(self): return json.loads((self.work/'STATE.json').read_text())
    def test_continuation_and_false_completion(self):
        self.config(['retry','false','next']); p=self.run_c(); self.assertEqual(p.returncode,2,p.stderr)
        s=self.state(); self.assertEqual(s['sessions'],5); self.assertEqual([t['status'] for t in s['tasks']],['verified','blocked','verified']); self.assertEqual(s['tokens'],75)
        self.assertEqual(self.run_c('resume').returncode,2); self.assertEqual(self.state()['sessions'],5)
    def test_verified_completion(self):
        self.config(['one','two']); p=self.run_c(); self.assertEqual(p.returncode,0,p.stderr); self.assertEqual(self.state()['status'],'complete')
    def test_budget_and_checkpoint(self):
        self.config(['slow'],seconds=1); p=self.run_c(); self.assertEqual(p.returncode,2,p.stderr); self.assertEqual(self.state()['status'],'budget_exhausted'); self.assertIsNone(self.state()['active_pid']); self.assertEqual(self.run_c('resume').returncode,2); self.assertEqual(self.state()['sessions'],1)
    def test_stop_and_resume(self):
        self.config(['one']); self.run_c('stop'); self.assertEqual(self.run_c().returncode,2); self.assertEqual(self.state()['sessions'],0); self.assertEqual(self.run_c('resume').returncode,0)
    def test_interrupted_checkpoint(self):
        self.config(['one']); self.run_c('stop'); self.run_c(); s=self.state(); s['active_pid']=2147483647; (self.work/'STATE.json').write_text(json.dumps(s)); self.assertEqual(self.run_c('resume').returncode,0); self.assertIn('Recovered interrupted',(self.work/'ERRORS.md').read_text())
    def test_discovery(self):
        discovery=self.base/'discover.py'; discovery.write_text("import json; print(json.dumps([dict(id='new',title='new',requirements='new',profile='fixture')]))")
        self.config(['one'],discovery_command=[sys.executable,str(discovery)]); self.assertEqual(self.run_c().returncode,0); self.assertEqual(len(self.state()['tasks']),2)
    def test_missing_agent(self):
        self.config(['one'],agent_command=['__missing_agent__']); self.assertEqual(self.run_c().returncode,3); self.assertEqual(self.state()['status'],'agent_unavailable'); self.assertIsNone(self.state()['deadline'])
if __name__=='__main__': unittest.main(verbosity=2)

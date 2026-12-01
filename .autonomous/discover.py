#!/usr/bin/env python3
"""Trusted discovery: inspect changed tracked source for concrete defects."""
import hashlib,json,os
from pathlib import Path
from diagnostics import inspect
root=Path(os.environ['AUTONOMOUS_ROOT']); issues=inspect(root)
if not issues: print('[]')
else:
    fingerprint=hashlib.sha256('\n'.join(issues).encode()).hexdigest()[:12]
    print(json.dumps([{'id':'repo-diagnostics-'+fingerprint,'title':'Resolve repository diagnostics','requirements':'\n'.join(issues)[:6000],'priority':0,'profile':'repo_diagnostics'}]))

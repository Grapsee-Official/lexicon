#!/usr/bin/env python3
"""Trusted operator-side verifier. 0=accepted, 1=needs work, 78=independent review needed."""
import hashlib,json,os,sys
from pathlib import Path
root=Path(os.environ['AUTONOMOUS_ROOT']).resolve()
task=json.loads(os.environ['AUTONOMOUS_TASK'])
def fail(message,code=1): print(message); raise SystemExit(code)
def file_hash(path): return hashlib.sha256(path.read_bytes()).hexdigest()
def files(record):
    result=record.get('files',{})
    if not isinstance(result,dict) or not result: fail('No concrete deliverables')
    for name,digest in result.items():
        path=(root/name).resolve()
        if root not in path.parents or not path.is_file() or name.startswith('.autonomous/'): fail('Invalid or missing deliverable '+name)
        if file_hash(path)!=digest: fail('Stale evidence for '+name)
    return result
if task['profile']=='repo_diagnostics':
    from diagnostics import inspect
    issues=inspect(root)
    if issues: fail('\n'.join(issues))
    print('Changed-source diagnostics passed'); raise SystemExit(0)
try:
    candidate=json.loads((root/'.autonomous/candidates'/f"{task['id']}.json").read_text())
    if candidate.get('id')!=task['id']: fail('Wrong task identity')
    delivered=files(candidate)
    for platform in ('native/android/','native/ios/'):
        if not any(name.startswith(platform) for name in delivered): fail('Missing platform source: '+platform)
    review_dir=Path(os.environ.get('AUTONOMOUS_REVIEW_DIR',str(Path(__file__).parent/'reviews'))).resolve()
    if root==review_dir or root in review_dir.parents: fail('Review directory must be external',78)
    review=review_dir/f"{task['id']}.json"
    if not review.is_file(): fail('Candidate present; independent acceptance review required',78)
    evidence=json.loads(review.read_text())
    if evidence.get('id')!=task['id'] or evidence.get('files')!=delivered: fail('Independent evidence does not match candidate',78)
    required={'functional','navigation','daylight','moonlight','accessibility','offline_truthfulness'}
    checks=evidence.get('checks',{})
    if not evidence.get('reviewer') or not evidence.get('evidence') or any(checks.get(key) is not True for key in required): fail('Independent reviewer has not accepted all criteria',78)
    print('Independent acceptance record matches current source hashes and required criteria')
except (OSError,ValueError,TypeError,KeyError) as e: fail('Missing or invalid candidate/review: '+str(e))

"""Read-only diagnostics on changed, tracked source files; no agent-provided commands."""
import ast,json,subprocess

def inspect(root):
    issues=[]
    check=subprocess.run(['git','diff','--check','HEAD'],cwd=root,capture_output=True,text=True)
    if check.returncode and check.stdout.strip(): issues.append(check.stdout.strip())
    names=subprocess.run(['git','diff','--name-only','-z','HEAD'],cwd=root,capture_output=True).stdout.split(b'\0')
    for raw in names:
        if not raw: continue
        name=raw.decode('utf-8','replace'); path=(root/name).resolve()
        if root not in path.parents or not path.is_file() or path.stat().st_size>2_000_000: continue
        if path.suffix not in {'.py','.json'}: continue
        try:
            text=path.read_text(encoding='utf-8')
            if path.suffix=='.py': ast.parse(text,filename=name)
            else: json.loads(text)
        except (SyntaxError,ValueError,UnicodeError) as exc:
            issues.append(f'{name}: {str(exc)[:500]}')
    return sorted(set(issues))

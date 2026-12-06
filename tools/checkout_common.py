import json, pathlib, subprocess
root=pathlib.Path(__file__).resolve().parents[1]
lock=json.loads((root/'common-independent.lock.json').read_text())
dest=root/'common-independent'
def git(*args): return subprocess.check_output(['git','-C',str(dest),*args],text=True).strip()
if not dest.exists():
    subprocess.check_call(['git','init',str(dest)])
    git('remote','add','origin','https://github.com/yagay/YCommon.git')
    git('fetch','--depth=1','origin',lock['commit'])
    git('checkout','--detach','FETCH_HEAD')
if git('rev-parse','HEAD')!=lock['commit']: raise SystemExit('YCommon commit mismatch')
if git('status','--porcelain','--untracked-files=all','--','common-ui/src','common-hook/src','common-media','common-build','common-version.json'): raise SystemExit('YCommon modified')
version=json.loads((dest/'common-version.json').read_text())
for key in ('version','apiMajor','sourceLayout'):
    if version[key]!=lock[key]: raise SystemExit('YCommon version mismatch: '+key)
print('Verified YCommon '+lock['version'])

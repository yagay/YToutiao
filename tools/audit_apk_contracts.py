#!/usr/bin/env python3
"""Offline DEX declaration audit for the supplied official APK. No decompiler/network needed.
The inventory names are audit evidence only, not runtime fallback names. Method declaration
presence is distinct from invocation/field/DOM and on-device effectiveness evidence.
"""
import argparse, functools, hashlib, pathlib, re, struct, zipfile
parser=argparse.ArgumentParser()
parser.add_argument("apk", type=pathlib.Path)
parser.add_argument("--targets", type=pathlib.Path, default=pathlib.Path(__file__).resolve().parent.parent/"docs/apk-17.6.9-targets.txt")
args=parser.parse_args()
roles={}
for line in args.targets.read_text().splitlines():
    if not line.strip() or line.startswith("#"): continue
    owner,*names=line.split()
    roles["L"+owner.replace(".","/")+";"]=set(names)
expected={(owner,name) for owner,names in roles.items() for name in names}
found=set(); count=0; classes=0; method_ids=0
print("APK SHA256", hashlib.file_digest(args.apk.open("rb"),"sha256").hexdigest())
with zipfile.ZipFile(args.apk) as z:
    for name in z.namelist():
        if not re.fullmatch(r"classes\d*\.dex",name):continue
        d=z.read(name)
        u=lambda p:struct.unpack_from("<I",d,p)[0]
        h=lambda p:struct.unpack_from("<H",d,p)[0]
        def leb(p):
            n=0
            for shift in range(0,35,7):
                b=d[p];p+=1;n|=(b&127)<<shift
                if b<128:return n,p
            raise ValueError("invalid ULEB128")
        sc,so,tc,to,pc,po,fc,fo,mc,mo,cc,co=struct.unpack_from("<12I",d,56)
        count+=1;classes+=cc;method_ids+=mc
        @functools.lru_cache(None)
        def st(i):
            _,p=leb(u(so+4*i))
            return d[p:d.index(0,p)].decode("utf-8","replace")
        @functools.lru_cache(None)
        def ty(i):return st(u(to+4*i))
        for i in range(cc):
            off=co+32*i;owner=ty(u(off));p=u(off+24)
            if owner not in roles or not p:continue
            sizes=[]
            for _ in range(4):n,p=leb(p);sizes.append(n)
            for n in sizes[:2]:
                for _ in range(n):_,p=leb(p);_,p=leb(p)
            for n in sizes[2:]:
                idx=0
                for _ in range(n):
                    delta,p=leb(p);idx+=delta;access,p=leb(p);code,p=leb(p)
                    off=mo+8*idx;method=st(u(off+4))
                    if method not in roles[owner]:continue
                    proto=po+12*h(off+2);params=u(proto+8)
                    types="".join(ty(h(params+4+2*j)) for j in range(u(params) if params else 0))
                    found.add((owner,method))
                    print(f"{name}\t{owner}->{method}({types}){ty(u(proto+4))}\taccess={access:x}\tcode={code:x}")
        st.cache_clear();ty.cache_clear()
missing=expected-found
print(f"DEX={count} class_defs={classes} method_ids={method_ids} owners={len(roles)} matched={len(found)}/{len(expected)}")
for owner,method in sorted(missing):print("MISSING",owner,method)
raise SystemExit(bool(missing))

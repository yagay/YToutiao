#!/usr/bin/env python3
"""Generate a verified module release manifest; never publish or sign an APK."""
import argparse, hashlib, json, pathlib, re, subprocess
p = argparse.ArgumentParser()
p.add_argument("apk", type=pathlib.Path)
p.add_argument("--aapt", default="aapt")
p.add_argument("--apksigner", default="apksigner")
p.add_argument("--notes", type=pathlib.Path)
p.add_argument("--output", type=pathlib.Path, default=pathlib.Path("latest.json"))
a = p.parse_args()
if a.apk.name != "YToutiao-release.apk": p.error("expected asset YToutiao-release.apk")
data = subprocess.check_output([a.aapt, "dump", "badging", str(a.apk)], text=True)
m = re.search(r"package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'", data)
if not m or m[1] != "com.yagay.ytoutiao" or not re.fullmatch(r"[0-9][A-Za-z0-9._-]{0,79}", m[3]) or "application-debuggable" in data:
    p.error("expected a non-debuggable YToutiao release")
certs = subprocess.check_output([a.apksigner, "verify", "--print-certs", str(a.apk)], text=True)
signers = re.findall(r"Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})", certs)
if len(signers) != 1: p.error("expected one verified signer")
size = a.apk.stat().st_size
if not 0 < size <= 64*1024*1024: p.error("APK size outside update contract")
notes = a.notes.read_text(encoding="utf-8")[:12000] if a.notes else ""
out = dict(packageName=m[1], versionCode=int(m[2]), versionName=m[3], tag="v"+m[3], channel="release",
           size=size, sha256=hashlib.sha256(a.apk.read_bytes()).hexdigest(), signerSha256=signers[0].lower(), notes=notes)
raw = json.dumps(out, ensure_ascii=False, indent=2)+"\n"
if len(raw.encode("utf-8")) > 32768: p.error("manifest exceeds 32 KiB")
a.output.write_text(raw, encoding="utf-8")
print(a.output)

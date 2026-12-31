#!/usr/bin/env python3
"""Fetch only version-pinned public OCR dependencies, verify release SHA256, and stage for deployment.
Run from repo root: python3 scripts/fetch-ocr-assets.py
This script does not access, transmit or process any document."""
import hashlib, json, pathlib, subprocess, sys, tempfile
script_dir=pathlib.Path(__file__).resolve().parent
manifest=script_dir/'ocr-assets.json'
if not manifest.exists(): manifest=script_dir.parent/'ocr-assets.json'
root=pathlib.Path.cwd()
with tempfile.TemporaryDirectory(prefix='markvacy-ocr-') as tmp:
 for row in json.loads(manifest.read_text()):
  p=root/row['path'].lstrip('/')
  p.parent.mkdir(parents=True,exist_ok=True)
  raw=pathlib.Path(tmp)/'payload'
  subprocess.run(['curl','--fail','--silent','--show-error','--location','--proto','=https','--retry','2','--max-time','120',row['source'],'-o',str(raw)],check=True)
  if row['gzip']:
   data=subprocess.check_output(['gzip','-n','-c',str(raw)])
  else:
   data=raw.read_bytes()
  if len(data)!=row['bytes'] or hashlib.sha256(data).hexdigest()!=row['sha256']:
   sys.exit(f'Asset integrity mismatch: {row["path"]}')
  p.write_bytes(data)
  print(f'OK {row["path"]} ({row["bytes"]:,} bytes)')

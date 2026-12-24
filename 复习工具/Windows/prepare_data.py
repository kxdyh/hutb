"""Local-only data packaging. Public builds must use an independently reviewed public manifest."""
import argparse, hashlib, json, gzip, pathlib, re
ap=argparse.ArgumentParser()
ap.add_argument('manifest',type=pathlib.Path)
ap.add_argument('output',type=pathlib.Path)
ap.add_argument('--scope',choices=['review','public'],required=True)
ap.add_argument('--expected-sha')
ap.add_argument('--public-approved',action='store_true',help='Only for independently reviewed and authorized structured materials; do not infer from repository visibility.')
a=ap.parse_args()
raw=a.manifest.read_bytes(); dig=hashlib.sha256(raw).hexdigest()
if a.expected_sha and dig.lower()!=a.expected_sha.lower(): raise SystemExit('Frozen input SHA256 mismatch')
doc=json.loads(raw)
b=doc.get('banks',[]); papers=doc.get('papers',[])
if a.scope=='public':
    if b and not a.public_approved: raise SystemExit('Structured questions require an explicitly reviewed public manifest.')
    if any(p.get('origin')!='upstream' and not a.public_approved for p in papers): raise SystemExit('Private paper entries are not allowed.')
    if any(p.get('origin')=='local-contribution' and ('待核' in p.get('shareStatus','') or '待审' in p.get('shareStatus','')) for p in papers): raise SystemExit('Unreviewed local entries remain; refusing publication.')
    for p in papers:
        for k in ('path','localSourcePath','sourcePath'):
            val=p.get(k) or ''
            if re.search(r'^(?:[A-Za-z]:|[/\\])',val): raise SystemExit('Absolute filename in public manifest.')
    for bank in b:
        for q in bank.get('questions',[]):
            if re.search(r'^(?:[A-Za-z]:|[/\\])',q.get('sourcePath') or ''):raise SystemExit('Absolute question sources in public manifest.')
if a.scope=='review':
    for p in papers:
        if p.get('path','').endswith('Python程序设计-年份待核-试卷扫描件.pdf'):
            p['title']='编程练习与作答（扫描件，年份待核）'
ids=[q['id'] for bank in b for q in bank['questions']]
if len(ids)!=len(set(ids)): raise SystemExit('Duplicate question IDs.')
paperids=[p['paperId'] for p in papers]
if len(paperids)!=len(set(paperids)): raise SystemExit('Duplicate paper IDs.')
a.output.mkdir(parents=True,exist_ok=True)
for name,val in [('banks.json.gz',b),('papers.json.gz',papers)]:
    with (a.output/name).open('wb') as of:
        with gzip.GzipFile(fileobj=of,mode='wb',mtime=0,compresslevel=6) as f:
            f.write(json.dumps(val,ensure_ascii=False,separators=(',',':')).encode('utf-8'))
report={'scope':a.scope,'inputSha256':dig,'banks':len(b),'questions':len(ids),'papers':len(papers),'files':{n:hashlib.sha256((a.output/n).read_bytes()).hexdigest() for n in ['banks.json.gz','papers.json.gz']}}
(a.output/'build-data.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps(report,ensure_ascii=False))
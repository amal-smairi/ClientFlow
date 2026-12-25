#!/usr/bin/env python3
"""Create checksummed MySQL snapshots; restore only into new isolated schemas."""
import argparse
from datetime import datetime,timezone
import gzip
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

def ident(name):return "`"+name.replace("`","``")+"`"
def digest(path):
    value=hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda:stream.read(1024*1024),b""):value.update(block)
    return value.hexdigest()

def rewrite_schema(sql,source,target):
    """Rewrite qualified identifiers while preserving quoted business data."""
    out=[];index=0
    while index<len(sql):
        char=sql[index]
        if char in "'\"":
            quote=char;start=index;index+=1
            while index<len(sql):
                if sql[index]=="\\":index+=2;continue
                if sql[index]==quote:
                    index+=1
                    if index<len(sql) and sql[index]==quote:index+=1;continue
                    break
                index+=1
            out.append(sql[start:index]);continue
        if sql.startswith("--",index) or char=="#":
            end=sql.find("\n",index);end=len(sql) if end<0 else end+1;out.append(sql[index:end]);index=end;continue
        if sql.startswith("/*",index) and not sql.startswith("/*!",index):
            end=sql.find("*/",index+2)
            if end<0:raise ValueError("Unterminated SQL comment")
            out.append(sql[index:end+2]);index=end+2;continue
        if char=="`":
            start=index;index+=1;name=[]
            while index<len(sql):
                if sql[index]=="`":
                    if index+1<len(sql) and sql[index+1]=="`":name.append("`");index+=2;continue
                    index+=1;break
                name.append(sql[index]);index+=1
            after=index
            while after<len(sql) and sql[after].isspace():after+=1
            out.append(ident(target) if "".join(name)==source and after<len(sql) and sql[after]=="." else sql[start:index]);continue
        if char.isalpha() or char=="_":
            start=index;index+=1
            while index<len(sql) and (sql[index].isalnum() or sql[index] in "_$"):index+=1
            word=sql[start:index];after=index
            while after<len(sql) and sql[after].isspace():after+=1
            if word.upper() in ("USE",):raise ValueError("Snapshot contains a schema-switch statement; review it manually.")
            out.append(target if word==source and after<len(sql) and sql[after]=="." else word);continue
        out.append(char);index+=1
    return "".join(out)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action",choices=["backup","restore"])
    parser.add_argument("--defaults-file",required=True,help="Private MySQL client config; credentials never enter process arguments.")
    parser.add_argument("--mysql",default="mysql");parser.add_argument("--mysqldump",default="mysqldump")
    parser.add_argument("--directory",required=True)
    parser.add_argument("--schemas",nargs="+")
    parser.add_argument("--target-prefix",default="uniq_restore")
    args=parser.parse_args()
    config=Path(args.defaults_file).resolve()
    if not config.is_file() or config.stat().st_mode&0o077:parser.error("The MySQL client configuration must be a private file (chmod 600).")
    common=[f"--defaults-file={config}"]
    def query(sql):
        result=subprocess.run([args.mysql,*common,"--batch","--skip-column-names","--execute",sql],check=True,capture_output=True,text=True)
        return result.stdout.strip()
    directory=Path(args.directory).resolve()
    if args.action=="backup":
        if not args.schemas or any(not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]{0,63}",s) for s in args.schemas):parser.error("Pass explicit valid schema names.")
        directory.mkdir(mode=0o700,parents=True,exist_ok=False)
        manifest={"format":"uniq-crm-snapshot","version":1,"createdAt":datetime.now(timezone.utc).isoformat(),"schemas":[]}
        for schema in args.schemas:
            path=directory/(schema+".sql.gz")
            command=[args.mysqldump,*common,"--single-transaction","--quick","--hex-blob","--routines","--triggers","--events","--set-gtid-purged=OFF","--no-tablespaces","--skip-add-locks","--skip-lock-tables","--skip-comments","--skip-dump-date",schema]
            with path.open("wb") as file,gzip.GzipFile(filename="",mode="wb",fileobj=file,mtime=0) as output:
                process=subprocess.Popen(command,stdout=subprocess.PIPE,stderr=subprocess.PIPE)
                for block in iter(lambda:process.stdout.read(1024*1024),b""):output.write(block)
                error=process.stderr.read();code=process.wait()
                if code:raise RuntimeError(f"Snapshot of {schema} failed (exit {code}); incomplete directory retained for review.")
            path.chmod(0o600)
            tables=query("SELECT table_name FROM information_schema.tables WHERE table_schema='"+schema+"' AND table_type='BASE TABLE' ORDER BY table_name").splitlines()
            counts={table:int(query("SELECT COUNT(*) FROM "+ident(schema)+"."+ident(table))) for table in tables if table}
            manifest["schemas"].append({"source":schema,"file":path.name,"sha256":digest(path),"rowCounts":counts})
        (directory/"manifest.json").write_text(json.dumps(manifest,indent=2)+"\n")
        (directory/"manifest.json").chmod(0o600)
        print(f"Snapshot complete: {len(manifest['schemas'])} schemas, checksums and row counts recorded.")
        return
    if not re.fullmatch(r"uniq_(restore|test)[a-z0-9_]{0,24}",args.target_prefix):parser.error("Restore targets must use a new uniq_restore* or uniq_test* prefix.")
    manifest=json.loads((directory/"manifest.json").read_text())
    if manifest.get("format")!="uniq-crm-snapshot" or manifest.get("version")!=1:parser.error("Unsupported snapshot format.")
    restored=[]
    for entry in manifest["schemas"]:
        source=entry["source"]
        if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]{0,63}",source):raise ValueError("Invalid source schema")
        path=directory/entry["file"]
        if path.parent!=directory or digest(path)!=entry["sha256"]:raise ValueError("Snapshot checksum or path validation failed")
        target=(args.target_prefix+"_"+source)[:64]
        if query("SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name='"+target+"'")!="0":raise ValueError("Restore target already exists; no schemas were overwritten.")
        with gzip.open(path,"rt",encoding="utf-8") as file:sql=file.read()
        # Application migrations use no stored programs. Restoring custom stored
        # programs requires a separate review of their cross-schema side effects.
        if re.search(r"\bCREATE\s+(?:DEFINER\s*=.*?\s+)?(?:EVENT|TRIGGER|PROCEDURE|FUNCTION)\b",sql,re.I):raise ValueError("Stored programs require manual review before isolated restoration.")
        sql=rewrite_schema(sql,source,target)
        query("CREATE DATABASE "+ident(target)+" CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci")
        subprocess.run([args.mysql,*common,"--database",target],input=sql,text=True,check=True,capture_output=True)
        actual={table:int(query("SELECT COUNT(*) FROM "+ident(target)+"."+ident(table))) for table in entry["rowCounts"]}
        if actual!=entry["rowCounts"]:raise ValueError("Restored row counts do not match the snapshot manifest.")
        restored.append({"source":source,"target":target,"rowCountsVerified":True})
    (directory/(args.target_prefix+"-restore-report.json")).write_text(json.dumps(restored,indent=2)+"\n")
    print(f"Restored {len(restored)} schemas into new targets; all table row counts reconcile.")

if __name__=="__main__":main()

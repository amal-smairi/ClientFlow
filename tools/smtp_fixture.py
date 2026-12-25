#!/usr/bin/env python3
"""Local SMTP acceptance sink. Stores private fixture messages and never relays."""
import argparse
from datetime import datetime,timezone
import json
from pathlib import Path
import socketserver
import uuid

ROOT=Path(__file__).resolve().parents[1]
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--directory',default=str(ROOT/'.runtime/smtp-fixture'))
    args=parser.parse_args();directory=Path(args.directory).resolve()
    if ROOT/'.runtime' not in directory.parents:
        parser.error('Use a private directory under this workspace .runtime/.')
    directory.mkdir(parents=True,mode=0o700,exist_ok=True);directory.chmod(0o700)
    class Handler(socketserver.StreamRequestHandler):
        def reply(self,text):self.wfile.write((text+'\r\n').encode('ascii'));self.wfile.flush()
        def handle(self):
            self.request.settimeout(15);sender='';recipients=[];self.reply('220 uniq-fixture ESMTP')
            while True:
                line=self.rfile.readline(4097)
                if not line or len(line)>4096:return
                text=line.decode('utf-8',errors='replace').strip();command=text.split(' ',1)[0].upper()
                if command in ['EHLO','HELO']:self.reply('250-uniq-fixture\r\n250 SIZE 262144')
                elif command=='MAIL':sender=text[5:];recipients=[];self.reply('250 Sender accepted')
                elif command=='RCPT':
                    if len(recipients)>=50:self.reply('452 Too many recipients')
                    else:recipients.append(text[5:]);self.reply('250 Recipient accepted')
                elif command=='DATA':
                    if not recipients:self.reply('503 A recipient is required');continue
                    self.reply('354 End with a dot');data=bytearray();oversize=False
                    while True:
                        raw=self.rfile.readline(262146)
                        if not raw:return
                        if raw in [b'.\r\n',b'.\n']:break
                        if raw.startswith(b'..'):raw=raw[1:]
                        if len(data)+len(raw)>262144:oversize=True
                        if not oversize:data.extend(raw)
                    if oversize:self.reply('552 Message exceeds fixture limit');continue
                    key=uuid.uuid4().hex;message=directory/(key+'.eml');message.write_bytes(data);message.chmod(0o600)
                    metadata=directory/(key+'.json');metadata.write_text(json.dumps({'id':key,'receivedAt':datetime.now(timezone.utc).isoformat(),'sender':sender,'recipients':recipients,'file':message.name})+'\n');metadata.chmod(0o600)
                    self.reply('250 Stored locally; no external delivery')
                elif command=='RSET':sender='';recipients=[];self.reply('250 Reset')
                elif command=='NOOP':self.reply('250 OK')
                elif command=='QUIT':self.reply('221 Closing');return
                else:self.reply('502 Command not implemented')
    class Server(socketserver.ThreadingTCPServer):allow_reuse_address=True;daemon_threads=True
    with Server(('127.0.0.1',11025),Handler) as server:
        print('SMTP fixture listening on127.0.0.1:11025; no external relay.',flush=True);server.serve_forever()

if __name__=='__main__':main()

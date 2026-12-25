#!/usr/bin/env python3
"""Serialize Maven reactors that share target artifacts in this workspace."""
import fcntl
from pathlib import Path
import subprocess
import sys
ROOT=Path(__file__).resolve().parents[1]
state=ROOT/".runtime";state.mkdir(exist_ok=True)
with (state/"maven-reactor.lock").open("a") as lock:
    try:fcntl.flock(lock,fcntl.LOCK_EX|fcntl.LOCK_NB)
    except BlockingIOError:
        print("Waiting for the workspace Maven verification lock.",flush=True)
        fcntl.flock(lock,fcntl.LOCK_EX)
    raise SystemExit(subprocess.call(["mvn",*sys.argv[1:]],cwd=ROOT))

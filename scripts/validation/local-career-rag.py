#!/usr/bin/env python3
"""Offline research CLI. Use only non-personal, authorized context, local model required."""
import argparse,json,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'ai-engine'))
from stageflow_nlp.career_rag import advise,local_ollama
p=argparse.ArgumentParser(); p.add_argument('--context',type=Path,required=True); p.add_argument('--model',required=True); p.add_argument('--question',required=True); p.add_argument('--confirm-local-authorized-context',action='store_true',required=True); a=p.parse_args()
print(json.dumps(advise(a.question,json.loads(a.context.read_text()),lambda messages:local_ollama(a.model,messages)),ensure_ascii=False,indent=2))

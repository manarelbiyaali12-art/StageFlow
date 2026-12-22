"""Single-process document worker. No network or persistent storage required."""
import json
import os
import resource
import sys
from dataclasses import asdict
from .documents import extract, DocumentRejected, MAX_BYTES

if __name__ == '__main__':
    resource.setrlimit(resource.RLIMIT_CPU, (35, 35))
    resource.setrlimit(resource.RLIMIT_AS, (1536*1024*1024, 1536*1024*1024))
    try:
        result = asdict(extract(sys.stdin.buffer.read(MAX_BYTES + 1), tessdata=os.environ.get('STAGEFLOW_TESSDATA')))
        result['text'] = result['text'][:60000]
    except DocumentRejected as exc:
        result = {'code': exc.code}
    print(json.dumps(result, ensure_ascii=True))

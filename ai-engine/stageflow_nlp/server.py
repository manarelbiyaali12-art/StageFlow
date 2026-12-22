"""Private, bounded NLP HTTP service. Never publish its port on the host."""
from functools import lru_cache
import hmac
import json
import math
import os
import signal
import subprocess
import sys
import threading
import tempfile
import time
from pathlib import Path
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from .engine import analyse

MAX_BODY = 8 * 1024 * 1024
MAX_OFFERS = 300
TOKEN = os.environ.get('AI_ENGINE_TOKEN', '')
OCR_LIMIT = threading.BoundedSemaphore(1)
MATCH_LIMIT = threading.BoundedSemaphore(2)


@lru_cache(maxsize=256)
def offer_concepts(text):
    # Only offer descriptions; immutable result, bounded memory. Never cache candidate profiles.
    return frozenset(analyse(text).claimed())


def match_batch(payload):
    if not isinstance(payload, dict) or not isinstance(payload.get('profile'), str):
        raise ValueError('invalid-profile')
    profile = payload['profile']
    offers = payload.get('offers')
    if len(profile) > 65000 or not isinstance(offers, list) or len(offers) > MAX_OFFERS:
        raise ValueError('invalid-size')
    validated, seen = [], set()
    for offer in offers:
        if not isinstance(offer, dict) or type(offer.get('id')) is not int or not isinstance(offer.get('text'), str):
            raise ValueError('invalid-offer')
        i, text = offer['id'], offer['text']
        if i in seen or len(text) > 10000:
            raise ValueError('invalid-offer')
        if not 0 < i <= 2**63-1:
            raise ValueError('invalid-id')
        seen.add(i)
        validated.append((i, text))
    # Reject invalid batches before expensive parsing or populating the cache.
    p = analyse(profile).claimed()
    out = []
    for i, text in validated:
        o = offer_concepts(text)
        shared = sorted(p & o)
        score = None if min(len(p), len(o)) < 2 else len(shared) / math.sqrt(len(p)*len(o))
        out.append(dict(id=i, score=score, shared=shared, profileConcepts=len(p), offerConcepts=len(o)))
    return {'engine': 'python-concepts-v1', 'results': out}


def extract_isolated(data):
    # Worker owns the entire parse/OCR process tree. On timeout kill descendants too.
    with tempfile.TemporaryDirectory(prefix='sf-worker-') as tmp:
        proc = subprocess.Popen([sys.executable, '-m', 'stageflow_nlp.worker'], stdin=subprocess.PIPE,
                                stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, start_new_session=True,
                                cwd=Path(__file__).resolve().parents[1],
                                env={**{k:v for k,v in os.environ.items() if k in {'PATH','LANG','LC_ALL','LC_CTYPE','TESSDATA_PREFIX','STAGEFLOW_TESSDATA'}}, 'TMPDIR': tmp, 'OMP_THREAD_LIMIT': '1', 'PYTHONIOENCODING': 'utf-8'})
        try:
            output, _ = proc.communicate(data, timeout=40)
        except subprocess.TimeoutExpired:
            os.killpg(proc.pid, signal.SIGKILL)
            proc.communicate()
            return 503, {'code': 'document-timeout'}
    if proc.returncode or len(output) > 500000:
        return 422, {'code': 'document-rejected'}
    try:
        result = json.loads(output)
    except ValueError:
        return 422, {'code': 'document-rejected'}
    return (422 if 'code' in result else 200), result


class Handler(BaseHTTPRequestHandler):
    def setup(self):
        super().setup()
        self.connection.settimeout(10)

    def log_message(self, *args):
        pass  # No user documents, URLs, or credentials in logs.

    def reply(self, status, payload):
        data = json.dumps(payload, ensure_ascii=False, allow_nan=False).encode('utf-8')
        self.send_response(status)
        self.send_header('Content-Type', 'application/json; charset=utf-8')
        self.send_header('Cache-Control', 'no-store')
        self.send_header('Content-Length', str(len(data)))
        self.end_headers()
        try:
            self.wfile.write(data)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def do_GET(self):
        self.reply(200 if self.path == '/health' else 404, {'status': 'up'} if self.path == '/health' else {'code': 'not-found'})

    def read_bounded_body(self, size):
        # Total body budget, not just a timeout between successive bytes.
        deadline = time.monotonic() + 10
        data = bytearray()
        while len(data) < size:
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise TimeoutError('body deadline')
            self.connection.settimeout(remaining)
            chunk = self.rfile.read1(min(65536, size-len(data)))
            if not chunk:
                break
            data.extend(chunk)
        self.connection.settimeout(10)
        return bytes(data)

    def do_POST(self):
        if len(self.headers.get_all('Authorization', [])) != 1 or not TOKEN or not hmac.compare_digest(self.headers.get('Authorization', '').encode(), ('Bearer ' + TOKEN).encode()):
            return self.reply(401, {'code': 'unauthorized'})
        if self.path not in ('/v1/match', '/v1/extract'):
            return self.reply(404, {'code': 'not-found'})
        extract = self.path == '/v1/extract'
        if self.headers.get('Transfer-Encoding') or len(self.headers.get_all('Content-Length', [])) != 1:
            return self.reply(400, {'code': 'invalid-length'})
        try:
            size = int(self.headers['Content-Length'])
        except (ValueError, TypeError):
            return self.reply(400, {'code': 'invalid-length'})
        if not 0 < size <= (5*1024*1024 if extract else MAX_BODY):
            return self.reply(413, {'code': 'invalid-size'})
        if len(self.headers.get_all('Content-Type', [])) != 1 or self.headers.get_content_type() != ('application/pdf' if extract else 'application/json'):
            return self.reply(415, {'code': 'invalid-type'})
        limit = OCR_LIMIT if extract else MATCH_LIMIT
        if not limit.acquire(timeout=0.15 if not extract else 0):
            return self.reply(503, {'code': 'busy'})
        try:
            data = self.read_bounded_body(size)
            if len(data) != size:
                return self.reply(400, {'code': 'incomplete-body'})
            if extract:
                status, result = extract_isolated(data)
            else:
                status, result = 200, match_batch(json.loads(data))
            return self.reply(status, result)
        except (ValueError, UnicodeError, RecursionError):
            return self.reply(400, {'code': 'invalid-input'})
        except (OSError, TimeoutError):
            return self.reply(503, {'code': 'unavailable'})
        finally:
            limit.release()


class BoundedServer(ThreadingHTTPServer):
    daemon_threads = True
    def __init__(self, *args, **kwargs):
        self.slots = threading.BoundedSemaphore(8)
        super().__init__(*args, **kwargs)
    def process_request(self, request, address):
        if not self.slots.acquire(blocking=False):
            self.shutdown_request(request)
            return
        try:
            super().process_request(request, address)
        except BaseException:
            self.slots.release()
            raise
    def process_request_thread(self, request, address):
        try:
            super().process_request_thread(request, address)
        finally:
            self.slots.release()


def main():
    if len(TOKEN) < 32:
        raise SystemExit('AI_ENGINE_TOKEN must have at least 32 characters')
    BoundedServer((os.environ.get('AI_BIND', '127.0.0.1'), 8090), Handler).serve_forever()

if __name__ == '__main__':
    main()

"""Verify an operator-approved manifest before loading local encoder weights.
The manifest itself must be obtained via a trusted, independent channel.
"""
import hashlib
import json
from pathlib import Path


def verify_manifest(directory, manifest):
    root = Path(directory).resolve(strict=True)
    expected = json.loads(Path(manifest).read_text(encoding='utf8'))
    if not isinstance(expected, dict) or not expected:
        raise ValueError('non-empty file-to-sha256 manifest required')
    files = {}
    for path in root.rglob('*'):
        if path.is_symlink():
            raise ValueError('symlink in model directory')
        if path.is_file():
            name = path.relative_to(root).as_posix()
            if path.suffix.lower() in {'.py', '.pyc', '.pkl', '.pickle', '.pt', '.bin', '.pth'}:
                raise ValueError('executable or unsafe model format')
            with path.open('rb') as f:
                files[name] = hashlib.file_digest(f, 'sha256').hexdigest()
    if not any(name.endswith('.safetensors') for name in files):
        raise ValueError('missing safetensors')
    if files != expected:
        raise ValueError('checkpoint does not match approved manifest')
    return files

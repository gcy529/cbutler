#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""从 ci/binary-assets/ 还原仓库内的 keystore 与图片二进制资源（纯标准库）。"""
import base64
import hashlib
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def main():
    mpath = os.path.join(ROOT, 'ci', 'binary-assets', 'manifest.json')
    with open(mpath, encoding='utf-8') as f:
        manifest = json.load(f)
    for rel, meta in sorted(manifest.items()):
        asset = os.path.join(ROOT, meta['asset'])
        with open(asset, encoding='ascii') as f:
            raw = base64.b64decode(f.read())
        if len(raw) != meta['size'] or hashlib.sha256(raw).hexdigest() != meta['sha256']:
            raise SystemExit('binary asset checksum mismatch: ' + rel)
        target = os.path.join(ROOT, rel)
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with open(target, 'wb') as f:
            f.write(raw)
        print('restored', rel, len(raw))


if __name__ == '__main__':
    main()

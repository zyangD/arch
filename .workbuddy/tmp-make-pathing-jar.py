# -*- coding: utf-8 -*-
"""Build a pathing jar whose MANIFEST.MF Class-Path references every jar in E:/repository."""
import os, zipfile

REPO = r'E:\repository'
OUT = os.path.join(REPO, 'arch-pathing.jar')

jars = []
for root, dirs, files in os.walk(REPO):
    for f in files:
        if f.endswith('.jar') and not f.endswith(('sources.jar', 'javadoc.jar')):
            rel = os.path.relpath(os.path.join(root, f), REPO).replace('\\', '/')
            jars.append(rel)
jars.sort()
# Class-Path entries are URL style; encode spaces defensively (none expected in E:\repository)
attrs = 'Class-Path: ' + ' '.join(jars) + '\n'

# Manifest spec: each line max 72 bytes; continuation lines start with a single space
def wrap(value_line):
    # value_line: full attribute value already joined
    lines = []
    line = 'Class-Path: '
    limit = 72
    for token in value_line[len('Class-Path: '):].split(' '):
        cand = token if not line.strip() else line + ' ' + token
        if len(cand.encode('utf-8')) <= limit:
            line = cand if line.strip() else line + token
        else:
            lines.append(line)
            line = ' ' + token
            while len(line.encode('utf-8')) > limit:
                lines.append(line[:limit])
                line = ' ' + line[limit:]
    lines.append(line)
    return '\r\n'.join(lines) + '\r\n'

manifest = 'Manifest-Version: 1.0\r\n' + wrap(attrs)

with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as z:
    z.writestr('META-INF/MANIFEST.MF', manifest)

print('wrote', OUT, 'with', len(jars), 'jars,', len(manifest), 'bytes manifest')

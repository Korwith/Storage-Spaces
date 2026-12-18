"""Publishes a tagged release's zips (the build job's artifacts, unchanged) to Modrinth.

    python3 ci/modrinth.py --tag v1.3 --label                     -> "1.3 build 1" (fails on a bad tag)
    python3 ci/modrinth.py --tag v1.3-build2 --dist dist [--changelog FILE] [--dry-run]

Tags: vVERSION is build 1 of that Storage Spaces version, vVERSION-buildN is build N (a rebuild of the same
version with small changes). VERSION must be the plugin's version in mod_KirmodStorageSpaces.java
(new KirPlugin("Storage Spaces", "VERSION", ...)), and every zip must carry it.

Every Minecraft version in versions/ (ci/layout.py --list) must have its zip in --dist:
mod_KirmodStorageSpaces-VERSION-mcMC.zip. Each becomes its own version of the Modrinth project:

    Storage Spaces 1.3 build 2 for 1.7.10        version number 1.3-b2+1.7.10

Every version lists Kirmod (MODRINTH_KIRMOD, default kirmod) as a required dependency.

A version number the project already has is skipped, so re-running a tag's workflow only uploads what is
missing. The uploads run in parallel.

Needs MODRINTH_TOKEN (scopes: Create versions, Read versions, Read projects). MODRINTH_PROJECT is the
project's slug or ID (default storage-spaces); MODRINTH_API overrides the API
(https://staging-api.modrinth.com/v2 for a test run).
"""
import argparse
import concurrent.futures
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
API = os.environ.get('MODRINTH_API', 'https://api.modrinth.com/v2').rstrip('/')
USER_AGENT = 'Korwith/Storage-Spaces-CI (github.com/Korwith/Storage-Spaces)'
LOADERS = ['modloader']  # Risugami's, through Kirmod
WORKERS = 6

TAG = re.compile(r'^v(?P<ver>[0-9][0-9A-Za-z.]*?)(?:-build(?P<build>[1-9][0-9]*))?$')
ZIP = re.compile(r'^mod_KirmodStorageSpaces-(?P<ver>[^-]+)-mc(?P<mc>.+)\.zip$')


def plugin_version():
    src = open(os.path.join(ROOT, 'src/net/minecraft/src/mod_KirmodStorageSpaces.java'), encoding='utf-8').read()
    return re.search(r'new KirPlugin\("Storage Spaces", "([^"]*)"', src).group(1)


def minecraft_versions():
    out = subprocess.run([sys.executable, os.path.join(ROOT, 'ci/layout.py'), '--list'],
                         check=True, capture_output=True, text=True).stdout
    return out.split()


def parse_tag(tag):
    """(version, build) of a release tag; exits on a tag that isn't one, or names another version."""
    m = TAG.match(tag)
    if not m:
        sys.exit('modrinth: tag %r is not vVERSION or vVERSION-buildN' % tag)
    ver, build = m.group('ver'), int(m.group('build') or 1)
    if ver != plugin_version():
        sys.exit('modrinth: tag %s is version %s, but the plugin is version %s' % (tag, ver, plugin_version()))
    return ver, build


def mc_label(mc):
    """'Alpha 1.2.6', 'Beta 1.7.3', '1.8.9' (as Kirmod's ci/modrinth.py)."""
    return {'a': 'Alpha ', 'b': 'Beta '}.get(mc[:1], '') + (mc[1:] if mc[:1] in 'ab' else mc)


def request(method, path, body=None, content_type=None, token=None, tries=4):
    url = path if path.startswith('http') else API + path
    headers = {'User-Agent': USER_AGENT}
    if token:
        headers['Authorization'] = token
    if content_type:
        headers['Content-Type'] = content_type
    for attempt in range(tries):
        req = urllib.request.Request(url, data=body, method=method, headers=headers)
        try:
            with urllib.request.urlopen(req, timeout=300) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            text = e.read().decode('utf-8', 'replace')
            if (e.code == 429 or e.code >= 500) and attempt + 1 < tries:
                time.sleep(int(e.headers.get('X-Ratelimit-Reset') or 0) or 5 * (attempt + 1))
                continue
            raise RuntimeError('%s %s: HTTP %d %s' % (method, url, e.code, text)) from None
        except urllib.error.URLError as e:
            if attempt + 1 < tries:
                time.sleep(5 * (attempt + 1))
                continue
            raise RuntimeError('%s %s: %s' % (method, url, e.reason)) from None


def multipart(data, path):
    boundary = uuid.uuid4().hex
    name = os.path.basename(path)
    with open(path, 'rb') as f:
        content = f.read()
    body = b''.join([
        ('--%s\r\nContent-Disposition: form-data; name="data"\r\nContent-Type: application/json\r\n\r\n'
         % boundary).encode(), json.dumps(data).encode(), b'\r\n',
        ('--%s\r\nContent-Disposition: form-data; name="file"; filename="%s"\r\n'
         'Content-Type: application/zip\r\n\r\n' % (boundary, name)).encode(), content, b'\r\n',
        ('--%s--\r\n' % boundary).encode()])
    return body, 'multipart/form-data; boundary=' + boundary


def plan(dist, ver, build, changelog):
    """One upload per Minecraft version, in versions/ order; exits if a zip is missing."""
    zips = {}
    for name in os.listdir(dist):
        m = ZIP.match(name)
        if m:
            if m.group('ver') != ver:
                sys.exit('modrinth: %s is not Storage Spaces %s' % (name, ver))
            zips[m.group('mc')] = os.path.join(dist, name)
    uploads, missing = [], []
    for mc in minecraft_versions():
        path = zips.get(mc)
        if not path:
            missing.append(mc)
            continue
        uploads.append((path, {
            'name': 'Storage Spaces %s build %d for %s' % (ver, build, mc_label(mc)),
            'version_number': '%s-b%d+%s' % (ver, build, mc),
            'changelog': changelog,
            'dependencies': [],
            'game_versions': [mc],
            'version_type': 'release',
            'loaders': LOADERS,
            'featured': False,
            'status': 'listed',
            'file_parts': ['file'],
            'primary_file': 'file',
        }))
    if missing:
        sys.exit('modrinth: no zip in %s for %s' % (dist, ', '.join(missing)))
    return uploads


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--tag', required=True, help='the release tag: vVERSION or vVERSION-buildN')
    ap.add_argument('--label', action='store_true', help='print "VERSION build N" for the tag and exit')
    ap.add_argument('--dist', default=os.path.join(ROOT, 'dist'), help='the folder holding the zips')
    ap.add_argument('--changelog', help='a file whose text becomes every version\'s changelog')
    ap.add_argument('--dry-run', action='store_true', help='print what would be uploaded, upload nothing')
    args = ap.parse_args()

    ver, build = parse_tag(args.tag)
    if args.label:
        print('%s build %d' % (ver, build))
        return
    changelog = open(args.changelog, encoding='utf-8').read().strip() if args.changelog else ''
    uploads = plan(args.dist, ver, build, changelog or 'Storage Spaces %s build %d.' % (ver, build))

    token = os.environ.get('MODRINTH_TOKEN')
    project = os.environ.get('MODRINTH_PROJECT') or 'storage-spaces'
    kirmod = os.environ.get('MODRINTH_KIRMOD') or 'kirmod'
    if args.dry_run and not token:
        for path, data in uploads:
            print('would upload %s as %s (%s)' % (os.path.basename(path), data['version_number'], data['name']))
        return
    if not token:
        sys.exit('modrinth: MODRINTH_TOKEN is not set')

    project_id = request('GET', '/project/' + urllib.parse.quote(project), token=token)['id']
    kirmod_id = request('GET', '/project/' + urllib.parse.quote(kirmod), token=token)['id']
    have = {v['version_number'] for v in
            request('GET', '/project/%s/version?include_changelog=false' % project_id, token=token)}
    todo = []
    for path, data in uploads:
        if data['version_number'] in have:
            print('skip %s: %s is already on Modrinth' % (os.path.basename(path), data['version_number']))
        else:
            data['project_id'] = project_id
            data['dependencies'] = [{'project_id': kirmod_id, 'dependency_type': 'required'}]
            todo.append((path, data))
    if args.dry_run:
        for path, data in todo:
            print('would upload %s as %s (%s)' % (os.path.basename(path), data['version_number'], data['name']))
        return

    def upload(item):
        path, data = item
        body, content_type = multipart(data, path)
        v = request('POST', '/version', body, content_type, token)
        return '%s -> %s (%s)' % (os.path.basename(path), data['version_number'], v['id'])

    failed = 0
    with concurrent.futures.ThreadPoolExecutor(WORKERS) as pool:
        futures = {pool.submit(upload, item): item for item in todo}
        for fut in concurrent.futures.as_completed(futures):
            try:
                print('uploaded ' + fut.result())
            except Exception as e:  # report every failure, not just the first
                failed += 1
                print('::error::%s: %s' % (os.path.basename(futures[fut][0]), e))
    print('%d uploaded, %d skipped, %d failed' % (len(todo) - failed, len(uploads) - len(todo), failed))
    if failed:
        sys.exit(1)


if __name__ == '__main__':
    main()

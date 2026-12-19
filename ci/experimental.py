"""Publishes the newest build of main as the rolling `experimental` pre-release, for Kirmod Updater.

    python3 ci/experimental.py --dist dist --name "Kirmod"

Run by the workflow's `experimental` job after every push to main, with the run's mod zips in dist/. The workflow
runs' artifacts can only be downloaded with a GitHub sign-in (and expire), so the Experimental channel of Kirmod
Updater (github.com/Korwith/Kirmod-Updater) reads this pre-release instead, through GitHub's public API:

- the tag `experimental` is moved to the commit that was built (created the first time);
- the release `experimental` is created as a pre-release (so it is never the repository's "latest" release, which
  the Releases channel reads), or retitled "<name> experimental: main @ <commit>" (the updater shows the commit);
- every zip in dist/ is uploaded, replacing the file of the same name;
- a file left from an earlier build of the same mod and Minecraft version under another name (the version in the
  name went up: mod_Kirmod-1.40-mc1.0.zip after mod_Kirmod-1.41-mc1.0.zip is uploaded) is deleted. A version whose
  build failed this time keeps its last file.

Kept the same in Kirmod, Kirmod Extras, Storage Spaces and Kirmod Updater. Needs gh (GH_TOKEN with contents: write),
git with push access (actions/checkout's token), GITHUB_REPOSITORY and GITHUB_SHA.
"""
import argparse
import json
import os
import re
import subprocess
import sys

TAG = 'experimental'

# mod_Kirmod-Lite-1.40-mcb1.7.3.zip: the mod, its version, its Minecraft version (as Kirmod Updater reads them).
NAME = re.compile(r'^(mod_[A-Za-z0-9]+(?:-Lite)?)-([0-9][^-]*)-mc(.+)\.(?:zip|jar)$')


def run(*cmd, capture=False, check=True):
    print('+ ' + ' '.join(cmd), flush=True)
    result = subprocess.run(cmd, check=False, text=True, stdout=subprocess.PIPE if capture else None)
    if check and result.returncode != 0:
        sys.exit('experimental: %s failed (%d)' % (cmd[0], result.returncode))
    return result


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--dist', required=True, help='folder holding the mod zips of this run')
    ap.add_argument('--name', required=True, help='the mod, for the release title ("Kirmod")')
    args = ap.parse_args()

    repo = os.environ['GITHUB_REPOSITORY']
    sha = os.environ['GITHUB_SHA']
    files = sorted(f for f in os.listdir(args.dist) if NAME.match(f)) if os.path.isdir(args.dist) else []
    if not files:
        print('experimental: no mod zips in %s (every build failed?): the pre-release keeps its files' % args.dist)
        return

    subject = run('git', 'log', '-1', '--format=%s', sha, capture=True).stdout.strip()
    date = run('git', 'log', '-1', '--format=%cd', '--date=format:%Y-%m-%d %H:%M UTC', sha, capture=True,
               check=False).stdout.strip()
    title = '%s experimental: main @ %s' % (args.name, sha[:7])
    notes = '\n'.join([
        'The newest build of `main`, for [Kirmod Updater](https://github.com/Korwith/Kirmod-Updater)\'s Experimental '
        'channel. **Not a release:** it can be unfinished or broken.',
        '',
        'Built from [`%s`](https://github.com/%s/commit/%s) (%s), %s.' % (sha[:7], repo, sha, subject, date),
        '',
        'Replaced on every push to `main`. Tagged versions are the other releases.',
    ])

    # The tag follows main (moved by force: it is the only tag that ever moves).
    run('git', 'push', '--force', 'origin', '%s:refs/tags/%s' % (sha, TAG))

    exists = run('gh', 'release', 'view', TAG, '--repo', repo, '--json', 'tagName', capture=True,
                 check=False).returncode == 0
    if exists:
        run('gh', 'release', 'edit', TAG, '--repo', repo, '--prerelease', '--title', title, '--notes', notes)
    else:
        run('gh', 'release', 'create', TAG, '--repo', repo, '--prerelease', '--verify-tag',
            '--title', title, '--notes', notes)

    run('gh', 'release', 'upload', TAG, '--repo', repo, '--clobber', *[os.path.join(args.dist, f) for f in files])

    built = {}
    for f in files:
        m = NAME.match(f)
        built[(m.group(1), m.group(3))] = f
    assets = json.loads(run('gh', 'release', 'view', TAG, '--repo', repo, '--json', 'assets',
                            capture=True).stdout)['assets']
    for asset in assets:
        m = NAME.match(asset['name'])
        if m and built.get((m.group(1), m.group(3)), asset['name']) != asset['name']:
            run('gh', 'release', 'delete-asset', TAG, asset['name'], '--repo', repo, '--yes')

    print('experimental: %d files on https://github.com/%s/releases/tag/%s' % (len(files), repo, TAG))


if __name__ == '__main__':
    main()

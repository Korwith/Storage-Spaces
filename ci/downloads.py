"""Writes the downloads page (README.md of the `downloads` branch): each version's newest main-branch artifact.

    python3 ci/downloads.py [--repo OWNER/NAME] [--kirmod DIR] [--out FILE]

The same page as Kirmod's and Kirmod Extras' downloads branches: it is built from Kirmod's own ci/downloads.py (badges,
artifact lookup, OptiFine column, build details), so all three look alike and stay so. KIRMOD_DIR (or --kirmod) is the
Kirmod checkout (default: <repo>/kirmod if present, else <repo>/../Kirmod), as for ci/layout.py.
"""
import argparse
import importlib.util
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPO = 'Korwith/Storage-Spaces'
NAME = re.compile(r'^mod_KirmodStorageSpaces-(?P<ver>[^-]+)-mc(?P<mc>.+)\.zip$')
TEAL = '1b998b'


def fail(msg):
    sys.exit('downloads: ' + msg)


def kirmod_downloads(arg):
    """Kirmod's ci/downloads.py, imported from the Kirmod checkout."""
    path = arg or os.environ.get('KIRMOD_DIR')
    if not path:
        path = os.path.join(ROOT, 'kirmod')
        if not os.path.isdir(path):
            path = os.path.join(ROOT, '..', 'Kirmod')
    script = os.path.join(os.path.abspath(path), 'ci', 'downloads.py')
    if not os.path.isfile(script):
        fail('Kirmod with ci/downloads.py not found in %s (set KIRMOD_DIR or --kirmod)' % path)
    spec = importlib.util.spec_from_file_location('kirmod_downloads', script)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def page(kd, versions, repo):
    arts = kd.newest_artifacts(repo, NAME, {('full', v) for v in versions})
    kir = kd.newest_artifacts(kd.KIRMOD_REPO, kd.KIRMOD_NAME, {(e, v) for v in versions for e in ('full', 'lite')})
    vdir = kd.optifine.VERSIONS
    out = kd.header('Storage Spaces Downloads', repo, [
        '[![Storage Spaces](%s)](https://github.com/%s)' % (kd.badge('Storage Spaces', kd.latest(arts), TEAL), repo),
        '[![Kirmod](%s)](%s)' % (kd.badge('Requires', 'Kirmod', kd.GREEN), kd.KIRMOD_PAGE),
        '[![Kirmod Extras](%s)](%s)' % (kd.badge('Kirmod Extras', 'downloads', kd.PURPLE), kd.EXTRAS_PAGE)],
        'The newest build of `main` for each Minecraft version.')
    out += ['| Minecraft | Storage Spaces | Kirmod | Kirmod Lite | OptiFine |', '|:--|:--|:--|:--|:--|']
    for mc in versions:
        out.append('| **%s** | %s | %s | %s | %s |' % (
            kd.mc_label(mc), kd.button(repo, arts.get(('full', mc)), 'Download', TEAL),
            kd.button(kd.KIRMOD_REPO, kir.get(('full', mc)), 'Kirmod', kd.GREEN),
            kd.button(kd.KIRMOD_REPO, kir.get(('lite', mc)), 'Lite', kd.BLUE), kd.optifine_cell(vdir, mc)))
    out += ['', '- **Storage Spaces**: the plugin; goes in `.minecraft/mods/`.',
            '- **Kirmod / Kirmod Lite**: Storage Spaces needs one of them (1.39 or later), for the same Minecraft '
            'version.',
            '- **OptiFine**: optional, and not inside Kirmod\'s zips. This is the build made for that version of '
            'Kirmod, from [OptiArchive](https://github.com/%s); install it into the game jar to turn on Kirmod\'s '
            'OptiFine tab (grayed out without it).' % kd.optifine.REPO, '']
    out += kd.details_table([(kd.mc_label(mc), [('Storage Spaces', kd.details(repo, arts.get(('full', mc))))])
                             for mc in versions])
    return '\n'.join(out) + '\n'


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('--repo', default=REPO, help='the repository whose artifacts are listed (default: %s)' % REPO)
    ap.add_argument('--kirmod', help='checkout of the Kirmod repository (default: $KIRMOD_DIR, ./kirmod, ../Kirmod)')
    ap.add_argument('--out', default='-', help='file to write (default: stdout)')
    args = ap.parse_args()

    kd = kirmod_downloads(args.kirmod)
    vdir = os.path.join(ROOT, 'versions')
    versions = sorted((v for v in os.listdir(vdir) if os.path.isdir(os.path.join(vdir, v))),
                      key=kd.optifine.version_key)
    text = page(kd, versions, args.repo)
    if args.out == '-':
        sys.stdout.write(text)
    else:
        with open(args.out, 'w', encoding='utf-8') as fh:
            fh.write(text)


if __name__ == '__main__':
    main()

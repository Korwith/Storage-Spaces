"""Lays out one Storage Spaces build for MCPCommit, for one Minecraft version.

    python3 ci/layout.py 1.4.7            -> build/1.4.7/omnimcp.json
    python3 ci/layout.py --list           -> the versions, oldest first, one per line (CI's build matrix)

Storage Spaces is a Kirmod plugin and follows Kirmod's own multi-version layout (Kirmod's ci/layout.py and README),
as Kirmod Extras does: the sources in src/ are shared by every version and written against 1.3.2's MCP names, and
each version may lay files of its own over them. The build folder gets:

- kirmod/: Kirmod laid out for the same version by Kirmod's own ci/layout.py. Its src/ is what
  Storage Spaces compiles against ("libraries": compiled, never shipped), so it always builds against the Kirmod of
  that version, with that version's KirCompat, KirBaseMod, Kir*Base classes and KirNames.
- patches/: Kirmod's patches for the version (Tessellator's constructor made protected for KirTessellator, and
  from 1.6 the line in Main that starts Kirmod's ModLoader). Every class a patch touches is added to "exclude",
  so Storage Spaces never ships a vanilla class: those come with Kirmod.
- src/: src/, then each folder listed in versions/<version>/layers.txt, then versions/<version>/src/, each laid
  over the last (a file replaces the one of the same path before it, or adds one); paths listed in
  versions/<version>/remove.txt are left out. Each source then keeps the lines meant for the version, with Kirmod's
  preprocessor (//#if MC >= 1.5 / //#elif / //#else / //#endif; see Kirmod's ci/layout.py, preprocess). Then, as
  Kirmod's own layout does: the vanilla classes and members named in Kirmod's versions/<version>/renames.txt are
  renamed (before 1.3: Vec3 is Vec3D, and GuiTextField is Kirmod's KirTextField; Alpha: Beta 1.7.3's member names
  renamed to Alpha's by searge number; 1.8: Tessellator is Kirmod's KirTess), then those this repository's
  versions/<version>/renames.txt names ("<name> <new name>" lines), the imports are corrected for the version's
  vanilla packages (1.6.4: Minecraft in net.minecraft.src; 1.7.10: every class in a package), and for the vanilla
  classes that became nested (NESTED). Characters past ASCII are written as \\uXXXX (MCP 2.x compiles with
  ISO-8859-1), and for Alpha 1.1.2_01 (RevEng) every source moves into the default package, as Kirmod's do.
- src/net/minecraft/src/StorageReflectionNames.java, generated: the obfuscated names of every vanilla field and
  method Storage Spaces looks up by reflection (StorageReflection.findField(MinecraftServer.class, "playersOnline")
  and the like), from Kirmod's versions/<version>/mappings.tsv.gz. Kirmod's own KirNames only lists Kirmod's names
  and ships in Kirmod's zip, so Storage Spaces has its own table. A name the version doesn't have fails the layout,
  and so the CI build, instead of quietly turning a feature off in game.
- omnimcp.json: Kirmod's versions/<version>/omnimcp.json for the toolchain (Minecraft version, MCP pack,
  ModLoader, exclude), then omnimcp.json at the root of this repository (name, version, file name), then
  versions/<version>/omnimcp.json, each overriding the one before, with its paths pointed at the above. Kirmod's
  Alpha "libraries" (compile-only copies of Risugami's BaseMod and ModLoader) are added to the libraries, and Alpha
  1.1.2_01's "names" (the decompiled game renamed to Alpha 1.2.6's names) is taken as it is.

The versions are the folders of versions/ that have an omnimcp.json (and Kirmod must have the same version); --list
leaves out those with a disabled.txt (not built by CI until Kirmod, or the port, is ready). Such a version can
still be laid out by name.

KIRMOD_DIR (or --kirmod): checkout of the Kirmod repository (default: <repo>/kirmod if present, else <repo>/../Kirmod).
"""
import argparse
import json
import os
import re
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VERSIONS = os.path.join(ROOT, 'versions')
JAVA_DIR = os.path.join('net', 'minecraft', 'src')

# The keys of Kirmod's version config Storage Spaces takes as they are: what to build against, not what to call it.
TOOLCHAIN = ('minecraft', 'mcp', 'sides', 'exclude', 'jar_mods', 'java')

# The keys of Kirmod's version config whose paths are Kirmod's (relative to its versions/<version>/) and are taken
# too: Alpha's compile-only BaseMod and ModLoader ("libraries", added to Kirmod's sources), and Alpha 1.1.2_01's
# "names" (the decompiled game renamed to Alpha 1.2.6's names).
KIRMOD_PATHS = ('libraries', 'names')

# Storage Spaces' reflection helper, whose (owner, name) arguments are checked at its callers, like KirUtil in Kirmod.
HELPERS = ('StorageReflection.java',)
NAMES_CLASS = 'StorageReflectionNames'

# Vanilla classes that became nested in a version (1.7: EntityPainting.EnumArt, BiomeGenBase.SpawnListEntry), and
# their outer class. The mappings only list top-level classes, so Kirmod's import fixing can't place these.
NESTED = {'EnumArt': 'EntityPainting', 'SpawnListEntry': 'BiomeGenBase'}


def fail(msg):
    sys.exit('layout: ' + msg)


def version_key(version):
    """Sorts Minecraft versions as Kirmod's ci/optifine.py does: alpha (a1.2.6) before beta (b1.7.3) before 1.0."""
    stage = {'a': 0, 'b': 1}.get(version[:1], 2)
    return (stage, [int(x) for x in re.findall(r'\d+', version)])


def versions(include_disabled=False):
    """
    The versions, oldest first (CI's build matrix and ci/modrinth.py's order). A version with a disabled.txt (why, in
    a comment) is left out, and so out of CI, the release and Modrinth; it can still be laid out by name.
    """
    return sorted((v for v in os.listdir(VERSIONS) if os.path.isfile(os.path.join(VERSIONS, v, 'omnimcp.json'))
                   and (include_disabled or not os.path.isfile(os.path.join(VERSIONS, v, 'disabled.txt')))),
                  key=version_key)


def find_kirmod(arg):
    path = arg or os.environ.get('KIRMOD_DIR')
    if not path:
        path = os.path.join(ROOT, 'kirmod') if os.path.isdir(os.path.join(ROOT, 'kirmod', 'src')) \
            else os.path.join(ROOT, '..', 'Kirmod')
    path = os.path.abspath(path)
    if not os.path.isfile(os.path.join(path, 'ci', 'layout.py')):
        fail('Kirmod with ci/layout.py not found in %s (set KIRMOD_DIR or --kirmod)' % path)
    return path


def kirmod_layout(kirmod):
    """Kirmod's ci/layout.py as a module: its mappings, renames, import fixing and reflection patterns."""
    sys.path.insert(0, os.path.join(kirmod, 'ci'))
    import layout as kl  # noqa: E402
    return kl


def load_json(path):
    with open(path, encoding='utf-8') as fh:
        return json.load(fh)


def class_names(src):
    names = set()
    for _, _, files in os.walk(src):
        names.update(os.path.splitext(f)[0] for f in files if f.endswith('.java'))
    return names


def patched_classes(patches):
    """The classes the patches in a folder change: net/minecraft/src/Tessellator from '+++ b/net/.../Tessellator.java'."""
    found = []
    for base, _, files in os.walk(patches):
        for name in sorted(files):
            with open(os.path.join(base, name), encoding='utf-8', errors='replace') as fh:
                for line in fh:
                    m = re.match(r'^\+\+\+ b/(\S+)\.java', line)
                    if m and m.group(1) not in found:
                        found.append(m.group(1))
    return found


def fix_nested_imports(kl, version, src):
    """Imports Outer.Inner where a file names a NESTED class that this version has only inside its outer class."""
    packages = {}
    kl.load_mappings(version, packages)
    wanted = {inner: packages[outer].replace('/', '.') + '.' + inner
              for inner, outer in NESTED.items() if inner not in packages and outer in packages}
    if not wanted:
        return 0
    changed = 0
    for base, _, files in os.walk(src):
        for name in files:
            if not name.endswith('.java'):
                continue
            path = os.path.join(base, name)
            with open(path, encoding='utf-8') as fh:
                text = fh.read()
            used = set(re.findall(r'\b([A-Z]\w*)\b', kl.CODE_NOISE.sub(' ', text)))
            extra = ['import %s;\n' % wanted[c] for c in sorted(used & set(wanted))
                     if not re.search(r'^import\s+[\w.]+\.%s\s*;' % c, text, re.M)]
            if extra:
                m = kl.PACKAGE_LINE.search(text)
                at = m.end() if m else 0
                with open(path, 'w', encoding='utf-8', newline='\n') as fh:
                    fh.write(text[:at] + '\n' + ''.join(extra) + text[at:])
                changed += 1
    return changed


def drop_stale_imports(kl, version, src, libs):
    """
    Drops the imports that Kirmod's renames.txt turned into imports of Kirmod's own classes (1.8: "GL11 KirGL" makes
    import org.lwjgl.opengl.GL11 into import org.lwjgl.opengl.KirGL). Kirmod's layout drops these only in Kirmod's own
    sources, where the class is; here it is in the libraries (Kirmod's laid-out src/), in net.minecraft.src.
    """
    ours = set()
    for line in kl.read_list(os.path.join(kl.VERSIONS, version, 'renames.txt')):
        pair = line.split()
        if len(pair) == 2 and pair[0] not in ('members', 'keep', 'package') \
                and os.path.isfile(os.path.join(libs, JAVA_DIR, pair[1] + '.java')):
            ours.add(pair[1])
    if not ours:
        return 0
    names = '|'.join(map(re.escape, sorted(ours)))
    stale = re.compile(r'^import\s+(?!net\.minecraft\.src\.)[\w.]+\.(%s)\s*;[ \t]*\n' % names, re.M)
    changed = 0
    for base, _, files in os.walk(src):
        for name in files:
            if name.endswith('.java'):
                path = os.path.join(base, name)
                with open(path, encoding='utf-8') as fh:
                    text = fh.read()
                new = stale.sub('', text)
                if new != text:
                    with open(path, 'w', encoding='utf-8', newline='\n') as fh:
                        fh.write(new)
                    changed += 1
    return changed


def own_renames(kl, version, src):
    """
    Renames as this repository's versions/<version>/renames.txt says, after Kirmod's: "<name> <new name>" a line,
    whole words, in code and text alike (for vanilla classes Storage Spaces names that Kirmod's sources don't).
    """
    pairs = []
    path = os.path.join(VERSIONS, version, 'renames.txt')
    for line in kl.read_list(path):
        pair = line.split()
        if len(pair) != 2:
            fail('%s: "%s" is not "<name> <new name>"' % (os.path.relpath(path, ROOT), line))
        pairs.append(pair)
    if not pairs:
        return 0
    table = dict(pairs)
    pattern = re.compile(r'\b(%s)\b' % '|'.join(re.escape(a) for a in table))
    changed = 0
    for base, _, files in os.walk(src):
        for name in files:
            if name.endswith('.java'):
                path = os.path.join(base, name)
                with open(path, encoding='utf-8') as fh:
                    text = fh.read()
                new = pattern.sub(lambda m: table[m.group(1)], text)
                if new != text:
                    with open(path, 'w', encoding='utf-8', newline='\n') as fh:
                        fh.write(new)
                    changed += 1
    return changed


def make_names(kl, version, src, lenient=False):
    """
    Writes StorageReflectionNames.java into src for the reflected names found in it, in the format of Kirmod's
    KirNames (see Kirmod's ci/layout.py), plus the obfuscated names of their classes; fails on unknown names
    (lenient: warns).
    """
    classes, fields, methods = kl.load_mappings(version)
    used_f, used_m, errors = {}, {}, []
    for base, _, files in os.walk(src):
        for name in sorted(files):
            if not name.endswith('.java') or name == NAMES_CLASS + '.java':
                continue
            path = os.path.join(base, name)
            with open(path, encoding='utf-8', errors='replace') as fh:
                text = fh.read()
            where = lambda pos: '%s:%d' % (os.path.relpath(path, src), text.count('\n', 0, pos) + 1)
            for pattern, kind in kl.CALLS:
                for m in re.finditer(pattern, text):
                    cls, member = m.group(1), m.group(2)
                    if cls not in classes:
                        continue  # not obfuscated: Kirmod's, ModLoader's, a library's
                    table, used = (fields, used_f) if kind == 'F' else (methods, used_m)
                    if (cls, member) not in table:
                        errors.append('%s: Minecraft %s has no %s %s.%s'
                                      % (where(m.start()), version, 'field' if kind == 'F' else 'method', cls, member))
                    else:
                        used[(cls, member)] = table[(cls, member)]
            if name not in HELPERS:
                for m in kl.UNCHECKABLE.finditer(text):
                    errors.append('%s: %s( needs a class literal and the member\'s MCP name as a string literal'
                                  % (where(m.start()), m.group(1)))
    if errors and lenient:
        print('layout: WARNING: reflected names that do not resolve:\n  ' + '\n  '.join(errors), file=sys.stderr)
    elif errors:
        fail('reflected names that do not resolve:\n  ' + '\n  '.join(errors))

    owners = sorted({cls for cls, _ in list(used_f) + list(used_m)})
    class_pairs, field_pairs, method_pairs = [], [], []
    for cls in owners:
        class_pairs += [classes[cls], cls]
    for (cls, member), names in sorted(used_f.items()):
        field_pairs += ['%s.%s' % (cls, member), ' '.join(names)]
    for (cls, member), names in sorted(used_m.items()):
        method_pairs += ['%s.%s' % (cls, member), ' '.join(names)]

    out = os.path.join(src, JAVA_DIR, NAMES_CLASS + '.java')
    with open(out, 'w', encoding='utf-8', newline='\n') as fh:
        fh.write('''package net.minecraft.src;

/**
 * Generated by Storage Spaces' ci/layout.py from Kirmod's versions/%(v)s/mappings.tsv.gz: do not edit. The
 * obfuscated names of the vanilla classes, fields and methods Storage Spaces looks up by reflection, in the format
 * of Kirmod's KirNames (pairs: the MCP name Storage Spaces' code uses, then the names to try besides it, separated
 * by spaces). Kirmod's KirNames only has Kirmod's own names. See StorageReflection.
 */
final class %(cls)s
{
    static final String MC_VERSION = %(vq)s;

    static final String[] CLASSES = new String[] {
%(c)s
    };

    static final String[] FIELDS = new String[] {
%(f)s
    };

    static final String[] METHODS = new String[] {
%(m)s
    };

    private %(cls)s()
    {
    }
}
''' % {'v': version, 'vq': kl.java_string(version), 'cls': NAMES_CLASS, 'c': kl.java_array(class_pairs),
       'f': kl.java_array(field_pairs, 4), 'm': kl.java_array(method_pairs, 4)})
    return len(used_f), len(used_m)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('version', nargs='?')
    ap.add_argument('--out', help='build folder (default build/<version>)')
    ap.add_argument('--kirmod', help='checkout of the Kirmod repository (default: $KIRMOD_DIR, ./kirmod, ../Kirmod)')
    ap.add_argument('--list', action='store_true', help='print the versions and exit')
    ap.add_argument('--lenient-names', action='store_true',
                    help='only warn about reflected names the version lacks (while porting to a new version)')
    args = ap.parse_args()
    if args.list:
        print('\n'.join(versions()))
        return
    if args.version not in versions(include_disabled=True):
        fail('no versions/%s/omnimcp.json; versions: %s' % (args.version, ', '.join(versions(include_disabled=True))))

    kirmod = find_kirmod(args.kirmod)
    kvdir = os.path.join(kirmod, 'versions', args.version)
    if not os.path.isfile(os.path.join(kvdir, 'omnimcp.json')):
        fail('Kirmod (%s) has no version %s' % (kirmod, args.version))
    kl = kirmod_layout(kirmod)

    vdir = os.path.join(VERSIONS, args.version)
    out = os.path.abspath(args.out or os.path.join(ROOT, 'build', args.version))
    if os.path.isdir(out):
        shutil.rmtree(out)
    os.makedirs(out)

    # Kirmod for this version, to compile against. Its own layout fails if its reflected names don't resolve.
    subprocess.check_call([sys.executable, os.path.join(kirmod, 'ci', 'layout.py'), args.version,
                           '--out', os.path.join(out, 'kirmod')])
    libs = os.path.join(out, 'kirmod', 'src')

    patches = os.path.join(out, 'patches')
    kpatches = os.path.join(kvdir, 'patches', 'client')
    if os.path.isdir(kpatches):
        shutil.copytree(kpatches, patches)
    else:
        os.makedirs(patches)

    src = os.path.join(out, 'src')
    shutil.copytree(os.path.join(ROOT, 'src'), src)
    for layer in kl.read_list(os.path.join(vdir, 'layers.txt')) + [os.path.relpath(vdir, ROOT)]:
        if not os.path.isdir(os.path.join(ROOT, layer)):
            fail('versions/%s/layers.txt: no folder %s' % (args.version, layer))
        kl.overlay(os.path.join(ROOT, layer, 'src'), src)
    for rel in kl.read_list(os.path.join(vdir, 'remove.txt')):
        path = os.path.join(out, rel)
        if os.path.isdir(path):
            shutil.rmtree(path)
        elif os.path.isfile(path):
            os.remove(path)
        else:
            fail('remove: %s is not in the build' % rel)
    if hasattr(kl, 'preprocess'):
        kl.preprocess(args.version, src)

    clash = sorted(class_names(src) & class_names(libs))
    if clash:
        fail('classes in both Storage Spaces and Kirmod (one would replace the other): ' + ', '.join(clash))

    # Kirmod's renames.txt for this version: Storage Spaces names vanilla classes as Kirmod's shared code does.
    kl.rename_types(args.version, src)
    drop_stale_imports(kl, args.version, src, libs)
    own_renames(kl, args.version, src)
    kl.fix_imports(args.version, src)
    fix_nested_imports(kl, args.version, src)
    nf, nm = make_names(kl, args.version, src, args.lenient_names)
    if hasattr(kl, 'ascii_sources'):
        kl.ascii_sources(src)  # MCP 2.x (Alpha) compiles with ISO-8859-1
    # Alpha 1.1.2_01 (RevEng): every class in the default package (Kirmod's own layout did the same to kirmod/src).
    flat = hasattr(kl, 'default_package') and kl.default_package(args.version, src)

    kcfg = load_json(os.path.join(kvdir, 'omnimcp.json'))
    cfg = {k: kcfg[k] for k in TOOLCHAIN if k in kcfg}
    cfg.update(load_json(os.path.join(ROOT, 'omnimcp.json')))
    cfg.update(load_json(os.path.join(vdir, 'omnimcp.json')))
    if flat:
        cfg['version'] = dict(cfg['version'], file=cfg['version']['file'].replace('src/net/minecraft/src/', 'src/'))
    if 'jar_mods' in cfg:
        # Kirmod's paths (ModLoader-1.4.7.zip) are relative to Kirmod's version folder.
        cfg['jar_mods'] = {side: [os.path.relpath(os.path.join(kvdir, i), out) if isinstance(i, str) else i
                                  for i in items] for side, items in cfg['jar_mods'].items()}
    exclude = list(cfg.get('exclude') or [])
    for cls in patched_classes(patches):
        if flat:
            cls = cls[len('net/minecraft/src/'):] if cls.startswith('net/minecraft/src/') else cls
        if cls not in exclude:
            exclude.append(cls)
    cfg['exclude'] = exclude
    cfg['sources'] = {'client': 'src'}
    libraries = ['kirmod/src']
    kpaths = {}
    for key in KIRMOD_PATHS:
        for side, v in (kcfg.get(key) or {}).items():
            kpaths.setdefault(key, {})[side] = [os.path.relpath(os.path.join(kvdir, p), out)
                                                for p in (v if isinstance(v, list) else [v])]
    libraries += kpaths.get('libraries', {}).get('client', [])
    cfg['libraries'] = {'client': libraries if len(libraries) > 1 else libraries[0]}
    if 'names' in kpaths:
        cfg['names'] = {side: v[0] for side, v in kpaths['names'].items()}
    cfg['patches'] = {'client': 'patches'}
    with open(os.path.join(out, 'omnimcp.json'), 'w', encoding='utf-8') as fh:
        json.dump(cfg, fh, indent=2)
        fh.write('\n')
    print('Storage Spaces for %s laid out in %s (%d reflected fields, %d methods; excluded: %s)'
          % (args.version, os.path.relpath(out, ROOT), nf, nm, ', '.join(exclude)))


if __name__ == '__main__':
    main()

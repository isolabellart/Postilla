"""Validate immutable run metadata and mapping provenance. No signing material here."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import zipfile


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def digest(file):
    with file.open('rb') as source:
        return hashlib.file_digest(source, 'sha256').hexdigest()


def eligible(run, sha, branch, repo):
    require(run['path'] == '.github/workflows/postilla-release.yml' and
            run['event'] == 'workflow_dispatch' and run['conclusion'] == 'success' and
            run['status'] == 'completed' and run['run_attempt'] == 1 and
            run['head_sha'] == sha and run['head_branch'] == branch and
            run['head_repository']['full_name'] == repo, 'Unexpected candidate source')


def validate_provenance(folder, run, sha, approved):
    data = dict(line.split('=', 1) for line in (folder / 'provenance.txt').read_text().splitlines())
    expected = dict(variant='release', commit=sha, run=run, attempt='1',
                    apk_sha256=approved, mapping_retained='encrypted',
                    encrypted_mapping_sha256=digest(folder / 'mapping.cms'))
    require(all(data.get(k) == v for k, v in expected.items()), 'Incorrect mapping provenance')
    require(re.fullmatch('[a-f0-9]{64}', data['mapping_sha256']) and
            re.fullmatch('[a-f0-9]{7,64}', data['r8_map_id']) and
            (folder / 'mapping.cms').stat().st_size > 0, 'Missing encrypted R8 identity')


def check_versions(tag, code, releases):
    latest = max((item for item in releases if not item['draft'] and not item['prerelease']),
                 key=lambda item: item['published_at'])
    version = lambda value: tuple(map(int, value.removeprefix('v').split('.')))
    require(version(tag) > version(latest['tag_name']), 'Version does not upgrade production')
    for item in releases:
        require(item['tag_name'] != tag, 'Tag already reserved')
        match = re.search(r'^Version: [0-9.]+ \(([0-9]+)\)\s*$', item['body'] or '', re.M)
        if item == latest:
            require(match, 'Missing production version code')
        if match:
            require(code > int(match[1]), 'Non-increasing version code')


def main():
    env = os.environ
    sha, branch, repo = env['GITHUB_SHA'], env['GITHUB_REF_NAME'], env['GITHUB_REPOSITORY']
    tag = env['TAG']
    require(re.fullmatch(r'v\d+\.\d+\.\d+', tag) and branch == 'release/postilla-' + tag,
            'Unexpected release branch')
    api = ['gh', 'api', 'repos/' + repo + '/']

    def get(path, *args):
        return json.loads(subprocess.check_output([*api[:2], api[2] + path, *args]))

    require(get('git/ref/heads/' + branch)['object']['sha'] == sha, 'Branch moved')
    releases = get('releases?per_page=100', '--paginate', '--slurp')
    check_versions(tag, int(env['CODE']), [r for page in releases for r in page])
    if env['OPERATION'] == 'candidate':
        return

    require(env['OPERATION'] == 'promote', 'Unexpected operation')
    run, approved = env['CANDIDATE_RUN'], env['APPROVED_SHA']
    require(re.fullmatch('[1-9][0-9]*', run) and re.fullmatch('[0-9a-f]{64}', approved),
            'Supply the tested run and SHA-256')
    base = 'actions/runs/' + run
    eligible(get(base), sha, branch, repo)
    scans = get('actions/workflows/codeql.yml/runs?event=push&head_sha=' + sha)['workflow_runs']
    require(any(s['head_branch'] == branch and s['head_sha'] == sha and
                s['conclusion'] == 'success' for s in scans), 'CodeQL missing for this release')
    artifacts = get(base + '/artifacts')['artifacts']
    folder = Path(env['RUNNER_TEMP']) / 'candidate'
    folder.mkdir(mode=0o700)
    for name, files in [('postilla-candidate-' + tag, ['app-release.apk']),
                        ('postilla-release-r8-1', ['mapping.cms', 'provenance.txt'])]:
        entry, = [a for a in artifacts if a['name'] == name and not a['expired']]
        archive = folder / (name + '.zip')
        with archive.open('xb') as output:
            subprocess.run([*api[:2], api[2] + 'actions/artifacts/' + str(entry['id']) + '/zip'],
                           stdout=output, check=True)
        require(entry['digest'] == 'sha256:' + digest(archive), 'Artifact digest mismatch')
        with zipfile.ZipFile(archive) as z:
            require(sorted(z.namelist()) == sorted(files), 'Unexpected artifact contents')
            for filename in files:
                z.extract(filename, folder)
    require(digest(folder / 'app-release.apk') == approved, 'Different APK from device test')
    validate_provenance(folder, run, sha, approved)


if __name__ == '__main__':
    main()

import { UpdateInfo } from '../domain/models';

export const APP_VERSION_NAME = '1.0.2';
export const APP_VERSION_CODE = 3;

function isNewerVersion(remote: string, current: string): boolean {
  const rParts = remote.replace(/^v/i, '').split('.').map((n) => parseInt(n, 10) || 0);
  const cParts = current.replace(/^v/i, '').split('.').map((n) => parseInt(n, 10) || 0);
  const len = Math.max(rParts.length, cParts.length);
  for (let i = 0; i < len; i++) {
    const r = rParts[i] ?? 0;
    const c = cParts[i] ?? 0;
    if (r > c) return true;
    if (r < c) return false;
  }
  return false;
}

export async function checkForGitHubUpdate(): Promise<UpdateInfo | null> {
  try {
    const res = await fetch('https://api.github.com/repos/xenon110/01Zaviro/releases/latest', {
      headers: { Accept: 'application/vnd.github+json' },
    });
    if (!res.ok) return null;
    const data = await res.json();
    const rawTag: string = data.tag_name ?? '';
    const versionName = rawTag.replace(/^v/i, '');
    if (!versionName || !isNewerVersion(versionName, APP_VERSION_NAME)) return null;

    const apkAsset = (data.assets || []).find((a: { name?: string }) =>
      (a.name ?? '').toLowerCase().endsWith('.apk')
    );

    return {
      versionName,
      releaseNotes: data.body?.trim() || 'Bug fixes and performance improvements.',
      apkDownloadUrl: apkAsset?.browser_download_url || data.html_url || 'https://github.com/xenon110/01Zaviro/releases/latest',
    };
  } catch {
    return null;
  }
}

const LATEST = "https://api.github.com/repos/midsonlajeanty/smartrccar/releases/latest";

interface Release {
  tag_name: string;
  assets: { name: string; browser_download_url: string }[];
}

export async function showLatestApp(link: HTMLAnchorElement, version: HTMLElement): Promise<void> {
  try {
    const answer = await fetch(LATEST, { headers: { Accept: "application/vnd.github+json" } });
    if (!answer.ok) {
      return;
    }
    const release = (await answer.json()) as Release;
    const apk = release.assets.find((asset) => asset.name.endsWith(".apk"));
    if (apk === undefined) {
      return;
    }
    link.href = apk.browser_download_url;
    version.textContent = release.tag_name;
  } catch {
    return;
  }
}

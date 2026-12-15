/** Site-wide constants and URL helpers that respect the configured base path. */

const base = import.meta.env.BASE_URL.replace(/\/+$/, "");

/** Turns a site-absolute path such as "/my-anime/" into one under the base path. */
export function withBase(path: string): string {
  return `${base}${path.startsWith("/") ? path : `/${path}`}`;
}

export const repoUrl = "https://github.com/amad3v/faharis";
export const releasesUrl = `${repoUrl}/releases/latest`;
export const issuesUrl = `${repoUrl}/issues`;
export const licenseUrl = `${repoUrl}/blob/main/LICENSE`;

export const obtainiumUrl =
  "https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22io.github.amad3v.faharis%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Famad3v%2Ffaharis%22%2C%22author%22%3A%22amad3v%22%2C%22name%22%3A%22faharis%22%7D";

export const certSha256 =
  "01:0E:E6:98:8E:6E:92:29:84:01:67:D4:19:8F:4B:B2:E9:BC:5F:93:29:AA:11:FC:61:C0:6B:CB:32:E7:32:9B";

export type NavSection = {
  readonly path: string;
  readonly label: string;
  readonly icon: "rocket_launch" | "video_library" | "explore" | "account_circle" | "settings";
};

/** The five sections, in the order of the app's bottom navigation bar. */
export const sections: readonly NavSection[] = [
  { path: "/", label: "Getting started", icon: "rocket_launch" },
  { path: "/my-anime/", label: "My Anime", icon: "video_library" },
  { path: "/discover/", label: "Discover", icon: "explore" },
  { path: "/profile/", label: "Profile", icon: "account_circle" },
  { path: "/settings/", label: "Settings", icon: "settings" },
];

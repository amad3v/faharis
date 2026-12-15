// @ts-check
import solid from "@astrojs/solid-js";
import { defineConfig } from "astro/config";

export default defineConfig({
  site: "https://amad3v.github.io",
  base: "/faharis",
  output: "static",
  trailingSlash: "always",
  integrations: [solid()],
});

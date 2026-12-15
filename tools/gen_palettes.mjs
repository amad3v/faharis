// Generates Faharis's fixed palettes as Kotlin, with Material's own algorithm (tonal spot, the variant Android
// uses for wallpaper colours, for the coloured ones).
//
//   npm install @material/material-color-utilities@0.3.0   (in a scratch folder; 0.4.0 doesn't load under Node)
//   node tools/gen_palettes.mjs <scratch>/node_modules/@material/material-color-utilities/index.js \
//     > app/src/main/java/io/github/amad3v/faharis/ui/theme/Palettes.kt
const mcu = await import(process.argv[2]);
const { Hct, SchemeTonalSpot, SchemeNeutral, SchemeMonochrome, MaterialDynamicColors, argbFromHex, DynamicScheme, TonalPalette } =
  mcu;
// Not exported from the package index.
const { Variant } = await import(new URL("dynamiccolor/variant.js", new URL(process.argv[2], "file://")).href);

// MAL Blue, then Tailwind CSS's colour spectrum (its 500 shades) in Tailwind's order. Coloured ones use tonal spot;
// the greys use neutral (a hint of their tint) and monochrome (pure grey).
const seeds = [
  ["MalBlue", "MAL Blue", "#2E51A2", SchemeTonalSpot],
  ["Red", "Red", "#EF4444", SchemeTonalSpot],
  ["Orange", "Orange", "#F97316", SchemeTonalSpot],
  ["Amber", "Amber", "#F59E0B", SchemeTonalSpot],
  ["Yellow", "Yellow", "#EAB308", SchemeTonalSpot],
  ["Lime", "Lime", "#84CC16", SchemeTonalSpot],
  ["Green", "Green", "#22C55E", SchemeTonalSpot],
  ["Emerald", "Emerald", "#10B981", SchemeTonalSpot],
  ["Teal", "Teal", "#14B8A6", SchemeTonalSpot],
  ["Cyan", "Cyan", "#06B6D4", SchemeTonalSpot],
  ["Sky", "Sky", "#0EA5E9", SchemeTonalSpot],
  ["Blue", "Blue", "#3B82F6", SchemeTonalSpot],
  ["Indigo", "Indigo", "#6366F1", SchemeTonalSpot],
  ["Violet", "Violet", "#8B5CF6", SchemeTonalSpot],
  ["Purple", "Purple", "#A855F7", SchemeTonalSpot],
  ["Fuchsia", "Fuchsia", "#D946EF", SchemeTonalSpot],
  ["Pink", "Pink", "#EC4899", SchemeTonalSpot],
  ["Rose", "Rose", "#F43F5E", SchemeTonalSpot],
  ["Slate", "Slate", "#64748B", SchemeNeutral],
  ["Gray", "Gray", "#6B7280", SchemeNeutral],
  ["Zinc", "Zinc", "#71717A", SchemeNeutral],
  ["Neutral", "Neutral", "#737373", SchemeMonochrome],
  ["Stone", "Stone", "#78716C", SchemeNeutral],
];

// Compose ColorScheme parameter -> MaterialDynamicColors method.
const roles = [
  "primary", "onPrimary", "primaryContainer", "onPrimaryContainer", "inversePrimary",
  "secondary", "onSecondary", "secondaryContainer", "onSecondaryContainer",
  "tertiary", "onTertiary", "tertiaryContainer", "onTertiaryContainer",
  "background", "onBackground", "surface", "onSurface", "surfaceVariant", "onSurfaceVariant",
  ["surfaceTint", "surfaceTint"], "inverseSurface", ["inverseOnSurface", "inverseOnSurface"],
  "error", "onError", "errorContainer", "onErrorContainer", "outline", "outlineVariant", "scrim",
  "surfaceBright", "surfaceContainer", "surfaceContainerHigh", "surfaceContainerHighest",
  "surfaceContainerLow", "surfaceContainerLowest", "surfaceDim",
];

const m = new MaterialDynamicColors();
const hex = (argb) => "0xFF" + (argb & 0xffffff).toString(16).padStart(6, "0").toUpperCase();

function scheme(Kind, seed, dark) {
  return render(new Kind(Hct.fromInt(argbFromHex(seed)), dark, 0.0), dark);
}

/** A DynamicScheme as a Compose colour scheme; [overrides] pins roles to exact colours. */
function render(s, dark, overrides = {}) {
  const fn = dark ? "darkColorScheme" : "lightColorScheme";
  const lines = roles.map((r) => {
    const [param, method] = Array.isArray(r) ? r : [r, r];
    const dc = typeof m[method] === "function" ? m[method]() : MaterialDynamicColors[method];
    const argb = param in overrides ? argbFromHex(overrides[param]) : dc.getArgb(s);
    return `          ${param} = Color(${hex(argb)}),`;
  });
  return `        ${fn}(\n${lines.join("\n")}\n        )`;
}

// Faharis's own colours, the app's default (Material You off): the icon's coral on its near-black, and Tailwind's
// slate-50 for light mode. Not Material You's tinted look: cards and sheets are navy in dark mode and slate in light,
// and the rest of the scheme is built from those hues around the coral, then the brand colours are pinned.
const CORAL = "#EC7F5F";
// The background in dark mode, the icon's; the navy gives the hue and chroma of everything raised above it.
const NIGHT = "#020408";
const NAVY = "#071426";
const MIST = "#F8FAFC";
// Coral at tone 45: coral text on #F8FAFC at 5.2:1 (the brand coral itself is 2.6:1, too faint for text), white on
// it at 5.4:1. Light mode keeps the brand coral for containers.
const DEEP_CORAL = "#AC4E32";
const AMBER_HUE = 70;

function faharis(dark) {
  const navy = Hct.fromInt(argbFromHex(NAVY)); // hue 260, chroma 18, tone 6: Material's own dark-surface tone
  const mist = Hct.fromInt(argbFromHex(MIST)); // hue 225 (slate), chroma 4, tone 98
  const coral = Hct.fromInt(argbFromHex(CORAL)); // hue 35, chroma 50, tone 65
  const neutralHue = dark ? navy.hue : mist.hue;
  const neutralChroma = dark ? navy.chroma : 6;
  const s = new DynamicScheme({
    sourceColorArgb: argbFromHex(CORAL),
    variant: Variant.TONAL_SPOT,
    contrastLevel: 0.0,
    isDark: dark,
    primaryPalette: TonalPalette.fromInt(argbFromHex(CORAL)),
    // The accents around the coral stay warm, never the navy's blue: secondary (the navigation bar's indicator,
    // selected segmented buttons and chips) is a softer coral, tertiary (the rank tags) an amber beside it.
    secondaryPalette: TonalPalette.fromHueAndChroma(coral.hue, 28),
    tertiaryPalette: TonalPalette.fromHueAndChroma(AMBER_HUE, 36),
    neutralPalette: TonalPalette.fromHueAndChroma(neutralHue, neutralChroma),
    neutralVariantPalette: TonalPalette.fromHueAndChroma(neutralHue, neutralChroma + 4),
  });
  const overrides = dark
    ? { background: NIGHT, surface: NIGHT, primary: CORAL, onPrimary: NIGHT, surfaceTint: CORAL, inversePrimary: DEEP_CORAL }
    : {
        background: MIST,
        surface: MIST,
        primary: DEEP_CORAL,
        onPrimary: "#FFFFFF",
        primaryContainer: CORAL,
        onPrimaryContainer: NAVY,
        surfaceTint: DEEP_CORAL,
        inversePrimary: CORAL,
      };
  return render(s, dark, overrides);
}

let out = `package io.github.amad3v.faharis.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Generated by tools/gen_palettes.mjs with Material's color utilities (@material/material-color-utilities 0.3.0):
// Faharis's own coral scheme (the default), then MAL Blue and Tailwind CSS's colours as seeds for tonal spot
// schemes (neutral or monochrome for the greys), so the app needs no colour library at runtime. Regenerate rather
// than edit by hand.

/**
 * A palette's light and dark colour schemes.
 */
class FixedPalette(
  val light: ColorScheme,
  val dark: ColorScheme,
  val seed: Color,
)

internal object FixedPalettes {
`;
// Laid out as ktlint formats it (.editorconfig), so the generated file passes ktlintCheck as written.
const palette = (id, light, dark, seed) =>
  `  val ${id} =\n    FixedPalette(\n      light =\n${light},\n      dark =\n${dark},\n      seed = Color(${hex(argbFromHex(seed))}),\n    )\n\n`;
out += `  /**\n   * Faharis's own colours (see tools/gen_palettes.mjs): coral on near-black, slate in light mode.\n   */\n`;
out += palette("Faharis", faharis(false), faharis(true), CORAL);
for (const [id, , seed, Kind] of seeds) {
  out += palette(id, scheme(Kind, seed, false), scheme(Kind, seed, true), seed);
}
out = out.trimEnd() + "\n}\n";
process.stdout.write(out);

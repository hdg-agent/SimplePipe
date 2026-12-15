// Prints SimplePipe's brand color schemes (core/designsystem Color.kt) from the logo's red.
//
//   npm install @material/material-color-utilities esbuild
//   npx esbuild docs/brand/color-scheme.mjs --bundle --platform=node --format=esm --outfile=/tmp/scheme.mjs
//   node /tmp/scheme.mjs
//
// Primary and tertiary roles come from SchemeFidelity (primary container close to the seed);
// every other role from SchemeTonalSpot (muted secondary and neutrals).
import {
  Hct, SchemeFidelity, SchemeTonalSpot, MaterialDynamicColors, hexFromArgb, argbFromHex,
} from '@material/material-color-utilities';

const SEED = '#FF0033';
const FIDELITY_ROLES = /^(primary|onPrimary|primaryContainer|onPrimaryContainer|inversePrimary|tertiary|onTertiary|tertiaryContainer|onTertiaryContainer|surfaceTint)$/;
const ROLES = [
  'primary', 'onPrimary', 'primaryContainer', 'onPrimaryContainer', 'inversePrimary',
  'secondary', 'onSecondary', 'secondaryContainer', 'onSecondaryContainer',
  'tertiary', 'onTertiary', 'tertiaryContainer', 'onTertiaryContainer',
  'background', 'onBackground', 'surface', 'onSurface', 'surfaceVariant', 'onSurfaceVariant',
  'surfaceTint', 'inverseSurface', 'inverseOnSurface',
  'error', 'onError', 'errorContainer', 'onErrorContainer', 'outline', 'outlineVariant', 'scrim',
  'surfaceBright', 'surfaceDim', 'surfaceContainer', 'surfaceContainerHigh',
  'surfaceContainerHighest', 'surfaceContainerLow', 'surfaceContainerLowest',
];

for (const dark of [false, true]) {
  const seed = Hct.fromInt(argbFromHex(SEED));
  const fidelity = new SchemeFidelity(seed, dark, 0);
  const tonalSpot = new SchemeTonalSpot(seed, dark, 0);
  console.log(dark ? '// Dark' : '// Light');
  for (const role of ROLES) {
    const scheme = FIDELITY_ROLES.test(role) ? fidelity : tonalSpot;
    const hex = hexFromArgb(MaterialDynamicColors[role].getArgb(scheme)).slice(1).toUpperCase();
    console.log(`        ${role} = Color(0xFF${hex}),`);
  }
}

# wazz notes — spec taken from glass-app-v44.html (1889 lines)

New app, built from scratch. From xnotes take ONLY the ink engine + pens + eraser.
Everything below comes from the prototype.

## Every element in the prototype
- app, sheet, draw, inkPath — the note page and its ink layer
- app .wall — gradient background (4 radial gradients + linear, light variant exists)
- bar — the single glass toolbar pill
- bar: navL / navR — page the tool strip left/right; toolsWrap wraps tools + nav
- bar: colors — inline colour swatches; barCols — bar colour swatches inside the panel
- bar: gearBtn — opens #set
- set — the settings panel: modeSeg (Basic | Liquid), themeSeg (auto/light/dark),
  custom (All | split), gAll/gAllV, gBar/gBarV, gRest/gRestV (glass strength),
  liqBlock (the liquid block), opacity/opacityV, radius/radiusV,
  barColRow + barCols (bar colour), size/sizeV (bar size %), vpos/vposV + vposWrap
  (vertical position), dock, floatTgl, single/split, resetAll, sample
- pop — Adobe-style colour popover: sv (square saturation/value), hue + huebar,
  hexrow + hexin + copyBtn, popGrid (swatch grid)
- ball — floating bubble; edges — the four edge strips
- side — "On this page" panel (highlights / notes / bookmark dots)
- penMenu (mini) — pmTitle, pmPens, pmCols, pmColLab, pmMore, pmPal, pmSize/penSize,
  penSizeV, penStab, penStabV
- penBar + penBarItems — the pinned pens strip; pinBtn — pin the current pen
- mini — the mini panel variant

## Glass
background rgba(var(--barRGB), var(--barTint))
backdrop-filter blur(--barBlur) saturate(--barSat) brightness(--barBright)
box-shadow 0 10px 30px rgba(0,0,0,.20), 0 2px 6px rgba(0,0,0,.10),
  inset 0 0 0 .5px rgba(255,255,255,.75), inset 0 1px 0 rgba(255,255,255,.9)
Basic mode: blur 0px, sat 100%, bright 1.00, tint 0.90
Liquid tint: opacity/100 * 0.465

## Scope now
Pens (all types) + eraser only. No other tools. Everything else as the site.

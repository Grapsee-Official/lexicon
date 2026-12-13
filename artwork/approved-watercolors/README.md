# Approved Lexora watercolor artwork

This folder contains 46 paired scenes. Six further pairs use their original native resource names. See the
[screen map and inventory](../../docs/native-experience/WATERCOLOR_HANDOFF.md).
Keep the RGBA PNG masters here. Android uses transparent WebP in drawable-nodpi.
iOS uses the same PNGs with hyphenated names in universal image sets.
Both platforms select the appearance at runtime. The existing reference
vectors remain available as fallbacks for the original ten scenes below.

| Resource stem | Reference placement |
| --- | --- |
| paint_light_search_hero | Search header cottage and fence |
| paint_light_search_quote | Search quote: stone bridge and church |
| paint_light_daily_bridge | Word of the Day: cottage and bridge |
| paint_light_detail_meadow | Dictionary entry: fence and daisies |
| paint_light_detail_quote | Dictionary entry: church panorama |
| paint_light_notes_hero | Notes: books, feather, inkwell and vase |
| paint_light_notes_quote | Notes: meadow path and church |
| paint_light_templates_hero | Templates: cottage and lantern |
| paint_light_study_hero | Study List: cottage and garden |
| paint_light_study_quote | Study List: double-arch bridge panorama |

The approved paintings are raster watercolor masters, not editable vector
paths. Keep their original RGBA files in the source pack; do not wrap a bitmap
in an SVG and claim it is vector artwork. Native text, controls and cards remain
separate editable Compose elements. Render the full alpha silhouette using
ContentScale.Fit; do not apply additional edge masks or crop the art.


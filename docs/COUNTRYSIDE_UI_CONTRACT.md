# Lexicon countryside native UI contract

The owner's nine watercolor UI screenshots are the design source of truth. Keep real English countryside painting, honey-stone cottages, old bridges, floral sprigs, warm parchment, sage/forest ink and readable literary typography.

The ten native destinations are Dictionary Home, Word of the Day, Word Detail, Collections, My Notes, Study Lists, Quick Templates, Search & Discovery, Search Results and Expanded Exploration. These are implemented in native Kotlin/Jetpack Compose and Swift/SwiftUI.

Always preserve the floating pill navigation: Home, Dictionary, raised Search, Collections, Explore (compass). More is retired as a destination (legacy route alias only); application management lives in the header Sidebar, identity in Profile. See `docs/native-experience/`. Light and dark illustration versions must exist on both platforms; scripts/check_countryside_art.py enforces filename parity. Complex existing watercolor paintings are raster; the native botanical strokes are editable code shapes, not falsely labelled editable SVG files.

Build policy: only main, Android Release (never debug), iOS Release simulator compilation, no automated screenshot audit. Publish the same signed APK asset to the tag lexicon-latest after both builds pass. A stable Android signing keystore must be supplied through Actions secrets. iOS simulator compilation is not signed device distribution; the owner handles visual verification.

## Non-negotiable illustrated-page and reading rules

Lexicon belongs to the world of an old English countryside library, not a contemporary app with vintage decoration. Cotswolds Scholarly by day and Nocturnal Academia by night: honey-stone cottages, weathered oak, aged leather bindings, handwritten paper, old brass, wildflowers, botanical engravings, candlelight and quiet literary typography. Native engineering must remain beneath that world. Preserve the owner-approved search placement and composition; do not replace artwork with generic cards or modern visual effects.

Artwork is part of the page architecture, not a background to erase for controls. Keep complete paintings, their natural feathered alpha edges, and their proportions at every size. Never cut transparent circles into the artwork, embed controls or status icons in a painting, place opaque patches over it, or introduce straight cutlines through a watercolor. Responsive layouts must preserve the complete art and readable text, and allow every bottom illustration to scroll fully above the dock. No external floating lookup overlay: use native selection actions where supported.

Use actual local lexical records, stable language/sense identities, accurate attribution and honest absence states. Never fill missing translations or definitions with guessed content or claim a complete 36-language catalog until verified corpus files are packaged. A successful compile alone is not visual acceptance.

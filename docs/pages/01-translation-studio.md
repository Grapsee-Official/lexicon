# Page 01 — Translation Studio

The desk is inspired by the intimacy of Jane Austen's Chawton writing table and the portable writing desk in the British Library (https://janeaustens.house/object/jane-austens-writing-table/ and https://searcharchives.bl.uk/catalog/032-002765606). This is an original interaction layout using the existing approved day/night quill-and-book illustration, rather than reproducing museum photographs. Source and destination sit in separate paper panels, with the small brass/sage swap control at the fold. Dense content stays opaque and selectable; the paper panel is not an image.

The studio uses exact dictionary records and shows actual source language and sense. Detection reports matching source languages, not probabilistic sentence detection. A phrase works only when it is a recorded dictionary entry. Source/target selection is a filter, not just a ranking hint; no invented translations or forced homonym choices. Microphone uses the existing native on-device recognizer and requires an explicit source language. Camera/import/history/selection routes remain connected. Only recent language pairs are persisted; the in-session draft is retained on back navigation. Android may retain saveable form state for normal OS recreation; no new translation text is written to preferences by the studio.

Native builds and device checks are required before accepting visual parity. Existing OCR, document and result destinations have not been redesigned in this page's pass.

The ETL's historical `source_language` field on a translation row is the original target-language variant (e.g. `nb`, `nn`, `cmn`), not the source entry's language. The studio keeps those variant identities intact and filters using the actual parent entry language and normalized target code.

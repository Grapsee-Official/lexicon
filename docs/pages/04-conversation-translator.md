# Page 04 — Conversation Translator

A correspondence journal rather than a chat-bot layout. Two participants choose their own language; each turn resembles a short letter on alternating muted paper. Source and destination remain visible, readable and selectable. The existing bridge painting represents connection; its day/night variants remain intact.

Both directions use exact source-language dictionary lookups and recorded target equivalents. The old implementation's reverse scan of English-only curated entries is removed. Ambiguous candidates are offered for explicit selection. Automatic lookup is debounced and does not silently choose an equivalent; turn passing is optional. A maximum of 100 turns avoids unbounded session memory. Each turn retains its dictionary record identity. The session is shared with the voice page, held in memory, and saved or shared only on request. Full sentence translation requires a separate engine; no generated text or inferred reverse meaning is supplied.

Native simulator checks and distinct new artwork remain outstanding.

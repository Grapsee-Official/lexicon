# Isolated iOS extension experiments

This standalone XcodeGen project leaves native/ios/Lexicon.xcodeproj unchanged.
Action and Share extension targets consume only the public host-provided
NSItemProvider text; explicit return is optional and host-controlled. The
keyboard extension accesses only active editable context on explicit lookup,
has RequestsOpenAccess=false, and inserts only on an explicit tap. It is
not a full keyboard, global selection injection or unrestricted clipboard
reader. Secure fields and hosts disallowing keyboards are outside its reach.

Shared adapter links the existing C++ C ABI and uses only the :embedded:
starter lexicon. The two Bengali lexical equivalents are taken from existing
LexiconData.swift curatedSerendipity/curatedSolitude. No sentence translation
claim; actual rule_translation.py is a separate experiment, not linked into
the Swift target yet. No app group, production data copy, network or retention.
The standalone host lets a developer test selected/shared text and secure
fields. CI builds unsigned simulator products and tests shared-engine smoke
and lookup timing. Compile success is not real extension invocation; device
signing, installation, Settings keyboard enablement and actual host-app
tests are still required. Extension RSS, launch and battery remain UNKNOWN.

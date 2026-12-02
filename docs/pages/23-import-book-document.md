# Page 23 — Import Book & Document

Acquisition shelf with optional title and author, explicit reading-language selection, destination and capacity, bounded UTF-8 file import, local progress, clear format limitations, and atomic content write. iOS performs the bounded read off the main thread; Android saves metadata after content and removes the new file on reported metadata failure. Existing imports remain readable. Maximum 100 books, each up to 256 KiB. No automatic language detection or PDF/EPUB/DOCX support. Existing artwork reused. No native build/test performed.

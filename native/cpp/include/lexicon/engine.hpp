// engine.hpp — Lexicon Engine public C++ API
// Orchestrates Hash Table, Levenshtein, DAWG, Unicode modules.
#pragma once

#include <string>
#include <string_view>
#include <optional>
#include <vector>
#include <memory>

namespace lexicon {

struct WordEntry {
    std::string id;
    std::string word;
    std::string phonetic;
    std::string part_of_speech;
    std::vector<std::string> definitions;
    std::string etymology;
    std::vector<std::string> synonyms;
    std::vector<std::string> antonyms;
    std::vector<std::string> examples;
    std::string language;
};

struct LexiconSearchResult {
    WordEntry entry;
    int edit_distance;
};

struct CatalogTranslation { std::string target_language, source_language, translated, transliteration, sense; };
struct CatalogSource { std::string source_language, page_title, page_url; };

struct MemoryInfo {
    size_t hash_table_bytes;
    size_t dawg_bytes;
    size_t total_bytes;
};

class LexiconEngine {
public:
    LexiconEngine();
    ~LexiconEngine();

    // Load canonical staged v2 lexicon.sqlite directory, or explicit :embedded: starter.
    bool load_database(const std::string& db_dir);

    // Exact lookup (NFC-normalized internally)
    std::optional<WordEntry> lookup(std::string_view word) const;

    // All exact identities, optionally scoped by catalog language code.
    std::vector<WordEntry> lookup_all(std::string_view word, std::string_view language = {}, size_t limit = 50) const;
    std::vector<WordEntry> full_text_search(std::string_view query, std::string_view language = {}, size_t limit = 50) const;
    std::vector<CatalogTranslation> translations_for(std::string_view id, size_t limit = 100) const;
    std::vector<CatalogSource> sources_for(std::string_view id, size_t limit = 100) const;
    bool catalog_loaded() const;

    // Fuzzy search (Levenshtein ≤ max_distance)
    std::vector<LexiconSearchResult> fuzzy_search(std::string_view query, int max_distance = 2, size_t limit = 20) const;

    // Prefix search via DAWG
    std::vector<std::string> prefix_search(std::string_view prefix, size_t limit = 50) const;

    // Get word by ID
    std::optional<WordEntry> get_word_by_id(const std::string& id) const;

    // DAWG toggle (for RAM pressure management)
    void enable_dawg(bool enabled);
    bool is_dawg_enabled() const;

    // Memory usage
    MemoryInfo get_memory_usage() const;

    // Close and release all resources
    void close();

private:
    struct Impl;
    std::unique_ptr<Impl> impl_;
};

} // namespace lexicon

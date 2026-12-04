// Shared Unicode 15.1 implementation using vendored utf8proc (MIT).
#include "lexicon/unicode.hpp"
#include "../third_party/utf8proc/utf8proc.h"
#include <cstdlib>
#include <memory>
#include <stdexcept>

namespace lexicon::unicode {
namespace {
using byte = utf8proc_uint8_t;
std::string mapped(std::string_view input, utf8proc_option_t options) {
    if (input.empty()) return {};
    // Repair ill-formed UTF-8 deterministically, without silently dropping bytes.
    auto valid = utf32_to_utf8(utf8_to_utf32(input));
    byte* raw = nullptr;
    auto size = utf8proc_map(reinterpret_cast<const byte*>(valid.data()),
        static_cast<utf8proc_ssize_t>(valid.size()), &raw, options);
    std::unique_ptr<byte, decltype(&std::free)> owned(raw, &std::free);
    if (size < 0) throw std::runtime_error(utf8proc_errmsg(size));
    if (!size) return {};
    return std::string(reinterpret_cast<const char*>(raw), static_cast<size_t>(size));
}
}
std::u32string utf8_to_utf32(std::string_view input) {
    std::u32string out;
    size_t pos = 0;
    while (pos < input.size()) {
        utf8proc_int32_t cp = 0;
        auto count = utf8proc_iterate(reinterpret_cast<const byte*>(input.data()+pos),
            static_cast<utf8proc_ssize_t>(input.size()-pos), &cp);
        if (count <= 0) { out.push_back(0xFFFD); ++pos; }
        else { out.push_back(static_cast<char32_t>(cp)); pos += static_cast<size_t>(count); }
    }
    return out;
}
std::string utf32_to_utf8(const std::u32string& input) {
    std::string out;
    for (auto cp : input) {
        byte buf[4];
        auto count = utf8proc_codepoint_valid(static_cast<utf8proc_int32_t>(cp))
            ? utf8proc_encode_char(static_cast<utf8proc_int32_t>(cp), buf)
            : utf8proc_encode_char(0xFFFD, buf);
        out.append(reinterpret_cast<const char*>(buf), static_cast<size_t>(count));
    }
    return out;
}
std::string normalize_nfc(std::string_view input) {
    return mapped(input, static_cast<utf8proc_option_t>(UTF8PROC_STABLE|UTF8PROC_COMPOSE));
}
std::string normalize_nfd(std::string_view input) {
    return mapped(input, static_cast<utf8proc_option_t>(UTF8PROC_STABLE|UTF8PROC_DECOMPOSE));
}
bool is_nfc(std::string_view input) { return normalize_nfc(input) == input; }
std::string casefold(std::string_view input) {
    return mapped(input, static_cast<utf8proc_option_t>(UTF8PROC_STABLE|UTF8PROC_CASEFOLD|UTF8PROC_COMPOSE));
}
bool is_combining_mark(char32_t cp) {
    auto cat=utf8proc_category(static_cast<utf8proc_int32_t>(cp));
    return cat==UTF8PROC_CATEGORY_MN || cat==UTF8PROC_CATEGORY_MC || cat==UTF8PROC_CATEGORY_ME;
}
char32_t base_char(char32_t cp) {
    auto d = utf8_to_utf32(normalize_nfd(utf32_to_utf8(std::u32string(1,cp))));
    return d.empty() ? cp : d.front();
}
std::string strip_diacritics(std::string_view input) {
    // Accent fallback is deliberately limited to Latin bases; never delete
    // Arabic/Indic vowel signs or marks that can distinguish words.
    auto cps=utf8_to_utf32(normalize_nfd(input));
    std::u32string out;
    bool latin=false;
    for(auto cp:cps) {
        if(!is_combining_mark(cp)) {
            latin=(cp>=U'A' && cp<=U'Z') || (cp>=U'a' && cp<=U'z') ||
                  (cp>=0x00C0 && cp<=0x024F) || (cp>=0x1E00 && cp<=0x1EFF);
        }
        if(!(latin && is_combining_mark(cp))) out.push_back(cp);
    }
    return normalize_nfc(utf32_to_utf8(out));
}
std::string catalog_accent_key(std::string_view input, std::string_view language_code) {
    return language_code == "zh" ? normalize_nfc(input) : strip_diacritics(input);
}
} // namespace lexicon::unicode

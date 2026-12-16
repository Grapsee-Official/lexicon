#include "translate.h"
#include <ctranslate2/translator.h>
#include <sentencepiece_processor.h>
#include <cstring>
#include <cstdlib>
#include <mutex>
#include "bpe.hpp"

extern "C" char *lexora_translate(const char *directory, const char *text) {
  if (!directory || !text || !*text) return nullptr;
  try {
    static std::mutex gate;
    std::lock_guard<std::mutex> guard(gate);
    std::string root(directory);
    sentencepiece::SentencePieceProcessor tokenizer;
    bool sp = tokenizer.Load(root + "/sentencepiece.model").ok();
    std::vector<std::string> tokens;
    if (sp) {
      if (!tokenizer.Encode(text, &tokens).ok()) return nullptr;
    } else tokens = ArgosBpe().encode(root + "/bpe.model", text);
    if (tokens.empty() || tokens.size() > 16384) return nullptr;
    ctranslate2::Translator model(root + "/model", ctranslate2::Device::CPU,
                                  ctranslate2::ComputeType::INT8);
    ctranslate2::TranslationOptions opts;
    opts.beam_size = 4;
    opts.max_input_length = 0;
    opts.max_decoding_length = 512;
    // Keep each inference bounded. Prefer a sentence or whole-word break.
    std::string value;
    for (size_t begin = 0; begin < tokens.size();) {
      auto end = std::min(begin + 256, tokens.size());
      if (end < tokens.size()) {
        size_t word = 0;
        for (auto i = end; i > begin + 128; --i) {
          const auto& prev = tokens[i-1];
          if (prev == "." || prev == "!" || prev == "?" || prev == "。" || prev == "।") {
            word = i;
            break;
          }
          if (!word && (sp ? tokens[i].rfind("▁", 0) == 0 :
                        (prev.size() < 2 || prev.compare(prev.size()-2, 2, "@@") != 0)))
            word = i;
        }
        if (word) end = word;
      }
      std::vector<std::string> chunk(tokens.begin()+begin, tokens.begin()+end);
      auto output = model.translate_batch({chunk}, opts);
      const auto& pieces = output.at(0).hypotheses.at(0);
      std::string translated;
      if (!sp) translated = ArgosBpe::decode(pieces);
      if (pieces.size() >= 512 || (sp && !tokenizer.Decode(pieces, &translated).ok()) ||
          translated.empty()) return nullptr;
      // Some Argos targets use pieces absent from the source vocabulary.
      // SentencePiece leaves their U+2581 boundaries in the decoded string.
      if (sp) {
        size_t pos = 0;
        while ((pos = translated.find("▁", pos)) != std::string::npos) {
          translated.replace(pos, 3, " ");
          ++pos;
        }
        translated.erase(0, translated.find_first_not_of(" "));
        if (translated.empty()) return nullptr;
      }
      if (!value.empty()) value += ' ';
      value += translated;
      begin = end;
    }
    return strdup(value.c_str());
  } catch (...) { return nullptr; }
}
extern "C" void lexora_release(char *text) { free(text); }

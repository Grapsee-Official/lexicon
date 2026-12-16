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
    if (tokens.empty() || tokens.size() > 384)
      return nullptr; // Reject long input instead of silently truncating it.
    ctranslate2::Translator model(root + "/model", ctranslate2::Device::CPU,
                                  ctranslate2::ComputeType::INT8);
    ctranslate2::TranslationOptions opts;
    opts.beam_size = 4;
    opts.max_input_length = 0;
    opts.max_decoding_length = 512;
    auto output = model.translate_batch({tokens}, opts);
    const auto& pieces = output.at(0).hypotheses.at(0);
    std::string value;
    if (!sp) value = ArgosBpe::decode(pieces);
    if (pieces.size() >= 512 || (sp && !tokenizer.Decode(pieces, &value).ok()) || value.empty())
      return nullptr;
    return strdup(value.c_str());
  } catch (...) { return nullptr; }
}
extern "C" void lexora_release(char *text) { free(text); }

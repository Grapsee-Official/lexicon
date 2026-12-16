#pragma once
#include "fastBPE/fastBPE.hpp"
#include <sstream>

// Argos uses subword-nmt two-column merges, not fastBPE's training file format.
// Use the existing inference routine directly without its CLI parser or exit().
class ArgosBpe {
  std::unordered_map<fastBPE::tps, uint32_t, fastBPE::pair_hash> ranks;
  std::unordered_map<std::string, fastBPE::tps> reverse;
  std::unordered_map<std::string, uint32_t> vocab;
public:
  std::vector<std::string> encode(const std::string& file, const std::string& input) {
    std::ifstream codes(file);
    std::string line, left, right;
    bool v02 = false;
    while (std::getline(codes, line)) {
      if (line.rfind("#version:", 0) == 0) {
        v02 = line.find("0.2") != std::string::npos;
        continue;
      }
      if (std::istringstream(line) >> left >> right)
        ranks.emplace(std::make_pair(left, right), ranks.size());
    }
    if (ranks.empty()) return {};
    std::vector<std::string> result, word;
    auto flush = [&]() {
      if (word.empty()) return;
      if (v02) word.back() += "</w>";
      else word.push_back("</w>");
      std::istringstream pieces(fastBPE::process_bpe(word, ranks, reverse, vocab));
      std::string token;
      while (pieces >> token) result.push_back(token);
      if (!v02 && !result.empty() && result.back().size() >= 2 &&
          result.back().compare(result.back().size()-2, 2, "@@")==0)
        result.back().resize(result.back().size()-2);
      word.clear();
    };
    for (size_t i=0; i<input.size();) {
      auto start=i++;
      while (i<input.size() && (input[i]&0xc0)==0x80) ++i;
      auto c=input.substr(start,i-start);
      if (c.size()==1 && std::isspace(static_cast<unsigned char>(c.front()))) { flush(); continue; }
      bool punct=(c.size()==1 && std::ispunct(static_cast<unsigned char>(c.front()))) ||
                 c=="¿" || c=="¡" || c=="…" || c=="—";
      if (punct) flush();
      word.push_back(c);
      if (punct) flush();
    }
    flush();
    return result;
  }
  static std::string decode(const std::vector<std::string>& pieces) {
    std::string text;
    bool join = true;
    for (auto piece : pieces) {
      if (!join && piece.find_first_of(".,?!:;)]%")!=0) text += ' ';
      join = piece.size()>=2 && piece.compare(piece.size()-2,2,"@@")==0;
      if (join) piece.resize(piece.size()-2);
      text += piece;
      if (piece=="(" || piece=="¿" || piece=="¡") join=true;
    }
    for (const auto& item : std::vector<std::pair<std::string,std::string>>{
           {"&apos;","'"},{"&quot;","\""},{"&lt;","<"},{"&gt;",">"},{"&amp;","&"}}) {
      size_t pos=0;
      while ((pos=text.find(item.first,pos))!=std::string::npos) {
        text.replace(pos,item.first.size(),item.second);
        pos+=item.second.size();
      }
    }
    return text;
  }
};

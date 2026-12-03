// Test current C++ normalizer against the official NormalizationTest corpus.
#include "lexicon/unicode.hpp"
#include <fstream>
#include <iostream>
#include <sstream>
#include <string>
#include <vector>
using namespace lexicon::unicode;
std::string decode(const std::string& hex) {
    std::istringstream in(hex);
    std::u32string cps;
    std::string token;
    while (in >> token) cps.push_back(static_cast<char32_t>(std::stoul(token,nullptr,16)));
    return utf32_to_utf8(cps);
}
int main(int argc, char** argv) {
    if (argc != 2) return 2;
    std::ifstream f(argv[1]);
    if (!f) return 2;
    unsigned rows=0, failed=0, assertions=0, failedAssertions=0;
    std::string line;
    while (std::getline(f,line)) {
        auto content=line.substr(0,line.find('#'));
        if (content.find_first_not_of(" \t\r")==std::string::npos ||
            content[content.find_first_not_of(" \t\r")]=='@') continue;
        std::istringstream s(content);
        std::vector<std::string> c; std::string field;
        while (std::getline(s,field,';') && c.size()<5) c.push_back(decode(field));
        if (c.size()!=5) {std::cerr<<"Malformed data row\n";return 2;}
        ++rows;
        bool ok=true;
        auto check=[&](bool v){++assertions;if(!v){++failedAssertions;ok=false;}};
        for (int i=0;i<5;i++) {
            check(normalize_nfc(c[i])==c[i<3?1:3]);
            check(normalize_nfd(c[i])==c[i<3?2:4]);
        }
        if (!ok) {
            ++failed;
            if (failed<=50) std::cout<<"FAIL "<<line<<"\n";
        }
    }
    std::cout<<"rows="<<rows<<" failed_rows="<<failed<<" assertions="<<assertions
             <<" failed_assertions="<<failedAssertions<<"\n";
    return rows==0?2:failed?1:0;
}

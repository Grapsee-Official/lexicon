// Official default full Unicode case folding; skip simple/Turkic alternatives.
#include "lexicon/unicode.hpp"
#include <fstream>
#include <iostream>
#include <sstream>
#include <vector>
#include <string>
std::string trim(const std::string& s){
 auto b=s.find_first_not_of(" \t\r\n");if(b==std::string::npos)return {};
 return s.substr(b,s.find_last_not_of(" \t\r\n")-b+1);
}
std::string decode(const std::string& s){
 std::istringstream in(s);std::string item;std::u32string result;
 while(in>>item)result.push_back(static_cast<char32_t>(std::stoul(item,nullptr,16)));
 return lexicon::unicode::utf32_to_utf8(result);
}
int main(int argc,char** argv){
 if(argc!=2)return 2;
 std::ifstream in(argv[1]);if(!in)return 2;
 size_t mappings=0,failed=0,skipped=0,idempotence_failed=0;
 std::string line;
 while(std::getline(in,line)){
  line=trim(line.substr(0,line.find('#')));if(line.empty())continue;
  std::vector<std::string> fields;std::istringstream ss(line);std::string field;
  while(std::getline(ss,field,';'))fields.push_back(trim(field));
  if(fields.size()<3)return 2;
  if(fields[1]!="C"&&fields[1]!="F"){++skipped;continue;}
  ++mappings;
  auto expected=lexicon::unicode::normalize_nfc(decode(fields[2]));
  auto actual=lexicon::unicode::casefold(decode(fields[0]));
  if(actual!=expected){++failed;if(failed<=10)std::cerr<<"Mismatch "<<fields[0]<<"\n";}
  if(lexicon::unicode::casefold(actual)!=actual)++idempotence_failed;
 }
 std::cout<<"CASEFOLD applicable_mappings="<<mappings<<" skipped_simple_or_turkic="<<skipped
          <<" failures="<<failed<<" idempotence_failures="<<idempotence_failed<<"\n";
 return mappings>1000&&!failed&&!idempotence_failed?0:1;
}

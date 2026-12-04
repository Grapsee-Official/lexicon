// CI-only comparator; no dependency added to the shipping engine.
#include <unicode/normalizer2.h>
#include <unicode/unistr.h>
#include <unicode/uversion.h>
#include <fstream>
#include <iostream>
#include <sstream>
#include <vector>
static icu::UnicodeString decode(const std::string& hex) {
  std::istringstream s(hex);
  std::string token;
  icu::UnicodeString result;
  while(s>>token) result.append(static_cast<UChar32>(std::stoul(token,nullptr,16)));
  return result;
}
int main(int argc,char** argv) {
  if(argc!=2) return 2;
  std::ifstream f(argv[1]); if(!f) return 2;
  UErrorCode error=U_ZERO_ERROR;
  auto* nfc=icu::Normalizer2::getNFCInstance(error);
  auto* nfd=icu::Normalizer2::getNFDInstance(error);
  if(U_FAILURE(error)) return 3;
  UVersionInfo version; u_getUnicodeVersion(version);
  char version_string[U_MAX_VERSION_STRING_LENGTH]; u_versionToString(version,version_string);
  unsigned rows=0, failed=0, assertions=0, failed_assertions=0;
  std::string line;
  while(std::getline(f,line)) {
    auto text=line.substr(0,line.find('#'));
    auto first=text.find_first_not_of(" \t\r");
    if(first==std::string::npos||text[first]=='@') continue;
    std::istringstream s(text);
    std::vector<icu::UnicodeString> c;
    std::string field;
    while(std::getline(s,field,';')&&c.size()<5) c.push_back(decode(field));
    if(c.size()!=5) return 4;
    bool ok=true; ++rows;
    for(int i=0;i<5;i++) {
      auto a=nfc->normalize(c[i],error);
      auto b=nfd->normalize(c[i],error);
      if(U_FAILURE(error)) return 5;
      assertions+=2;
      if(a!=c[i<3?1:3]) {ok=false; ++failed_assertions;}
      if(b!=c[i<3?2:4]) {ok=false; ++failed_assertions;}
    }
    if(!ok) ++failed;
  }
  std::cout<<"ICU Unicode "<<version_string<<" rows="<<rows<<" failed_rows="<<failed
           <<" assertions="<<assertions<<" failed_assertions="<<failed_assertions<<"\n";
  return rows && !failed ? 0 : 1;
}

#include "lexicon/engine.hpp"
#include "lexicon/unicode.hpp"
#include <sqlite3.h>
#include <iostream>
#include <stdexcept>
#include <string>
#include <set>
#include <vector>
#include <algorithm>
void require(bool x,const char* why){if(!x)throw std::runtime_error(why);}
int main(int argc,char** argv){
 if(argc!=2)return 2;
 try{
 std::string dir=argv[1];lexicon::LexiconEngine engine;require(engine.load_database(dir),"load");
 sqlite3* db=nullptr;sqlite3_stmt* s=nullptr;
 require(sqlite3_open_v2((dir+"/lexicon.sqlite").c_str(),&db,SQLITE_OPEN_READONLY,nullptr)==SQLITE_OK,"reference open");
 const char* sql="SELECT w.id,l.code,w.word,k.folded FROM words w JOIN catalog_word_languages l ON l.id=w.id JOIN word_lookup k ON k.id=w.id JOIN (SELECT l.code,w.word_no_diacritics FROM words w JOIN catalog_word_languages l ON l.id=w.id JOIN word_lookup k ON k.id=w.id GROUP BY l.code,w.word_no_diacritics HAVING count(DISTINCT k.folded)>1) g ON g.code=l.code AND g.word_no_diacritics=w.word_no_diacritics";
 require(sqlite3_prepare_v2(db,sql,-1,&s,nullptr)==SQLITE_OK,"reference query");
 size_t n=0;
 while(sqlite3_step(s)==SQLITE_ROW){
  auto val=[&](int i){return std::string(reinterpret_cast<const char*>(sqlite3_column_text(s,i)));};
  auto id=val(0),lang=val(1),word=val(2),fold=val(3);
  auto rows=engine.lookup_all(word,lang,500);
  require(std::any_of(rows.begin(),rows.end(),[&](const auto& r){return r.id==id;}),"collision identity absent");
  for(auto& r:rows)require(lexicon::unicode::casefold(r.word)==fold,"accent collision falsely returned by exact lookup");
  ++n;
 }
 sqlite3_finalize(s);sqlite3_close(db);
 require(n>0,"no real collision records tested");
 std::cout<<"ACCENT_IDENTITY PASS collision_members="<<n<<"\n";
 }catch(const std::exception& e){std::cerr<<e.what()<<"\n";return 1;}
}

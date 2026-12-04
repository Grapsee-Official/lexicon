#include "lexicon/unicode.hpp"
#include <sqlite3.h>
#include <iostream>
#include <string>
#include <stdexcept>
int main(int argc,char** argv) {
 if(argc!=2)return 2;
 sqlite3* db=nullptr;sqlite3_stmt* s=nullptr;
 if(sqlite3_open_v2(argv[1],&db,SQLITE_OPEN_READONLY,nullptr)!=SQLITE_OK)return 2;
 if(sqlite3_prepare_v2(db,"SELECT word,word_nfc,folded,word_no_diacritics,l.code FROM words w JOIN word_lookup k ON k.id=w.id JOIN catalog_word_languages l ON l.id=w.id",-1,&s,nullptr)!=SQLITE_OK){sqlite3_close(db);return 2;}
 size_t n=0,nfc=0,fold=0,accent=0;int rc;
 while((rc=sqlite3_step(s))==SQLITE_ROW){
  auto value=[&](int i){auto p=sqlite3_column_text(s,i);return p?std::string(reinterpret_cast<const char*>(p),sqlite3_column_bytes(s,i)):std::string();};
  auto word=value(0);++n;
  nfc+=lexicon::unicode::normalize_nfc(word)!=value(1);
  fold+=lexicon::unicode::casefold(word)!=value(2);
  accent+=lexicon::unicode::catalog_accent_key(word,value(4))!=value(3);
 }
 sqlite3_finalize(s);sqlite3_close(db);
 std::cout<<"KEY_CONTRACT entries="<<n<<" nfc_mismatch="<<nfc<<" fold_mismatch="<<fold<<" accent_mismatch="<<accent<<"\n";
 return rc==SQLITE_DONE&&n==12866&&!(nfc||fold||accent)?0:1;
}

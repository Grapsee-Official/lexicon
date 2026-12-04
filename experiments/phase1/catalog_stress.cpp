// Actual generated catalogue, shared and independent C++ handles, read-only.
#include "lexicon/engine.hpp"
#include "lexicon/unicode.hpp"
#include <sqlite3.h>
#include <atomic>
#include <iostream>
#include <random>
#include <stdexcept>
#include <thread>
#include <vector>
#include <set>
#include <map>
struct Row {std::string id,word,lang;};
void check(bool yes,const char* why){if(!yes)throw std::runtime_error(why);}
std::vector<Row> read_rows(const std::string& dir){
 sqlite3* db=nullptr;sqlite3_stmt* stmt=nullptr;
 check(sqlite3_open_v2((dir+"/lexicon.sqlite").c_str(),&db,SQLITE_OPEN_READONLY,nullptr)==SQLITE_OK,"reference open");
 check(sqlite3_prepare_v2(db,"SELECT w.id,w.word,l.code FROM words w JOIN catalog_word_languages l ON l.id=w.id JOIN word_lookup k ON k.id=w.id WHERE length(w.word)>0 AND (SELECT count(*) FROM word_lookup d WHERE d.folded=k.folded)=1 ORDER BY l.code,w.id",-1,&stmt,nullptr)==SQLITE_OK,"reference select");
 std::vector<Row> rows;std::map<std::string,int> count;
 auto value=[&](int i){return std::string(reinterpret_cast<const char*>(sqlite3_column_text(stmt,i)));};
 while(sqlite3_step(stmt)==SQLITE_ROW){
  auto lang=value(2);if(count[lang]>=30)continue;
  ++count[lang];rows.push_back({value(0),value(1),std::move(lang)});
 }
 sqlite3_finalize(stmt);sqlite3_close(db);
 check(count.size()==5&&rows.size()==150,"all five language test identities");
 return rows;
}
int main(int argc,char** argv){
 if(argc<3)return 2;
 try{
  std::string dir=argv[1];auto rows=read_rows(dir);
  lexicon::LexiconEngine shared;check(shared.load_database(dir),"shared load");
  std::atomic<int> failed{0},completed{0};
  std::vector<std::thread> pool;
  for(unsigned tid=0;tid<8;++tid)pool.emplace_back([&,tid]{
   try{
    lexicon::LexiconEngine own;
    if(tid%2)check(own.load_database(dir),"independent load");
    auto& engine=tid%2?own:shared;
    std::mt19937 random(7812+tid);
    for(int i=0;i<400;++i){
     const auto& row=rows[random()%rows.size()];
     auto e=engine.get_word_by_id(row.id);
     check(e&&e->id==row.id&&e->word==row.word,"stable ID or stale statement binding");
     auto q=engine.lookup(lexicon::unicode::normalize_nfd(row.word));
     check(q&&q->id==row.id,"canonical exact lookup");
     check(!engine.get_word_by_id("__missing_id_12345__"),"stale cached result");
     if(i%20==0){
      auto all=engine.lookup_all(row.word,row.lang,10);
      check(all.size()==1&&all[0].id==row.id,"scoped lookup");
      check(!engine.prefix_search(row.word,10).empty(),"prefix");
      check(!engine.sources_for(row.id).empty(),"source metadata");
     }
     ++completed;
    }
   }catch(const std::exception& e){++failed;std::cerr<<"worker "<<tid<<": "<<e.what()<<"\n";}
  });
  for(auto& t:pool)t.join();
  check(!failed&&completed==3200,"concurrent regression");
  // Every malformed fixture must be rejected without dropping valid state.
  for(int i=2;i<argc;++i){
   check(!shared.load_database(argv[i]),"invalid catalog accepted");
   check(shared.catalog_loaded(),"failed load discarded current catalogue");
   auto e=shared.get_word_by_id(rows.front().id);
   check(e&&e->id==rows.front().id,"failed load destroyed current identity");
  }
  for(int i=0;i<20;++i){
   shared.close();check(!shared.catalog_loaded(),"close");
   check(!shared.get_word_by_id(rows.back().id),"cached stale data after close");
   check(shared.load_database(dir),"reload");
   check(bool(shared.get_word_by_id(rows.back().id)),"reload query");
  }
  shared.close();
  std::cout<<"CATALOG_STRESS PASS threads=8 iterations=3200 reloads=20 invalid_fixtures="<<argc-2<<"\n";
 }catch(const std::exception& e){std::cerr<<e.what()<<"\n";return 1;}
}

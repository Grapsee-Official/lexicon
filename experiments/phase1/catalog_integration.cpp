// Integration gate against actual independently generated catalog v2.
#include "lexicon/engine.hpp"
#include "lexicon/c_api.h"
#include "lexicon/unicode.hpp"
#include <sqlite3.h>
#include <algorithm>
#include <chrono>
#include <cmath>
#include <iostream>
#include <map>
#include <stdexcept>
#include <string>
#include <vector>
using namespace lexicon;
using Clock=std::chrono::steady_clock;
void require(bool ok,const std::string& reason){if(!ok)throw std::runtime_error(reason);}
struct DB {
 sqlite3* db=nullptr;
 explicit DB(const std::string& path){require(sqlite3_open_v2(path.c_str(),&db,SQLITE_OPEN_READONLY,nullptr)==SQLITE_OK,"reference DB open failed");}
 ~DB(){if(db)sqlite3_close(db);}
};
struct Stmt {
 sqlite3_stmt* s=nullptr;
 Stmt(sqlite3* db,const std::string& sql){require(sqlite3_prepare_v2(db,sql.c_str(),-1,&s,nullptr)==SQLITE_OK,sqlite3_errmsg(db));}
 ~Stmt(){sqlite3_finalize(s);}
 bool row(){int code=sqlite3_step(s);require(code==SQLITE_ROW||code==SQLITE_DONE,"reference query failed");return code==SQLITE_ROW;}
 void bind(int i,const std::string& v){require(sqlite3_bind_text(s,i,v.data(),v.size(),SQLITE_TRANSIENT)==SQLITE_OK,"reference bind");}
 std::string get(int i){auto p=sqlite3_column_text(s,i);return p?std::string(reinterpret_cast<const char*>(p),sqlite3_column_bytes(s,i)):"";}
};
std::vector<std::string> array(sqlite3* db,const std::string& value){
 Stmt s(db,"SELECT value FROM json_each(?) WHERE type='text' ORDER BY key");s.bind(1,value);
 std::vector<std::string> out;while(s.row())out.push_back(s.get(0));return out;
}
double elapsed(Clock::time_point t){return std::chrono::duration<double,std::milli>(Clock::now()-t).count();}
void latency(std::string name,std::vector<double> v){
 std::sort(v.begin(),v.end());require(!v.empty(),"no latency samples");
 auto p=[&](double q){return v[std::ceil(q*v.size())-1];};
 std::cout<<name<<" n="<<v.size()<<" p50_ms="<<p(.5)<<" p95_ms="<<p(.95)<<" p99_ms="<<p(.99)<<"\n";
}
bool contains_id(const std::vector<WordEntry>& rows,const std::string& id){return std::any_of(rows.begin(),rows.end(),[&](auto& e){return e.id==id;});}
int main(int argc,char** argv){
 if(argc!=2)return 2;
 try{
  std::string dir=argv[1];DB ref(dir+"/lexicon.sqlite");
  LexiconEngine engine;
  auto start=Clock::now();require(engine.load_database(dir),"canonical catalog load failed");
  std::cout<<"catalog_load_ms="<<elapsed(start)<<"\n";
  require(engine.catalog_loaded(),"unexpected fallback");
  Stmt rows(ref.db,"SELECT w.id,w.word,w.phonetic,w.part_of_speech,w.definitions,w.etymology,w.synonyms,w.antonyms,w.examples,w.language,l.code,k.folded "
      "FROM words w JOIN catalog_word_languages l ON l.id=w.id JOIN word_lookup k ON k.id=w.id ORDER BY l.code,w.id");
  std::map<std::string,int> seen,exact,fts,prefix,canonical,fuzzy,with_translation;
  int total=0,translation_rows=0,source_rows=0;std::vector<double> exact_ms,prefix_ms,fts_ms,fuzzy_ms,id_ms;
  while(rows.row()){
    auto id=rows.get(0),word=rows.get(1),lang=rows.get(10),fold=rows.get(11);
    ++seen[lang];++total;
    start=Clock::now();auto found=engine.get_word_by_id(id);id_ms.push_back(elapsed(start));
    require(found.has_value(),"by-id absent "+id);
    auto& e=*found;
    require(e.id==id&&e.word==word&&e.phonetic==rows.get(2)&&e.part_of_speech==rows.get(3)&&e.definitions==array(ref.db,rows.get(4))&&e.etymology==rows.get(5)&&e.synonyms==array(ref.db,rows.get(6))&&e.antonyms==array(ref.db,rows.get(7))&&e.examples==array(ref.db,rows.get(8))&&e.language==rows.get(9),"record mismatch "+id);
    auto src=engine.sources_for(id,500);
    Stmt sr(ref.db,"SELECT source_language,page_title,page_url FROM word_sources WHERE word_id=? ORDER BY source_language,page_title");sr.bind(1,id);
    size_t j=0;while(sr.row()){require(j<src.size()&&src[j].source_language==sr.get(0)&&src[j].page_title==sr.get(1)&&src[j].page_url==sr.get(2),"source mismatch "+id);++j;}
    require(j==src.size()&&j>0,"source count mismatch "+id);source_rows+=j;
    auto tr=engine.translations_for(id,500);
    Stmt ts(ref.db,"SELECT target_language,source_language,translated,transliteration,sense FROM translations WHERE word_id=? ORDER BY target_language,source_language,translated,transliteration,sense");ts.bind(1,id);
    j=0;while(ts.row()){require(j<tr.size()&&tr[j].target_language==ts.get(0)&&tr[j].source_language==ts.get(1)&&tr[j].translated==ts.get(2)&&tr[j].transliteration==ts.get(3)&&tr[j].sense==ts.get(4),"translation mismatch "+id);++j;}
    require(j==tr.size(),"translation count mismatch "+id);translation_rows+=j;if(j)++with_translation[lang];
    if(word.empty()||word.find('\0')!=std::string::npos||word.size()>4096)continue;
    if(exact[lang]<100){
      start=Clock::now();auto matches=engine.lookup_all(word,lang,500);exact_ms.push_back(elapsed(start));
      require(contains_id(matches,id),"scoped exact missed "+lang+" "+id);++exact[lang];
      auto nfd=unicode::normalize_nfd(word);
      require(contains_id(engine.lookup_all(nfd,lang,500),id),"NFD exact missed "+id);++canonical[lang];
      auto cps=unicode::utf8_to_utf32(fold);
      if(!cps.empty()){
        auto q=unicode::utf32_to_utf8(cps.substr(0,std::min<size_t>(2,cps.size())));
        start=Clock::now();auto pref=engine.prefix_search(q,100);prefix_ms.push_back(elapsed(start));
        require(!pref.empty(),"prefix missed "+lang+" "+id);
        for(auto& v:pref)require(unicode::casefold(v).rfind(q,0)==0,"prefix mismatch");
        ++prefix[lang];
      }
      std::string phrase="\"";for(char ch:word){phrase+=ch;if(ch=='"')phrase+='"';}phrase+='"';
      Stmt fs(ref.db,"SELECT w.id FROM words_fts JOIN words w ON w.rowid=words_fts.rowid JOIN catalog_word_languages l ON l.id=w.id WHERE words_fts MATCH ? AND l.code=? ORDER BY w.word_nfc,w.id LIMIT 50");
      fs.bind(1,phrase);fs.bind(2,lang);
      std::vector<std::string> ids;while(fs.row())ids.push_back(fs.get(0));
      start=Clock::now();auto results=engine.full_text_search(word,lang,50);fts_ms.push_back(elapsed(start));
      require(results.size()==ids.size(),"FTS count differs");for(size_t k=0;k<ids.size();++k)require(results[k].id==ids[k],"FTS identity differs");
      if(!ids.empty())++fts[lang];
      if(fuzzy[lang]<10&&cps.size()>2&&cps.size()<25){
        // delete final Unicode scalar; the original must be within distance 1.
        auto typo=unicode::utf32_to_utf8(cps.substr(0,cps.size()-1));
        start=Clock::now();auto result=engine.fuzzy_search(typo,1,500);fuzzy_ms.push_back(elapsed(start));
        bool hit=false;for(auto& row:result)if(row.entry.id==id&&row.edit_distance<=1)hit=true;
        require(hit,"fuzzy identity missing "+id);++fuzzy[lang];
      }
    }
  }
  for(auto lang:{"ar","bn","en","th","zh"}){
    require(seen[lang]>=1000&&exact[lang]==100&&canonical[lang]==100&&prefix[lang]>0&&fts[lang]>0&&fuzzy[lang]==10,std::string("coverage gate failed ")+lang);
    std::cout<<"LANG "<<lang<<" entries="<<seen[lang]<<" exact="<<exact[lang]<<" canonical="<<canonical[lang]<<" prefix="<<prefix[lang]<<" nonempty_fts="<<fts[lang]<<" fuzzy="<<fuzzy[lang]<<" with_translations="<<with_translation[lang]<<"\n";
  }
  require(translation_rows>0,"no real translations");
  require(!engine.load_database(dir+"/nonexistent"),"missing catalog loaded");
  require(engine.catalog_loaded(),"failed reload discarded valid catalog");
  require(!engine.lookup("__missing_lexora_word_abcdef__"),"missing word invented");
  require(engine.fuzzy_search("example",1,0).empty(),"zero limit not honored");
  std::cout<<"TOTAL entries="<<total<<" sources="<<source_rows<<" translations="<<translation_rows<<" sqlite_memory_bytes="<<engine.get_memory_usage().total_bytes<<"\n";
  latency("by_id",id_ms);latency("exact",exact_ms);latency("prefix",prefix_ms);latency("fts",fts_ms);latency("fuzzy",fuzzy_ms);
  auto* handle=lexicon_engine_create();require(handle!=nullptr,"C ABI create failed");require(lexicon_engine_load(handle,dir.c_str())==0,"C ABI load failed");
  Stmt one(ref.db,"SELECT id,word FROM words ORDER BY id LIMIT 1");require(one.row(),"empty catalog");
  auto* item=lexicon_engine_get_word_by_id(handle,one.get(0).c_str());require(item&&std::string(item->word)==one.get(1),"C ABI identity mismatch");lexicon_engine_free_entry(item);lexicon_engine_close(handle);
  engine.close();require(!engine.catalog_loaded()&&!engine.lookup("word"),"close failed");
  require(engine.load_database(":embedded:")&&engine.lookup("Solitude"),"embedded regression");
  std::cout<<"PASS canonical v2 integration\n";return 0;
 }catch(const std::exception& ex){std::cerr<<"FAIL "<<ex.what()<<"\n";return 1;}
}

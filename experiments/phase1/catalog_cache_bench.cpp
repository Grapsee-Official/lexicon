// Same source, same actual corpus, baseline and candidate binaries.
#include "lexicon/engine.hpp"
#include <sqlite3.h>
#include <algorithm>
#include <chrono>
#include <cmath>
#include <iostream>
#include <random>
#include <stdexcept>
#include <vector>
using Clock=std::chrono::steady_clock;
void check(bool ok,const char* reason){if(!ok)throw std::runtime_error(reason);}
double ms(Clock::time_point t){return std::chrono::duration<double,std::milli>(Clock::now()-t).count();}
void report(const char* phase,std::vector<double> v){
 std::sort(v.begin(),v.end());
 auto p=[&](double q){return v.at(std::ceil(q*v.size())-1);};
 std::cout<<phase<<" n="<<v.size()<<" p50_ms="<<p(.5)<<" p95_ms="<<p(.95)<<" p99_ms="<<p(.99)<<" max_ms="<<v.back()<<"\n";
}
int main(int argc,char** argv){
 if(argc!=2)return 2;
 std::string dir=argv[1];sqlite3* db=nullptr;
 check(sqlite3_open_v2((dir+"/lexicon.sqlite").c_str(),&db,SQLITE_OPEN_READONLY,nullptr)==SQLITE_OK,"fixture");
 sqlite3_stmt* st=nullptr;check(sqlite3_prepare_v2(db,"SELECT id FROM words ORDER BY id",-1,&st,nullptr)==SQLITE_OK,"select");
 std::vector<std::string> ids;while(sqlite3_step(st)==SQLITE_ROW)ids.emplace_back(reinterpret_cast<const char*>(sqlite3_column_text(st,0)));
 sqlite3_finalize(st);sqlite3_close(db);check(ids.size()==12866,"expected frozen corpus");
 std::mt19937 rng(312);std::shuffle(ids.begin(),ids.end(),rng);
 lexicon::LexiconEngine engine;auto t=Clock::now();check(engine.load_database(dir),"load");std::cout<<"load_ms="<<ms(t)<<"\n";
 auto pass=[&](){std::vector<double> times;times.reserve(ids.size());for(const auto& id:ids){
   auto start=Clock::now();{auto e=engine.get_word_by_id(id);check(e&&e->id==id,"identity");}times.push_back(ms(start));
 }return times;};
 report("first_pass",pass());
 for(int n=0;n<3;n++)report("warm",pass());
 std::cout<<"engine_bytes="<<engine.get_memory_usage().total_bytes<<"\n";
 engine.close();check(!engine.get_word_by_id(ids.front()),"closed lookup");check(engine.load_database(dir),"reload");check(bool(engine.get_word_by_id(ids.back())),"reopened");
}

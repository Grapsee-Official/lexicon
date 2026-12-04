#include "lexora/engine.hpp"
#include <chrono>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <stdexcept>
#include <vector>
#include <algorithm>
#include <cmath>
#include <thread>
#include <atomic>
#include <iterator>
using namespace lexora::linguistic;
int main(int argc,char** argv){
 if(argc!=2)return 2;
 int checks=0;
 auto check=[&](bool ok,const char* name){++checks;if(!ok)throw std::runtime_error(name);std::cout<<"PASS "<<name<<"\n";};
 try{
 Engine e(argv[1]);
 auto good=[&](const char* s,const char* t,const char* in,const char* expected){
  auto r=e.translate(s,t,in);check(r.status==LEXORA_LINGUISTIC_CANDIDATE&&r.text==expected&&r.stages.size()==6&&r.representation_json!="null",in);
  check(r.json()==e.translate(s,t,in).json(),"byte_repeatability");
 };
 good("es","pt-BR","Yo leo el libro nuevo.","Eu leio o livro novo.");
 good("pt-BR","es","Eu leio o livro novo.","Yo leo el libro nuevo.");
 good("es","pt-BR","Ella compra la leche nueva.","Ela compra o leite novo.");
 good("pt-BR","es","Ela compra o leite novo.","Ella compra la leche nueva.");
 good("es","pt-BR","¿Nosotros no dormimos?","Nós não dormimos?");
 good("pt-BR","es","Nós não dormimos?","¿Nosotros no dormimos?");
 good("es","pt-BR","Ellos abren los libros.","Eles abrem os livros.");
 good("pt-BR","es","Eles abrem os livros.","Ellos abren los libros.");
 good("es","pt-BR","Yo compro el cafe\u0301.","Eu compro o café.");
 good("es","pt-BR","Yo vuelvo a leer el libro.","Eu volto a ler o livro.");
 good("pt-BR","es","Eu volto a ler o livro.","Yo vuelvo a leer el libro.");
 auto amb=e.translate("es","pt-BR","Yo compro el banco.");
 check(amb.status==LEXORA_LINGUISTIC_ABSTAIN&&amb.reason=="unresolved_source_ambiguity"&&amb.alternatives.size()==2&&amb.parse_count==2&&amb.text.empty(),"ambiguity_abstention");
 for(auto s:{"Yo compra el libro.","Ella compra el leche.","Yo leo el libro nueva.","Yo leo el libro. Ella duerme.","¿Yo leo el libro.","Yo leo 42 libros.","Yo leo el gato.","Yo leo el libro, nuevo."}){
  auto r=e.translate("es","pt-BR",s);check(r.status==LEXORA_LINGUISTIC_ABSTAIN&&r.text.empty(),s);
 }
 auto unknown=e.translate("es","pt-BR","Yo leo el gato.");
 check(unknown.unknown_tokens==std::vector<std::size_t>{3},"unknown_token_span");
 check(e.translate("es","pt-BR",std::string("1 \xc0\xaf",4)).status==LEXORA_LINGUISTIC_INVALID_INPUT,"validate_entire_input_before_abstention");
 auto invalid=e.translate("es","pt-BR",std::string("Yo\0leo",6));check(invalid.status==LEXORA_LINGUISTIC_INVALID_INPUT,"embedded_nul");
 check(e.translate("es","pt-BR",std::string("\xc0\xaf",2)).status==LEXORA_LINGUISTIC_INVALID_INPUT,"malformed_utf8");
 check(e.translate("bn","es","word").status==LEXORA_LINGUISTIC_INVALID_INPUT,"unsupported_pair");
 check(e.translate("es","es","word").status==LEXORA_LINGUISTIC_INVALID_INPUT,"same_language");
 check(e.translate("es","pt-BR",std::string(4097,'x')).status==LEXORA_LINGUISTIC_INVALID_INPUT,"input_budget");
 auto nfd=e.translate("es","pt-BR","Yo compro el cafe\u0301.");check(nfd.tokens[3].end-nfd.tokens[3].begin==6&&nfd.tokens[3].surface=="café","original_offsets_nfc");
 try{Engine missing(std::string(argv[1])+"/missing");throw std::logic_error("accepted missing resource");}catch(const std::runtime_error&){check(true,"missing_pack_rejected");}
 // Negative loader fixtures are disposable; never mutate the committed pack.
 namespace fs=std::filesystem;
 struct Temp {
  fs::path path;
  ~Temp(){std::error_code ec;fs::remove_all(path,ec);}
 } tmp{fs::temp_directory_path()/("lexora-resource-tests-"+std::to_string(std::chrono::steady_clock::now().time_since_epoch().count()))};
 fs::create_directory(tmp.path);
 auto read=[](const fs::path& p){std::ifstream in(p,std::ios::binary);return std::string(std::istreambuf_iterator<char>(in),{});};
 const auto manifest=read(fs::path(argv[1])/"manifest.tsv"), forms=read(fs::path(argv[1])/"forms.tsv");
 auto reject_pack=[&](std::string m,std::string f,const char* name){
  {std::ofstream out(tmp.path/"manifest.tsv",std::ios::binary);out<<m;}
  {std::ofstream out(tmp.path/"forms.tsv",std::ios::binary);out<<f;}
  bool rejected=false;try{Engine bad(tmp.path.string());}catch(const std::exception&){rejected=true;}
  check(rejected,name);
 };
 auto alter=[](std::string v,const std::string& from,const std::string& to){auto i=v.find(from);if(i==std::string::npos)throw std::runtime_error("test_fixture");v.replace(i,from.size(),to);return v;};
 reject_pack(alter(manifest,"format\t1","format\t2"),forms,"reject_resource_version");
 reject_pack(alter(manifest,"scope\tdevelopment-fixture","scope\tproduction"),forms,"reject_production_scope");
 reject_pack(alter(manifest,"algorithm\texplicit-unweighted-forms-v1","algorithm\tprobabilistic"),forms,"reject_model_algorithm");
 reject_pack(manifest+"resource_id\tduplicate\n",forms,"reject_duplicate_manifest");
 reject_pack(manifest,forms+"es\tbad\tvt\t-\tsg\t-\tpresent\tx\n","reject_missing_verb_person");
 reject_pack(manifest,forms+"es\ti\tpron\t1\tsg\t-\t-\tyo\n","reject_duplicate_form");
 reject_pack(manifest,forms+"es\tbad\tvt\t1\tsg\t-\tpresent\tbad!\n","reject_nonlexical_surface");
 reject_pack(manifest,forms+"es\tbad\tvt\t1\tsg\t-\tpresent\t\xc0\xaf\n","reject_invalid_resource_utf8");
 // Real execution, but tiny development fixture: not mobile or full-resource performance.
 const auto baseline=e.translate("es","pt-BR","Yo leo el libro nuevo.").json();std::atomic<int> failures{0};std::vector<std::thread> threads;
 for(int i=0;i<4;i++)threads.emplace_back([&]{for(int j=0;j<100;j++)if(e.translate("es","pt-BR","Yo leo el libro nuevo.").json()!=baseline)++failures;});
 for(auto& t:threads)t.join();check(failures==0,"concurrent_repeatability_400");
 std::vector<double> ms;
 for(int i=0;i<2000;i++){auto start=std::chrono::steady_clock::now();auto r=e.translate("es","pt-BR","Yo leo el libro nuevo.");ms.push_back(std::chrono::duration<double,std::milli>(std::chrono::steady_clock::now()-start).count());if(r.status!=LEXORA_LINGUISTIC_CANDIDATE)throw std::runtime_error("benchmark_status");}
 std::sort(ms.begin(),ms.end());auto p=[&](double x){return ms[static_cast<std::size_t>(std::ceil(x*ms.size()))-1];};
 std::cout<<"STAGE_A_SMOKE_BENCH n=2000 p50_ms="<<p(.5)<<" p95_ms="<<p(.95)<<" p99_ms="<<p(.99)<<" max_ms="<<ms.back()<<"\n";
 std::cout<<"STAGE_A_CHECKS "<<checks<<"/"<<checks<<" PASS\n";
 }catch(const std::exception& x){std::cerr<<"FAIL "<<x.what()<<"\n";return 1;}
}

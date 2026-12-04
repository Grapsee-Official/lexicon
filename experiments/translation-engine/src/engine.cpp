#include "lexora/engine.hpp"
#include "lexicon/unicode.hpp"
#include "utf8proc.h"
#include <algorithm>
#include <array>
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <map>
#include <set>
#include <sstream>
#include <stdexcept>
#include <tuple>
#include <utility>
namespace lexora::linguistic {
namespace {
namespace u=lexicon::unicode;
constexpr std::size_t max_input=4096,max_tokens=48,max_forms=100000,max_states=20000,max_resource=16*1024*1024;
struct Rejected : std::runtime_error { lexora_linguistic_status status; Rejected(lexora_linguistic_status s,const std::string& m):std::runtime_error(m),status(s){} };
[[noreturn]] void invalid(const char* m){throw Rejected(LEXORA_LINGUISTIC_INVALID_INPUT,m);}
[[noreturn]] void abstain(const char* m){throw Rejected(LEXORA_LINGUISTIC_ABSTAIN,m);}
bool letter(int c){auto k=utf8proc_category(c);return k>=UTF8PROC_CATEGORY_LU&&k<=UTF8PROC_CATEGORY_LO;}
bool mark(int c){auto k=utf8proc_category(c);return k>=UTF8PROC_CATEGORY_MN&&k<=UTF8PROC_CATEGORY_ME;}
bool whitespace(int c){auto k=utf8proc_category(c);return c==' '||c=='\t'||k==UTF8PROC_CATEGORY_ZS;}
bool terminal(int c){return c=='.'||c=='?'||c=='!';}
int next(std::string_view s,std::size_t& i){
 utf8proc_int32_t c=0;auto n=utf8proc_iterate(reinterpret_cast<const utf8proc_uint8_t*>(s.data()+i),static_cast<utf8proc_ssize_t>(s.size()-i),&c);
 if(n<=0||c==0)invalid("invalid_utf8_or_nul");
 i+=static_cast<std::size_t>(n);return c;
}
std::string quote(std::string_view s){
 std::string o="\"";const char* hex="0123456789abcdef";
 for(unsigned char c:s){if(c=='"'||c=='\\'){o+='\\';o+=static_cast<char>(c);}
 else if(c<32){o+="\\u00";o+=hex[c>>4];o+=hex[c&15];}else o+=static_cast<char>(c);}
 return o+"\"";
}
std::string array(const std::vector<std::string>& a){std::string s="[";for(const auto& x:a){if(s.size()>1)s+=",";s+=quote(x);}return s+"]";}
Language language(std::string_view x){if(x=="es")return Language::Spanish;if(x=="pt-BR")return Language::BrazilianPortuguese;invalid("unsupported_language");}
std::vector<Token> tokenize(std::string_view input){
 if(input.empty()||input.size()>max_input)invalid("input_length");
 for(std::size_t i=0;i<input.size();)next(input,i);
 std::vector<Token> out;
 for(std::size_t i=0;i<input.size();){
  auto begin=i;int c=next(input,i);
  if(whitespace(c))continue;
  if(letter(c)){
   while(i<input.size()){auto j=i;int d=next(input,j);if(!letter(d)&&!mark(d))break;i=j;}
  }else if(!terminal(c)&&c!=0xBF&&c!=0xA1){abstain("unsupported_token_or_punctuation");}
  std::string raw(input.substr(begin,i-begin));
  out.push_back({u::normalize_nfc(raw),u::casefold(raw),begin,i});
  if(out.size()>max_tokens)abstain("token_budget");
 }
 if(out.empty())invalid("empty_input");
 return out;
}
std::vector<std::string> split(const std::string& s){
 std::vector<std::string> result;std::size_t start=0;
 for(;;){auto end=s.find('\t',start);result.push_back(s.substr(start,end==std::string::npos?end:end-start));if(end==std::string::npos)break;start=end+1;}
 return result;
}
template<class F> void read_rows(const std::filesystem::path& path,F fn){
 if(!std::filesystem::is_regular_file(path)||std::filesystem::file_size(path)>max_resource)throw std::runtime_error("resource_missing_or_too_large");
 std::ifstream in(path,std::ios::binary);if(!in)throw std::runtime_error("resource_open_failed");
 std::string row;std::size_t total=0;
 while(std::getline(in,row)){
  total+=row.size()+1;if(total>max_resource||row.size()>8192)throw std::runtime_error("resource_size_limit");
  if(!row.empty()&&row.back()=='\r')row.pop_back();
  if(row.empty()||row[0]=='#')continue;
  for(std::size_t i=0;i<row.size();)next(row,i);
  fn(split(row));
 }
 if(in.bad())throw std::runtime_error("resource_read_failed");
}
template<class E> E enum_field(const std::string& v,std::initializer_list<std::pair<const char*,E>> values){
 for(auto x:values)if(v==x.first)return x.second;
 throw std::runtime_error("invalid_feature:"+v);
}
Features features(const std::vector<std::string>& r){
 return {enum_field<Person>(r[3],{{"-",Person::None},{"1",Person::First},{"2",Person::Second},{"3",Person::Third}}),
 enum_field<Number>(r[4],{{"-",Number::None},{"sg",Number::Singular},{"pl",Number::Plural}}),
 enum_field<Gender>(r[5],{{"-",Gender::None},{"m",Gender::Masculine},{"f",Gender::Feminine}}),
 enum_field<Tense>(r[6],{{"-",Tense::None},{"present",Tense::Present},{"past",Tense::Past},{"future",Tense::Future}})};
}
bool is_verb(Pos p){return p==Pos::VerbTransitive||p==Pos::VerbIntransitive;}
bool agrees(Gender a,Gender b){return a==Gender::None||b==Gender::None||a==b;}
bool agrees(Number a,Number b){return a==Number::None||b==Number::None||a==b;}
bool matches(const Features& a,const Features& b){
 return (b.person==Person::None||a.person==b.person)&&
 (b.number==Number::None||a.number==b.number)&&
 (b.gender==Gender::None||a.gender==b.gender)&&
 (b.tense==Tense::None||a.tense==b.tense);
}
std::string feature_json(const Features& f){
 return "{\"person\":"+std::to_string(static_cast<int>(f.person))+",\"number\":"+std::to_string(static_cast<int>(f.number))+
 ",\"gender\":"+std::to_string(static_cast<int>(f.gender))+",\"tense\":"+std::to_string(static_cast<int>(f.tense))+"}";
}
std::string clause_json(const Clause& c){
 return "{\"subject\":"+quote(c.subject)+",\"subject_features\":"+feature_json(c.subject_features)+",\"predicate\":"+quote(c.predicate)+
 ",\"verb_features\":"+feature_json(c.verb_features)+",\"negative\":"+(c.negative?"true":"false")+",\"question\":"+(c.question?"true":"false")+
 ",\"object\":"+(c.has_object?("{\"noun\":"+quote(c.object.noun)+",\"determiner\":"+quote(c.object.determiner)+",\"adjective\":"+quote(c.object.adjective)+",\"features\":"+feature_json(c.object.source_features)+"}"):"null")+"}";
}
std::string capitalize(std::string s){auto cps=u::utf8_to_utf32(s);if(!cps.empty())cps[0]=static_cast<char32_t>(utf8proc_toupper(static_cast<int>(cps[0])));return u::utf32_to_utf8(cps);}
struct Match { const Form* form; std::size_t end; };
}
struct Engine::Impl {
 std::string id;
 std::vector<Form> forms;
 std::map<std::pair<Language,std::string>,std::vector<std::size_t>> analysis, generation;
 explicit Impl(const std::string& dir){
  auto root=std::filesystem::path(dir);std::map<std::string,std::string> manifest;
  read_rows(root/"manifest.tsv",[&](const auto& r){if(r.size()!=2||r[0].empty()||r[1].empty()||!manifest.emplace(r[0],r[1]).second)throw std::runtime_error("invalid_manifest");});
  const std::set<std::string> keys={"format","resource_id","scope","languages","provenance","license","algorithm"};
  if(manifest.size()!=keys.size())throw std::runtime_error("manifest_fields");
  for(const auto& key:keys)if(!manifest.count(key))throw std::runtime_error("manifest_field_missing");
  if(manifest["format"]!="1"||manifest["scope"]!="development-fixture"||manifest["languages"]!="es,pt-BR"||manifest["algorithm"]!="explicit-unweighted-forms-v1")throw std::runtime_error("unsupported_resource_contract");
  id=manifest["resource_id"];std::set<std::string> duplicates;std::set<Language> languages;
  read_rows(root/"forms.tsv",[&](const auto& r){
   if(r.size()!=8||r[1].empty()||r[1].size()>128||forms.size()>=max_forms)throw std::runtime_error("invalid_form_row");
   if(!std::all_of(r[1].begin(),r[1].end(),[](unsigned char c){return (c>='a'&&c<='z')||(c>='0'&&c<='9')||c=='_';}))throw std::runtime_error("invalid_sense_id");
   auto l=language(r[0]);auto pos=enum_field<Pos>(r[2],{{"pron",Pos::Pronoun},{"det",Pos::Determiner},{"noun",Pos::Noun},{"vt",Pos::VerbTransitive},{"vi",Pos::VerbIntransitive},{"adj",Pos::Adjective},{"neg",Pos::Negation}});
   auto f=features(r);
   if(is_verb(pos)&&(f.person==Person::None||f.number==Number::None||f.tense==Tense::None))throw std::runtime_error("verb_features_missing");
   if(pos==Pos::Pronoun&&(f.person==Person::None||f.number==Number::None))throw std::runtime_error("pronoun_features_missing");
   if((pos==Pos::Noun||pos==Pos::Determiner||pos==Pos::Adjective)&&(f.number==Number::None||f.gender==Gender::None))throw std::runtime_error("nominal_features_missing");
   auto tokens=tokenize(r[7]);if(tokens.size()>4||u::normalize_nfc(r[7])!=r[7])throw std::runtime_error("invalid_form_surface");
   std::vector<std::string> words;for(auto& t:tokens){auto cps=u::utf8_to_utf32(t.key);if(cps.empty()||!letter(static_cast<int>(cps.front())))throw std::runtime_error("nonlexical_form");words.push_back(t.key);}
   std::string signature;for(auto& x:r){signature+=x;signature+='\t';}
   if(!duplicates.insert(signature).second)throw std::runtime_error("duplicate_form");
   auto i=forms.size();forms.push_back({l,r[1],pos,f,r[7],words});analysis[{l,words.front()}].push_back(i);generation[{l,r[1]}].push_back(i);languages.insert(l);
  });
  if(languages.size()!=2||forms.empty())throw std::runtime_error("missing_language_forms");
 }
 std::vector<Match> analyze(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,Pos pos,std::size_t& budget) const{
  std::vector<Match> v;if(i>=end)return v;
  auto it=analysis.find({l,ts[i].key});if(it==analysis.end())return v;
  for(auto k:it->second){if(++budget>max_states)abstain("analysis_budget");const auto& f=forms[k];
   if(f.pos!=pos||f.keys.size()>end-i)continue;
   bool match=true;for(std::size_t j=0;j<f.keys.size();++j)if(f.keys[j]!=ts[i+j].key)match=false;
   if(match)v.push_back({&f,i+f.keys.size()});
  }return v;
 }
 std::vector<const Form*> realize(Language l,const std::string& sense,Pos p,Features f) const{
  std::vector<const Form*> v;auto it=generation.find({l,sense});if(it!=generation.end())for(auto k:it->second){auto& x=forms[k];if(x.pos==p&&matches(x.features,f))v.push_back(&x);}return v;
 }
 const Form& one(Language l,const std::string& sense,Pos p,Features f) const{
  auto v=realize(l,sense,p,f);if(v.empty())abstain("missing_target_form");if(v.size()!=1)abstain("ambiguous_target_form");return *v.front();
 }
};
Engine::Engine(const std::string& d):impl_(std::make_unique<Impl>(d)){}
Engine::~Engine()=default;Engine::Engine(Engine&&) noexcept=default;Engine& Engine::operator=(Engine&&) noexcept=default;
Result Engine::translate(std::string_view source,std::string_view target,std::string_view input) const{
 Result r;r.resource_id=impl_->id;
 try{
  auto sl=language(source),tl=language(target);if(sl==tl)invalid("same_language");
  r.tokens=tokenize(input);r.stages.push_back("strict_utf8_nfc_casefold_original_byte_offsets");
  auto& ts=r.tokens;std::size_t begin=0,end=ts.size(),budget=0;std::string punct=".";
  bool opening=ts[0].surface=="¿"||ts[0].surface=="¡";if(opening){if(sl!=Language::Spanish)abstain("unexpected_opening_punctuation");begin++;}
  if(end>begin&&(ts[end-1].surface=="."||ts[end-1].surface=="?"||ts[end-1].surface=="!")){punct=ts[end-1].surface;--end;}
  if(opening&&((ts[0].surface=="¿"&&punct!="?")||(ts[0].surface=="¡"&&punct!="!")))abstain("unmatched_punctuation");
  if(begin==end)invalid("empty_sentence");
  for(std::size_t i=begin;i<end;++i){if(!letter(static_cast<int>(u::utf8_to_utf32(ts[i].key).front())))abstain("multiple_sentences_or_internal_punctuation");}
  std::set<std::size_t> recognized;
  for(std::size_t i=begin;i<end;++i)for(auto p:{Pos::Pronoun,Pos::Determiner,Pos::Noun,Pos::VerbTransitive,Pos::VerbIntransitive,Pos::Adjective,Pos::Negation})
   for(auto m:impl_->analyze(sl,ts,i,end,p,budget))for(auto j=i;j<m.end;++j)recognized.insert(j);
  if(recognized.size()!=end-begin){
   for(std::size_t i=begin;i<end;++i)if(!recognized.count(i))r.unknown_tokens.push_back(i);
   abstain("unknown_lexical_form");
  }
  r.stages.push_back("lexical_lattice_including_multiword_forms");
  std::map<std::string,std::pair<Clause,Pos>> parses;
  for(auto sm:impl_->analyze(sl,ts,begin,end,Pos::Pronoun,budget)){
   auto sf=sm.form->features;
   std::vector<std::pair<std::size_t,bool>> starts{{sm.end,false}};
   for(auto n:impl_->analyze(sl,ts,sm.end,end,Pos::Negation,budget))starts.emplace_back(n.end,true);
   for(auto st:starts)for(auto p:{Pos::VerbTransitive,Pos::VerbIntransitive})for(auto vm:impl_->analyze(sl,ts,st.first,end,p,budget)){
    auto vf=vm.form->features;if(vf.person!=sf.person||vf.number!=sf.number)continue;
    Clause c;c.subject=sm.form->sense;c.predicate=vm.form->sense;c.subject_features=sf;c.verb_features=vf;c.negative=st.second;c.question=punct=="?";
    if(p==Pos::VerbIntransitive&&vm.end==end){parses.emplace(clause_json(c),std::make_pair(c,p));continue;}
    if(p!=Pos::VerbTransitive)continue;
    for(auto dm:impl_->analyze(sl,ts,vm.end,end,Pos::Determiner,budget))for(auto nm:impl_->analyze(sl,ts,dm.end,end,Pos::Noun,budget)){
     auto nf=nm.form->features,df=dm.form->features;if(!agrees(nf.gender,df.gender)||!agrees(nf.number,df.number))continue;
     c.has_object=true;c.object={nm.form->sense,dm.form->sense,"",nf};
     if(nm.end==end)parses.emplace(clause_json(c),std::make_pair(c,p));
     for(auto am:impl_->analyze(sl,ts,nm.end,end,Pos::Adjective,budget)){
      auto af=am.form->features;if(am.end!=end||!agrees(af.gender,nf.gender)||!agrees(af.number,nf.number))continue;
      c.object.adjective=am.form->sense;parses.emplace(clause_json(c),std::make_pair(c,p));
     }
    }
   }
  }
  r.parse_count=parses.size();
  if(parses.empty())abstain("unsupported_clause_or_agreement");
  if(parses.size()!=1){for(auto& kv:parses){if(r.alternatives.size()==8)break;r.alternatives.push_back(kv.first);}abstain("unresolved_source_ambiguity");}
  r.stages.push_back("contextual_constraints_subject_verb_and_nominal_agreement");
  auto [c,verbpos]=parses.begin()->second;r.representation_json=clause_json(c);
  r.stages.push_back("typed_clause_representation");
  auto& subject=impl_->one(tl,c.subject,Pos::Pronoun,c.subject_features);
  // Target agreement is driven by the target pronoun's grammatical person,
  // not by the source conjugation. This permits locale-specific feature maps.
  Features vf=c.verb_features;vf.person=subject.features.person;vf.number=subject.features.number;
  auto& verb=impl_->one(tl,c.predicate,verbpos,vf);
  std::vector<std::string> words{subject.surface};
  if(c.negative)words.push_back(impl_->one(tl,"not",Pos::Negation,{}).surface);
  words.push_back(verb.surface);
  if(c.has_object){
   Features nf;nf.number=c.object.source_features.number;
   auto& noun=impl_->one(tl,c.object.noun,Pos::Noun,nf);
   Features agreement;agreement.gender=noun.features.gender;agreement.number=noun.features.number;
   words.push_back(impl_->one(tl,c.object.determiner,Pos::Determiner,agreement).surface);words.push_back(noun.surface);
   if(!c.object.adjective.empty())words.push_back(impl_->one(tl,c.object.adjective,Pos::Adjective,agreement).surface);
  }
  r.stages.push_back("directional_sense_transfer_and_target_agreement");
  std::string output;for(auto& w:words){if(!output.empty())output+=' ';output+=w;}
  output=capitalize(output);if(tl==Language::Spanish){if(punct=="?")output="¿"+output;else if(punct=="!")output="¡"+output;}
  output+=punct;
  // Validate generated lexical form, punctuation and bounded output; this is
  // not an automatic semantic-quality guarantee.
  if(output.size()>max_input||tokenize(output).empty())abstain("output_integrity");
  r.stages.push_back("reconstruction_and_structural_output_validation");
  r.status=LEXORA_LINGUISTIC_CANDIDATE;r.reason="development_fixture_unreviewed_candidate";r.text=std::move(output);
 }catch(const Rejected& e){r.status=e.status;r.reason=e.what();r.text.clear();}
 return r;
}
std::string Result::json() const{
 std::string s="{\"abi\":1,\"status\":"+std::to_string(static_cast<int>(status))+",\"resource_id\":"+quote(resource_id)+",\"quality\":\"UNREVIEWED\",\"reason\":"+quote(reason)+",\"text\":"+quote(text)+",\"stages\":"+array(stages)+",\"representation\":"+representation_json+",\"parse_count\":"+std::to_string(parse_count)+",\"alternatives\":"+array(alternatives)+",\"unknown_token_indices\":[";
 bool unknown_first=true;for(auto i:unknown_tokens){if(!unknown_first)s+=",";unknown_first=false;s+=std::to_string(i);}s+="],\"tokens\":[";
 bool first=true;for(auto& t:tokens){if(!first)s+=",";first=false;s+="{\"surface\":"+quote(t.surface)+",\"key\":"+quote(t.key)+",\"begin\":"+std::to_string(t.begin)+",\"end\":"+std::to_string(t.end)+"}";}return s+"]}";
}
}

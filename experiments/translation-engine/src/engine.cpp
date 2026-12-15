#include "lexora/engine.hpp"
#include "lexicon/unicode.hpp"
#include "utf8proc.h"
#include <algorithm>
#include <array>
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <functional>
#include <map>
#include <optional>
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
bool speech_quote(int c){return c=='\"'||c==0xAB||c==0xBB||c==0x201C||c==0x201D;}
bool digit(int c){return c>='0'&&c<='9';}
bool cardinal_token(std::string_view s){
 return !s.empty()&&s.size()<=6&&(s.size()==1||s.front()!='0')&&std::all_of(s.begin(),s.end(),[](unsigned char c){return digit(c);});
}
// No binary floating point, rounding, or locale inference. A decimal
// comma with one/two nonzero fractional digits and a dot-grouped
// integer with at least two complete groups are unambiguous in the
// admitted written convention. Single dot-group tokens and comma
// groups of three digits remain withheld.
bool exact_numeric_token(std::string_view s,bool extended){
 if(cardinal_token(s))return true;
 if(!extended||s.empty()||s.size()>16)return false;
 auto digits=[](std::string_view v){return !v.empty()&&std::all_of(v.begin(),v.end(),[](unsigned char c){return digit(c);});};
 if(digits(s))return s.size()<=12&&s.front()!='0';
 auto comma=s.find(',');
 if(comma!=std::string_view::npos){
  auto whole=s.substr(0,comma),fraction=s.substr(comma+1);
  return whole.size()<=6&&digits(whole)&&(whole.size()==1||whole.front()!='0')&&
    fraction.size()<=2&&digits(fraction)&&std::any_of(fraction.begin(),fraction.end(),[](char c){return c!='0';});
 }
 auto dot=s.find('.');
 if(dot==std::string_view::npos||dot==0||dot>3||s.front()=='0'||!digits(s.substr(0,dot)))return false;
 unsigned groups=0;
 while(dot!=std::string_view::npos){
  auto following=s.find('.',dot+1);
  auto group=s.substr(dot+1,following==std::string_view::npos?following:following-dot-1);
  if(group.size()!=3||!digits(group))return false;
  ++groups;dot=following;
 }
 return groups>=2&&groups<=3;
}
bool decimal_quantity(std::string_view s){return s.find(',')!=std::string_view::npos;}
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
std::vector<Token> tokenize(std::string_view input,bool comma=false,bool hyphen=false,bool cardinal=false,bool written_boundaries=false,bool quotation=false,bool numeric_extended=false){
 if(input.empty()||input.size()>max_input)invalid("input_length");
 for(std::size_t i=0;i<input.size();)next(input,i);
 std::vector<Token> out;
 for(std::size_t i=0;i<input.size();){
  auto begin=i;int c=next(input,i);
  if(whitespace(c))continue;
  if(letter(c)){
   while(i<input.size()){auto j=i;int d=next(input,j);if(!letter(d)&&!mark(d))break;i=j;}
  }else if(cardinal&&digit(c)){
   while(i<input.size()){
    auto j=i;auto d=next(input,j);
    if(digit(d)){i=j;continue;}
    if(numeric_extended&&(d=='.'||d==',')&&j<input.size()){
     auto k=j;if(digit(next(input,k))){i=j;continue;}
    }
    break;
   }
   auto value=input.substr(begin,i-begin);
   if(!exact_numeric_token(value,numeric_extended))abstain("unsupported_numeric_notation");
   // Digits must be separated from words; no decimal, grouping,
   // ordinal suffix, identifier, date, or signed-number normalization.
   if(!out.empty()&&out.back().end==begin)abstain("unsupported_numeric_notation");
   if(i<input.size()){
    auto j=i;auto d=next(input,j);
    if(!whitespace(d)&&!terminal(d)&&!(numeric_extended&&comma&&d==',')&&!(written_boundaries&&(d==';'||d==':'))&&!(quotation&&speech_quote(d)))abstain("unsupported_numeric_notation");
    if(terminal(d)&&j<input.size()){auto k=j;auto following=next(input,k);if(digit(following)||letter(following))abstain("unsupported_numeric_notation");}
   }
  }else if(!terminal(c)&&c!=0xBF&&c!=0xA1&&!(comma&&c==',')&&!(hyphen&&c=='-')&&!(written_boundaries&&(c==';'||c==':'))&&!(quotation&&speech_quote(c))){abstain("unsupported_token_or_punctuation");}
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
 enum_field<Tense>(r[6],{{"-",Tense::None},{"present",Tense::Present},{"past",Tense::Past},{"future",Tense::Future},{"imperfect",Tense::Imperfect},{"infinitive",Tense::Infinitive},{"gerund",Tense::Gerund},{"conditional",Tense::Conditional},{"subj_present",Tense::SubjunctivePresent},{"participle",Tense::Participle},{"passive_participle",Tense::PassiveParticiple},{"subj_future",Tense::SubjunctiveFuture},{"imperative",Tense::Imperative}})};
}
Pos parse_pos(const std::string& s){return enum_field<Pos>(s,{{"pron",Pos::Pronoun},{"det",Pos::Determiner},{"noun",Pos::Noun},{"vt",Pos::VerbTransitive},{"vi",Pos::VerbIntransitive},{"adj",Pos::Adjective},{"neg",Pos::Negation},{"vc",Pos::VerbCopular},{"vp",Pos::VerbPrepositional},{"adv",Pos::Adverb},{"clitic",Pos::Clitic},{"prep",Pos::Preposition},{"conj",Pos::Conjunction},{"aux",Pos::Auxiliary},{"wh",Pos::Interrogative},{"vcl",Pos::VerbComplement},{"place",Pos::ProperPlace},{"person_name",Pos::ProperPerson}});}
bool is_verb(Pos p){return p==Pos::VerbTransitive||p==Pos::VerbIntransitive||p==Pos::VerbCopular||p==Pos::VerbPrepositional||p==Pos::VerbComplement;}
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
std::string np_json(const NounPhrase& n);
std::string clause_json(const Clause& c){
 return "{\"subject\":"+quote(c.subject)+",\"subject_features\":"+feature_json(c.subject_features)+",\"predicate\":"+quote(c.predicate)+
 ",\"verb_features\":"+feature_json(c.verb_features)+",\"negative\":"+(c.negative?"true":"false")+",\"question\":"+(c.question?"true":"false")+
 ",\"object\":"+(c.has_object?np_json(c.object):"null")+"}";
}
std::string capitalize(std::string s){auto cps=u::utf8_to_utf32(s);if(!cps.empty())cps[0]=static_cast<char32_t>(utf8proc_toupper(static_cast<int>(cps[0])));return u::utf32_to_utf8(cps);}
bool nonfinite(Tense tense){
 return tense==Tense::Infinitive||tense==Tense::Gerund||tense==Tense::Participle||tense==Tense::PassiveParticiple;
}
bool admits_mood(Tense actual,Tense required){
 if(required!=Tense::None)return actual==required;
 return actual!=Tense::SubjunctivePresent&&actual!=Tense::SubjunctiveFuture;
}
Tense future_temporal_mood(Language language){
 return language==Language::Spanish?Tense::SubjunctivePresent:Tense::SubjunctiveFuture;
}
Tense auxiliary_complement(const std::string& auxiliary){
 if(auxiliary=="progressive"||auxiliary=="continuative")return Tense::Gerund;
 if(auxiliary=="perfect")return Tense::Participle;
 return Tense::Infinitive;
}
struct Match { const Form* form; std::size_t end; };
struct VerbMatch {
 const Form* form;
 std::size_t end;
 Features finite_features;
 std::string modality;
 std::string embedded_clitic{};
};
bool infinitival_control(const std::string& auxiliary){
 return auxiliary=="desire"||auxiliary=="ability"||auxiliary=="prospective"||auxiliary=="obligation";
}
// Embedded infinitive clitics attach locally under subject-controlled
// infinitive auxiliaries, including cessative and recent-past.
// Clitic climbing to the finite auxiliary remains limited to the
// control set above: a preverbal clitic before dejar de/acabar de is
// not admitted.
bool infinitival_clitic_host(const std::string& auxiliary){
 return infinitival_control(auxiliary)||auxiliary=="cessative"||auxiliary=="recent";
}
std::string np_json(const NounPhrase& n){return "{\"noun\":"+quote(n.noun)+",\"determiner\":"+quote(n.determiner)+",\"adjective\":"+quote(n.adjective)+",\"features\":"+feature_json(n.source_features)+(n.possessor?",\"possessor\":"+np_json(*n.possessor):"")+(n.coordinate?",\"coordinate\":"+np_json(*n.coordinate):"")+(n.proper_person?",\"proper_person\":true":"")+(n.proper_place?",\"proper_place\":true":"")+(n.cardinal.empty()?"":",\"cardinal\":"+quote(n.cardinal))+(n.pronoun_possessor.empty()?"":",\"pronoun_possessor\":"+quote(n.pronoun_possessor))+(n.genitive_relation.empty()?"":",\"genitive_relation\":"+quote(n.genitive_relation))+(n.prenominal_modifier.empty()?"":",\"prenominal_modifier\":"+quote(n.prenominal_modifier))+(n.quantity_bound.empty()?"":",\"quantity_bound\":"+quote(n.quantity_bound))+(n.lexical_prenominal.empty()?"":",\"lexical_prenominal\":"+quote(n.lexical_prenominal))+(n.para_temporal.empty()?"":",\"para_temporal\":"+quote(n.para_temporal))+(n.stacked_dem.empty()?"":",\"stacked_dem\":"+quote(n.stacked_dem))+(n.adjective2.empty()?"":",\"adjective2\":"+quote(n.adjective2))+(n.para_infinitive.empty()?"":",\"para_infinitive\":"+quote(n.para_infinitive))+(n.para_nominal?",\"para_nominal\":"+np_json(*n.para_nominal):"")+"}";}
std::string extended_json(const Clause& c,Pos p){
 auto j=clause_json(c);j.pop_back();
 if(c.imperative)j+=",\"imperative\":true";
 if(!c.postverbal_manner.empty())j+=",\"postverbal_manner\":"+quote(c.postverbal_manner);
 if(c.recipient)j+=",\"recipient\":"+np_json(*c.recipient);
 if(c.clitic_antecedent)j+=",\"clitic_antecedent\":"+np_json(*c.clitic_antecedent);
 if(!c.additional_adjectives.empty()){
  j+=",\"adjective_coordination\":"+quote(c.adjective_coordination)+",\"additional_adjectives\":[";
  bool first=true;
  for(const auto& a:c.additional_adjectives){if(!first)j+=",";first=false;j+="{\"sense\":"+quote(a.sense)+",\"degree\":"+quote(a.degree)+",\"features\":"+feature_json(a.features)+"}";}
  j+="]";
 }
 if(c.passive_agent)j+=",\"passive_agent\":"+np_json(*c.passive_agent);
 if(!c.spatial_relation.empty()){
  j+=",\"spatial_relation\":"+quote(c.spatial_relation);
  if(c.second_landmark)j+=",\"second_landmark\":"+np_json(*c.second_landmark);
 }
 if(!c.temporal_relation.empty())j+=",\"temporal_relation\":"+quote(c.temporal_relation)+",\"fronted_interval\":"+(c.fronted_interval?"true":"false");
 if(c.relative_clause){
  const auto& r=*c.relative_clause;
  j+=std::string(r.object_gap?",\"object_relative\":{":",\"subject_relative\":{")+
     "\"nonrestrictive\":"+std::string(r.nonrestrictive?"true":"false")+
     ",\"clause\":"+extended_json(r.clause,r.predicate_pos)+"}";
 }
 if(c.object_relative_clause){
  const auto& r=*c.object_relative_clause;
  j+=",\"object_np_relative\":{\"object_gap\":"+std::string(r.object_gap?"true":"false")+
     ",\"clause\":"+extended_json(r.clause,r.predicate_pos)+"}";
 }
 if(c.purpose_clause)j+=",\"purpose_clause\":"+extended_json(c.purpose_clause->clause,c.purpose_clause->predicate_pos);
 if(c.activity_complement)j+=",\"activity_complement\":"+extended_json(c.activity_complement->clause,c.activity_complement->predicate_pos);
 if(c.coordinated_infinitive)j+=",\"coordinated_infinitive\":"+extended_json(c.coordinated_infinitive->clause,c.coordinated_infinitive->predicate_pos);
 if(c.subject_infinitive)j+=",\"subject_infinitive\":"+extended_json(c.subject_infinitive->clause,c.subject_infinitive->predicate_pos);
 if(c.controlled_infinitive)j+=",\"controlled_infinitive\":true";
 if(c.postposed_subject)j+=",\"postposed_subject\":true";
 if(!c.event_adjuncts.empty()){
  j+=",\"event_adjuncts\":[";
  bool first=true;
  for(const auto& a:c.event_adjuncts){
   if(!first)j+=",";
   first=false;
   j+="{\"role\":"+quote(a.kind)+",\"sense\":"+quote(a.sense)+",\"nominal\":"+(a.nominal?np_json(*a.nominal):"null")+"}";
  }
  j+="]";
 }
 return j+",\"verb_pos\":"+std::to_string(static_cast<int>(p))+",\"subject_np\":"+(c.nominal_subject?np_json(c.subject_np):"null")+",\"implicit_subject\":"+(c.implicit_subject?"true":"false")+",\"temporal\":"+quote(c.temporal)+",\"temporal_degree\":"+quote(c.temporal_degree)+",\"clitic\":"+quote(c.clitic)+",\"complement_adjective\":"+quote(c.complement_adjective)+",\"complement_features\":"+feature_json(c.complement_features)+",\"location\":"+(c.has_location?np_json(c.location):"null")+",\"experiencer_construction\":"+(c.experiencer_construction?"true":"false")+",\"modality\":"+quote(c.modality)+",\"interrogative\":"+quote(c.interrogative)+",\"nominal_complement\":"+(c.has_nominal_complement?np_json(c.nominal_complement):"null")+",\"personal_object\":"+(c.personal_object?"true":"false")+",\"fronted_temporal\":"+(c.fronted_temporal?"true":"false")+(c.temporal_interval?",\"temporal_interval\":"+np_json(*c.temporal_interval):"")+(c.fronted_location?",\"fronted_location\":true":"")+(c.path_role.empty()?"":",\"path_role\":"+quote(c.path_role)+",\"path_place\":"+np_json(c.path_place))+(c.infinitival_clitic?",\"infinitival_clitic\":true":"")+(c.reflexive_object?",\"reflexive_object\":true":"")+(c.aspectual_clitic?",\"aspectual_clitic\":true":"")+(c.elliptical_verb?",\"elliptical_verb\":true":"")+(c.existential?",\"existential\":true":"")+(c.future_temporal_subordinate?",\"future_temporal_subordinate\":true":"")+(c.passive?",\"voice\":\"passive\"":"")+(c.please?",\"please\":true":"")+(c.please_fronted?",\"please_fronted\":true":"")+(c.alternate_de?",\"alternate_de\":true":"")+(c.temporal_before_path?",\"temporal_before_path\":true":"")+(c.exclamative_fragment?",\"exclamative_fragment\":true":"")+(c.fragment_adjective.empty()?"":",\"fragment_adjective\":"+quote(c.fragment_adjective))+(c.fragment_adverb.empty()?"":",\"fragment_adverb\":"+quote(c.fragment_adverb))+(c.fragment_degree.empty()?"":",\"fragment_degree\":"+quote(c.fragment_degree))+(c.free_relative_head.empty()?"":",\"free_relative_head\":"+quote(c.free_relative_head))+(c.trailing_place.empty()?"":",\"trailing_place\":"+quote(c.trailing_place))+(c.accidental_me.empty()?"":",\"accidental_me\":"+quote(c.accidental_me))+(c.temporal_pp?",\"temporal_pp\":"+np_json(*c.temporal_pp):"")+(c.shared_subject?",\"shared_subject\":true":"")+(c.adjective_degree.empty()?"":",\"adjective_degree\":"+quote(c.adjective_degree))+(c.adjective_complement?",\"adjective_complement\":"+np_json(*c.adjective_complement):"")+(c.object_de_noun?",\"object_de_noun\":"+np_json(*c.object_de_noun):"")+(c.object_infinitive?",\"object_infinitive\":1":"")+(c.finite_subject_clause?",\"finite_subject_clause\":"+extended_json(c.finite_subject_clause->clause,c.finite_subject_clause->predicate_pos):"")+(c.conditional_clause?",\"conditional_clause\":"+extended_json(c.conditional_clause->clause,c.conditional_clause->predicate_pos):"")+(c.suppress_subject_pronoun?",\"suppress_subject_pronoun\":true":"")+(c.comitative?",\"comitative\":"+np_json(*c.comitative):"")+(c.object_like?",\"object_like\":"+np_json(*c.object_like):"")+(c.manner_adjective.empty()?"":",\"manner_adjective\":"+quote(c.manner_adjective))+(c.predicate_pp?",\"predicate_pp\":"+np_json(*c.predicate_pp):"")+(c.predicate_pp_prep.empty()?"":",\"predicate_pp_prep\":"+quote(c.predicate_pp_prep))+(c.predicate_pp_favor.empty()?"":",\"predicate_pp_favor\":"+quote(c.predicate_pp_favor))+"}";
}
std::string concept(const std::string& id){return id.size()>3?id.substr(3):id;}
bool spanish_or_before_o(std::string_view word){
 return word.rfind("o",0)==0||word.rfind("ó",0)==0||word.rfind("ho",0)==0||word.rfind("hó",0)==0;
}
bool prenominal_modifier(const std::string& id){return id.rfind("ordinal_",0)==0||id=="pre_great"||id=="pre_same";}
bool degree(const std::string& id){return id=="degree_very"||id=="degree_too"||id=="degree_little";}
bool indefinite_pronoun(const std::string& id){return id=="indef_someone"||id=="indef_nobody"||id=="indef_something"||id=="indef_nothing"||id=="indef_everything";}
bool named_language(const std::string& id){return concept(id).rfind("language_name_",0)==0;}
bool has_named_language(const NounPhrase& np){
 return named_language(np.noun)||(np.possessor&&has_named_language(*np.possessor))||(np.coordinate&&has_named_language(*np.coordinate));
}
bool plain_named_language(const NounPhrase& np){
 return named_language(np.noun)&&(np.determiner.empty()||np.determiner=="def")&&np.source_features.number==Number::Singular&&
  np.source_features.gender==Gender::Masculine&&!np.possessor&&!np.coordinate&&np.adjective.empty()&&
  np.pronoun_possessor.empty()&&np.prenominal_modifier.empty()&&np.lexical_prenominal.empty()&&np.quantity_bound.empty();
}
bool language_like(const std::string& id){return named_language(id)||concept(id)=="spanish"||concept(id)=="german"||concept(id)=="japanese"||concept(id)=="russian";}
bool plain_language_object(const NounPhrase& np){
 return language_like(np.noun)&&(np.determiner.empty()||np.determiner=="def")&&np.source_features.number==Number::Singular&&
  np.source_features.gender==Gender::Masculine&&!np.possessor&&np.adjective.empty()&&
  np.pronoun_possessor.empty()&&np.prenominal_modifier.empty()&&np.lexical_prenominal.empty()&&np.quantity_bound.empty();
}
bool deictic_pronoun(const std::string& id){return id=="deictic_proximal"||id=="deictic_medial"||id=="deictic_distal";}
bool demonstrative_determiner(const std::string& id){return id=="proximal"||id=="medial"||id=="distal";}
std::string demonstrative_fusion(const std::string& prep){
 for(const auto* base:{"de","in","to"})for(const auto* det:{"proximal","medial","distal"}){
  if(std::string(base)=="to"&&std::string(det)!="distal")continue;
  const auto prefix=std::string(base)+"_"+det+"_";
  if(prep.rfind(prefix,0)!=0)continue;
  const auto suffix=prep.substr(prefix.size());
  if(suffix=="m"||suffix=="f"||suffix=="mp"||suffix=="fp")return det;
 }
 return "";
}
bool requires_demonstrative_fusion(const std::string& prep,const std::string& det){
 return demonstrative_determiner(det)&&(prep=="de"||prep=="in"||(prep=="to"&&det=="distal"));
}
bool fused_demo_for(const std::string& key,const std::string& prep){
 return key.rfind(prep+"_",0)==0&&!demonstrative_fusion(key).empty();
}
std::string agreement_suffix(const Features& f){
 return f.number==Number::Plural?(f.gender==Gender::Feminine?"_fp":"_mp"):(f.gender==Gender::Feminine?"_f":"_m");
}
bool negative_pronoun(const std::string& id){return id=="indef_nobody"||id=="indef_nothing";}
bool person_pronoun(const std::string& id){return id=="indef_someone"||id=="indef_nobody";}
bool frequency(const std::string& id){
 return id=="always"||id=="never"||id=="sometimes"||id=="often"||id=="rarely";
}
bool manner(const std::string& id){return id.rfind("manner_",0)==0;}
bool deictic_place(const std::string& id){return id=="place_here"||id=="place_there";}
bool temporal_adjunct(const std::string& id){return id=="time_early"||id=="time_late"||id=="time_recently"||id=="time_later"||id=="time_soon";}
bool ordinary_adjunct(const std::string& id){return manner(id)||deictic_place(id)||temporal_adjunct(id);}
bool phase_operator(const std::string& id){return id=="phase_already"||id=="phase_still";}
bool additive_operator(const std::string& id){return id=="additive_also";}
bool medial_operator(const std::string& id){return phase_operator(id)||additive_operator(id);}
bool scoped_adverb(const std::string& id){return id.rfind("advctx_",0)==0;}
bool adjunct_frame(const std::string& id,const std::string& predicate,Pos p){
 const auto verb=concept(predicate);
 if(deictic_place(id)){
  static const std::set<std::string> places={"live","work","sleep","study","walk","run","swim","sing","dance","read","write","buy","eat","drink","read_activity","write_activity","eat_activity","study_obj","cook","prepare","wait","be_state"};
  return places.count(verb)&&(p==Pos::VerbTransitive||p==Pos::VerbIntransitive||p==Pos::VerbCopular);
 }
 if(temporal_adjunct(id)){
  static const std::set<std::string> events={"arrive","leave","return","travel","sleep","work","start","finish","start_obj","finish_obj","wake","read","write","buy","eat","drink","read_activity","write_activity","eat_activity","study","study_obj","speak","speak_topic","speak_language","hablar"};
  return events.count(verb)&&(p==Pos::VerbTransitive||p==Pos::VerbIntransitive||p==Pos::VerbPrepositional);
 }
 static const std::set<std::string> actions={"read","write","remember","read_activity","write_activity","eat","eat_activity","drink","walk","run","swim","sing","sing_obj","dance","work","study","study_obj","speak","speak_language","cook","cook_activity","prepare","wash","clean","paint","repair","build","translate","explain","repeat","go","go_path","know_person"};
 return manner(id)&&actions.count(verb)&&(p==Pos::VerbTransitive||p==Pos::VerbIntransitive);
}
struct Transfer {std::string target;Pos source_pos,target_pos;std::set<std::string> objects;std::string source_prep,target_prep;};
struct NPMatch {NounPhrase np;std::size_t end;};
struct SubjectMatch {Clause c;std::size_t end;};
}
struct Engine::Impl {
 std::string id;
 bool research=false;
 std::map<std::pair<Language,std::string>,Transfer> transfers;
 std::map<std::pair<Language,std::string>,std::string> copular,noun_classes;
 std::set<std::pair<Language,std::string>> subjunctive_matrix,negative_subjunctive_matrix,imperative_homographs,recipient_frames;
 std::map<std::pair<Language,std::string>,std::string> indicative_pro_drop;
 std::set<std::tuple<Language,std::string,std::string>> automatic_first_person;
 std::set<std::pair<Language,std::string>> perfect_copular;
 std::map<std::pair<Language,std::string>,std::set<std::string>> nominal_subject_frames, scoped_adverb_frames, speaker_role_frames;
 std::set<std::tuple<Language,std::string,std::string>> prenominal_lexical_frames;
 std::set<std::tuple<Language,std::string,std::string,std::string>> nominal_de_frames;
 std::set<std::pair<Language,std::string>> nominal_de_heads;
 std::set<std::tuple<Language,std::string,std::string,std::string,std::string>> joint_core_frames;
 std::set<std::pair<Language,std::string>> common_gender_nouns, qualified_human_roles;
 std::map<std::pair<Language,std::string>,std::set<std::string>> argument_classes;
 std::map<std::pair<Language,std::string>,std::set<std::string>> scoped_noun_competitors, scoped_object_predicates;
 bool inflected_locative_subject_support=false, activity_complement_support=false;
 bool event_adjunct_chart_support=false, predicate_coordination_support=false, discourse_clitic_support=false, demonstrative_composition_support=false, language_domain_support=false;
 bool extended=false, prenominal_frames_present=false, complement_support=false, path_support=false, reflexive_support=false, nominal_modifier_support=false, nominal_coordination_support=false, implicit_third_support=false, passage_support=false, cardinal_support=false, clause_composition_support=false, shared_subject_support=false, fronted_location_support=false, infinitival_clitic_support=false, future_temporal_support=false, subject_relative_support=false, object_relative_support=false, written_boundary_support=false, direct_speech_support=false, adjunct_location_support=false, passive_agent_support=false, object_np_relative_support=false, relational_nominal_support=false, purpose_clause_support=false, exact_numeric_support=false, indefinite_pronoun_support=false, clause_chart_support=false, temporal_relation_support=false, spatial_relation_support=false, written_large_cardinal_support=false, composed_passive_support=false, threshold_quantity_support=false, multiword_linkage_support=false, postposed_subject_support=false;
 std::vector<Form> forms;
 std::map<std::pair<Language,std::string>,std::vector<std::size_t>> analysis, generation;
 explicit Impl(const std::string& dir){
  auto root=std::filesystem::path(dir);std::map<std::string,std::string> manifest;
  read_rows(root/"manifest.tsv",[&](const auto& r){if(r.size()!=2||r[0].empty()||r[1].empty()||!manifest.emplace(r[0],r[1]).second)throw std::runtime_error("invalid_manifest");});
  std::set<std::string> keys={"format","resource_id","scope","languages","provenance","license","algorithm"};
  research=manifest["format"]=="2";
  if(research)keys.insert({"forms_count","es_mapping_count","pt_mapping_count"});
  if(manifest.size()!=keys.size())throw std::runtime_error("manifest_fields");
  for(const auto& key:keys)if(!manifest.count(key))throw std::runtime_error("manifest_field_missing");
  if(manifest["languages"]!="es,pt-BR"||
     (!research&&(manifest["format"]!="1"||manifest["scope"]!="development-fixture"||manifest["algorithm"]!="explicit-unweighted-forms-v1"))||
     (research&&(manifest["scope"]!="research-linguistic-data"||manifest["algorithm"]!="explicit-unweighted-forms-v2"||manifest["provenance"]!="provenance.json")))throw std::runtime_error("unsupported_resource_contract");
  id=manifest["resource_id"];std::set<std::string> duplicates;std::set<Language> languages;
  // Directional target-only identities are valid realizations, not
  // source analyses. This contract is opt-in and cannot hide an active
  // directional mapping. Older packs retain their original lattice.
  std::set<std::pair<Language,std::string>> generation_only;
  if(research&&std::filesystem::exists(root/"generation-only-identities.tsv")){
   read_rows(root/"generation-only-identities.tsv",[&](const auto& r){
    if(r.size()!=2||concept(r[1]).rfind("target_domain_",0)!=0||
       !generation_only.emplace(language(r[0]),r[1]).second)
     throw std::runtime_error("invalid_generation_only_identity");
   });
  }
  read_rows(root/"forms.tsv",[&](const auto& r){
   if(r.size()!=8||r[1].empty()||r[1].size()>128||forms.size()>=max_forms)throw std::runtime_error("invalid_form_row");
   if(!std::all_of(r[1].begin(),r[1].end(),[](unsigned char c){return (c>='a'&&c<='z')||(c>='0'&&c<='9')||c=='_';}))throw std::runtime_error("invalid_sense_id");
   auto l=language(r[0]);auto pos=parse_pos(r[2]);
   if(pos==Pos::VerbComplement)complement_support=true;
   if(pos==Pos::Preposition&&r[1]=="destination")path_support=true;
   if(pos==Pos::Clitic&&r[1]=="refl_3")reflexive_support=true;
   auto f=features(r);
   if(f.tense==Tense::SubjunctiveFuture){
    if(!research||l!=Language::BrazilianPortuguese||!is_verb(pos))
     throw std::runtime_error("invalid_future_subjunctive");
    future_temporal_support=true;
   }
   if(is_verb(pos)||pos==Pos::Auxiliary){
    if(nonfinite(f.tense)){
     bool agreeing=f.tense==Tense::PassiveParticiple;
     if(!research||pos==Pos::Auxiliary||f.person!=Person::None||
        (!agreeing&&f.number!=Number::None))throw std::runtime_error("invalid_nonfinite_verb_features");
    }else if(f.tense==Tense::None||f.person==Person::None||f.number==Number::None)
     throw std::runtime_error("verb_features_missing");
   }
   if(f.tense==Tense::PassiveParticiple&&
      (pos!=Pos::VerbTransitive||f.gender==Gender::None||f.number==Number::None))
    throw std::runtime_error("invalid_passive_participle_features");
   if(pos==Pos::Pronoun&&(f.person==Person::None||f.number==Number::None))throw std::runtime_error("pronoun_features_missing");
   if((pos==Pos::Noun||pos==Pos::Determiner||pos==Pos::Adjective)&&(f.number==Number::None||f.gender==Gender::None))throw std::runtime_error("nominal_features_missing");
   auto tokens=tokenize(r[7]);if(tokens.size()>4||u::normalize_nfc(r[7])!=r[7])throw std::runtime_error("invalid_form_surface");
   if(pos==Pos::ProperPlace&&(!research||tokens.size()!=1||f.number!=Number::Singular||f.person!=Person::None||f.tense!=Tense::None))
    throw std::runtime_error("invalid_proper_place_form");
   if(pos==Pos::ProperPerson&&(!research||tokens.size()<2||f.number!=Number::Singular||
      f.gender!=Gender::None||f.person!=Person::None||f.tense!=Tense::None))
    throw std::runtime_error("invalid_proper_person_form");
   std::vector<std::string> words;for(auto& t:tokens){auto cps=u::utf8_to_utf32(t.key);if(cps.empty()||!letter(static_cast<int>(cps.front())))throw std::runtime_error("nonlexical_form");words.push_back(t.key);}
   std::string signature;for(auto& x:r){signature+=x;signature+='\t';}
   if(!duplicates.insert(signature).second)throw std::runtime_error("duplicate_form");
   auto i=forms.size();forms.push_back({l,r[1],pos,f,r[7],words});
   if(!generation_only.count({l,r[1]}))analysis[{l,words.front()}].push_back(i);
   else if(pos!=Pos::Noun||words.size()!=1)throw std::runtime_error("invalid_generation_only_form");
   generation[{l,r[1]}].push_back(i);languages.insert(l);
  });
  if(languages.size()!=2||forms.empty())throw std::runtime_error("missing_language_forms");
  if(research){
   if(manifest["forms_count"]!=std::to_string(forms.size()))throw std::runtime_error("form_count_mismatch");
   auto has=[&](Language l,const std::string& sense,Pos p){
    auto it=generation.find({l,sense});if(it==generation.end())return false;
    return std::any_of(it->second.begin(),it->second.end(),[&](auto i){return forms[i].pos==p;});
   };
   for(auto l:{Language::Spanish,Language::BrazilianPortuguese}){
    std::size_t count=0;auto tl=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
    read_rows(root/(l==Language::Spanish?"es-ptBR.tsv":"ptBR-es.tsv"),[&](const auto& r){
     if(r.size()!=7||language(r[0])!=l||language(r[2])!=tl)throw std::runtime_error("invalid_directional_row");
     auto sp=parse_pos(r[4]),tp=parse_pos(r[5]);
     if((sp==Pos::VerbComplement)!=(tp==Pos::VerbComplement))throw std::runtime_error("invalid_clause_complement_mapping");
     if((sp==Pos::ProperPlace)!=(tp==Pos::ProperPlace))throw std::runtime_error("invalid_proper_place_mapping");
     if((sp==Pos::ProperPerson)!=(tp==Pos::ProperPerson))throw std::runtime_error("invalid_proper_person_mapping");
     if(!has(l,r[1],sp)||!has(tl,r[3],tp))throw std::runtime_error("mapping_form_missing");
     Transfer tr{r[3],sp,tp,{},sp==Pos::VerbPrepositional?"de":"",tp==Pos::VerbPrepositional?"de":""};
     if(r[6]!="-"){std::istringstream in(r[6]);std::string x;while(std::getline(in,x,',')){if(x.empty()||!tr.objects.insert(x).second)throw std::runtime_error("invalid_object_constraint");}}
     if((sp==Pos::VerbTransitive||sp==Pos::VerbPrepositional)&&tr.objects.empty())throw std::runtime_error("missing_argument_frame");
     if(!transfers.emplace(std::make_pair(l,r[1]),std::move(tr)).second)throw std::runtime_error("duplicate_transfer");
     ++count;
    });
    if(!count||manifest[l==Language::Spanish?"es_mapping_count":"pt_mapping_count"]!=std::to_string(count))throw std::runtime_error("mapping_count_mismatch");
   }
   if(std::filesystem::exists(root/"analysis-only-forms.tsv")){
    read_rows(root/"analysis-only-forms.tsv",[&](const auto& r){
     if(r.size()!=9||forms.size()>=max_forms)throw std::runtime_error("invalid_analysis_only_row");
     auto l=language(r[0]);auto pos=parse_pos(r[2]);auto m=mapping(l,r[1]);
     auto f=features(r);
     if(!m||m->source_pos!=pos||generation_only.count({l,r[1]})||
        (pos!=Pos::Noun&&pos!=Pos::Adjective&&!is_verb(pos)))throw std::runtime_error("analysis_only_mapping_missing");
     auto canon=realize(l,r[1],pos,f);
     if(canon.size()!=1||canon.front()->surface!=r[8]||
        canon.front()->features.person!=f.person||canon.front()->features.number!=f.number||
        canon.front()->features.gender!=f.gender||canon.front()->features.tense!=f.tense)
      throw std::runtime_error("analysis_only_canonical_cell_mismatch");
     auto tokens=tokenize(r[7]);if(tokens.size()!=1||u::normalize_nfc(r[7])!=r[7]||
        !letter(static_cast<int>(u::utf8_to_utf32(tokens[0].key).front()))||
        analysis.count({l,tokens[0].key}))throw std::runtime_error("analysis_only_surface_conflict");
     auto index=forms.size();
     forms.push_back({l,r[1],pos,f,r[7],{tokens[0].key}});
     analysis[{l,tokens[0].key}].push_back(index);
     // Intentionally no generation entry: this is a source spelling,
     // not an alternative target realization.
    });
   }
   for(const auto& key:generation_only){
    if(transfers.count(key)||!has(key.first,key.second,Pos::Noun))throw std::runtime_error("generation_only_source_conflict");
    auto other=key.first==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
    bool used=false;
    for(const auto& tr:transfers)if(tr.first.first==other&&tr.second.target==key.second&&tr.second.target_pos==Pos::Noun)used=true;
    if(!used)throw std::runtime_error("orphan_generation_only_identity");
   }
   if(std::filesystem::exists(root/"governed-prepositions.tsv")){
    std::set<std::pair<Language,std::string>> seen;
    read_rows(root/"governed-prepositions.tsv",[&](const auto& r){
     if(r.size()!=4)throw std::runtime_error("invalid_governed_preposition_row");
     auto l=language(r[0]);
     auto tl=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
     auto key=std::make_pair(l,r[1]);
     auto frame=transfers.find(key);
     if(frame==transfers.end()||!seen.insert(key).second)throw std::runtime_error("invalid_governed_preposition_mapping");
     const std::set<std::string> allowed={"de","in","with","about"};
     auto valid=[&](Language lang,Pos pos,const std::string& prep){
      return pos==Pos::VerbPrepositional?allowed.count(prep)&&has(lang,prep,Pos::Preposition):prep=="-";
     };
     if(!valid(l,frame->second.source_pos,r[2])||!valid(tl,frame->second.target_pos,r[3]))
      throw std::runtime_error("invalid_governed_preposition");
     frame->second.source_prep=r[2]=="-"?"":r[2];
     frame->second.target_prep=r[3]=="-"?"":r[3];
    });
   }
   if(std::filesystem::exists(root/"prenominal-lexical-frames.tsv")){
     prenominal_frames_present=true;
    read_rows(root/"prenominal-lexical-frames.tsv",[&](const auto& r){
     if(r.size()!=5)throw std::runtime_error("invalid_prenominal_lexical_frame_row");
     auto l=language(r[0]);auto n=mapping(l,r[1]);auto a=mapping(l,r[2]);
     if(!n||!a||n->source_pos!=Pos::Noun||n->target_pos!=Pos::Noun||
        a->source_pos!=Pos::Adjective||a->target_pos!=Pos::Adjective||
        n->target!=r[3]||a->target!=r[4]||
        !prenominal_lexical_frames.emplace(l,r[1],r[2]).second)
      throw std::runtime_error("invalid_prenominal_lexical_frame");
    });
   }
   if(std::filesystem::exists(root/"scoped-adverbs.tsv")){
    read_rows(root/"scoped-adverbs.tsv",[&](const auto& r){
     if(r.size()!=4||!scoped_adverb(r[1]))throw std::runtime_error("invalid_scoped_adverb_row");
     auto l=language(r[0]),tl=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
     auto m=mapping(l,r[2]);
     if(!m||m->target!=r[3]||m->source_pos!=m->target_pos||
        (m->source_pos!=Pos::VerbIntransitive&&m->source_pos!=Pos::VerbTransitive)||
        realize(l,r[1],Pos::Adverb,{}).size()!=1||realize(tl,r[1],Pos::Adverb,{}).size()!=1||
        !scoped_adverb_frames[{l,r[1]}].insert(r[2]).second)
      throw std::runtime_error("invalid_scoped_adverb_frame");
    });
   }
   if(std::filesystem::exists(root/"speaker-role-frames.tsv")){
    read_rows(root/"speaker-role-frames.tsv",[&](const auto& r){
     if(r.size()!=4||(r[2]!="i"&&r[2]!="we"))throw std::runtime_error("invalid_speaker_role_row");
     auto l=language(r[0]);auto m=mapping(l,r[1]);auto k=concept(r[1]);
     if(!m||m->source_pos!=m->target_pos||(m->source_pos!=Pos::VerbIntransitive&&m->source_pos!=Pos::VerbTransitive)||
        k.find("rolegraph_")==std::string::npos||m->target!=r[3]||
        !speaker_role_frames[{l,r[1]}].insert(r[2]).second)throw std::runtime_error("invalid_speaker_role_frame");
    });
   }
   if(std::filesystem::exists(root/"nominal-subject-frames.tsv")){
    read_rows(root/"nominal-subject-frames.tsv",[&](const auto& r){
     if(r.size()!=5)throw std::runtime_error("invalid_nominal_subject_frame_row");
     auto l=language(r[0]);auto v=mapping(l,r[1]);auto n=mapping(l,r[2]);
     auto key=concept(r[1]);
     if(!v||!n||v->source_pos!=v->target_pos||
        (v->source_pos!=Pos::VerbTransitive&&v->source_pos!=Pos::VerbIntransitive)||
        (key.rfind("framev_",0)!=0&&key.rfind("framet_",0)!=0)||key.find("udctx_")!=std::string::npos||
        n->source_pos!=Pos::Noun||n->target_pos!=Pos::Noun||v->target!=r[3]||n->target!=r[4]||
        !nominal_subject_frames[{l,r[1]}].insert(r[2]).second)
      throw std::runtime_error("invalid_nominal_subject_frame");
    });
   }
   if(std::filesystem::exists(root/"discourse-clitics.tsv")){
    std::size_t count=0;read_rows(root/"discourse-clitics.tsv",[&](const auto& row){
     if(row.size()!=2||row[0]!="adjacent_explicit_object_antecedent"||row[1]!="1"||++count!=1)throw std::runtime_error("invalid_discourse_clitic_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_discourse_clitic_contract");
    for(auto l:{Language::Spanish,Language::BrazilianPortuguese})
     for(const auto& id:{"acc3_m_sg","acc3_f_sg","acc3_m_pl","acc3_f_pl"})
      if(!has(l,id,Pos::Clitic))throw std::runtime_error("incomplete_discourse_clitic_forms");
    discourse_clitic_support=true;
   }
   if(std::filesystem::exists(root/"predicate-coordination.tsv")){
    std::size_t count=0;read_rows(root/"predicate-coordination.tsv",[&](const auto& row){
     if(row.size()!=2||row[0]!="typed_associative_adjective_predication"||row[1]!="1"||++count!=1)throw std::runtime_error("invalid_predicate_coordination");
    });
    if(count!=1)throw std::runtime_error("incomplete_predicate_coordination");
    predicate_coordination_support=true;
   }
   if(std::filesystem::exists(root/"joint-core-frames.tsv")){
    read_rows(root/"joint-core-frames.tsv",[&](const auto& row){
     if(row.size()!=8||(row[2]!="pron"&&row[2]!="noun"))throw std::runtime_error("invalid_joint_core_row");
     auto l=language(row[0]),tl=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
     auto v=mapping(l,row[1]);
     if(!v||v->source_pos!=v->target_pos||v->target!=row[5]||
        concept(row[1]).find("joint_")==std::string::npos||
        (v->source_pos!=Pos::VerbIntransitive&&v->source_pos!=Pos::VerbTransitive))
      throw std::runtime_error("invalid_joint_predicate");
     if(row[2]=="noun"){
      auto sub=mapping(l,row[3]);
      if(!sub||sub->source_pos!=Pos::Noun||sub->target_pos!=Pos::Noun||sub->target!=row[6])throw std::runtime_error("invalid_joint_nominal_subject");
     }else if(row[3]!=row[6]||!has(l,row[3],Pos::Pronoun)||!has(tl,row[6],Pos::Pronoun))throw std::runtime_error("invalid_joint_pronominal_subject");
     if(v->source_pos==Pos::VerbIntransitive){
      if(row[4]!="-"||row[7]!="-")throw std::runtime_error("invalid_joint_intransitive_object");
     }else{
      auto ob=mapping(l,row[4]);
      if(!ob||ob->source_pos!=Pos::Noun||ob->target_pos!=Pos::Noun||ob->target!=row[7]||!v->objects.count(concept(row[4])))throw std::runtime_error("invalid_joint_transitive_object");
     }
     if(!joint_core_frames.emplace(l,row[1],row[2],row[3],row[4]).second)throw std::runtime_error("duplicate_joint_frame");
    });
   }
   if(std::filesystem::exists(root/"nominal-de-frames.tsv")){
    read_rows(root/"nominal-de-frames.tsv",[&](const auto& row){
     if(row.size()!=6||(row[3]!="def"&&row[3]!="bare"&&row[3]!="poss"))throw std::runtime_error("invalid_nominal_de_row");
     auto l=language(row[0]);auto h=mapping(l,row[1]),d=mapping(l,row[2]);
     if(!h||!d||h->source_pos!=Pos::Noun||h->target_pos!=Pos::Noun||
        d->source_pos!=Pos::Noun||d->target_pos!=Pos::Noun||
        h->target!=row[4]||d->target!=row[5]||
        !nominal_de_frames.emplace(l,row[1],row[2],row[3]).second)
      throw std::runtime_error("invalid_nominal_de_mapping");
     nominal_de_heads.emplace(l,row[1]);
    });
   }
   if(std::filesystem::exists(root/"recipient-frames.tsv")){
    read_rows(root/"recipient-frames.tsv",[&](const auto& r){
     if(r.size()!=3)throw std::runtime_error("invalid_recipient_frame_row");
     auto l=language(r[0]);auto frame=mapping(l,r[1]);
     if(!frame||frame->source_pos!=Pos::VerbTransitive||frame->target_pos!=Pos::VerbTransitive||
        frame->target!=r[2]||!recipient_frames.emplace(l,r[1]).second)throw std::runtime_error("invalid_recipient_frame");
    });
   }
   if(std::filesystem::exists(root/"qualified-human-roles.tsv")){
    read_rows(root/"qualified-human-roles.tsv",[&](const auto& r){
     if(r.size()!=4||(r[3]!="m"&&r[3]!="f"))throw std::runtime_error("invalid_qualified_human_role");
     auto l=language(r[0]);auto m=mapping(l,r[1]);
     auto tl=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
     if(!m||m->source_pos!=Pos::Noun||m->target_pos!=Pos::Noun||m->target!=r[2]||
        !qualified_human_roles.emplace(l,r[1]).second)throw std::runtime_error("invalid_qualified_human_mapping");
     auto g=r[3]=="m"?Gender::Masculine:Gender::Feminine;
     for(auto n:{Number::Singular,Number::Plural}){
      Features f;f.number=n;
      auto a=realize(l,r[1],Pos::Noun,f),b=realize(tl,r[2],Pos::Noun,f);
      if(a.size()!=1||b.size()!=1||a[0]->features.gender!=g||b[0]->features.gender!=g)
       throw std::runtime_error("incompatible_qualified_human_paradigm");
     }
    });
   }
   if(std::filesystem::exists(root/"common-gender-nouns.tsv")){
    read_rows(root/"common-gender-nouns.tsv",[&](const auto& r){
     if(r.size()!=2)throw std::runtime_error("invalid_common_gender_noun");
     auto l=language(r[0]);auto m=mapping(l,r[1]);
     auto tl=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
     if(!m||m->source_pos!=Pos::Noun||m->target_pos!=Pos::Noun||
        !common_gender_nouns.emplace(l,r[1]).second)throw std::runtime_error("invalid_common_gender_mapping");
     for(auto g:{Gender::Masculine,Gender::Feminine})for(auto n:{Number::Singular,Number::Plural}){
      Features f;f.gender=g;f.number=n;
      if(realize(l,r[1],Pos::Noun,f).empty()||realize(tl,m->target,Pos::Noun,f).empty())
       throw std::runtime_error("incomplete_common_gender_mapping");
     }
    });
   }
   bool nc=std::filesystem::exists(root/"noun-classes.tsv"),ac=std::filesystem::exists(root/"argument-classes.tsv");
   if(nc!=ac)throw std::runtime_error("incomplete_argument_class_resources");
   extended=nc&&ac;
   if(extended){
    const std::set<std::string> valid={"artifact","food","plant","animal","object","person","location","body","act","attribute","cognition","communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time"};
    read_rows(root/"noun-classes.tsv",[&](const auto& r){
     if(r.size()!=3||!valid.count(r[2])||!has(language(r[0]),r[1],Pos::Noun)||!transfers.count({language(r[0]),r[1]})||
        !noun_classes.emplace(std::make_pair(language(r[0]),r[1]),r[2]).second)throw std::runtime_error("invalid_noun_class");
    });
    read_rows(root/"argument-classes.tsv",[&](const auto& r){
     if(r.size()!=3)throw std::runtime_error("invalid_argument_class");
     auto key=std::make_pair(language(r[0]),r[1]);auto it=transfers.find(key);
     if(it==transfers.end()||(it->second.source_pos!=Pos::VerbTransitive&&it->second.source_pos!=Pos::VerbPrepositional))throw std::runtime_error("missing_class_frame_mapping");
     std::set<std::string> vals;std::istringstream in(r[2]);std::string x;
     while(std::getline(in,x,',')){if(!valid.count(x)||!vals.insert(x).second)throw std::runtime_error("invalid_argument_class_value");}
     if(vals.empty()||!argument_classes.emplace(key,std::move(vals)).second)throw std::runtime_error("duplicate_class_frame");
    });
   }
   if(std::filesystem::exists(root/"scoped-object-nouns.tsv")){
    read_rows(root/"scoped-object-nouns.tsv",[&](const auto& r){
     if(r.size()!=5)throw std::runtime_error("invalid_scoped_object_row");
     auto l=language(r[0]);auto n=mapping(l,r[1]);auto v=mapping(l,r[2]);
     if(concept(r[1]).rfind("wnobjctx_",0)!=0||!n||!v||
        n->source_pos!=Pos::Noun||n->target_pos!=Pos::Noun||n->target!=r[3]||
        v->source_pos!=Pos::VerbTransitive||v->target_pos!=Pos::VerbTransitive||v->target!=r[4]||
        !scoped_object_predicates[{l,r[1]}].insert(r[2]).second)
      throw std::runtime_error("invalid_scoped_object_frame");
    });
   }
   if(std::filesystem::exists(root/"scoped-noun-senses.tsv")){
    static const std::set<std::string> scoped_classes={"artifact","food","plant","object","location","act","attribute","cognition","communication","event","feeling","motive","phenomenon","process","quantity","relation","shape","state","substance","time"};
    read_rows(root/"scoped-noun-senses.tsv",[&](const auto& r){
     if(r.size()!=4||!scoped_classes.count(r[2]))throw std::runtime_error("invalid_scoped_noun_row");
     auto key=std::make_pair(language(r[0]),r[1]);
     auto cls=noun_classes.find(key);
     if(cls==noun_classes.end()||cls->second!=r[2])throw std::runtime_error("invalid_scoped_noun_class");
     std::set<std::string> competitors;
     std::istringstream input(r[3]);std::string value;
     while(std::getline(input,value,',')){
      if(!scoped_classes.count(value)||value==r[2]||!competitors.insert(value).second)
       throw std::runtime_error("invalid_scoped_noun_competitor");
     }
     if(competitors.empty()||!scoped_noun_competitors.emplace(key,std::move(competitors)).second)
      throw std::runtime_error("duplicate_or_unscoped_noun");
    });
   }
   if(std::filesystem::exists(root/"subject-relative.tsv")){
    std::size_t count=0;read_rows(root/"subject-relative.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="overt_subject_relative_gap"||r[1]!="1"||++count!=1)
      throw std::runtime_error("invalid_subject_relative_contract");
    });
    if(count!=1||!complement_support)throw std::runtime_error("incomplete_subject_relative_contract");
    subject_relative_support=true;
   }
   if(std::filesystem::exists(root/"object-relative.tsv")){
    std::size_t count=0;read_rows(root/"object-relative.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="nonhuman_direct_object_relative_gap"||r[1]!="1"||++count!=1)
      throw std::runtime_error("invalid_object_relative_contract");
    });
    if(count!=1||!subject_relative_support)throw std::runtime_error("incomplete_object_relative_contract");
    object_relative_support=true;
   }
   if(std::filesystem::exists(root/"object-np-relative.tsv")){
    std::size_t count=0;read_rows(root/"object-np-relative.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="restrictive_relative_on_overt_object_np"||r[1]!="1"||++count!=1)
      throw std::runtime_error("invalid_object_np_relative_contract");
    });
    if(count!=1||!object_relative_support)throw std::runtime_error("incomplete_object_np_relative_contract");
    object_np_relative_support=true;
   }
   if(std::filesystem::exists(root/"spatial-relations.tsv")){
    std::size_t count=0;read_rows(root/"spatial-relations.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="typed_spatial_landmarks_and_binary_between"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_spatial_relation_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_spatial_relation_contract");
    spatial_relation_support=true;
   }
   if(std::filesystem::exists(root/"temporal-relations.tsv")){
    std::size_t count=0;read_rows(root/"temporal-relations.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="typed_nominal_temporal_landmark"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_temporal_relation_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_temporal_relation_contract");
    temporal_relation_support=true;
   }
   if(std::filesystem::exists(root/"clause-chart.tsv")){
    std::size_t count=0;read_rows(root/"clause-chart.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="bounded_complete_scope_chart"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_clause_chart_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_clause_chart_contract");
    clause_chart_support=true;
   }
   if(std::filesystem::exists(root/"clause-composition.tsv")){
    std::size_t count=0;read_rows(root/"clause-composition.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="explicit_temporal_conditional_nested"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_clause_composition_resource");
    });
    if(count!=1)throw std::runtime_error("invalid_clause_composition_resource");
    clause_composition_support=true;
   }
   if(std::filesystem::exists(root/"shared-subject-coordination.tsv")){
    std::size_t count=0;read_rows(root/"shared-subject-coordination.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="contiguous_explicit_subject_and"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_shared_subject_contract");
    });
    if(count!=1)throw std::runtime_error("missing_shared_subject_contract");
    shared_subject_support=true;
   }
   if(std::filesystem::exists(root/"infinitival-clitics.tsv")){
    std::size_t count=0;read_rows(root/"infinitival-clitics.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="single_controlled_object_clitic"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_infinitival_clitic_contract");
    });
    if(count!=1||!reflexive_support)throw std::runtime_error("incomplete_infinitival_clitic_contract");
    infinitival_clitic_support=true;
   }
   if(std::filesystem::exists(root/"fronted-location.tsv")){
    std::size_t count=0;read_rows(root/"fronted-location.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="comma_delimited_event_location"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_fronted_location_contract");
    });
    if(count!=1||!path_support)throw std::runtime_error("incomplete_fronted_location_contract");
    fronted_location_support=true;
   }
   if(std::filesystem::exists(root/"passive-agents.tsv")){
    std::size_t count=0;read_rows(root/"passive-agents.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="explicit_eventive_passive_agent"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_passive_agent_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_passive_agent_contract");
    passive_agent_support=true;
   }
   if(std::filesystem::exists(root/"language-domain.tsv")){
    std::size_t count=0;read_rows(root/"language-domain.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="typed_named_language_objects"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_language_domain_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_language_domain_contract");
    language_domain_support=true;
   }
   if(std::filesystem::exists(root/"demonstrative-composition.tsv")){
    std::size_t count=0;read_rows(root/"demonstrative-composition.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="typed_deictic_reference_and_fused_prepositions"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_demonstrative_composition_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_demonstrative_composition_contract");
    demonstrative_composition_support=true;
   }
   if(std::filesystem::exists(root/"indefinite-pronouns.tsv")){
    std::size_t count=0;read_rows(root/"indefinite-pronouns.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="typed_indefinite_quantification"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_indefinite_pronoun_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_indefinite_pronoun_contract");
    indefinite_pronoun_support=true;
   }
   if(std::filesystem::exists(root/"adjunct-location.tsv")){
    std::size_t count=0;read_rows(root/"adjunct-location.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="typed_location_and_adjunct_v1"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_adjunct_location_contract");
    });
    if(count!=1||!path_support)throw std::runtime_error("incomplete_adjunct_location_contract");
    adjunct_location_support=true;
   }
   if(std::filesystem::exists(root/"inflected-locative-subject.tsv")){
    std::size_t count=0;read_rows(root/"inflected-locative-subject.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="unambiguous_first_person_locative"||r[1]!="1"||++count!=1)
      throw std::runtime_error("invalid_inflected_locative_subject_contract");
    });
    if(count!=1||!path_support)throw std::runtime_error("incomplete_inflected_locative_subject_contract");
    inflected_locative_subject_support=true;
   }
   if(std::filesystem::exists(root/"event-adjunct-chart.tsv")){
    std::size_t count=0;read_rows(root/"event-adjunct-chart.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="independent_event_modifier_composition"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_event_adjunct_chart_contract");
    });
    if(count!=1||!adjunct_location_support)throw std::runtime_error("incomplete_event_adjunct_chart_contract");
    event_adjunct_chart_support=true;
   }
   if(std::filesystem::exists(root/"exact-numeric.tsv")){
    std::size_t count=0;read_rows(root/"exact-numeric.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="exact_locale_decimal_and_grouped_integer"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_exact_numeric_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_exact_numeric_contract");
    exact_numeric_support=true;
   }
   if(std::filesystem::exists(root/"cardinal-phrases.tsv")){
    std::size_t count=0;read_rows(root/"cardinal-phrases.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="ascii_integer_nominal"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_cardinal_contract");
    });
    if(count!=1)throw std::runtime_error("missing_cardinal_contract");
    cardinal_support=true;
   }
   if(std::filesystem::exists(root/"written-large-cardinals.tsv")){
    std::size_t count=0;read_rows(root/"written-large-cardinals.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="compositional_hundreds_thousands"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_written_large_cardinal_contract");
    });
    if(count!=1||!cardinal_support)throw std::runtime_error("missing_written_large_cardinal_contract");
    written_large_cardinal_support=true;
   }
   if(std::filesystem::exists(root/"perfect-copular.tsv")){
    read_rows(root/"perfect-copular.tsv",[&](const auto& r){
     if(r.size()!=3)throw std::runtime_error("invalid_perfect_copular_row");
     auto l=language(r[0]);auto m=mapping(l,r[1]);
     Features f;f.tense=Tense::Participle;
     auto cells=realize(l,r[1],Pos::VerbCopular,f);
     if(!m||m->source_pos!=Pos::VerbCopular||m->target_pos!=Pos::VerbCopular||
        (concept(r[1])!="be_identity"&&concept(r[1])!="be_state")||
        cells.size()!=1||cells.front()->surface!=r[2]||
        !perfect_copular.emplace(l,r[1]).second)throw std::runtime_error("invalid_perfect_copular_cell");
    });
   }
   if(std::filesystem::exists(root/"composed-passives.tsv")){
    std::size_t count=0;read_rows(root/"composed-passives.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="modal_ser_passive"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_composed_passive_contract");
    });
    if(count!=1||!passive_agent_support)throw std::runtime_error("missing_composed_passive_contract");
    composed_passive_support=true;
   }
   if(std::filesystem::exists(root/"threshold-quantities.tsv")){
    std::size_t count=0;read_rows(root/"threshold-quantities.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="strict_integer_bound_nominal"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_threshold_quantity_contract");
    });
    if(count!=1||!cardinal_support)throw std::runtime_error("missing_threshold_quantity_contract");
    threshold_quantity_support=true;
   }
   if(std::filesystem::exists(root/"multiword-linkage.tsv")){
    std::size_t count=0;read_rows(root/"multiword-linkage.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="typed_causal_and_concessive_spans"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_multiword_linkage_contract");
    });
    if(count!=1)throw std::runtime_error("missing_multiword_linkage_contract");
    multiword_linkage_support=true;
   }
   if(std::filesystem::exists(root/"postposed-subjects.tsv")){
    std::size_t count=0;read_rows(root/"postposed-subjects.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="explicit_intransitive_postposed_nominal"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_postposed_subject_contract");
    });
    if(count!=1)throw std::runtime_error("missing_postposed_subject_contract");
    postposed_subject_support=true;
   }
   if(std::filesystem::exists(root/"passage-segmentation.tsv")){
    std::size_t count=0;read_rows(root/"passage-segmentation.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="atomic_terminal_boundaries"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_passage_segmentation_resource");
    });
    if(count!=1)throw std::runtime_error("missing_passage_segmentation_contract");
    passage_support=true;
   }
   if(std::filesystem::exists(root/"written-boundaries.tsv")){
    std::size_t count=0;read_rows(root/"written-boundaries.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="atomic_declarative_parataxis"||r[1]!="1"||++count!=1)
      throw std::runtime_error("invalid_written_boundary_resource");
    });
    if(count!=1||!passage_support)throw std::runtime_error("incomplete_written_boundary_resource");
    written_boundary_support=true;
   }
   if(std::filesystem::exists(root/"direct-speech.tsv")){
    std::size_t count=0;read_rows(root/"direct-speech.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="explicit_reporting_clause_and_balanced_quote"||r[1]!="1"||++count!=1)
      throw std::runtime_error("invalid_direct_speech_resource");
    });
    if(count!=1||!written_boundary_support||!complement_support)
     throw std::runtime_error("incomplete_direct_speech_resource");
    direct_speech_support=true;
   }
   if(std::filesystem::exists(root/"activity-complement.tsv")){
    std::size_t count=0;read_rows(root/"activity-complement.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="first_person_experiencer_controlled_activity"||r[1]!="1"||++count!=1)
      throw std::runtime_error("invalid_activity_complement_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_activity_complement_contract");
    activity_complement_support=true;
   }
   if(std::filesystem::exists(root/"purpose-clauses.tsv")){
    std::size_t count=0;read_rows(root/"purpose-clauses.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="subject_controlled_purpose_infinitive"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_purpose_clause_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_purpose_clause_contract");
    purpose_clause_support=true;
   }
   if(std::filesystem::exists(root/"relational-nominals.tsv")){
    std::size_t count=0;read_rows(root/"relational-nominals.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="typed_nominal_relation_de"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_relational_nominal_contract");
    });
    if(count!=1)throw std::runtime_error("incomplete_relational_nominal_contract");
    relational_nominal_support=true;
   }
   if(std::filesystem::exists(root/"nominal-modifiers.tsv")){
    std::size_t count=0;read_rows(root/"nominal-modifiers.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="possessive_de"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_nominal_modifier_resource");
    });
    if(count!=1)throw std::runtime_error("missing_nominal_modifier_contract");
    nominal_modifier_support=true;
   }
   if(std::filesystem::exists(root/"imperative-ambiguity.tsv")){
    read_rows(root/"imperative-ambiguity.tsv",[&](const auto& r){
     if(r.size()!=2||r[1].empty()||!imperative_homographs.emplace(language(r[0]),u::casefold(r[1])).second)throw std::runtime_error("invalid_imperative_ambiguity_resource");
    });
    if(imperative_homographs.empty())throw std::runtime_error("missing_imperative_ambiguity_evidence");
    implicit_third_support=true;
   }
   if(std::filesystem::exists(root/"indicative-pro-drop.tsv")){
    read_rows(root/"indicative-pro-drop.tsv",[&](const auto& r){
     if(r.size()!=6||!implicit_third_support)throw std::runtime_error("invalid_indicative_pro_drop_resource");
     auto l=language(r[0]),tl=language(r[2]);
     auto m=mapping(l,r[1]);
     if(l==tl||!m||m->target!=r[3])throw std::runtime_error("invalid_indicative_pro_drop_mapping");
     Features f;
     f.person=Person::Third;f.number=Number::Singular;f.tense=Tense::Present;
     auto source=realize(l,r[1],m->source_pos,f);
     auto target=realize(tl,r[3],m->target_pos,f);
     auto source_key=u::casefold(r[4]),target_key=u::casefold(r[5]);
     if(source.size()!=1||target.size()!=1||
        u::casefold(source.front()->surface)!=source_key||u::casefold(target.front()->surface)!=target_key||
        imperative_homographs.count({l,source_key})||
        !indicative_pro_drop.emplace(std::make_pair(l,r[1]),source_key).second)
      throw std::runtime_error("invalid_indicative_pro_drop_contrast");
    });
   }
   if(std::filesystem::exists(root/"automatic-first-person.tsv")){
    read_rows(root/"automatic-first-person.tsv",[&](const auto& r){
     if(r.size()!=9||r[4]!="1"||(r[5]!="sg"&&r[5]!="pl")||
        (r[6]!="present"&&r[6]!="past"&&r[6]!="future"))throw std::runtime_error("invalid_automatic_first_person_row");
     auto l=language(r[0]),tl=language(r[2]);auto m=mapping(l,r[1]);
     auto id=concept(r[1]);
     if(l==tl||!m||m->target!=r[3]||m->source_pos!=m->target_pos||
        (m->source_pos!=Pos::VerbIntransitive&&m->source_pos!=Pos::VerbTransitive)||
        (id.rfind("framev_",0)!=0&&id.rfind("framet_",0)!=0)||
        id.find("udctx_")!=std::string::npos||id.find("rolegraph_")!=std::string::npos||
        id.find("joint_")!=std::string::npos||id.find("synslot_")!=std::string::npos)
      throw std::runtime_error("invalid_automatic_first_person_mapping");
     Features f;f.person=Person::First;f.number=r[5]=="sg"?Number::Singular:Number::Plural;
     f.tense=r[6]=="present"?Tense::Present:r[6]=="past"?Tense::Past:Tense::Future;
     auto src=realize(l,r[1],m->source_pos,f),dst=realize(tl,r[3],m->target_pos,f);
     auto key=u::casefold(r[7]);
     if(src.size()!=1||dst.size()!=1||src.front()->surface!=r[7]||dst.front()->surface!=r[8]||
        imperative_homographs.count({l,key}))throw std::runtime_error("invalid_automatic_first_person_cell");
     auto readings=analysis.find({l,key});
     if(readings==analysis.end())throw std::runtime_error("missing_automatic_first_person_reading");
     for(auto i:readings->second){
      const auto& a=forms[i];
      if(a.keys.size()!=1||(!is_verb(a.pos)&&a.pos!=Pos::Auxiliary))continue;
      if(a.sense!=r[1]||a.pos!=m->source_pos||a.features.person!=f.person||
         a.features.number!=f.number||a.features.tense!=f.tense)
       throw std::runtime_error("competing_automatic_first_person_reading");
     }
     if(!automatic_first_person.emplace(l,r[1],key).second)throw std::runtime_error("duplicate_automatic_first_person");
    });
   }
   if(std::filesystem::exists(root/"nominal-coordination.tsv")){
    std::size_t count=0;read_rows(root/"nominal-coordination.tsv",[&](const auto& r){
     if(r.size()!=2||r[0]!="explicit_binary_and"||r[1]!="1"||++count!=1)throw std::runtime_error("invalid_nominal_coordination_resource");
    });
    if(count!=1)throw std::runtime_error("missing_nominal_coordination_contract");
    nominal_coordination_support=true;
   }
   if(std::filesystem::exists(root/"negative-complement-moods.tsv")){
    read_rows(root/"negative-complement-moods.tsv",[&](const auto& r){
     if(r.size()!=4||r[3]!="present_subjunctive")throw std::runtime_error("invalid_negative_complement_row");
     auto l=language(r[0]);
     auto frame=mapping(l,r[1]);
     if(!frame||frame->source_pos!=Pos::VerbComplement||frame->target_pos!=Pos::VerbComplement||
        frame->target!=r[2]||!negative_subjunctive_matrix.emplace(l,r[1]).second)
      throw std::runtime_error("invalid_negative_complement_frame");
    });
    for(const auto& key:negative_subjunctive_matrix){
     auto target=key.first==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
     if(!negative_subjunctive_matrix.count({target,mapping(key.first,key.second)->target}))
      throw std::runtime_error("unpaired_negative_complement_frame");
    }
   }
   if(std::filesystem::exists(root/"complement-moods.tsv")){
    read_rows(root/"complement-moods.tsv",[&](const auto& r){
     if(r.size()!=4||r[3]!="subj_present")throw std::runtime_error("invalid_complement_mood");
     auto l=language(r[0]);auto m=mapping(l,r[1]);
     if(!m||m->source_pos!=Pos::VerbComplement||m->target_pos!=Pos::VerbComplement||m->target!=r[2]||!subjunctive_matrix.emplace(l,r[1]).second)throw std::runtime_error("invalid_complement_mood_mapping");
    });
    for(const auto& key:subjunctive_matrix){
     auto m=mapping(key.first,key.second);
     auto target=key.first==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
     if(!subjunctive_matrix.count({target,m->target}))throw std::runtime_error("unpaired_complement_mood");
    }
   }
   read_rows(root/"copular.tsv",[&](const auto& r){
    if(r.size()!=3||(r[2]!="both"&&r[2]!="identity"&&r[2]!="state")||!has(language(r[0]),r[1],Pos::Adjective)||!copular.emplace(std::make_pair(language(r[0]),r[1]),r[2]).second)throw std::runtime_error("invalid_copular_constraint");
   });
  }
 }
 std::vector<Match> analyze(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,Pos pos,std::size_t& budget) const{
  std::vector<Match> v;if(i>=end)return v;
  auto it=analysis.find({l,ts[i].key});if(it==analysis.end())return v;
  for(auto k:it->second){if(++budget>max_states)abstain("analysis_budget");const auto& f=forms[k];
   if(f.pos!=pos||f.keys.size()>end-i)continue;
   if(pos==Pos::ProperPlace&&u::normalize_nfc(ts[i].surface)!=f.surface)continue;
   if(pos==Pos::ProperPerson){
    std::string span;
    for(std::size_t j=0;j<f.keys.size();++j){
     if(j)span+=" ";
     span+=ts[i+j].surface;
    }
    if(u::normalize_nfc(span)!=f.surface)continue;
   }
   bool match=true;for(std::size_t j=0;j<f.keys.size();++j)if(f.keys[j]!=ts[i+j].key)match=false;
   if(match)v.push_back({&f,i+f.keys.size()});
  }return v;
 }
 std::vector<const Form*> realize(Language l,const std::string& sense,Pos p,Features f) const{
  std::vector<const Form*> v;auto it=generation.find({l,sense});if(it!=generation.end())for(auto k:it->second){auto& x=forms[k];if(x.pos==p&&matches(x.features,f))v.push_back(&x);}return v;
 }
 const Transfer* mapping(Language l,const std::string& sense) const {
  auto it=transfers.find({l,sense});return it==transfers.end()?nullptr:&it->second;
 }
 bool allows_object(Language l,const std::string& verb,const Transfer& m,const std::string& noun) const{
  // New natural-kind readings are not silently promoted to an
  // unmarked or human direct object across Iberian animacy systems.
  if(concept(noun).rfind("wnanimal_",0)==0)return false;
  auto a=argument_classes.find({l,verb});auto n=noun_classes.find({l,noun});
  auto exact_scope=scoped_object_predicates.find({l,noun});
  if(concept(noun).rfind("wnobjctx_",0)==0)
   return exact_scope!=scoped_object_predicates.end()&&exact_scope->second.count(verb);
  auto scoped=scoped_noun_competitors.find({l,noun});
  if(scoped!=scoped_noun_competitors.end()){
   if(a==argument_classes.end()||n==noun_classes.end()||!a->second.count(n->second))return false;
   return std::none_of(scoped->second.begin(),scoped->second.end(),[&](const std::string& other){
    return a->second.count(other);
   });
  }
  if(m.objects.count(concept(noun)))return true;
  return a!=argument_classes.end()&&n!=noun_classes.end()&&a->second.count(n->second);
 }
 bool has_scoped_noun(Language l,const NounPhrase& phrase) const{
  return concept(phrase.noun).rfind("wnobjctx_",0)==0||scoped_noun_competitors.count({l,phrase.noun})||
    (phrase.possessor&&has_scoped_noun(l,*phrase.possessor))||
    (phrase.coordinate&&has_scoped_noun(l,*phrase.coordinate));
 }
 bool human_object(Language l,const std::string& noun) const{
  static const std::set<std::string> human={"person","friend","friend_f","child","girl","boy","teacher","teacher_f","doctor","doctor_f","student","mother","father","sister","brother","baby","man","woman"};
  auto n=noun_classes.find({l,noun});
  return human.count(concept(noun))||concept(noun).rfind("wnhuman_",0)==0||qualified_human_roles.count({l,noun})||common_gender_nouns.count({l,noun})||
   (n!=noun_classes.end()&&n->second=="person");
 }
 bool personal_a(Language l,const std::string& verb,const std::string& noun) const{
  static const std::set<std::string> frames={"see","hear","find","search","visit","love","hate","call","assist","know_person"};
  return extended&&frames.count(concept(verb))&&human_object(l,noun);
 }
 const Transfer& require_mapping(Language l,const std::string& sense,Pos p) const {
  auto m=mapping(l,sense);if(!m||m->source_pos!=p)abstain("missing_directional_mapping");return *m;
 }
 const Form& one(Language l,const std::string& sense,Pos p,Features f) const{
  auto v=realize(l,sense,p,f);if(v.empty())abstain("missing_target_form");
  // Several analyses with identical emitted surface do not introduce a
  // lexical preference. Callers still supply person/number constraints.
  for(auto* x:v)if(x->surface!=v.front()->surface)abstain("ambiguous_target_form");
  return *v.front();
 }

 std::vector<NPMatch> prenominal(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,std::size_t& budget,const std::string& determiner,Features agreement) const{
  std::vector<NPMatch> out;
  if(determiner!="def"&&determiner!="indef"&&determiner!="proximal"&&determiner!="medial"&&determiner!="distal")return out;
  for(auto a:analyze(l,ts,i,end,Pos::Adjective,budget)){
   auto id=a.form->sense;
   bool fixed=prenominal_modifier(id);
   if((!fixed&&!mapping(l,id))||!agrees(agreement.gender,a.form->features.gender)||!agrees(agreement.number,a.form->features.number))continue;
   if(id=="pre_same"&&determiner!="def")continue;
   for(auto n:analyze(l,ts,a.end,end,Pos::Noun,budget)){
    auto f=n.form->features;
    if(!mapping(l,n.form->sense)||!agrees(f.gender,agreement.gender)||!agrees(f.number,agreement.number)||
       !agrees(f.gender,a.form->features.gender)||!agrees(f.number,a.form->features.number))continue;
    NounPhrase np{n.form->sense,determiner,"",f};
    if(fixed)np.prenominal_modifier=id;
    else{
     if(!prenominal_lexical_frames.count({l,n.form->sense,id}))continue;
     np.lexical_prenominal=id;
    }
    if(has_scoped_noun(l,np))continue;
    out.push_back({np,n.end});
    // A second modifier can alter scope of a lexical prenominal
    // adjective. Keep that combination outside this attested frame.
    if(!fixed)continue;
    // Separate ordinal/evaluative prenominal role from an ordinary
    // postnominal adjective. Both agreement contracts must survive.
    for(auto post:analyze(l,ts,n.end,end,Pos::Adjective,budget))
     if(mapping(l,post.form->sense)&&agrees(post.form->features.gender,f.gender)&&agrees(post.form->features.number,f.number)){
      auto modified=np;modified.adjective=post.form->sense;out.push_back({std::move(modified),post.end});
     }
   }
  }
  return out;
 }
 struct WrittenNumber{unsigned value;Gender gender;std::size_t end;};
 static unsigned number_id(const std::string& id,const std::string& prefix){
  if(id.rfind(prefix,0)!=0||id.size()<=prefix.size()||id.size()>prefix.size()+6)return 0;
  unsigned value=0;for(std::size_t j=prefix.size();j<id.size();++j){
   if(id[j]<'0'||id[j]>'9')return 0;
   value=value*10+static_cast<unsigned>(id[j]-'0');
  }return value;
 }
 static Gender merge_numeric_gender(Gender a,Gender b){return a==Gender::None?b:a;}
 std::vector<WrittenNumber> small_written(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,std::size_t& budget) const{
  std::vector<WrittenNumber> out;
  for(auto m:analyze(l,ts,i,end,Pos::Determiner,budget)){
   auto n=number_id(m.form->sense,"number_");
   if(m.form->sense=="indef"&&m.form->features.number==Number::Singular)n=1;
   if(n>=1&&n<=99)out.push_back({n,m.form->features.gender,m.end});
  }return out;
 }
 bool numeric_and(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end) const{
  return i<end&&ts[i].key==(l==Language::Spanish?"y":"e");
 }
 std::vector<WrittenNumber> under_thousand(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,std::size_t& budget) const{
  auto out=small_written(l,ts,i,end,budget);
  for(auto m:analyze(l,ts,i,end,Pos::Determiner,budget)){
   const auto& id=m.form->sense;
   auto n=number_id(id,"num_hundred_");
   if(id=="num_exact_100"){out.push_back({100,Gender::None,m.end});continue;}
   if(id=="num_prefix_100")n=100;
   if(n<100||n>900||n%100)continue;
   auto g=m.form->features.gender;
   if(n!=100)out.push_back({n,g,m.end});
   auto j=m.end;
   if(l==Language::BrazilianPortuguese){if(!numeric_and(l,ts,j,end))continue;++j;}
   for(auto tail:small_written(l,ts,j,end,budget))if(agrees(g,tail.gender))
    out.push_back({n+tail.value,merge_numeric_gender(g,tail.gender),tail.end});
  }return out;
 }
 std::vector<WrittenNumber> large_written(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,std::size_t& budget) const{
  std::vector<WrittenNumber> out;if(!written_large_cardinal_support||i>=end)return out;
  auto first=analyze(l,ts,i,end,Pos::Determiner,budget);
  if(std::none_of(first.begin(),first.end(),[](const Match& m){
   return m.form->sense.rfind("num_",0)==0||number_id(m.form->sense,"number_")>=2;
  }))return out;
  auto parts=under_thousand(l,ts,i,end,budget);
  for(auto p:parts)if(p.value>=100)out.push_back(p);
  std::vector<WrittenNumber> thousands;
  for(auto m:first)if(m.form->sense=="num_thousand")thousands.push_back({1000,Gender::None,m.end});
  // The 2–9 thousand multipliers avoid ambiguous apocope before mil.
  // Larger multipliers and millions remain unsupported, not guessed.
  for(auto p:parts)if(p.value>=2&&p.value<=9){
   for(auto m:analyze(l,ts,p.end,end,Pos::Determiner,budget))if(m.form->sense=="num_thousand")
    thousands.push_back({p.value*1000,p.gender,m.end});
  }
  for(auto p:thousands){
   out.push_back(p);
   bool joined=l==Language::BrazilianPortuguese&&numeric_and(l,ts,p.end,end);
   auto j=p.end+(joined?1:0);
   for(auto tail:under_thousand(l,ts,j,end,budget)){
    if(!agrees(p.gender,tail.gender))continue;
    if(l==Language::BrazilianPortuguese&&joined!=(tail.value<100||tail.value%100==0))continue;
    out.push_back({p.value+tail.value,merge_numeric_gender(p.gender,tail.gender),tail.end});
   }
  }
  std::set<std::tuple<unsigned,Gender,std::size_t>> seen;
  out.erase(std::remove_if(out.begin(),out.end(),[&](const WrittenNumber& n){return !seen.emplace(n.value,n.gender,n.end).second;}),out.end());
  return out;
 }
 std::string render_large_written(Language l,unsigned value,Gender g) const{
  if(value<100||value>9999||g==Gender::None)abstain("written_cardinal_generation_integrity");
  Features f;f.number=Number::Plural;f.gender=g;
  auto small=[&](unsigned n){
   if(n==1){auto singular=f;singular.number=Number::Singular;return one(l,"indef",Pos::Determiner,singular).surface;}
   return one(l,"number_"+std::to_string(n),Pos::Determiner,f).surface;
  };
  auto join=l==Language::Spanish?" ":" e ";
  auto low=[&](unsigned n){
   if(n<100)return small(n);
   unsigned h=n/100*100,r=n%100;
   std::string text=h==100?one(l,r?"num_prefix_100":"num_exact_100",Pos::Determiner,{}).surface:
     one(l,"num_hundred_"+std::to_string(h),Pos::Determiner,f).surface;
   if(r)text+=join+small(r);return text;
  };
  if(value<1000)return low(value);
  unsigned k=value/1000,r=value%1000;
  std::string text=k==1?"":small(k)+" ";
  text+=one(l,"num_thousand",Pos::Determiner,{}).surface;
  if(r){text+=(l==Language::BrazilianPortuguese&&(r<100||r%100==0))?" e ":" ";text+=low(r);}
  return text;
 }
 // Bounded recursive constituent extension. Preserve attested
 // definiteness, lexical identities, and ambiguity between attachments.
 void extend_nominal_de(Language l,const std::vector<Token>& ts,std::size_t end,std::size_t& budget,
   std::vector<NPMatch>& out,std::map<std::string,std::size_t>* diagnostics,unsigned depth) const{
  if(!depth||nominal_de_frames.empty())return;
  const auto base=out;
  for(const auto& head:base){
   if(!nominal_de_heads.count({l,head.np.noun})||
      head.np.possessor||head.np.coordinate||!head.np.pronoun_possessor.empty()||
      head.np.proper_person||head.np.proper_place||has_scoped_noun(l,head.np))continue;
   for(auto pr:analyze(l,ts,head.end,end,Pos::Preposition,budget)){
    const auto& k=pr.form->sense;
    bool fused=k=="de_m"||k=="de_f"||k=="de_mp"||k=="de_fp";
    if(!fused&&k!="de")continue;
    std::vector<NPMatch> owners;
    if(fused){
     if(l==Language::Spanish&&k!="de_m")continue;
     owners=contracted_nominal(l,ts,pr.end,end,budget,k,0);
     // Fused de can also govern a possessor-determined owner
     // (do meu relógio): keep possessor nominals beside the
     // contracted definite ones.
     for(auto n:nominal(l,ts,pr.end,end,budget,false,diagnostics,false))
      if(n.np.determiner.rfind("poss_",0)==0)owners.push_back(n);
    }else{
     owners=nominal(l,ts,pr.end,end,budget,false,diagnostics,false);
     owners.erase(std::remove_if(owners.begin(),owners.end(),[&](const auto& n){
      return (n.np.determiner!="def"&&n.np.determiner.rfind("poss_",0)!=0)||(l==Language::BrazilianPortuguese&&n.np.determiner=="def")||
       (n.np.source_features.gender==Gender::Masculine&&n.np.source_features.number==Number::Singular);
     }),owners.end());
     for(auto n:analyze(l,ts,pr.end,end,Pos::Noun,budget)){
      if(!mapping(l,n.form->sense))continue;
      NounPhrase np{n.form->sense,"","",n.form->features};owners.push_back({np,n.end});
      for(auto a:analyze(l,ts,n.end,end,Pos::Adjective,budget)){
       if(!mapping(l,a.form->sense)||!agrees(a.form->features.gender,np.source_features.gender)||
          !agrees(a.form->features.number,np.source_features.number))continue;
       auto x=np;x.adjective=a.form->sense;owners.push_back({x,a.end});
      }
     }
    }
    extend_nominal_de(l,ts,end,budget,owners,diagnostics,depth-1);
    for(const auto& owner:owners){
     if(owner.np.coordinate||owner.np.proper_person||owner.np.proper_place||has_scoped_noun(l,owner.np))continue;
     auto mode=owner.np.determiner.empty()?"bare":owner.np.determiner=="def"?"def":owner.np.determiner.rfind("poss_",0)==0?"poss":"";
     if(std::string(mode).empty()||!nominal_de_frames.count({l,head.np.noun,owner.np.noun,mode}))continue;
     if(owner.np.possessor){
      const auto& inner=*owner.np.possessor;
      auto inner_mode=inner.determiner.empty()?"bare":"def";
      if(nominal_de_frames.count({l,head.np.noun,inner.noun,inner_mode})){
       if(diagnostics)++(*diagnostics)["nominal_de_attachment_ambiguity"];
       continue;
      }
     }
     auto x=head.np;x.genitive_relation="lexical_de";x.possessor=std::make_shared<const NounPhrase>(owner.np);
     bool duplicate=false;
     for(const auto& prior:out){
      if(prior.end!=owner.end||!prior.np.possessor)continue;
      auto a=prior.np,b=x;a.genitive_relation.clear();b.genitive_relation.clear();
      if(np_json(a)==np_json(b)){duplicate=true;break;}
     }
     if(!duplicate){
      if(out.size()>=128)abstain("nominal_de_chart_budget");
      out.push_back({std::move(x),owner.end});
     }
    }
   }
  }
 }
 std::vector<NPMatch> nominal(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,std::size_t& budget,bool bare,std::map<std::string,std::size_t>* diagnostics=nullptr,bool genitive=true,bool predicate_nominal=false,bool bare_object=false) const{
  auto reject=[&](const char* why){if(diagnostics)++(*diagnostics)[why];};
  std::vector<NPMatch> out;
  std::vector<std::pair<std::string,std::pair<Features,std::size_t>>> starts;
  if(bare)starts.push_back({"",{{},i}});
  for(auto d:analyze(l,ts,i,end,Pos::Determiner,budget))if(d.form->sense.rfind("num_",0)!=0)starts.push_back({d.form->sense,{d.form->features,d.end}});
  for(auto n:large_written(l,ts,i,end,budget)){
   Features f;f.number=Number::Plural;f.gender=n.gender;
   starts.push_back({"number_"+std::to_string(n.value),{f,n.end}});
  }
  if(cardinal_support&&i<end&&exact_numeric_token(ts[i].surface,exact_numeric_support)){
   Features f;f.number=ts[i].surface=="1"?Number::Singular:Number::Plural;
   starts.push_back({"cardinal",{f,i+1}});
  }
  const std::set<std::string> mass={"milk","water","coffee","tea","juice","wine","bread","food","meat","rice","cheese","money","music","help","salt","alcohol","sugar","rain"};
  if(starts.empty())reject("no_determiner_at_np_slot");
  // Brazilian Portuguese allows an agreeing definite article before
  // a possessive determiner (os meus pais). The article carries no
  // separate restrictor here; keep the possessive NP unchanged.
  if(l==Language::BrazilianPortuguese)
   for(auto d:analyze(l,ts,i,end,Pos::Determiner,budget))
    if(d.form->sense=="def")
     for(auto inner:nominal(l,ts,d.end,end,budget,false,diagnostics,false))
      if(inner.np.determiner.rfind("poss_",0)==0&&agrees(d.form->features.gender,inner.np.source_features.gender)&&agrees(d.form->features.number,inner.np.source_features.number))
       out.push_back(inner);
  // Stacked demonstrative plus written cardinal (esos dos niños /
  // essas duas crianças): the demonstrative precedes a cardinal
  // nominal and agrees with its head.
  for(auto d:analyze(l,ts,i,end,Pos::Determiner,budget))
   if(d.form->sense=="proximal"||d.form->sense=="medial"||d.form->sense=="distal")
    for(auto inner:nominal(l,ts,d.end,end,budget,false,diagnostics,false))
     if(inner.np.determiner.rfind("number_",0)==0&&agrees(d.form->features.gender,inner.np.source_features.gender)&&agrees(d.form->features.number,inner.np.source_features.number)){
      auto np=inner.np;np.stacked_dem=d.form->sense;out.push_back({std::move(np),inner.end});
     }
  for(auto& d:starts)for(auto n:analyze(l,ts,d.second.second,end,Pos::Noun,budget)){
   auto f=n.form->features;
   if(!agrees(f.gender,d.second.first.gender)||!agrees(f.number,d.second.first.number)){reject("determiner_noun_agreement");continue;}
   // Plural quantifiers and distributive cada require explicit noun
   // agreement. These closed-class senses are not interchangeable.
   if((d.first=="many"||d.first=="few"||d.first=="several"||d.first=="some"||d.first=="all_def")&&f.number!=Number::Plural){reject("quantifier_number");continue;}
   if((d.first=="each"||d.first=="every"||d.first=="negative_indef")&&f.number!=Number::Singular){reject("quantifier_number");continue;}
   if((d.first=="quantity_more"||d.first=="quantity_less"||d.first=="little_amount")&&f.number==Number::Singular&&!mass.count(concept(n.form->sense))){reject("quantity_requires_mass_or_plural");continue;}
   if(d.first.empty()&&f.number==Number::Singular&&!predicate_nominal&&!bare_object&&!mass.count(concept(n.form->sense))&&!(language_domain_support&&(named_language(n.form->sense)||concept(n.form->sense)=="russian"))){reject("unsupported_bare_singular");continue;}
   if(!mapping(l,n.form->sense)){reject("missing_directional_noun");continue;}
   NounPhrase np{n.form->sense,d.first,"",f};
   if(d.first=="cardinal"){
    np.cardinal=ts[i].surface;
    if(decimal_quantity(np.cardinal)){
     // Decimal quantities are measurements, not fractional count
     // objects. No unit conversion or implicit measurement inference.
     static const std::set<std::string> units={"year","month","week","day","hour","minute"};
     if(!units.count(concept(n.form->sense))||f.number!=Number::Plural){reject("decimal_measurement_unit_unresolved");continue;}
    }
   }
   out.push_back({np,n.end});
   for(auto a:analyze(l,ts,n.end,end,Pos::Adjective,budget)){
    if(!agrees(a.form->features.gender,f.gender)||!agrees(a.form->features.number,f.number)){reject("noun_adjective_agreement");continue;}
    if(!mapping(l,a.form->sense)){reject("missing_directional_adjective");continue;}
    np.adjective=a.form->sense;out.push_back({np,a.end});
    // A second agreeing postnominal adjective composes in order
    // (revista científica preferida).
    for(auto a2:analyze(l,ts,a.end,end,Pos::Adjective,budget)){
     if(!agrees(a2.form->features.gender,f.gender)||!agrees(a2.form->features.number,f.number)){reject("noun_adjective_agreement");continue;}
     if(!mapping(l,a2.form->sense)){reject("missing_directional_adjective");continue;}
     auto np2=np;np2.adjective2=a2.form->sense;out.push_back({std::move(np2),a2.end});
    }
   }
   // Partitive quantification: little_amount determiner plus de
    // plus a mass noun (un poco de azucar). The quantity is typed on
    // the nominal; no measure conversion is inferred.
    if(false&&d.first=="little_amount")
     for(auto pr:analyze(l,ts,n.end,end,Pos::Preposition,budget))
      if(pr.form->sense=="de")
       for(auto n2:analyze(l,ts,pr.end,end,Pos::Noun,budget)){
        if(!mass.count(concept(n2.form->sense))){reject("partitive_requires_mass");continue;}
        if(!mapping(l,n2.form->sense)){reject("missing_directional_noun");continue;}
        NounPhrase pn{n2.form->sense,d.first,"",n2.form->features};
        pn.quantity_bound="partitive";out.push_back({pn,n2.end});
       }
    // Prenominal attributive adjectives (un nuevo estudiante) share
   // the same agreement and mapping requirements as postnominal ones.
   for(auto a:analyze(l,ts,d.second.second,n.end,Pos::Adjective,budget)){
    if(a.end!=n.end-n.form->keys.size())continue;
    if(!agrees(a.form->features.gender,f.gender)||!agrees(a.form->features.number,f.number)){reject("prenominal_adjective_agreement");continue;}
    if(!mapping(l,a.form->sense)){reject("missing_directional_adjective");continue;}
    NounPhrase pn{n.form->sense,d.first,"",f};pn.lexical_prenominal=a.form->sense;out.push_back({pn,n.end});
   }
   }
   // Shifted noun starts: determiner + adjective + noun, where the
   // noun does not begin immediately after the determiner. This loop
   // is independent of the noun loop above, which only sees nouns
   // starting right after the determiner.
   for(auto& d:starts){
   reject("shifted_loop_entered");
    if(d.first.empty()||!prenominal_frames_present)continue;
    for(auto a:analyze(l,ts,d.second.second,end,Pos::Adjective,budget)){
    if(prenominal_modifier(a.form->sense))continue;
     bool operator_dup=false;
     for(auto oa:analyze(l,ts,d.second.second,end,Pos::Adjective,budget))if(oa.end==a.end&&prenominal_modifier(oa.form->sense))operator_dup=true;
     if(operator_dup)continue;
     if(a.end>=end)continue;
    for(auto n2:analyze(l,ts,a.end,end,Pos::Noun,budget)){
      reject("shifted_noun_seen");
     auto f2=n2.form->features;
     if(!agrees(f2.gender,d.second.first.gender)||!agrees(f2.number,d.second.first.number)){reject("prenominal_adjective_agreement");continue;}
     if(!agrees(a.form->features.gender,f2.gender)||!agrees(a.form->features.number,f2.number)){reject("prenominal_adjective_agreement");continue;}
     if(!mapping(l,a.form->sense)||!mapping(l,n2.form->sense))continue;
     NounPhrase pn{n2.form->sense,d.first,"",f2};pn.lexical_prenominal=a.form->sense;
      bool duplicate=false;
      for(auto& existing:out)if(existing.end==n2.end&&existing.np.noun==pn.noun&&existing.np.determiner==pn.determiner&&(!existing.np.prenominal_modifier.empty()||existing.np.lexical_prenominal==pn.lexical_prenominal))duplicate=true;
      if(!duplicate)out.push_back({pn,n2.end});
    }
   }
  }
  for(const auto& d:starts){
   auto pre=prenominal(l,ts,d.second.second,end,budget,d.first,d.second.first);
   if(d.first=="little_amount")
    for(auto pr:analyze(l,ts,d.second.second,end,Pos::Preposition,budget))
     if(pr.form->sense=="de")
      for(auto n2:analyze(l,ts,pr.end,end,Pos::Noun,budget)){
       if(!mass.count(concept(n2.form->sense))){reject("partitive_requires_mass");continue;}
       if(!mapping(l,n2.form->sense)){reject("missing_directional_noun");continue;}
       NounPhrase pn{n2.form->sense,d.first,"",n2.form->features};
       pn.quantity_bound="partitive";out.push_back({pn,n2.end});
      }
   out.insert(out.end(),pre.begin(),pre.end());
  }
  // A typed possessive modifier attaches to the noun phrase, never to
  // an arbitrary verb. Bounded one level; concrete possessed object and
  // explicit definite human possessor. This avoids ambiguous content,
  // material, partitive and source readings of de.
  if(nominal_modifier_support&&genitive){
   const auto base=out;
   static const std::set<std::string> possessions={"book","key","car","house","phone","computer","bag","box","letter","document","shirt","shoe","bicycle","clock","suitcase","jacket","photo","table","chair"};
   for(const auto& head:base){
    const auto head_id=concept(head.np.noun);
    bool possessive=possessions.count(head_id);
    static const std::set<std::string> institutions={"government","company","organization","school","university","hospital","library","factory","museum","church","bank"};
    static const std::set<std::string> places={"city","country","region","village","island"};
    static const std::set<std::string> relations={"population","economy","government","name","address","budget","president_m","minister_m","result","duration","importance","decision","law","report","meeting","education","health","service","door","window","room","kitchen","bathroom","year","month"};
    bool relational=relational_nominal_support&&relations.count(head_id);
    if((!possessive&&!relational)||head.np.determiner.empty())continue;
    for(auto pr:analyze(l,ts,head.end,end,Pos::Preposition,budget)){
     auto k=pr.form->sense;
     if(possessive&&k.rfind("possessor_",0)==0&&(head.np.determiner=="def"||head.np.determiner=="indef")){
      auto n=head.np;n.pronoun_possessor=k;out.push_back({std::move(n),pr.end});continue;
     }
     // 'genitive' is the resource capability marker, not a lexical reading.
     if(k!="de"&&k!="de_m"&&k!="de_f"&&k!="de_mp"&&k!="de_fp")continue;
     std::vector<NPMatch> owners;
     if(k=="de"){
      for(auto n:nominal(l,ts,pr.end,end,budget,false,diagnostics,false)){
       if(n.np.determiner!="def")continue;
       auto f=n.np.source_features;
       if(l==Language::BrazilianPortuguese||(f.gender==Gender::Masculine&&f.number==Number::Singular))continue;
       owners.push_back(n);
      }
     }else{
      bool pl=k=="de_mp"||k=="de_fp",fem=k=="de_f"||k=="de_fp";
      for(auto n:analyze(l,ts,pr.end,end,Pos::Noun,budget)){
       auto f=n.form->features;
       if(f.number!=(pl?Number::Plural:Number::Singular)||f.gender!=(fem?Gender::Feminine:Gender::Masculine)||!mapping(l,n.form->sense))continue;
       owners.push_back({NounPhrase{n.form->sense,"def","",f},n.end});
       for(auto adj:analyze(l,ts,n.end,end,Pos::Adjective,budget))if(mapping(l,adj.form->sense)&&agrees(adj.form->features.gender,f.gender)&&agrees(adj.form->features.number,f.number))owners.push_back({NounPhrase{n.form->sense,"def",adj.form->sense,f},adj.end});
      }
     }
     if(relational){
      auto geographical=geographical_nominal(l,ts,pr.end,end,budget,k);
      owners.insert(owners.end(),geographical.begin(),geographical.end());
     }
     if(k!="de"){
      Features f;f.gender=(k=="de_f"||k=="de_fp")?Gender::Feminine:Gender::Masculine;
      f.number=(k=="de_mp"||k=="de_fp")?Number::Plural:Number::Singular;
      auto pre=prenominal(l,ts,pr.end,end,budget,"def",f);
      owners.insert(owners.end(),pre.begin(),pre.end());
     }
     for(auto& owner:owners){
      if(possessive&&human_object(l,owner.np.noun)&&concept(owner.np.noun).rfind("wn_",0)!=0){
       auto n=head.np;n.possessor=std::make_shared<const NounPhrase>(owner.np);out.push_back({std::move(n),owner.end});continue;
      }
      if(!relational||has_scoped_noun(l,owner.np))continue;
      const auto id=concept(owner.np.noun);
      bool place=owner.np.proper_place||places.count(id);
      bool institution=institutions.count(id);
      std::string relation;
      if(place&&(head_id=="population"||head_id=="economy"||head_id=="government"||head_id=="name"||head_id=="budget"||head_id=="president_m"||head_id=="education"||head_id=="health"))relation="territorial";
      else if(institution&&(head_id=="name"||head_id=="address"||head_id=="budget"||head_id=="president_m"||head_id=="decision"||head_id=="meeting"||head_id=="report"||head_id=="service"))relation="institutional";
      else if((id=="house"||id=="room"||id=="school"||id=="hospital"||id=="library"||id=="building")&&(head_id=="door"||head_id=="window"||head_id=="room"||head_id=="kitchen"||head_id=="bathroom"))relation="structural_part";
      else if((id=="project"||id=="meeting"||id=="match"||id=="election"||id=="public_program")&&(head_id=="duration"||head_id=="importance"||head_id=="result"||head_id=="budget"||head_id=="name"))relation="event_attribute";
      if(relation.empty())continue;
      auto n=head.np;n.genitive_relation=relation;n.possessor=std::make_shared<const NounPhrase>(owner.np);
      out.push_back({std::move(n),owner.end});
     }
    }
   }
  }
  if(threshold_quantity_support&&i+2<end){
   for(auto q:analyze(l,ts,i,end,Pos::Determiner,budget)){
    auto bound=q.form->sense;if(bound!="quantity_more"&&bound!="quantity_less")continue;
    for(auto pr:analyze(l,ts,q.end,end,Pos::Preposition,budget)){
     if(pr.form->sense!="de"||pr.end>=end)continue;
     // Recursion is bounded by checking the first numeral token. A
     // nested bound cannot be reinterpreted as a numeric constituent.
     bool numeric=exact_numeric_token(ts[pr.end].surface,exact_numeric_support);
     if(!numeric){
      for(auto m:analyze(l,ts,pr.end,end,Pos::Determiner,budget))
       if(m.form->sense.rfind("number_",0)==0||m.form->sense.rfind("num_",0)==0){numeric=true;break;}
     }
     if(!numeric)continue;
     for(auto n:nominal(l,ts,pr.end,end,budget,false,diagnostics,false)){
      if(n.np.source_features.number!=Number::Plural||n.np.coordinate||n.np.possessor||
         !n.np.quantity_bound.empty()||has_scoped_noun(l,n.np))continue;
      if(n.np.determiner=="cardinal"){
       if(decimal_quantity(n.np.cardinal)||n.np.cardinal=="0"||n.np.cardinal=="1")continue;
      }else if(number_id(n.np.determiner,"number_")<2)continue;
      n.np.quantity_bound=bound;
      out.push_back(std::move(n));
     }
    }
   }
  }
  // Para-temporal nominal modifier (el pronóstico para mañana):
  // para plus the tomorrow adverb inside the nominal span.
  {
   const auto base=out;
   for(const auto& head:base){
    if(!head.np.para_temporal.empty()||head.np.possessor||head.np.coordinate)continue;
    for(auto pr:analyze(l,ts,head.end,end,Pos::Preposition,budget))
     if(pr.form->sense=="purpose"){
      for(auto adv:analyze(l,ts,pr.end,end,Pos::Adverb,budget))
       if(adv.form->sense=="tomorrow"){
        auto np=head.np;np.para_temporal="tomorrow";out.push_back({std::move(np),adv.end});
       }
      // Para-nominal and para-infinitive modifiers (pausa para o
      // almoço / pausa para comer) inside the nominal span.
      if(concept(head.np.noun)!="pause")continue;
      for(auto inner:nominal(l,ts,pr.end,end,budget,false,diagnostics,false))
       if(!inner.np.para_temporal.empty()||!inner.np.para_infinitive.empty()||inner.np.para_nominal)continue;
       else{
        auto np=head.np;np.para_nominal=std::make_shared<const NounPhrase>(inner.np);out.push_back({std::move(np),inner.end});
       }
      for(auto v:analyze(l,ts,pr.end,end,Pos::VerbIntransitive,budget))
       if(v.form->features.tense==Tense::Infinitive&&mapping(l,v.form->sense)){
        auto np=head.np;np.para_infinitive=v.form->sense;out.push_back({std::move(np),v.end});
       }
     }
   }
  }
  if(genitive)extend_nominal_de(l,ts,end,budget,out,diagnostics,2);
  if(out.empty())reject("no_admitted_nominal_phrase");
  return out;
 }
 // Binary nominal coordination composes two independently identified
 // noun phrases. Require overt determiners to avoid grouping ambiguity.
 // No shared article, omitted head, mixed conjunction or genitive scope.
 std::vector<NPMatch> coordinated_nominal(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,std::size_t& budget,std::map<std::string,std::size_t>* diagnostics,bool bare=false) const{
  std::vector<NPMatch> out;
  if(!nominal_coordination_support)return out;
  static const std::set<std::string> determiners={"def","indef","poss_i","poss_we","proximal","medial","distal"};
  auto det_ok=[&](const NounPhrase& np){return determiners.count(np.determiner)||np.determiner.rfind("number_",0)==0||(np.determiner.empty()&&language_like(np.noun));};
  for(auto a:nominal(l,ts,i,end,budget,bare,diagnostics,false,false,bare)){
   if(!det_ok(a.np))continue;
   for(auto c:analyze(l,ts,a.end,end,Pos::Conjunction,budget))if(c.form->sense=="and")
    for(auto b:nominal(l,ts,c.end,end,budget,bare,diagnostics,false,false,bare)){
     if(!det_ok(b.np))continue;
     auto n=a.np;n.coordinate=std::make_shared<const NounPhrase>(b.np);out.push_back({std::move(n),b.end});
    }
  }
  return out;
 }
 // Only geographically interpretable nouns from the explicit pilot
 // inventory. A generic WordNet location class is not sufficient for
 // a source/destination sense (e.g. direction, region, imaginary place).
 bool bound_reflexive(Language l,const Clause& subject,const std::string& clitic,const std::string& predicate) const{
  if(!reflexive_support||subject.subject_features.number!=Number::Singular)return false;
   if(subject.implicit_subject&&!(activity_complement_support&&subject.subject=="implicit3"))return false;
  static const std::set<std::string> frames={"wash","comb","dress","dry"};
  if(!frames.count(concept(predicate))&&!(activity_complement_support&&concept(predicate)=="cut"))return false;
   if(subject.subject=="implicit3")return clitic=="refl_3";
  if(subject.nominal_subject){
   return clitic=="refl_3"&&(subject.subject_np.proper_person||human_object(l,subject.subject_np.noun));
  }
  if(subject.subject=="i")return clitic=="me";
  if(subject.subject=="you")return clitic==(l==Language::Spanish?"refl_2":"refl_3");
  return (subject.subject=="he"||subject.subject=="she")&&clitic=="refl_3";
 }
 std::string accusative_identity(const Features& f) const{
  if((f.gender!=Gender::Masculine&&f.gender!=Gender::Feminine)||
     (f.number!=Number::Singular&&f.number!=Number::Plural))return "";
  return std::string("acc3_")+(f.gender==Gender::Feminine?"f_":"m_")+(f.number==Number::Plural?"pl":"sg");
 }
 // Only one explicitly mentioned, nonhuman object in the immediately
 // preceding affirmative clause. No inference across a sentence
 // boundary, a relative clause, quantifier or competing nominal role.
 bool discourse_antecedent(Language l,const Clause& c,Pos p) const{
  if(!discourse_clitic_support||p!=Pos::VerbTransitive||!c.has_object||c.negative||
     c.implicit_subject||c.shared_subject||c.passive||c.existential||
     c.experiencer_construction||!c.clitic.empty()||!c.modality.empty()||
     c.recipient||c.has_location||c.temporal_interval||!c.path_role.empty()||
     c.relative_clause||c.object_relative_clause||c.purpose_clause||
     !c.event_adjuncts.empty()||!c.temporal.empty()||c.personal_object)return false;
  if(c.nominal_subject){
   if(!human_object(l,c.subject_np.noun)||c.subject_np.coordinate||c.subject_np.possessor||has_scoped_noun(l,c.subject_np))return false;
  }else if(c.subject!="i"&&c.subject!="we"&&c.subject!="you"&&c.subject!="you_pl")return false;
  const auto& obj=c.object;
  return (obj.determiner=="def"||obj.determiner=="indef")&&!obj.coordinate&&!obj.possessor&&
   obj.pronoun_possessor.empty()&&!obj.proper_person&&!obj.proper_place&&
   !human_object(l,obj.noun)&&!has_scoped_noun(l,obj)&&!accusative_identity(obj.source_features).empty();
 }
 bool nonreflexive_clitic(const std::string& clitic,const Clause& c,Pos p) const{
  static const std::set<std::string> frames={"see","hear","find","visit","assist","love","hate","call","know_person","understand"};
  if(p!=Pos::VerbTransitive||!(concept(c.predicate)=="see"||(extended&&frames.count(concept(c.predicate)))))return false;
  if(clitic=="object_you"){
   // A distinct addressee object needs an identified, non-addressee subject.
   // Do not infer reflexive binding for third-person Portuguese inflections.
   return extended&&(!c.implicit_subject||c.subject=="i"||c.subject=="we")&&!c.shared_subject&&
    (c.nominal_subject||c.subject=="i"||c.subject=="we"||c.subject=="he"||c.subject=="she"||c.subject=="they_m"||c.subject=="they_f");
  }
  if(clitic.rfind("acc3_",0)==0)return extended&&!c.shared_subject;
  return (clitic=="me"||clitic=="us")&&c.subject_features.person!=Person::First;
 }
 bool path_place_allowed(const std::string& sense) const{
  static const std::set<std::string> places={"house","room","city","school","hospital","country","park","university","restaurant","hotel","library","garden","store","kitchen","bathroom","station","airport","beach","museum","office","market","bank","church","village","island","farm","factory","theater","cinema","river","car","bed","work_noun"};
  return places.count(concept(sense));
 }
 std::vector<NPMatch> geographical_nominal(Language l,const std::vector<Token>& ts,std::size_t i,
                                           std::size_t end,std::size_t& budget,const std::string& prep) const{
  std::vector<NPMatch> out;
  auto include=[&](const Match& place,Gender required, bool definite){
   const auto& f=place.form->features;
   if(f.gender!=required||!mapping(l,place.form->sense))return;
   NounPhrase np{place.form->sense,definite?"def":"","",f};np.proper_place=true;
   out.push_back({std::move(np),place.end});
  };
  bool masculine=prep=="in_m"||prep=="de_m"||prep=="to_m";
  bool feminine=prep=="in_f"||prep=="de_f"||prep=="to_f";
  if(masculine||feminine){
   for(auto place:analyze(l,ts,i,end,Pos::ProperPlace,budget))
    include(place,masculine?Gender::Masculine:Gender::Feminine,true);
   return out;
  }
  if(prep!="in"&&prep!="de"&&prep!="to"&&prep!="destination")return out;
  for(auto place:analyze(l,ts,i,end,Pos::ProperPlace,budget))include(place,Gender::None,false);
  if(l==Language::Spanish||prep=="destination"){
   for(auto det:analyze(l,ts,i,end,Pos::Determiner,budget)){
    const auto& f=det.form->features;
    if(det.form->sense!="def"||f.number!=Number::Singular||
       (l==Language::Spanish&&prep!="in"&&f.gender==Gender::Masculine))continue;
    for(auto place:analyze(l,ts,det.end,end,Pos::ProperPlace,budget))include(place,f.gender,true);
   }
  }
  return out;
 }
 std::vector<NPMatch> path_nominal(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,std::size_t& budget,const std::string& prep,std::map<std::string,std::size_t>* diagnostics) const{
  if(demonstrative_composition_support&&l==Language::BrazilianPortuguese&&!demonstrative_fusion(prep).empty()){
   auto result=contracted_nominal(l,ts,i,end,budget,prep);
   result.erase(std::remove_if(result.begin(),result.end(),[&](const auto& n){
    return !path_place_allowed(n.np.noun)||n.np.possessor||n.np.coordinate;
   }),result.end());return result;
  }
  auto out=geographical_nominal(l,ts,i,end,budget,prep);
  bool fused=prep=="to_m"||prep=="to_f"||prep=="to_mp"||prep=="to_fp"||prep=="de_m"||prep=="de_f"||prep=="de_mp"||prep=="de_fp"||prep=="in_m"||prep=="in_f"||prep=="in_mp"||prep=="in_fp";
  if(fused){
   bool pl=prep=="to_mp"||prep=="to_fp"||prep=="de_mp"||prep=="de_fp"||prep=="in_mp"||prep=="in_fp";
   bool fem=prep=="to_f"||prep=="to_fp"||prep=="de_f"||prep=="de_fp"||prep=="in_f"||prep=="in_fp";
   Features required;required.gender=fem?Gender::Feminine:Gender::Masculine;required.number=pl?Number::Plural:Number::Singular;
   auto pre=prenominal(l,ts,i,end,budget,"def",required);
   for(auto& np:pre)if(path_place_allowed(np.np.noun))out.push_back(std::move(np));
   for(auto nm:analyze(l,ts,i,end,Pos::Noun,budget)){
    auto f=nm.form->features;
    if(f.number!=required.number||f.gender!=required.gender||!mapping(l,nm.form->sense)||!path_place_allowed(nm.form->sense))continue;
    NounPhrase np{nm.form->sense,"def","",f};out.push_back({np,nm.end});
    for(auto a:analyze(l,ts,nm.end,end,Pos::Adjective,budget))if(mapping(l,a.form->sense)&&agrees(a.form->features.gender,f.gender)&&agrees(a.form->features.number,f.number)){np.adjective=a.form->sense;out.push_back({np,a.end});}
   }
  }else{
   for(auto np:nominal(l,ts,i,end,budget,false,diagnostics)){
    if(!path_place_allowed(np.np.noun))continue;
    auto f=np.np.source_features;
    if(demonstrative_composition_support&&l==Language::BrazilianPortuguese&&requires_demonstrative_fusion(prep,np.np.determiner))continue;
    if(np.np.determiner=="def"&&((l==Language::BrazilianPortuguese&&prep!="destination")||(l==Language::Spanish&&prep!="in"&&f.gender==Gender::Masculine&&f.number==Number::Singular)))continue;
    out.push_back(np);
   }
   // Bare casa is a conventional home destination/source, not a
   // general license for bare singular count nouns.
   for(auto n:analyze(l,ts,i,end,Pos::Noun,budget))if(concept(n.form->sense)=="house"&&n.form->features.number==Number::Singular&&mapping(l,n.form->sense))
    out.push_back({NounPhrase{n.form->sense,"","",n.form->features},n.end});
  }
  return out;
 }
 std::vector<std::pair<const Form*,std::string>> spanish_infinitival_objects(const Token& token,std::size_t& budget) const{
  std::vector<std::pair<const Form*,std::string>> out;
  static constexpr std::pair<std::string_view,std::string_view> suffixes[]={
   {"me","me"},{"nos","us"},{"te","object_you"},{"te","refl_2"},{"se","refl_3"}
  };
  for(auto [suffix,role]:suffixes){
   auto size=token.key.size();
   if(size<=suffix.size()||std::string_view(token.key).substr(size-suffix.size())!=suffix)continue;
   auto it=analysis.find({Language::Spanish,token.key.substr(0,size-suffix.size())});
   if(it==analysis.end())continue;
   for(auto index:it->second){
    if(++budget>max_states)abstain("analysis_budget");
    const auto& base=forms[index];
    if(base.pos==Pos::VerbTransitive&&base.features.tense==Tense::Infinitive&&base.keys.size()==1)
     out.emplace_back(&base,role);
   }
  }
  return out;
 }
 std::vector<VerbMatch> finite_verbs(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,Pos p,std::size_t& budget) const{
  std::vector<VerbMatch> out;
  for(auto v:analyze(l,ts,i,end,p,budget))if(!nonfinite(v.form->features.tense))
   out.push_back({v.form,v.end,v.form->features,""});
  for(auto a:analyze(l,ts,i,end,Pos::Auxiliary,budget)){
   // The existential auxiliary cannot occupy an ordinary modal slot.
   if(a.form->sense=="existential")continue;
   const auto expected=auxiliary_complement(a.form->sense);
   for(auto v:analyze(l,ts,a.end,end,p,budget)){
    if(v.form->features.tense!=expected)continue;
    out.push_back({v.form,v.end,a.form->features,a.form->sense});
   }
   if(!infinitival_clitic_support||p!=Pos::VerbTransitive||a.end>=end||!infinitival_clitic_host(a.form->sense))continue;
   if(l==Language::Spanish){
    for(const auto& reading:spanish_infinitival_objects(ts[a.end],budget))
     out.push_back({reading.first,a.end+1,a.form->features,a.form->sense,reading.second});
   }else{
    for(auto cl:analyze(l,ts,a.end,end,Pos::Clitic,budget))
     for(auto v:analyze(l,ts,cl.end,end,p,budget))
      if(v.form->features.tense==Tense::Infinitive)
       out.push_back({v.form,v.end,a.form->features,a.form->sense,cl.form->sense});
    // Token validation has already checked contiguous hyphen attachment.
    for(auto v:analyze(l,ts,a.end,end,p,budget)){
     if(v.form->features.tense!=Tense::Infinitive||v.end>=end||ts[v.end].surface!="-")continue;
     for(auto cl:analyze(l,ts,v.end+1,end,Pos::Clitic,budget))
      out.push_back({v.form,cl.end,a.form->features,a.form->sense,cl.form->sense});
    }
   }
  }
  return out;
 }
 std::vector<NPMatch> contracted_nominal(Language l,const std::vector<Token>& ts,std::size_t start,
                                         std::size_t end,std::size_t& budget,const std::string& prep,unsigned de_depth=2) const{
  auto demo=demonstrative_fusion(prep);
  if(!demo.empty()&&(!demonstrative_composition_support||l!=Language::BrazilianPortuguese))return {};
  auto suffix=prep.substr(prep.rfind('_')+1);
  if(suffix!="m"&&suffix!="f"&&suffix!="mp"&&suffix!="fp")return {};
  auto number=suffix=="mp"||suffix=="fp"?Number::Plural:Number::Singular;
  auto gender=suffix=="f"||suffix=="fp"?Gender::Feminine:Gender::Masculine;
  auto det=demo.empty()?"def":demo;
  Features required;required.gender=gender;required.number=number;
  auto matches=prenominal(l,ts,start,end,budget,det,required);
  for(auto nm:analyze(l,ts,start,end,Pos::Noun,budget)){
   auto f=nm.form->features;
   if(f.number!=number||f.gender!=gender||!mapping(l,nm.form->sense))continue;
   NounPhrase np{nm.form->sense,det,"",f};
   matches.push_back({np,nm.end});
   for(auto a:analyze(l,ts,nm.end,end,Pos::Adjective,budget))
    if(mapping(l,a.form->sense)&&agrees(a.form->features.gender,f.gender)&&agrees(a.form->features.number,f.number)){
     np.adjective=a.form->sense;matches.push_back({np,a.end});
    }
  }
  extend_nominal_de(l,ts,end,budget,matches,nullptr,de_depth);
  return matches;
 }

 struct SpatialMatch{
  std::string relation;NounPhrase ground;std::optional<NounPhrase> second;std::size_t end;
 };
 // Physical figure/ground readings are certified by the existing
 // directional lexical identities, never by spelling or a generic
 // noun's ability to follow a preposition.
 bool spatial_physical(Language l,const NounPhrase& np,bool ground) const{
  if(np.coordinate||np.possessor||has_scoped_noun(l,np))return false;
  if(np.proper_place||path_place_allowed(np.noun))return true;
  if(np.proper_person||human_object(l,np.noun)||person_pronoun(np.noun))return !ground;
  static const std::set<std::string> physical={"table","chair","bed","door","window","box","bag","book","key","car","bicycle","tree","river","mountain","bridge","building","street","road","wall","floor","roof","bottle","cup","glass","plate","cat","dog"};
  if(physical.count(concept(np.noun)))return true;
  auto m=mapping(l,np.noun);if(!m)return false;
  auto tl=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
  auto a=noun_classes.find({l,np.noun}),b=noun_classes.find({tl,m->target});
  if(a==noun_classes.end()||b==noun_classes.end()||a->second!=b->second)return false;
  static const std::set<std::string> kinds={"artifact","object","location","plant","animal"};
  return kinds.count(a->second)&&(!ground||a->second!="animal");
 }
 std::vector<SpatialMatch> spatial_phrases(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,std::size_t& budget,std::map<std::string,std::size_t>* diagnostics) const{
  std::vector<SpatialMatch> out;if(!spatial_relation_support)return out;
  auto grounds=[&](std::size_t a,const std::string& prep){
   std::vector<NPMatch> result;
   bool fused=prep=="de_m"||prep=="de_f"||prep=="de_mp"||prep=="de_fp"||(demonstrative_composition_support&&l==Language::BrazilianPortuguese&&fused_demo_for(prep,"de"));
   if(fused)result=contracted_nominal(l,ts,a,end,budget,prep);
   else{
    result=nominal(l,ts,a,end,budget,false,diagnostics,false);
    if(prep=="de")result.erase(std::remove_if(result.begin(),result.end(),[&](const NPMatch& n){
     return (n.np.determiner=="def"&&(l==Language::BrazilianPortuguese||
       (n.np.source_features.gender==Gender::Masculine&&n.np.source_features.number==Number::Singular)))||
       (demonstrative_composition_support&&l==Language::BrazilianPortuguese&&requires_demonstrative_fusion(prep,n.np.determiner));
    }),result.end());
   }
   if(prep=="de"||fused||prep.empty()){
    // Geography needs the correct source article policy.
    auto geo=geographical_nominal(l,ts,a,end,budget,prep.empty()?"to":prep);
    // Geographic names need a dedicated non-governed article realizer;
    // for now only explicit de-governed geographic landmarks qualify.
    if(!prep.empty())result.insert(result.end(),geo.begin(),geo.end());
   }
   result.erase(std::remove_if(result.begin(),result.end(),[&](const NPMatch& n){
    auto d=n.np.determiner;
    return !spatial_physical(l,n.np,true)||(!n.np.proper_place&&d!="def"&&d!="indef"&&d!="proximal"&&d!="medial"&&d!="distal");
   }),result.end());return result;
  };
  for(auto m:analyze(l,ts,i,end,Pos::Preposition,budget)){
   auto key=m.form->sense;
   if(key=="spatial_between"){
    for(auto left:grounds(m.end,"")){
     for(auto link:analyze(l,ts,left.end,end,Pos::Conjunction,budget))if(link.form->sense=="and")
      for(auto right:grounds(link.end,"")){
       if(np_json(left.np)==np_json(right.np))continue;
       out.push_back({key,left.np,right.np,right.end});
      }
    }
   }else if(key=="spatial_over"){
    for(auto n:grounds(m.end,""))out.push_back({key,n.np,std::nullopt,n.end});
   }else if(key=="spatial_near"||key=="spatial_far"||key=="spatial_inside"||key=="spatial_outside"||
            key=="spatial_below"||key=="spatial_above"||key=="spatial_behind"||key=="spatial_front"){
    for(auto pr:analyze(l,ts,m.end,end,Pos::Preposition,budget)){
     auto k=pr.form->sense;
     if(k!="de"&&k!="de_m"&&!(l==Language::BrazilianPortuguese&&(k=="de_f"||k=="de_mp"||k=="de_fp"||(demonstrative_composition_support&&fused_demo_for(k,"de")))))continue;
     for(auto n:grounds(pr.end,k))out.push_back({key,n.np,std::nullopt,n.end});
    }
   }
  }
  return out;
 }
 struct TemporalMatch{std::string relation;NounPhrase landmark;std::size_t end;};
 bool temporal_landmark(Language l,const NounPhrase& np) const{
  if(np.possessor||np.coordinate||np.proper_person||np.proper_place||has_scoped_noun(l,np))return false;
  static const std::set<std::string> landmarks={"year","month","week","day","hour","minute","winter","summer","spring","autumn","afternoon","morning","meeting","lesson","match","election"};
  if(landmarks.count(concept(np.noun)))return true;
  auto m=mapping(l,np.noun);if(!m)return false;
  auto tl=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
  auto a=noun_classes.find({l,np.noun}),b=noun_classes.find({tl,m->target});
  return a!=noun_classes.end()&&b!=noun_classes.end()&&a->second==b->second&&
   (a->second=="time"||a->second=="event");
 }
 std::vector<TemporalMatch> temporal_phrases(Language l,const std::vector<Token>& ts,std::size_t i,std::size_t end,std::size_t& budget,std::map<std::string,std::size_t>* diagnostics) const{
  std::vector<TemporalMatch> out;if(!temporal_relation_support)return out;
  auto add=[&](const std::string& role,const NPMatch& n){
   if(!temporal_landmark(l,n.np))return;
   auto det=n.np.determiner;
   // A duration quantity is not a temporal endpoint. Only explicit
   // anchored nominal landmarks are admitted; no numeric inference.
   if(det!="def"&&det!="proximal"&&det!="medial"&&det!="distal"&&
      det!="poss_i"&&det!="poss_we"&&!(det=="indef"&&(role=="before"||role=="after"))&&!(role=="in_future"&&(det=="indef"||det.rfind("number_",0)==0)))return;
   out.push_back({role,n.np,n.end});
  };
  for(auto marker:analyze(l,ts,i,end,Pos::Preposition,budget)){
   auto k=marker.form->sense;
   if(k=="before_marker"||k=="after_marker"){
    std::string role=k=="before_marker"?"before":"after";
    for(auto pr:analyze(l,ts,marker.end,end,Pos::Preposition,budget)){
     auto prep=pr.form->sense;
     if(prep=="de"){
      for(auto n:nominal(l,ts,pr.end,end,budget,false,diagnostics,false)){
       if(n.np.determiner=="def"&&(l==Language::BrazilianPortuguese||
          (n.np.source_features.gender==Gender::Masculine&&n.np.source_features.number==Number::Singular)))continue;
       add(role,n);
      }
     }else if(prep=="de_m"||(l==Language::BrazilianPortuguese&&(prep=="de_f"||prep=="de_mp"||prep=="de_fp"))){
      for(auto n:contracted_nominal(l,ts,pr.end,end,budget,prep))add(role,n);
     }
    }
   }else if(k=="after_simple"||k=="since_marker"){
    auto role=k=="after_simple"?"after":"since";
    for(auto n:nominal(l,ts,marker.end,end,budget,false,diagnostics,false))add(role,n);
   }else if(k=="in"){
     // Future point: en una hora / em uma hora. Only an indefinite
     // duration noun qualifies; the store guard requires future
     // tense so present/past readings stay locked.
     static const std::set<std::string> durations={"hour","minute","day","week","month","year"};
     for(auto n:nominal(l,ts,marker.end,end,budget,false,diagnostics,false))
      if((n.np.determiner=="indef"||n.np.determiner.rfind("number_",0)==0)&&durations.count(concept(n.np.noun)))add("in_future",n);
    }else if(k=="to"||k=="to_m"||k=="to_f"||k=="to_mp"||k=="to_fp"||k=="destination"){
    // Clock time: a las siete / as sete horas. The cardinal is a
    // typed determiner; an explicit hour noun may follow.
    for(auto d:analyze(l,ts,marker.end,end,Pos::Determiner,budget)){
     if(d.form->sense.rfind("number_",0)==0&&(k=="to_fp"||k=="to_f"||k=="to_m"||k=="to_mp")){
       std::size_t stop=d.end;
       if(stop<end){
        bool hour=false;
        for(auto hn:analyze(l,ts,stop,end,Pos::Noun,budget))
         if(concept(hn.form->sense)=="hour"&&hn.end==end){hour=true;stop=hn.end;}
        if(!hour)continue;
       }
       if(stop!=end)continue;
       NounPhrase np{d.form->sense,"clock","",d.form->features};np.source_features.gender=Gender::Feminine;
       out.push_back({"clock",np,stop});
       continue;
      }
      if(d.form->sense!="def")continue;
     for(auto num:analyze(l,ts,d.end,end,Pos::Determiner,budget)){
      if(num.form->sense.rfind("number_",0)!=0)continue;
      std::size_t stop=num.end;
      if(stop<end){
       bool hour=false;
       for(auto hn:analyze(l,ts,stop,end,Pos::Noun,budget))
        if(concept(hn.form->sense)=="hour"&&hn.end==end){hour=true;stop=hn.end;}
       if(!hour)continue;
      }
      if(stop!=end)continue;
      NounPhrase np{num.form->sense,"clock","",num.form->features};np.source_features.gender=Gender::Feminine;
      out.push_back({"clock",np,stop});
     }
    }
   }
  }
  return out;
 }
 // Bounded chart over a complete core clause and independent suffix
 // constituents. Every edge has a typed role, a nonempty span and a
 // previously licensed lexical/grammatical construction. Preserve all
 // complete paths; never prefer a first parse or drop a suffix.
 struct AdjunctMatch{EventAdjunct adjunct;std::size_t end;};
 std::vector<std::vector<EventAdjunct>> event_adjunct_chart(Language l,const std::vector<Token>& ts,
   std::size_t start,std::size_t end,std::size_t& budget,const Clause& c,Pos pos,
   std::map<std::string,std::size_t>* diagnostics) const{
  std::vector<std::vector<EventAdjunct>> out;
  if(!event_adjunct_chart_support||start>=end||!c.event_adjuncts.empty()||
     (!c.temporal.empty()&&!frequency(c.temporal))||c.has_location||c.temporal_interval||!c.path_role.empty()||
     c.negative||c.implicit_subject||c.shared_subject||c.existential||c.passive||
     c.experiencer_construction||!c.modality.empty()||!c.clitic.empty()||c.recipient||
     c.purpose_clause||c.relative_clause||c.object_relative_clause||
     c.has_nominal_complement||!c.complement_adjective.empty()||c.postposed_subject||
     (pos!=Pos::VerbIntransitive&&pos!=Pos::VerbTransitive)||
     (pos==Pos::VerbTransitive&&!c.has_object)||
     (indefinite_pronoun(c.subject)&&c.subject!="indef_everything")||(c.has_object&&indefinite_pronoun(c.object.noun))||
     (c.nominal_subject&&c.subject_np.determiner=="negative_indef")||
     (c.has_object&&c.object.determiner=="negative_indef")||
     (c.verb_features.tense!=Tense::Present&&c.verb_features.tense!=Tense::Past&&
      c.verb_features.tense!=Tense::Imperfect&&c.verb_features.tense!=Tense::Future&&c.verb_features.tense!=Tense::Conditional))return out;
  std::map<std::size_t,std::vector<AdjunctMatch>> lattice;
  auto edges=[&](std::size_t i)->const std::vector<AdjunctMatch>&{
   auto found=lattice.find(i);if(found!=lattice.end())return found->second;
   auto& rows=lattice[i];
   auto add=[&](std::string kind,std::string sense,std::optional<NounPhrase> np,std::size_t j){
    if(j>i&&j<=end)rows.push_back({{std::move(kind),std::move(sense),std::move(np)},j});
   };
   for(auto m:analyze(l,ts,i,end,Pos::Adverb,budget)){
    const auto& id=m.form->sense;auto tense=c.verb_features.tense;
    if(ordinary_adjunct(id)&&adjunct_frame(id,c.predicate,pos)){
     if(id=="time_recently"&&tense!=Tense::Past&&tense!=Tense::Imperfect)continue;
     add(manner(id)?"manner":deictic_place(id)?"place":"time",id,std::nullopt,m.end);
    }else if((id=="yesterday"&&(tense==Tense::Past||tense==Tense::Imperfect))||
             (id=="tomorrow"&&tense==Tense::Future)||(id=="now"&&tense==Tense::Present)){
     add("time",id,std::nullopt,m.end);
    }
   }
   static const std::set<std::string> iv_locations={"live","work","sleep","study","walk","run","swim","sing","dance"};
   static const std::set<std::string> tv_locations={"read","write","buy","eat","drink","study_obj","read_activity","write_activity","eat_activity","cook","prepare","wash","clean","paint","build","repair"};
   bool place_allowed=(pos==Pos::VerbIntransitive&&iv_locations.count(concept(c.predicate)))||
    (pos==Pos::VerbTransitive&&tv_locations.count(concept(c.predicate))&&
     !c.object.possessor&&!c.object.coordinate&&!path_place_allowed(c.object.noun));
   static const std::set<std::string> time_units={"year","month","week","day","hour","minute","winter","summer","spring","autumn","afternoon","morning"};
   for(auto pr:analyze(l,ts,i,end,Pos::Preposition,budget)){
    auto k=pr.form->sense;
    if(place_allowed&&(k=="in"||(l==Language::BrazilianPortuguese&&(k=="in_m"||k=="in_f"||k=="in_mp"||k=="in_fp"||(demonstrative_composition_support&&fused_demo_for(k,"in")))))){
     for(auto np:path_nominal(l,ts,pr.end,end,budget,k,diagnostics)){
      if(np.np.coordinate||np.np.possessor||has_scoped_noun(l,np.np))continue;
      add("place","in",np.np,np.end);
     }
    }else if(k=="during"){
     for(auto np:nominal(l,ts,pr.end,end,budget,false,diagnostics)){
      if(np.np.possessor||np.np.coordinate||has_scoped_noun(l,np.np)||!time_units.count(concept(np.np.noun)))continue;
      const auto& det=np.np.determiner;
      if(det=="def"||det=="indef"||det=="cardinal"||det.rfind("number_",0)==0)
       add("duration","during",np.np,np.end);
     }
    }
   }
   for(auto m:temporal_phrases(l,ts,i,end,budget,diagnostics)){
    // A since-boundary and a separate duration require aspect/scope
    // resolution. Do not add it to this independent-modifier chart.
    if(m.relation=="before"||m.relation=="after")add("time",m.relation,m.landmark,m.end);
   }
   return rows;
  };
  std::vector<EventAdjunct> path;std::set<std::string> occupied;
  std::function<void(std::size_t)> walk=[&](std::size_t i){
   if(i==end){
    if(path.empty())return;
   if(path.size()==1&&(path[0].kind!="manner"||(concept(c.predicate)!="go"&&concept(c.predicate)!="go_path")))return;
    // The legacy intransitive locative parser already recognizes a
    // final simple calendar adverb or duration/landmark after a PP.
    // Keep its representation byte-identical for these existing paths.
    if(path.size()==2&&pos==Pos::VerbIntransitive&&path[0].kind=="place"&&path[0].nominal&&
       (path[1].nominal||path[1].sense=="yesterday"||path[1].sense=="tomorrow"||path[1].sense=="now"))return;
    if(out.size()>=128)abstain("event_adjunct_chart_budget");
    out.push_back(path);return;
   }
   if(path.size()>=3)return;
   for(const auto& m:edges(i)){
    if(occupied.count(m.adjunct.kind))continue;
    occupied.insert(m.adjunct.kind);path.push_back(m.adjunct);
    walk(m.end);path.pop_back();occupied.erase(m.adjunct.kind);
   }
  };
  walk(start);return out;
 }
 std::map<std::string,std::pair<Clause,Pos>> parse_research(Language l,const std::vector<Token>& ts,std::size_t begin,std::size_t end,std::size_t& budget,bool question,std::map<std::string,std::size_t>* diagnostics=nullptr,bool complement_head=false,Tense required_mood=Tense::None,const Clause* inherited=nullptr,bool object_question=false,const NounPhrase* relative_object=nullptr,bool location_question=false,bool controlled_infinitive=false,const NounPhrase* discourse_object=nullptr) const{
  const bool object_gap=object_question||relative_object;
  auto reject=[&](const char* why){if(diagnostics)++(*diagnostics)[why];};
  auto observe=[&](const char* name){if(diagnostics)++(*diagnostics)[std::string("@trace/")+name];};
  observe("constituent_search");
  std::map<std::string,std::pair<Clause,Pos>> parses;
  auto add_candidate=[&](Clause c,Pos pos,std::size_t stop,const NounPhrase* front_location){
   auto store=[&](Clause x){
     observe("store_entered");
         if(front_location){
     // A detached location modifies the event. Keep it separate from
     // verbal path arguments, noun attachment and other scope operators.
     static const std::set<std::string> event_verbs={"read","write","buy","eat","drink","live","work","sleep","study","walk","run","swim","sing","dance","speak_language"};
     if(x.has_location||!x.path_role.empty()||!x.modality.empty()||!x.temporal.empty()||
        (x.implicit_subject&&x.clitic!="refl_3")||!event_verbs.count(concept(x.predicate))){
      reject("fronted_event_location_constraint");return;
     }
     x.location=*front_location;x.has_location=true;x.fronted_location=true;
    }
    if(!x.spatial_relation.empty()){
     if(!spatial_relation_support||!x.has_location||!spatial_physical(l,x.location,true)||
        x.fronted_location||!x.path_role.empty()||x.temporal_interval||!x.temporal.empty()||
        x.shared_subject||x.passive||x.recipient||x.experiencer_construction||!x.modality.empty()||
        (x.spatial_relation=="spatial_between")!=bool(x.second_landmark)||
        (x.second_landmark&&!spatial_physical(l,*x.second_landmark,true))){
      reject("spatial_relation_scope_unresolved");return;
     }
     bool figure=x.existential?spatial_physical(l,x.object,false):
       x.nominal_subject?spatial_physical(l,x.subject_np,false):
       (!x.subject.empty()&&(!x.implicit_subject||
        (inflected_locative_subject_support&&pos==Pos::VerbCopular&&concept(x.predicate)=="be_state"&&
         x.subject_features.person==Person::First&&
         (x.verb_features.tense==Tense::Present||x.verb_features.tense==Tense::Past||x.verb_features.tense==Tense::Future)))&&
        !indefinite_pronoun(x.subject));
     if(!figure){reject("spatial_figure_unresolved");return;}
    }
    if(concept(x.predicate)=="exist"&&(!postposed_subject_support||!x.nominal_subject||
       x.implicit_subject||x.shared_subject||x.subject_np.coordinate||x.passive||
       !x.modality.empty()||!x.clitic.empty()||x.has_object)){
     reject("existence_requires_overt_nominal_subject");return;
    }
    if(x.postposed_subject&&(!postposed_subject_support||!x.nominal_subject||x.implicit_subject||
       x.shared_subject||x.has_object||x.passive||pos!=Pos::VerbIntransitive||question||complement_head)){
     reject("postposed_subject_integrity");return;
    }
    if(x.temporal_interval&&has_scoped_noun(l,*x.temporal_interval)){
     reject("temporal_landmark_scope_unresolved");return;
    }
    if(!x.temporal_relation.empty()){
     if(!temporal_relation_support||!x.temporal_interval||(x.temporal_relation!="clock"&&!temporal_landmark(l,*x.temporal_interval))||
        x.negative||(question&&x.temporal_relation!="bare_duration"&&x.temporal_relation!="at_afternoon")||complement_head||x.shared_subject||x.existential||x.passive||
        x.experiencer_construction||(!x.modality.empty()&&x.temporal_relation!="bare_duration"&&x.temporal_relation!="at_afternoon")||!x.temporal.empty()||x.recipient||
        ((pos!=Pos::VerbIntransitive&&pos!=Pos::VerbTransitive)&&!x.predicate_pp)){
      reject("temporal_relation_scope_unresolved");return;
     }
     // Since establishes a start boundary of a continuing event.
     // Do not infer continuative aspect from a perfective past.
     if(x.temporal_relation=="since"&&x.verb_features.tense!=Tense::Present&&x.verb_features.tense!=Tense::Imperfect){
      reject("temporal_start_aspect_unresolved");return;
     }
     if(x.temporal_relation=="in_future"&&x.verb_features.tense!=Tense::Future){
      reject("future_point_tense_unresolved");return;
     }
    }
    if(x.activity_complement){
     const auto& a=x.activity_complement->clause;
     bool desire_shape=concept(x.predicate)=="hate"||concept(x.predicate)=="love"||concept(x.predicate)=="start"||concept(x.predicate)=="start_obj"||concept(x.predicate)=="need"||(concept(x.predicate)=="arrive"&&concept(a.predicate)=="be_identity");
     if(!activity_complement_support||!(x.experiencer_construction&&concept(x.predicate)=="like"&&
        x.subject_features.person==Person::First||desire_shape)||x.nominal_subject||x.has_object||x.has_location||
        x.shared_subject||!(x.modality.empty()||(x.modality=="progressive"&&(concept(x.predicate)=="start"||concept(x.predicate)=="start_obj")))||!x.clitic.empty()||!x.temporal.empty()||
        x.recipient||x.temporal_interval||!x.path_role.empty()||!a.controlled_infinitive||
        !a.shared_subject||a.activity_complement||a.purpose_clause||a.negative||
        a.passive||a.existential||a.experiencer_construction||a.recipient||!a.clitic.empty()||
        !a.modality.empty()&&a.modality!="progressive"||(!a.temporal.empty()&&concept(x.predicate)!="need")||a.temporal_interval||
        !a.path_role.empty()||a.relative_clause||a.object_relative_clause||!a.event_adjuncts.empty()){
      reject("activity_control_scope_unresolved");return;
     }
    }
    if(concept(x.predicate).find("joint_")!=std::string::npos){
     if(x.implicit_subject||x.shared_subject||x.passive||!x.modality.empty()||!x.clitic.empty()||
        object_gap||location_question||complement_head||
        (x.nominal_subject&&(x.subject_np.coordinate||x.subject_np.proper_person))||
        (x.has_object&&(x.object.coordinate||x.personal_object))||
        !joint_core_frames.count({l,x.predicate,x.nominal_subject?"noun":"pron",
          x.nominal_subject?x.subject_np.noun:x.subject,x.has_object?x.object.noun:"-"})){
      reject("joint_core_semantic_role_unresolved");return;
     }
     observe("licensed_joint_core_frame");
    }
    if((x.nominal_subject&&has_scoped_noun(l,x.subject_np))||
       (x.has_location&&has_scoped_noun(l,x.location))||
       (x.has_nominal_complement&&has_scoped_noun(l,x.nominal_complement))||
       (!x.path_role.empty()&&has_scoped_noun(l,x.path_place))){
     reject("lexical_sense_requires_exclusive_object_frame");return;
    }
    if(x.has_object&&has_scoped_noun(l,x.object)){
     auto frame=mapping(l,x.predicate);
     if((pos!=Pos::VerbTransitive&&pos!=Pos::VerbPrepositional)||x.passive||
        x.experiencer_construction||x.object.coordinate||x.object.possessor||!x.object.pronoun_possessor.empty()||!frame||
        !allows_object(l,x.predicate,*frame,x.object.noun)){
      reject("lexical_sense_requires_exclusive_object_frame");return;
     }
    }
    // Spanish and Brazilian Portuguese have negative concord. An overt
    // preverbal negative subject licenses a negative object without
    // verbal no/não. Otherwise a postverbal negative indefinite requires
    // an overt verbal negator. Do not erase any of these operators.
    // Do not interpret invariant demonstratives as personal pronouns.
    // Their referent stays unresolved, so admit only explicitly licensed
    // nonhuman/propositional predicate slots with no referent inference.
    if((x.nominal_subject&&has_named_language(x.subject_np))||
       (x.has_nominal_complement&&has_named_language(x.nominal_complement))||
       (x.has_location&&has_named_language(x.location))||
       (!x.path_role.empty()&&has_named_language(x.path_place))||
       (x.temporal_interval&&has_named_language(*x.temporal_interval))||
       (x.recipient&&has_named_language(*x.recipient))||
       (x.passive_agent&&has_named_language(*x.passive_agent))){
      reject("named_language_requires_language_object");return;
    }
    if(x.has_object&&has_named_language(x.object)){
     auto frame=mapping(l,x.predicate);
     static const std::set<std::string> roles={"speak_language","learn","study_obj","study"};
     if(!language_domain_support||pos!=Pos::VerbTransitive||!roles.count(concept(x.predicate))||!frame||
        !(plain_named_language(x.object)||(x.object.coordinate&&plain_language_object(x.object)&&plain_language_object(*x.object.coordinate)))||!(allows_object(l,x.predicate,*frame,x.object.noun)||language_like(x.object.noun))||x.personal_object||
        x.passive||x.existential||x.experiencer_construction||(!x.clitic.empty()&&x.clitic!="refl_3")||x.object_relative_clause){
      reject("named_language_object_unresolved");return;
     }
    }
    if(deictic_pronoun(x.subject)){
     static const std::set<std::string> attributes={"important","necessary","possible","impossible","easy","difficult","interesting","different","expensive","cheap","large","small","beautiful","long","short"};
     // Two licensed shapes, neither of which invents an antecedent for
     // the deictic subject: a closed-set predicative adjective, or a
     // concrete nominal complement supplying the predicate nominal.
     bool adjective_ok=attributes.count(concept(x.complement_adjective))&&!x.has_nominal_complement&&
        !x.has_location&&!x.has_object&&!x.passive&&!x.shared_subject&&x.modality.empty()&&
        x.additional_adjectives.empty()&&x.clitic.empty();
     bool nominal_ok=x.has_nominal_complement&&x.complement_adjective.empty()&&
        !x.nominal_complement.coordinate&&!x.nominal_complement.possessor&&
        !x.has_location&&!x.has_object&&!x.passive&&!x.shared_subject&&x.modality.empty()&&
        x.additional_adjectives.empty()&&x.clitic.empty();
     if(!demonstrative_composition_support||pos!=Pos::VerbCopular||concept(x.predicate)!="be_identity"||
        x.subject_features.number!=Number::Singular||!(adjective_ok||nominal_ok)){
      reject("deictic_reference_scope_unresolved");return;
     }
    }
    if(x.has_object&&deictic_pronoun(x.object.noun)){
     static const std::set<std::string> predicates={"see","hear","find","read","write","learn","know_answer","do","repeat","know_person","speak","speak_topic","trust_in","have","explain"};
     // UD-attested transitive pair senses carry their own bilingual
     // object evidence; an explicit deictic pronoun object is not an
     // inferred argument, so the same admission applies to them.
     bool deictic_predicate=predicates.count(concept(x.predicate))||concept(x.predicate).rfind("framet_",0)==0;
     if(!demonstrative_composition_support||!(pos==Pos::VerbTransitive||pos==Pos::VerbPrepositional)||!deictic_predicate||
        x.personal_object||(x.shared_subject&&!x.controlled_infinitive)||x.passive||x.experiencer_construction||
        !(x.modality.empty()||x.modality=="progressive"||x.modality=="ability")||(!x.clitic.empty()&&x.clitic!="me"&&x.clitic!="us")||x.recipient||x.object.coordinate||
        x.object.possessor||x.object_relative_clause){
      reject("deictic_object_scope_unresolved");return;
     }
    }
    bool is=indefinite_pronoun(x.subject),io=x.has_object&&indefinite_pronoun(x.object.noun);
    if(is||io){
     // An indefinite pronoun denotes a quantified argument, not an
     // inferred antecedent. Keep scope, animacy and singular agreement.
     if(!indefinite_pronoun_support||(question&&!(io&&(x.object.noun=="indef_something"||x.object.noun=="indef_nothing")))||complement_head||x.shared_subject||x.passive||
        !x.modality.empty()&&x.modality!="desire"||(!x.temporal.empty()&&x.temporal!="never"&&!frequency(x.temporal))||x.recipient||!x.clitic.empty()||
        x.experiencer_construction||(x.has_location&&!(x.existential&&io&&person_pronoun(x.object.noun)))||!x.path_role.empty()||x.temporal_interval||
        x.has_nominal_complement||!x.complement_adjective.empty()||
        (io&&x.nominal_subject&&x.subject_np.coordinate)){
      reject("indefinite_pronoun_scope_unresolved");return;
     }
     if(is){
      static const std::set<std::string> human_subjects={"work","sleep","study","walk","run","swim","sing","dance","arrive","leave","read","write","buy","eat","drink","see","hear","find","visit","help","call","love","hate","want"};
      // Nonhuman indefinite subjects require separately attested
      // selectional frames; do not guess an agent from algo/nada/todo.
      if((!person_pronoun(x.subject)||!human_subjects.count(concept(x.predicate))||
         (pos!=Pos::VerbIntransitive&&pos!=Pos::VerbTransitive))&&
         !(x.subject=="indef_everything"&&pos==Pos::VerbIntransitive)){
       reject("indefinite_subject_selection_unresolved");return;
      }
     }
     // Positive indefinites under negation can express either wide or
     // narrow scope. Universal object under negation is likewise held.
     if(io&&!negative_pronoun(x.object.noun)&&(x.negative||negative_pronoun(x.subject))){
      reject("indefinite_object_scope_unresolved");return;
     }
    }
    bool ns=(x.nominal_subject&&x.subject_np.determiner=="negative_indef")||negative_pronoun(x.subject);
    bool no=x.has_object&&(x.object.determiner=="negative_indef"||negative_pronoun(x.object.noun));
    bool other=(x.has_nominal_complement&&x.nominal_complement.determiner=="negative_indef")||
      (x.has_location&&x.location.determiner=="negative_indef")||
      (!x.path_role.empty()&&x.path_place.determiner=="negative_indef");
    if(other||(ns&&x.negative)||(no&&!ns&&!x.negative)||
       ((ns||no)&&(!(x.modality.empty()||x.modality=="desire")||frequency(x.temporal)||x.experiencer_construction||complement_head||x.shared_subject))){
     reject("negative_quantifier_scope_unresolved");return;
    }
    // Scope is a linguistic constraint, not a word-order preference.
    // Keep simple, unnegated finite propositions and standalone nunca;
    // competing negation, modal, question and experiencer scopes abstain.
    if(frequency(x.temporal)&&(x.negative||!(x.modality.empty()||x.modality=="progressive"||x.modality=="desire")||question||x.experiencer_construction||complement_head)){reject("frequency_scope_unresolved");return;}
    // Phase and additive operators have an overt preverbal position.
    // Preserve that position across transfer, rather than turning an
    // aspectual presupposition into a final time adjunct. Negative
    // phase constructions (already not / still not) retain both
    // operators, with no inference of the omitted prior state.
    if(medial_operator(x.temporal)){
     if(x.existential||x.experiencer_construction||x.shared_subject||x.passive||
        question||complement_head||!(x.modality.empty()||x.modality=="progressive"||phase_operator(x.temporal))||x.subject=="implicit3"||
        ns||no||x.temporal_interval||x.fronted_location){
      reject("phase_or_additive_scope_unresolved");return;
     }
     auto tense=x.verb_features.tense;
     if(tense!=Tense::Present&&tense!=Tense::Past&&tense!=Tense::Imperfect){
      reject("phase_tense_unresolved");return;
     }
     if(x.temporal=="phase_still"&&tense==Tense::Past&&!x.negative){
      reject("continuative_perfective_scope_unresolved");return;
     }
     if(additive_operator(x.temporal)&&(x.negative||x.implicit_subject)){
      reject("additive_focus_unresolved");return;
     }
    }
    if(scoped_adverb(x.temporal)){
     auto frame=scoped_adverb_frames.find({l,x.temporal});
     if(frame==scoped_adverb_frames.end()||!frame->second.count(x.predicate)||
        x.negative||question||complement_head||x.experiencer_construction||x.passive||
        x.shared_subject||!x.modality.empty()||x.fronted_location||x.temporal_interval||
        x.has_location||!x.path_role.empty()||x.recipient||!x.clitic.empty()){
      reject("scoped_adverb_predicate_or_scope_unresolved");return;
     }
    }
    if(ordinary_adjunct(x.temporal)){
     // These adjuncts are not frequency or degree operators. Their
     // admissible predicate class is explicit, with no scope inference.
     // A deictic place can locate an existential pivot, but is not
     // a subject or an additional argument. Other existential adverbs
     // retain the existing constraints.
     bool existential_place=inflected_locative_subject_support&&x.existential&&
       pos==Pos::Auxiliary&&deictic_place(x.temporal)&&x.has_object;
     if((!existential_place&&!adjunct_frame(x.temporal,x.predicate,pos))||x.has_location||
        (!x.path_role.empty()&&!temporal_adjunct(x.temporal))||x.temporal_interval||x.experiencer_construction||
        x.passive||(x.shared_subject&&!x.controlled_infinitive)||!(x.modality.empty()||x.modality=="ability")||complement_head||
        (x.existential&&!existential_place)||x.recipient){
      reject("adjunct_scope_or_predicate_constraint");return;
     }
     if(x.temporal=="time_recently"&&x.verb_features.tense!=Tense::Past&&
        x.verb_features.tense!=Tense::Imperfect){
      reject("temporal_tense_conflict");return;
     }
    }
    if(x.temporal=="yesterday"&&x.verb_features.tense!=Tense::Past&&x.verb_features.tense!=Tense::Imperfect){reject("temporal_tense_conflict");return;}
    if(x.temporal=="tomorrow"&&x.verb_features.tense!=Tense::Future&&
       !(x.modality=="prospective"&&x.verb_features.tense==Tense::Present)){reject("temporal_tense_conflict");return;}
    if(x.temporal=="now"&&x.verb_features.tense!=Tense::Present){reject("temporal_tense_conflict");return;}
    x.question=question;
    observe("complete_clause_analysis");
    observe("parse_stored");
          parses.emplace(extended_json(x,pos),std::make_pair(x,pos));
    if(parses.size()>128)abstain("parse_budget");
   };
   if(stop==end)store(c);
   else{
    reject("nonterminal_constituent");
    if(!question&&!object_gap&&!location_question&&!complement_head&&!front_location&&!inherited){
     for(auto modifiers:event_adjunct_chart(l,ts,stop,end,budget,c,pos,diagnostics)){
      auto composed=c;composed.event_adjuncts=std::move(modifiers);store(std::move(composed));
     }
    }
    if(c.temporal.empty())for(auto adv:analyze(l,ts,stop,end,Pos::Adverb,budget))if(adv.end==end&&!degree(adv.form->sense)&&(!medial_operator(adv.form->sense)||(phase_operator(adv.form->sense)&&!c.modality.empty()))){
     // Postverbal nunca without negative concord is not admitted.
     if(adv.form->sense=="never"){reject("postverbal_negative_frequency");continue;}
     auto timed=c;timed.temporal=adv.form->sense;store(std::move(timed));
    }
    // Comma-trailing temporal/additive adjuncts (é outono, agora /
    // eu fui, também): comma plus one adjunct adverb at clause end.
    if(c.temporal.empty()&&stop<end&&ts[stop].surface==",")
     for(auto adv:analyze(l,ts,stop+1,end,Pos::Adverb,budget))
      if(adv.end==end&&!degree(adv.form->sense)&&(temporal_adjunct(adv.form->sense)||additive_operator(adv.form->sense)||adv.form->sense=="now")){
       auto timed=c;timed.temporal=adv.form->sense;store(std::move(timed));
      }
    // Two-adverb trailing chains: a degree adverb modifying a
     // trailing temporal adverb (mas tarde). Only degree_very plus
     // ordinary temporal pairs compose.
     if(c.temporal.empty())for(auto dgr:analyze(l,ts,stop,end,Pos::Adverb,budget))
      if(degree(dgr.form->sense)&&dgr.form->sense=="degree_very"&&dgr.end<end)
       for(auto adv:analyze(l,ts,dgr.end,end,Pos::Adverb,budget))
        if(adv.end==end&&temporal_adjunct(adv.form->sense)){
         auto timed=c;timed.temporal=adv.form->sense;timed.temporal_degree=dgr.form->sense;observe("two_adverb_chain_fired");store(std::move(timed));
        }
     // Degree-modified adverbial adjective after speech verbs
     // (habla muy rápido): degree_very plus the masculine-singular
     // quick adjective, preserved as a typed manner adjunct.
     if(!question&&!object_gap&&!complement_head&&!c.has_object&&!c.activity_complement&&c.modality.empty()&&c.temporal.empty()&&c.postverbal_manner.empty()&&c.manner_adjective.empty()&&(concept(c.predicate)=="speak"||concept(c.predicate)=="speak_language"||concept(c.predicate)=="speak_topic")){
      for(auto dgr:analyze(l,ts,stop,end,Pos::Adverb,budget))
       if(dgr.form->sense=="degree_very")
        for(auto a:analyze(l,ts,dgr.end,end,Pos::Adjective,budget))
         if(a.end==end&&concept(a.form->sense)=="quick"&&a.form->features.number==Number::Singular&&a.form->features.gender==Gender::Masculine&&mapping(l,a.form->sense)){
          auto mannered=c;mannered.manner_adjective=a.form->sense;mannered.manner_degree=dgr.form->sense;store(std::move(mannered));
         }
     }
     // Controlled infinitives may carry a trailing comitative PP
     // (comer con palillos chinos): with plus a complete nominal.
     if(c.controlled_infinitive&&c.shared_subject&&!c.comitative&&!c.has_object&&!c.passive&&c.modality.empty()){
      for(auto pr:analyze(l,ts,stop,end,Pos::Preposition,budget))
       if(pr.form->sense=="with")
        for(auto np:nominal(l,ts,pr.end,end,budget,true,diagnostics,false))
         if(np.end==end&&!np.np.possessor&&!np.np.coordinate){
          auto composed=c;composed.comitative=np.np;store(std::move(composed));
         }
     }
     // Finite bound reflexives may carry a trailing instrumental
     // comitative PP (se cortó con el papel).
     if(activity_complement_support&&c.reflexive_object&&!c.comitative&&!c.has_object&&!c.passive&&c.modality.empty()){
      for(auto pr:analyze(l,ts,stop,end,Pos::Preposition,budget))
       if(pr.form->sense=="with")
        for(auto np:nominal(l,ts,pr.end,end,budget,true,diagnostics,false))
         if(np.end==end&&!np.np.possessor&&!np.np.coordinate){
          auto composed=c;composed.comitative=np.np;store(std::move(composed));
         }
     }
     // Trailing please adjunct on imperatives (assine o contrato,
// por favor): comma plus the fixed por favor token pair.
     if(c.imperative&&stop+2<end+1&&stop+3==end&&ts[stop].surface==","&&ts[stop+1].key=="por"&&ts[stop+2].key=="favor"){
      auto polite=c;polite.please=true;store(std::move(polite));
     }
     // Beneficiary para phrase after a predicate nominal
     // (una novedad para ellos): para plus a pronoun or nominal.
     if(c.has_nominal_complement&&c.predicate_pp_favor.empty()&&c.predicate_pp_prep.empty())
      for(auto pr:analyze(l,ts,stop,end,Pos::Preposition,budget))
       if(pr.form->sense=="purpose"){
        for(auto np:nominal(l,ts,pr.end,end,budget,false,diagnostics,false))
         if(np.end==end&&!np.np.coordinate){
          auto composed=c;composed.predicate_pp=np.np;composed.predicate_pp_prep="purpose";store(std::move(composed));
         }
        for(auto q:analyze(l,ts,pr.end,end,Pos::Pronoun,budget))
         if(q.end==end&&(q.form->sense=="he"||q.form->sense=="she"||q.form->sense=="they_m"||q.form->sense=="they_f"||q.form->sense=="i"||q.form->sense=="we")){
          auto composed=c;composed.predicate_pp=NounPhrase{q.form->sense,"","",q.form->features};composed.predicate_pp_prep="purpose";store(std::move(composed));
         }
       }
     // Topic de-PP on a gapped know clause (lo que sé de él):
     // saber governs de plus a pronoun/nominal topic while the
     // relative head fills the direct-object gap.
     if(activity_complement_support&&object_gap&&pos==Pos::VerbTransitive&&concept(c.predicate)=="know_answer"&&!c.predicate_pp&&!c.has_object)
      for(auto pr:analyze(l,ts,stop,end,Pos::Preposition,budget))
       if(pr.form->sense=="de"||pr.form->sense=="de_m"||pr.form->sense=="de_f"||pr.form->sense=="possessor_he"||pr.form->sense=="possessor_she"){
        if((pr.form->sense=="possessor_he"||pr.form->sense=="possessor_she")&&pr.end==end&&pr.end==stop+1){
         auto composed=c;composed.predicate_pp=NounPhrase{pr.form->sense=="possessor_he"?"he":"she","","",pr.form->features};composed.predicate_pp_prep="de";store(std::move(composed));
        }
        for(auto np:nominal(l,ts,pr.end,end,budget,true,diagnostics,false))
         if(np.end==end&&!np.np.coordinate&&!np.np.possessor){
          auto composed=c;composed.predicate_pp=np.np;composed.predicate_pp_prep="de";store(std::move(composed));
         }
        for(auto q:analyze(l,ts,pr.end,end,Pos::Pronoun,budget))
         if(q.end==end&&(q.form->sense=="he"||q.form->sense=="she"||q.form->sense=="they_m"||q.form->sense=="they_f"||q.form->sense=="i"||q.form->sense=="we"||q.form->sense=="i_oblique"||q.form->sense=="you")){
          auto composed=c;composed.predicate_pp=NounPhrase{q.form->sense,"","",q.form->features};composed.predicate_pp_prep="de";store(std::move(composed));
         }
       }
      // Fused de+pronoun topics (sei dele): the contracted token
      // analyzes as the pronoun itself with a de-prefixed surface.
      for(auto q:analyze(l,ts,stop,end,Pos::Pronoun,budget))
       if(q.end==end&&q.form->surface.rfind("de",0)==0&&(q.form->sense=="he"||q.form->sense=="she"||q.form->sense=="they_m"||q.form->sense=="they_f")){
        auto composed=c;composed.predicate_pp=NounPhrase{q.form->sense,"","",q.form->features};composed.predicate_pp_prep="de";store(std::move(composed));
       }
     // Event and existential locatives are independent of the core
    // argument frame. Reuse the same typed place parser and contraction
    // checks as motion/stative predicates. Do not reinterpret an
    // object-internal PP or attach a place to an unlicensed predicate.
    static const std::set<std::string> location_events={"read","write","buy","eat","drink","study_obj","read_activity","write_activity","eat_activity","cook","prepare","wash","clean","paint","build","repair","have","wait_obj","hate","wait","swim"};
    if(adjunct_location_support&&path_support&&!location_question&&!object_gap&&!c.has_location&&c.path_role.empty()&&
       !c.recipient&&!c.passive&&!c.experiencer_construction&&(!c.shared_subject||concept(c.predicate)=="wait_obj"||c.controlled_infinitive)&&(c.modality.empty()||c.modality=="progressive")&&
       !c.temporal_interval&&
       (c.existential||(pos==Pos::VerbIntransitive&&concept(c.predicate)=="swim")||(pos==Pos::VerbTransitive&&location_events.count(concept(c.predicate))&&
        (!c.has_object&&(concept(c.predicate)=="wait_obj"||concept(c.predicate)=="have")||c.has_object&&
        !c.object.possessor&&!c.object.coordinate&&!path_place_allowed(c.object.noun))))){
     for(auto pr:analyze(l,ts,stop,end,Pos::Preposition,budget)){
      auto k=pr.form->sense;
      if(k!="in"&&!(l==Language::BrazilianPortuguese&&(k=="in_m"||k=="in_f"||k=="in_mp"||k=="in_fp"||(demonstrative_composition_support&&fused_demo_for(k,"in")))))continue;
      for(auto np:path_nominal(l,ts,pr.end,end,budget,k,diagnostics)){
       if(np.end!=end||np.np.coordinate||np.np.possessor)continue;
       auto loc=c;loc.has_location=true;loc.location=np.np;store(std::move(loc));
      }
      // Size variants under have (en una talla más grande /
      // em tamanho maior) are locative nominals, not places.
      if(concept(c.predicate)=="have"){
       for(auto np:nominal(l,ts,pr.end,end,budget,true,diagnostics,false))
        if(np.end==end&&concept(np.np.noun)=="size"&&!np.np.possessor&&!np.np.coordinate){
         auto loc=c;loc.has_location=true;loc.location=np.np;store(std::move(loc));
        }
       for(auto n:analyze(l,ts,pr.end,end,Pos::Noun,budget))
        if(concept(n.form->sense)=="size"&&mapping(l,n.form->sense)){
         NounPhrase base{n.form->sense,"","",n.form->features};
         if(n.end==end){auto loc=c;loc.has_location=true;loc.location=base;store(std::move(loc));}
         for(auto a:analyze(l,ts,n.end,end,Pos::Adjective,budget))
          if(a.end==end&&mapping(l,a.form->sense)&&agrees(a.form->features.gender,n.form->features.gender)&&agrees(a.form->features.number,n.form->features.number)){
           auto with_adj=base;with_adj.adjective=a.form->sense;auto loc=c;loc.has_location=true;loc.location=with_adj;store(std::move(loc));
          }
        }
      }
     }
    }
    if(spatial_relation_support&&!location_question&&!object_gap&&!c.has_location&&c.path_role.empty()&&
       !c.recipient&&!c.passive&&!c.experiencer_construction&&!c.shared_subject&&(c.modality.empty()||c.modality=="progressive")&&
       c.temporal.empty()&&!c.temporal_interval){
     static const std::set<std::string> stationary={"live","work","sleep","study","sit","stand"};
     if(c.existential||(pos==Pos::VerbIntransitive&&stationary.count(concept(c.predicate)))){
      for(auto m:spatial_phrases(l,ts,stop,end,budget,diagnostics)){
       if(m.end!=end)continue;
       auto loc=c;loc.has_location=true;loc.location=std::move(m.ground);
       loc.spatial_relation=m.relation;loc.second_landmark=std::move(m.second);store(std::move(loc));
      }
     }
    }
    if(temporal_relation_support&&!c.temporal_interval&&c.temporal.empty()&&!c.negative&&
       !question&&!complement_head&&!c.shared_subject&&c.modality.empty()&&
       (pos==Pos::VerbIntransitive||pos==Pos::VerbTransitive)){
     for(auto m:temporal_phrases(l,ts,stop,end,budget,diagnostics)){
      if(m.end!=end)continue;
      auto timed=c;timed.temporal_relation=m.relation;timed.temporal_interval=std::move(m.landmark);
      store(std::move(timed));
     }
    }
    // Aspectual start: a plus a shared-subject infinitive
    // (empezaste a estudiar francés). The embedded clause is the
    // same controlled-infinitive activity complement used for
    // desire verbs; generation re-emits the governed a.
    if((concept(c.predicate)=="start"||concept(c.predicate)=="start_obj")&&!c.has_object&&!c.activity_complement&&(c.modality.empty()||c.modality=="progressive")&&!c.shared_subject&&!c.passive&&!c.experiencer_construction&&!c.temporal_interval){
     for(auto pr:analyze(l,ts,stop,end,Pos::Preposition,budget))
      if(pr.form->sense=="to"){
       auto subs=parse_research(l,ts,pr.end,end,budget,false,diagnostics,false,Tense::None,&c,false,nullptr,false,true);
       if(subs.size()!=1)continue;
       auto composed=c;composed.activity_complement=std::make_shared<const RelativeClause>(RelativeClause{subs.begin()->second.first,subs.begin()->second.second,false,false});
       store(std::move(composed));
      }
    }
    if(!question&&!complement_head&&c.temporal.empty()&&!c.negative&&!c.temporal_interval&&
       c.modality.empty()&&!c.existential&&!c.experiencer_construction&&!c.shared_subject&&
       (pos==Pos::VerbTransitive||pos==Pos::VerbIntransitive)){
     static const std::set<std::string> time_units={"year","month","week","day","hour","minute","winter","summer","spring","autumn","afternoon","morning"};
     for(auto prep:analyze(l,ts,stop,end,Pos::Preposition,budget)){
      if(prep.form->sense!="during")continue;
      for(auto np:nominal(l,ts,prep.end,end,budget,false,diagnostics)){
       if(np.end!=end||np.np.possessor||np.np.coordinate||!time_units.count(concept(np.np.noun)))continue;
       const auto& det=np.np.determiner;
       if(det!="def"&&det!="indef"&&det!="cardinal"&&det.rfind("number_",0)!=0)continue;
       auto timed=c;timed.temporal_interval=std::move(np.np);store(std::move(timed));
      }
     }
    }
    // Bare duration and anchored demonstrative time phrases carry no
    // preposition in either language. Keep the same landmark, scope
    // and event-predicate gates as the durante construction; modality
    // is admitted because the duration scopes over the whole event,
    // while negation keeps the existing conservative rejection.
    if(temporal_relation_support&&!complement_head&&c.temporal.empty()&&!c.negative&&!c.temporal_interval&&
       !c.existential&&!c.experiencer_construction&&!c.shared_subject&&
       (pos==Pos::VerbTransitive||pos==Pos::VerbIntransitive)){
     static const std::set<std::string> time_units={"year","month","week","day","hour","minute","winter","summer","spring","autumn","afternoon","morning"};
     for(auto np:nominal(l,ts,stop,end,budget,false,diagnostics)){
      if(np.end!=end||np.np.possessor||np.np.coordinate||!time_units.count(concept(np.np.noun)))continue;
      const auto& det=np.np.determiner;
      if(det!="cardinal"&&det.rfind("number_",0)!=0&&det!="proximal"&&det!="medial"&&det!="distal"&&det!="many")continue;
      auto timed=c;timed.temporal_relation="bare_duration";timed.temporal_interval=std::move(np.np);store(std::move(timed));
     }
    }
    // Por-duration PP (nevó por una semana): por plus an
     // indefinite/cardinal time-unit nominal, scoped like the
     // bare duration above.
     if(temporal_relation_support&&!complement_head&&c.temporal.empty()&&!c.negative&&!c.temporal_interval&&
        !c.existential&&!c.experiencer_construction&&!c.shared_subject&&
        (pos==Pos::VerbTransitive||pos==Pos::VerbIntransitive)){
      static const std::set<std::string> time_units={"year","month","week","day","hour","minute","winter","summer","spring","autumn","afternoon","morning"};
      for(auto prep:analyze(l,ts,stop,end,Pos::Preposition,budget)){
       if(prep.form->sense!="per_frequency")continue;
       for(auto np:nominal(l,ts,prep.end,end,budget,false,diagnostics)){
        if(np.end!=end||np.np.possessor||np.np.coordinate||!time_units.count(concept(np.np.noun)))continue;
        const auto& det=np.np.determiner;
        if(det!="indef"&&det!="cardinal"&&det.rfind("number_",0)!=0&&det!="many")continue;
        auto timed=c;timed.temporal_relation="for_duration";timed.temporal_interval=std::move(np.np);store(std::move(timed));
       }
      }
     }
     // Contracted afternoon landmark (vou sair à tarde): PT to_f
    // plus a bare afternoon noun, typed distinctly from the
    // demonstrative bare duration so each language keeps its
    // idiomatic realization.
    if(temporal_relation_support&&l==Language::BrazilianPortuguese&&!complement_head&&c.temporal.empty()&&!c.negative&&!c.temporal_interval&&
       !c.existential&&!c.experiencer_construction&&!c.shared_subject&&
       (pos==Pos::VerbTransitive||pos==Pos::VerbIntransitive)){
     for(auto prep:analyze(l,ts,stop,end,Pos::Preposition,budget)){
      if(prep.form->sense!="to_f")continue;
      for(auto nn:analyze(l,ts,prep.end,end,Pos::Noun,budget)){
       if(nn.end!=end||nn.form->features.number!=Number::Singular||concept(nn.form->sense)!="afternoon")continue;
       if(!mapping(l,nn.form->sense))continue;
       auto timed=c;timed.temporal_relation="at_afternoon";
       timed.temporal_interval=NounPhrase{nn.form->sense,"","",nn.form->features};
       store(std::move(timed));
      }
     }
    }
    // Frequency phrases: an occurrence quantity, optionally followed
    // by a per-unit time phrase. Both constituents keep their surface
    // order as typed event adjuncts; negation keeps abstaining.
    if(temporal_relation_support&&!complement_head&&c.temporal.empty()&&!c.negative&&!c.temporal_interval&&
       c.temporal_relation.empty()&&!c.existential&&!c.experiencer_construction&&!c.shared_subject&&
       (pos==Pos::VerbTransitive||pos==Pos::VerbIntransitive)){
     static const std::set<std::string> time_units={"year","month","week","day","hour","minute","winter","summer","spring","autumn","afternoon","morning"};
     for(auto np:nominal(l,ts,stop,end,budget,false,diagnostics)){
      if(np.np.possessor||np.np.coordinate||concept(np.np.noun)!="occurrence")continue;
      const auto& det=np.np.determiner;
      if(det!="indef"&&det!="cardinal"&&det.rfind("number_",0)!=0)continue;
      if(np.end==end){
       auto timed=c;timed.event_adjuncts.push_back({"frequency","times",np.np});store(std::move(timed));
       continue;
      }
      for(auto pr:analyze(l,ts,np.end,end,Pos::Preposition,budget)){
       if(pr.form->sense!="per_frequency")continue;
       for(auto unit:nominal(l,ts,pr.end,end,budget,false,diagnostics)){
        if(unit.end!=end||unit.np.possessor||unit.np.coordinate||!time_units.count(concept(unit.np.noun)))continue;
        const auto& udet=unit.np.determiner;
        if(udet!="def"&&udet!="indef"&&udet!="cardinal"&&udet.rfind("number_",0)!=0)continue;
        auto timed=c;
        timed.event_adjuncts.push_back({"frequency","times",np.np});
        timed.event_adjuncts.push_back({"frequency_per","per",unit.np});
        store(std::move(timed));
       }
       // Bare singular time units are idiomatic after per_frequency
       // (por semana, por dia) but nominal() rejects bare count nouns
       // generally. Admit the bare form only in this typed slot.
       for(auto nn:analyze(l,ts,pr.end,end,Pos::Noun,budget)){
        if(nn.end!=end||nn.form->features.number!=Number::Singular||!time_units.count(concept(nn.form->sense)))continue;
        if(!mapping(l,nn.form->sense))continue;
        auto timed=c;
        timed.event_adjuncts.push_back({"frequency","times",np.np});
        timed.event_adjuncts.push_back({"frequency_per","per",NounPhrase{nn.form->sense,"","",nn.form->features}});
        store(std::move(timed));
       }
      }
     }
    }
   }
  };
  struct ClauseStart{std::string temporal;std::size_t next;std::optional<NounPhrase> location;std::optional<TemporalMatch> landmark{};bool please=false;std::optional<NounPhrase> temporal_pp;};
  std::vector<ClauseStart> starts{{"",begin,std::nullopt}};
  for(auto a:analyze(l,ts,begin,end,Pos::Adverb,budget)){
   if(degree(a.form->sense)||medial_operator(a.form->sense)||scoped_adverb(a.form->sense))continue;
   bool comma=extended&&a.end<end&&ts[a.end].surface==",";
   starts.push_back({a.form->sense,a.end+(comma?1:0),std::nullopt});
   // Stacked fronted temporal (hoy a la tarde / hoje pela tarde):
   // a temporal PP after the fronted adverb, kept as one start.
   if(a.form->sense=="today"&&!comma)
    for(auto pr:analyze(l,ts,a.end,end,Pos::Preposition,budget))
     if(pr.form->sense=="to"||pr.form->sense=="agent_f"){
      bool found=false;
      for(auto np:nominal(l,ts,pr.end,end,budget,false,diagnostics,false))
       if(concept(np.np.noun)=="afternoon"){starts.push_back({a.form->sense,np.end,std::nullopt,std::nullopt,false,np.np});found=true;}
      if(!found)
       for(auto n:analyze(l,ts,pr.end,end,Pos::Noun,budget))
        if(concept(n.form->sense)=="afternoon"&&mapping(l,n.form->sense))
         starts.push_back({a.form->sense,n.end,std::nullopt,std::nullopt,false,NounPhrase{n.form->sense,"","",n.form->features}});
     }
  }
  if(fronted_location_support&&!question&&!inherited&&!complement_head&&required_mood==Tense::None){
   for(auto pr:analyze(l,ts,begin,end,Pos::Preposition,budget)){
    const auto& key=pr.form->sense;
    if(key!="in"&&key!="in_m"&&key!="in_f"&&key!="in_mp"&&key!="in_fp"&&!(demonstrative_composition_support&&l==Language::BrazilianPortuguese&&fused_demo_for(key,"in")))continue;
    for(auto place:path_nominal(l,ts,pr.end,end,budget,key,diagnostics)){
     const auto& det=place.np.determiner;
     if(place.end>=end||place.np.possessor||
        (!det.empty()&&det!="def"&&det!="indef"&&!(demonstrative_composition_support&&demonstrative_determiner(det))))continue;
     starts.push_back({"",place.end+(ts[place.end].surface==","?1:0),std::move(place.np)});
    }
   }
  }
  // Discourse-initial por favor (por favor, no haga ruido):
  // optional comma, then the clause proper starts.
  if(begin+1<end&&ts[begin].key=="por"&&ts[begin+1].key=="favor"){
   std::size_t nx=begin+2;
   if(nx<end&&ts[nx].surface==",")++nx;
   starts.push_back({"",nx,std::nullopt,std::nullopt,true});
  }
  if(temporal_relation_support&&!question&&!inherited&&!complement_head&&required_mood==Tense::None){
   for(auto m:temporal_phrases(l,ts,begin,end,budget,diagnostics)){
    if(m.end<end&&ts[m.end].surface==",")starts.push_back({"",m.end+1,std::nullopt,std::move(m)});
   }
  }
  for(const auto& st:starts){
   if(inherited&&!st.temporal.empty())continue;
   auto add=[&](Clause c,Pos p,std::size_t stop){
    if(st.landmark){
     observe("add_landmark_guard");
      if(c.temporal_interval||!c.temporal.empty())return;
     c.temporal_relation=st.landmark->relation;c.temporal_interval=st.landmark->landmark;c.fronted_interval=true;
    }
    add_candidate(std::move(c),p,stop,st.location?&*st.location:nullptr);
   };
   // Existential clauses have a pivot argument, not a grammatical
   // subject. The finite auxiliary remains impersonal singular even
   // when the pivot is plural. Definites and possessor/coordinate
   // attachments are not inferred, nor is a missing pivot.
   if(!object_gap&&!inherited&&!complement_head&&required_mood==Tense::None&&!frequency(st.temporal)){
    std::vector<std::pair<bool,std::size_t>> neg{{false,st.next}};
    for(auto n:analyze(l,ts,st.next,end,Pos::Negation,budget))neg.emplace_back(true,n.end);
    for(auto n:neg)for(auto v:analyze(l,ts,n.second,end,Pos::Auxiliary,budget)){
     if(v.form->sense!="existential")continue;
     auto pivots=nominal(l,ts,v.end,end,budget,true,diagnostics,false);
     if(indefinite_pronoun_support)for(auto q:analyze(l,ts,v.end,end,Pos::Pronoun,budget)){
      if(!indefinite_pronoun(q.form->sense)||q.form->sense=="indef_everything")continue;
      pivots.push_back({NounPhrase{q.form->sense,"","",q.form->features},q.end});
     }
     for(auto np:pivots){
      static const std::set<std::string> allowed={"","indef","many","few","several","some","cardinal","negative_indef"};
      if((!allowed.count(np.np.determiner)&&np.np.determiner.rfind("number_",0)!=0&&np.np.determiner!="other"&&np.np.determiner!="quantity_more"&&np.np.determiner!="quantity_less")||np.np.possessor||np.np.coordinate)continue;
      Clause x;x.existential=true;x.predicate="existential";x.verb_features=v.form->features;
      x.negative=n.first;x.temporal=st.temporal;x.has_object=true;x.object=np.np;
      x.fronted_temporal=extended&&!st.temporal.empty()&&st.next>begin&&ts[st.next-1].surface==",";
      add(x,Pos::Auxiliary,np.end);
     }
     // Spanish impersonal obligation: hay que plus a controlled
     // infinitive (hay que aprender inglés). The existential aux
     // keeps its generic implicit subject; the infinitive clause
     // is stored as the object infinitive for evaluative transfer.
     if(l==Language::Spanish&&!n.first&&v.form->features.tense==Tense::Present)
      for(auto cj:analyze(l,ts,v.end,end,Pos::Conjunction,budget))
       if(cj.form->sense=="that"){
        Clause x;x.existential=true;x.predicate="existential";x.verb_features=v.form->features;
        x.temporal=st.temporal;x.subject="implicit3";x.subject_features.person=Person::Third;x.subject_features.number=Number::Singular;x.implicit_subject=true;
        auto subs=parse_research(l,ts,cj.end,end,budget,false,diagnostics,false,Tense::None,&x,false,nullptr,false,true);
        if(subs.size()!=1)continue;
        const auto& sub=subs.begin()->second;
        if(!sub.first.controlled_infinitive||!sub.first.shared_subject)continue;
        x.object_infinitive=std::make_shared<const RelativeClause>(RelativeClause{sub.first,sub.second,false,true});
        add(x,Pos::Auxiliary,end);
       }
    }
   }
   // Spanish accidental se+me with a transitive break verb and an
   // overt postverbal theme (se me rompió el cristal): the theme
   // controls agreement and is the shared subject in transfer.
   if(!object_gap&&!inherited&&l==Language::Spanish&&!complement_head&&st.temporal.empty())
    for(auto se:analyze(l,ts,st.next,end,Pos::Clitic,budget))
     if(se.form->sense=="refl_3")
      for(auto me:analyze(l,ts,se.end,end,Pos::Clitic,budget))
       if(me.form->sense=="me")
        for(auto v:analyze(l,ts,me.end,end,Pos::VerbTransitive,budget))
         if(concept(v.form->sense)=="break"&&admits_mood(v.form->features.tense,required_mood)){
          auto bm=mapping(l,v.form->sense);if(!bm)continue;
          for(auto np:nominal(l,ts,v.end,end,budget,false,diagnostics,true)){
           if(np.end!=end||v.form->features.number!=np.np.source_features.number||np.np.coordinate||np.np.possessor&&np.np.genitive_relation!="lexical_de")continue;
           if(!allows_object(l,v.form->sense,*bm,np.np.noun))continue;
           Clause x;x.nominal_subject=true;x.subject_np=np.np;x.subject_features=np.np.source_features;x.subject_features.person=Person::Third;
           x.predicate=v.form->sense;x.verb_features=v.form->features;x.accidental_me="me";x.temporal=st.temporal;
           add(x,Pos::VerbTransitive,np.end);
          }
         }
   // Spanish gustar: experiencer is a dative clitic, not the grammatical
   // subject. The overt theme controls the finite verb. Preserve both
   // roles in the shared representation; no person or gender guessing.
   if(!object_gap&&!inherited&&l==Language::Spanish&&!complement_head){
    std::vector<std::pair<bool,std::size_t>> ng{{false,st.next}};
    for(auto n:analyze(l,ts,st.next,end,Pos::Negation,budget))ng.emplace_back(true,n.end);
    for(auto n:ng)for(auto cl:analyze(l,ts,n.second,end,Pos::Clitic,budget)){
     auto k=cl.form->sense;if(k!="me"&&k!="us"&&k!="object_you")continue;
     std::string exp_subject=k=="me"?"i":k=="us"?"we":"you";
     Person exp_person=k=="object_you"?Person::Second:Person::First;
     Number exp_number=k=="us"?Number::Plural:Number::Singular;
     for(auto v:analyze(l,ts,cl.end,end,Pos::VerbTransitive,budget)){
      if(concept(v.form->sense)!="like"||v.form->features.person!=Person::Third||!admits_mood(v.form->features.tense,required_mood))continue;
      auto m=mapping(l,v.form->sense);if(!m)continue;
      // The infinitival proposition is the singular theme of gustar,
      // controlled by the first-person experiencer. Never infer an
      // independent embedded subject or treat an infinitive as a noun.
      if(activity_complement_support&&!controlled_infinitive&&st.temporal.empty()&&
         v.form->features.number==Number::Singular&&v.end<end){
       Clause x;x.experiencer_construction=true;x.subject=exp_subject;
       x.subject_features.person=exp_person;x.subject_features.number=exp_number;
       x.predicate=v.form->sense;x.verb_features=v.form->features;x.negative=n.first;
       for(const auto& e:parse_research(l,ts,v.end,end,budget,false,diagnostics,false,Tense::None,&x,false,nullptr,false,true)){
        auto a=x;a.activity_complement=std::make_shared<const RelativeClause>(RelativeClause{e.second.first,e.second.second,false,false});
        add(a,Pos::VerbTransitive,end);
       }
      }
      for(auto np:nominal(l,ts,v.end,end,budget,false,diagnostics)){
       if(v.form->features.number!=np.np.source_features.number||!m->objects.count(concept(np.np.noun)))continue;
       Clause c;c.experiencer_construction=true;c.subject=exp_subject;
       c.subject_features.person=exp_person;c.subject_features.number=exp_number;
       c.predicate=v.form->sense;c.verb_features=v.form->features;c.negative=n.first;c.temporal=st.temporal;
       c.fronted_temporal=extended&&!st.temporal.empty()&&st.next>begin&&ts[st.next-1].surface==",";
       c.has_object=true;c.object=np.np;add(c,Pos::VerbTransitive,np.end);
      }
     }
    }
   }
   // Explicit postverbal subject is not an impersonal pivot or a
   // missing direct object. Preserve order and full finite agreement.
   // Only independently aligned intransitive predicates participate.
   if(postposed_subject_support&&!inherited&&!object_gap&&!question&&!complement_head&&
      required_mood==Tense::None&&!st.location&&!st.landmark){
    static const std::set<std::string> predicates={"exist","arrive","leave","return","die"};
    std::vector<std::pair<bool,std::size_t>> neg{{false,st.next}};
    for(auto n:analyze(l,ts,st.next,end,Pos::Negation,budget))neg.emplace_back(true,n.end);
    for(auto n:neg)for(auto v:analyze(l,ts,n.second,end,Pos::VerbIntransitive,budget)){
     auto verb=concept(v.form->sense);const auto& vf=v.form->features;
     if(!predicates.count(verb)||!mapping(l,v.form->sense)||vf.person!=Person::Third||
        !admits_mood(vf.tense,Tense::None)||nonfinite(vf.tense))continue;
     for(auto np:nominal(l,ts,v.end,end,budget,true,diagnostics)){
      if(np.np.coordinate||has_scoped_noun(l,np.np)||vf.number!=np.np.source_features.number)continue;
      if(verb!="exist"){
       auto noun=concept(np.np.noun);
       bool vehicle=verb!="die"&&(noun=="train"||noun=="bus"||noun=="airplane"||noun=="car");
       bool animate=human_object(l,np.np.noun)||noun=="dog"||noun=="cat";
       if(!vehicle&&!animate)continue;
       if(np.np.determiner.empty()&&vf.number!=Number::Plural)continue;
      }
      Clause c;c.nominal_subject=true;c.postposed_subject=true;c.subject_np=np.np;
      c.subject_features=np.np.source_features;c.subject_features.person=Person::Third;
      c.predicate=v.form->sense;c.verb_features=vf;c.negative=n.first;c.temporal=st.temporal;
      c.fronted_temporal=extended&&!st.temporal.empty()&&st.next>begin&&ts[st.next-1].surface==",";
      add(c,Pos::VerbIntransitive,np.end);
      if(path_support&&(verb=="arrive"||verb=="leave"||verb=="return")){
       for(auto pr:analyze(l,ts,np.end,end,Pos::Preposition,budget)){
        auto k=pr.form->sense;
        bool dest=k=="to"||k=="to_m"||(l==Language::BrazilianPortuguese&&(k=="to_f"||k=="to_mp"||k=="to_fp"||k=="destination"||(demonstrative_composition_support&&fused_demo_for(k,"to"))));
        bool origin=k=="de"||k=="de_m"||(l==Language::BrazilianPortuguese&&(k=="de_f"||k=="de_mp"||k=="de_fp"||(demonstrative_composition_support&&fused_demo_for(k,"de"))));
        if((dest&&(verb=="leave"||(verb=="arrive"&&k=="destination")))||(!dest&&!origin))continue;
        for(auto place:path_nominal(l,ts,pr.end,end,budget,k,diagnostics)){
         auto path=c;path.path_role=dest?"destination":"origin";path.path_place=place.np;
         add(path,Pos::VerbIntransitive,place.end);
        }
       }
      }
     }
    }
   }
   std::vector<SubjectMatch> subjects;
   if(inherited){
    Clause c;c.subject=inherited->subject;c.subject_features=inherited->subject_features;
    c.nominal_subject=inherited->nominal_subject;c.subject_np=inherited->subject_np;c.implicit_subject=inherited->implicit_subject;
    c.shared_subject=true;subjects.push_back({std::move(c),st.next});
   }else{
   for(auto p:analyze(l,ts,st.next,end,Pos::Pronoun,budget)){
    Clause c;c.subject=p.form->sense;c.subject_features=p.form->features;c.temporal=st.temporal;subjects.push_back({c,p.end});
   }
   for(auto name:analyze(l,ts,st.next,end,Pos::ProperPerson,budget)){
    if(!mapping(l,name.form->sense))continue;
    Clause c;c.nominal_subject=true;c.subject_features=name.form->features;
    c.subject_features.person=Person::Third;c.temporal=st.temporal;
    c.subject_np=NounPhrase{name.form->sense,"","",name.form->features};
    c.subject_np.proper_person=true;subjects.push_back({std::move(c),name.end});
   }
   auto nominal_subjects=nominal(l,ts,st.next,end,budget,false,diagnostics);
   auto coordinated_subjects=coordinated_nominal(l,ts,st.next,end,budget,diagnostics);
   nominal_subjects.insert(nominal_subjects.end(),coordinated_subjects.begin(),coordinated_subjects.end());
   for(auto& np:nominal_subjects){
    Clause c;c.nominal_subject=true;c.subject_np=np.np;c.subject_features=np.np.source_features;c.subject_features.person=Person::Third;c.temporal=st.temporal;
    if(np.np.coordinate){
     c.subject_features.number=Number::Plural;
     c.subject_features.gender=c.subject_features.gender==Gender::Feminine&&np.np.coordinate->source_features.gender==Gender::Feminine?Gender::Feminine:Gender::Masculine;
    }
    subjects.push_back({c,np.end});
   }
   // Coordinated personal pronouns (él y yo / eu e ele) form one
   // plural subject; person is computed from the conjuncts and both
   // pronouns are preserved in generation.
   std::vector<Match> coord_firsts=analyze(l,ts,st.next,end,Pos::Pronoun,budget);
   // Unaccented clause-initial El for él in coordinated subjects
   // (El y yo): parse-side only; generation uses canonical él.
   if(l==Language::Spanish&&st.next<end&&ts[st.next].key=="el"){
    auto it=analysis.find({l,"él"});
    if(it!=analysis.end())for(auto k:it->second){const auto& f=forms[k];if(f.pos==Pos::Pronoun&&f.sense=="he"){coord_firsts.push_back({&f,st.next+1});break;}}
   }
   for(auto p1:coord_firsts){
    auto personal_id=[&](const std::string& id){return id=="he"||id=="she"||id=="they_m"||id=="they_f"||id=="i"||id=="we";};
    if(!personal_id(p1.form->sense))continue;
    for(auto cj:analyze(l,ts,p1.end,end,Pos::Conjunction,budget))
     if(cj.form->sense=="and")
      for(auto p2:analyze(l,ts,cj.end,end,Pos::Pronoun,budget))
       if(personal_id(p2.form->sense)){
        Clause c;c.nominal_subject=true;c.temporal=st.temporal;
        c.subject_np=NounPhrase{p1.form->sense,"","",p1.form->features};
        c.subject_np.coordinate=std::make_shared<const NounPhrase>(NounPhrase{p2.form->sense,"","",p2.form->features});
        c.subject_features=p1.form->features;c.subject_features.number=Number::Plural;
        c.subject_features.person=p1.form->features.person==Person::First||p2.form->features.person==Person::First?Person::First:Person::Third;
        c.subject_features.gender=p1.form->features.gender==Gender::Feminine&&p2.form->features.gender==Gender::Feminine?Gender::Feminine:Gender::Masculine;
        subjects.push_back({std::move(c),p2.end});
       }
   }
   // Spanish pro-drop for first-person only; no invented third-person
   // gender or subject. Keep omission in output if target permits it.
   if(l==Language::Spanish||l==Language::BrazilianPortuguese){
    for(auto n:{Number::Singular,Number::Plural}){
     Clause c;c.subject=n==Number::Singular?"i":"we";c.subject_features.person=Person::First;c.subject_features.number=n;c.implicit_subject=true;c.temporal=st.temporal;subjects.push_back({c,st.next});
    }
    if(l==Language::Spanish){Clause c;c.subject="you";c.subject_features.person=Person::Second;c.subject_features.number=Number::Singular;c.implicit_subject=true;c.temporal=st.temporal;subjects.push_back({c,st.next});}
    if(l==Language::Spanish){Clause c;c.subject="you_pl";c.subject_features.person=Person::Second;c.subject_features.number=Number::Plural;c.implicit_subject=true;c.temporal=st.temporal;subjects.push_back({c,st.next});}
    if(l==Language::BrazilianPortuguese){Clause c;c.subject="you";c.subject_features.person=Person::Second;c.subject_features.number=Number::Singular;c.implicit_subject=true;c.temporal=st.temporal;subjects.push_back({c,st.next});}
    if(implicit_third_support&&!complement_head&&(required_mood==Tense::None||(activity_complement_support&&required_mood==Tense::SubjunctivePresent)))for(auto n:{Number::Singular,Number::Plural}){
     Clause c;c.subject="implicit3";c.subject_features.person=Person::Third;c.subject_features.number=n;c.implicit_subject=true;c.temporal=st.temporal;subjects.push_back({c,st.next});
    }
   }
   }
   if(st.please)for(auto& subject:subjects){subject.c.please=true;subject.c.please_fronted=true;}
   if(extended){
    std::vector<SubjectMatch> medial;
    for(const auto& subject:subjects)if(subject.c.temporal.empty())
     for(auto adv:analyze(l,ts,subject.end,end,Pos::Adverb,budget))if(frequency(adv.form->sense)||medial_operator(adv.form->sense)){
      auto x=subject;x.c.temporal=adv.form->sense;x.end=adv.end;medial.push_back(std::move(x));
     }
    subjects.insert(subjects.end(),medial.begin(),medial.end());
   }
   for(auto& subject:subjects){
    if(st.temporal_pp)subject.c.temporal_pp=*st.temporal_pp;
    observe(subject.c.implicit_subject?"implicit_subject_hypothesis":"overt_subject_constituent");
    auto sf=subject.c.subject_features;
    subject.c.fronted_temporal=extended&&!st.temporal.empty()&&st.next>begin&&ts[st.next-1].surface==",";
    std::vector<std::pair<bool,std::size_t>> neg{{false,subject.end}};
    for(auto x:analyze(l,ts,subject.end,end,Pos::Negation,budget))neg.emplace_back(true,x.end);
    for(auto& n:neg){
     // A constrained first-person clitic is permitted only with the
     // explicitly listed transitive perception verb; no antecedent guessing.
     std::vector<std::pair<std::string,std::size_t>> cls{{"",n.second}};
     for(auto x:analyze(l,ts,n.second,end,Pos::Clitic,budget))cls.emplace_back(x.form->sense,x.end);
     for(auto& cl:cls)for(auto p:{Pos::VerbTransitive,Pos::VerbIntransitive,Pos::VerbCopular,Pos::VerbPrepositional,Pos::VerbComplement}){
      if((p==Pos::VerbComplement)!=complement_head)continue;
      std::vector<VerbMatch> finite;
      if(controlled_infinitive){
        observe("controlled_entered");
       if(!inherited||question||complement_head||p==Pos::VerbComplement||
          (p==Pos::VerbCopular&&!activity_complement_support)||!cl.first.empty()||!subject.c.temporal.empty())continue;
       for(auto v:analyze(l,ts,cl.second,end,p,budget)){
        if(v.form->features.tense!=Tense::Infinitive)continue;
        auto logical=sf;logical.tense=Tense::Infinitive;
        finite.push_back({v.form,v.end,logical,""});
       }
       // Progressive controlled complements: finite estar plus a
       // gerund shares the matrix subject with progressive aspect.
       for(auto aux:analyze(l,ts,cl.second,end,Pos::VerbCopular,budget)){observe("controlled_aux_seen");
        if(concept(aux.form->sense)=="be_state"&&aux.form->features.tense==Tense::Infinitive)
         for(auto v:analyze(l,ts,aux.end,end,p,budget))
          if(v.form->features.tense==Tense::Gerund)
           finite.push_back({v.form,v.end,[&]{auto x=sf;x.tense=Tense::Present;return x;}(),"progressive"});
        }
      }else finite=finite_verbs(l,ts,cl.second,end,p,budget);
      if(finite.empty()){reject("no_finite_predicate_for_slot_pos");if(controlled_infinitive)observe("controlled_finite_empty");}
       else if(controlled_infinitive)observe("controlled_finite_nonempty");
      for(auto v:finite){
       auto vf=v.finite_features;
       // Standalone present-subjunctive clauses are admitted only as
       // imperatives. With negation, every second/third-person form
       // qualifies. Without negation, only morphologically distinct
       // imperative persons qualify: third-person (usted/você) and
       // first-person plural hortatives. Second-person affirmative
       // subjunctives and first-person singular subjunctives are not
       // imperatives in either language and keep abstaining, as do
       // second-person affirmative indicatives (homophonous with the
       // tú/você imperative) which never reach this gate.
       bool imperative=!controlled_infinitive&&!complement_head&&!inherited&&!object_gap&&
        required_mood==Tense::None&&!question&&subject.c.implicit_subject&&
        subject.c.temporal.empty()&&st.temporal.empty()&&v.modality.empty()&&
        ((vf.tense==Tense::SubjunctivePresent&&
        (n.first?(sf.person==Person::Second||sf.person==Person::Third)
                :(sf.person==Person::Third||(sf.person==Person::First&&sf.number==Number::Plural))))||
        (vf.tense==Tense::Imperative&&!n.first&&sf.person==Person::Second&&sf.number==Number::Singular));
       if(subject.c.implicit_subject&&!imperative&&sf.person==Person::Second&&
          ((l==Language::BrazilianPortuguese&&subject.c.subject=="you")||
           (l==Language::Spanish&&subject.c.subject=="you_pl"))){
        reject("implicit_second_person_unlicensed");continue;
       }
       if(!controlled_infinitive&&!imperative&&!admits_mood(vf.tense,required_mood)){reject("complement_mood_constraint");continue;}
       if(vf.person!=sf.person||vf.number!=sf.number){if(controlled_infinitive)observe("controlled_agreement_reject");reject("subject_verb_agreement");continue;}
       if(implicit_third_support&&subject.c.implicit_subject){
        bool snow_chain=concept(v.form->sense)=="start"&&v.modality=="progressive";
        if(snow_chain){
         bool ahead=false;
         for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget))if(pr.form->sense=="to")
          for(auto inf:analyze(l,ts,pr.end,end,Pos::VerbIntransitive,budget))if(concept(inf.form->sense)=="snow"&&inf.form->features.tense==Tense::Infinitive&&inf.end==end)ahead=true;
         snow_chain=ahead;
        }
        // First/third singular imperfect and conditional are syncretic
        // in both languages even if a resource lacks one of the cells.
        if(sf.number==Number::Singular&&(sf.person==Person::First||sf.person==Person::Third)&&
           (vf.tense==Tense::Imperfect||vf.tense==Tense::Conditional)&&concept(v.form->sense)!="snow"&&!snow_chain){reject("implicit_subject_person_ambiguity");continue;}
        if(concept(v.form->sense)=="snow"&&subject.c.subject!="implicit3"){reject("weather_subject_person");continue;}
        if(snow_chain&&subject.c.subject!="implicit3"){reject("weather_subject_person");continue;}
        if(subject.c.subject=="implicit3"){
         // Cessative/recent auxiliaries compose with an omitted third-person
         // subject only when negation or a question supplies the mood
         // evidence that distinguishes them from imperative homographs.
         bool cessative_recent_ok=(v.modality=="cessative"||v.modality=="recent")&&(n.first||question);
         if((!v.modality.empty()&&!cessative_recent_ok&&sf.number!=Number::Plural&&concept(v.form->sense)!="snow"&&!snow_chain)||(vf.tense==Tense::SubjunctivePresent&&!imperative&&concept(v.form->sense)!="snow")){reject("implicit_subject_modal_scope");continue;}
         // A question, explicit negation, or attested imperative contrast supplies mood evidence.
         if(vf.tense==Tense::Present&&sf.number==Number::Singular&&!question&&!n.first&&!(cl.first=="refl_3"&&concept(v.form->sense)=="speak_language")){
          auto contrast=indicative_pro_drop.find({l,v.form->sense});
          if(contrast==indicative_pro_drop.end()||contrast->second!=ts[cl.second].key){reject("implicit_subject_mood_ambiguity");continue;}
         }
         if(!question&&!n.first&&!imperative&&!(cl.first=="refl_3"&&concept(v.form->sense)=="speak_language")&&concept(v.form->sense)!="snow"&&imperative_homographs.count({l,ts[cl.second].key})){reject("implicit_subject_mood_ambiguity");continue;}
        }
       }
       auto m=mapping(l,v.form->sense);if(!m||m->source_pos!=p){if(controlled_infinitive)observe("controlled_mapping_reject");reject("missing_directional_predicate");continue;}
       if(complement_head){
        // Negation changes the selected embedded mood only for a listed
        // predicate, with an overt subject and a present matrix.
        bool negative_ok=n.first&&vf.tense==Tense::Present&&!subject.c.implicit_subject&&
                         negative_subjunctive_matrix.count({l,v.form->sense});
        if((n.first&&!negative_ok)||!cl.first.empty()||!v.modality.empty()||question){
         reject("unsupported_matrix_mood_or_clitic");continue;
        }
        if(subject.c.implicit_subject){
         // Imperfect first and third singular are syncretic in both
         // languages even if an incomplete resource omits one reading.
         if((vf.tense==Tense::Imperfect||vf.tense==Tense::Conditional)&&sf.person==Person::First&&sf.number==Number::Singular){reject("matrix_subject_unresolved");continue;}
         bool other_person=false;
         for(auto alt:analyze(l,ts,cl.second,end,p,budget))
          if(alt.end==v.end&&alt.form->sense==v.form->sense&&alt.form->features.person!=sf.person&&
             !nonfinite(alt.form->features.tense))other_person=true;
         if(other_person){reject("matrix_subject_unresolved");continue;}
        }
        Clause c=subject.c;c.predicate=v.form->sense;c.verb_features=vf;c.negative=n.first;
        c.fronted_temporal=extended&&!st.temporal.empty()&&st.next>begin&&ts[st.next-1].surface==",";
        add(c,p,v.end);continue;
       }
       // English generic intransitive frames are evidence for candidate
       // transfer only. Restrict automatically aligned verbs to explicit
       // personal pronouns; avoid unknown noun animacy and inferred subjects.
       if(concept(v.form->sense).rfind("framev_",0)==0||concept(v.form->sense).rfind("framet_",0)==0){
        if(subject.c.implicit_subject){
         if(sf.person!=Person::First||!v.modality.empty()||!cl.first.empty()||
            !v.embedded_clitic.empty()||subject.c.shared_subject||object_gap||location_question||
            controlled_infinitive||v.end!=cl.second+1||
            !automatic_first_person.count({l,v.form->sense,ts[cl.second].key})){
          reject("automatic_implicit_subject_unlicensed");continue;
         }
         observe("certified_automatic_first_person");
        }
        if(concept(v.form->sense).find("rolegraph_")!=std::string::npos&&
           (subject.c.shared_subject||!v.modality.empty()||
            !cl.first.empty()||object_gap||relative_object||object_question||location_question||
            !admits_mood(vf.tense,Tense::None))){
         reject("role_graph_requires_explicit_finite_argument_structure");continue;
        }
        if(concept(v.form->sense).find("rolegraph_")!=std::string::npos&&!subject.c.nominal_subject){
         auto witnessed=speaker_role_frames.find({l,v.form->sense});
         if(witnessed==speaker_role_frames.end()||!witnessed->second.count(subject.c.subject)||
            sf.person!=Person::First){reject("speaker_role_unresolved");continue;}
        }
        if(subject.c.nominal_subject){
         auto witnessed=nominal_subject_frames.find({l,v.form->sense});
         const auto& np=subject.c.subject_np;
         if(witnessed==nominal_subject_frames.end()||!witnessed->second.count(np.noun)||
            np.coordinate||np.proper_person||has_scoped_noun(l,np)){
          reject("automatic_predicate_subject_unresolved");continue;
         }
        }
       }
       if(concept(v.form->sense)=="like"&&(l==Language::Spanish||(sf.person!=Person::First&&subject.c.subject!="you")||subject.c.nominal_subject))continue;
       observe("finite_predicate_with_subject_agreement");
        if(p==Pos::VerbPrepositional)observe("vp_predicate_reached");
       Clause c=subject.c;c.predicate=v.form->sense;c.verb_features=vf;c.negative=n.first;c.clitic=cl.first;c.modality=v.modality;c.imperative=imperative;
       c.controlled_infinitive=controlled_infinitive;
       if(!v.embedded_clitic.empty()&&!cl.first.empty()){reject("multiple_object_clitics");continue;}
       if(!v.embedded_clitic.empty())c.clitic=v.embedded_clitic;
       if(!c.modality.empty()&&concept(c.predicate)=="like")continue;
       if(!c.modality.empty()&&!c.clitic.empty()){
        // Progressive bound reflexives with an overt definite
        // object (te estás lavando las manos): the clitic is
        // bound to the subject and the clause falls through to
        // the ordinary object loop below.
        bool bound_progressive=activity_complement_support&&c.modality=="progressive"&&p==Pos::VerbTransitive&&m->target_pos==Pos::VerbTransitive&&
         !c.shared_subject&&!object_gap&&(concept(c.predicate)=="wash"||concept(c.predicate)=="comb"||concept(c.predicate)=="dress"||concept(c.predicate)=="dry")&&
         ((c.subject=="i"&&c.clitic=="me")||(c.subject=="we"&&c.clitic=="us")||
          (c.subject=="you"&&((l==Language::Spanish&&c.clitic=="refl_2")||(l==Language::BrazilianPortuguese&&c.clitic=="refl_3")))||
          ((c.subject=="he"||c.subject=="she")&&c.clitic=="refl_3")||
          (c.nominal_subject&&c.clitic=="refl_3"&&human_object(l,c.subject_np.noun)));
        if(bound_progressive){
         c.reflexive_object=true;
        }else{
        bool climbing=infinitival_clitic_support&&l==Language::Spanish&&infinitival_control(c.modality);
        if((v.embedded_clitic.empty()&&!climbing)||p!=Pos::VerbTransitive||
           m->target_pos!=Pos::VerbTransitive||(c.implicit_subject&&v.embedded_clitic.empty())||c.shared_subject||object_gap){
         reject("infinitival_object_binding_unresolved");continue;
        }
        c.reflexive_object=bound_reflexive(l,c,c.clitic,c.predicate);
        if(!c.reflexive_object&&!nonreflexive_clitic(c.clitic,c,p)){reject("infinitival_object_binding_unresolved");continue;}
        c.infinitival_clitic=true;add(c,p,v.end);continue;
        }
       }
       // Controlled infinitive objects: desire/hate/love predicates take
        // a same-subject infinitive clause directly (odio estar
        // esperando, quiero aprender). The embedded clause must
        // resolve uniquely as controlled.
        if(activity_complement_support&&!controlled_infinitive&&c.modality.empty()&&
           !inherited&&!object_gap&&cl.first.empty()&&p==Pos::VerbTransitive&&
           (concept(c.predicate)=="hate"||concept(c.predicate)=="love")){
         for(auto& e:parse_research(l,ts,v.end,end,budget,false,diagnostics,false,Tense::None,&c,false,nullptr,false,true)){
          if(!e.second.first.controlled_infinitive||!e.second.first.shared_subject||e.second.first.has_object)continue;
          auto a=c;a.activity_complement=std::make_shared<const RelativeClause>(RelativeClause{e.second.first,e.second.second,false,false});
          add(a,p,end);
         }
        }
        if(concept(c.predicate)=="like"){
        if(inherited||object_gap||!cl.first.empty())continue;c.experiencer_construction=true;
        // Portuguese gostar selects de plus a subject-controlled
        // activity. The argument stays a proposition in transfer.
        if(activity_complement_support&&l==Language::BrazilianPortuguese&&
           !controlled_infinitive&&c.modality.empty()&&c.temporal.empty()&&p==Pos::VerbPrepositional)
         for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget)){
          if(pr.form->sense!="de"||pr.end>=end)continue;
          for(const auto& e:parse_research(l,ts,pr.end,end,budget,false,diagnostics,false,Tense::None,&c,false,nullptr,false,true)){
           auto a=c;a.activity_complement=std::make_shared<const RelativeClause>(RelativeClause{e.second.first,e.second.second,false,false});
           add(a,p,end);
          }
         }
       }
       // Need predicates take a same-subject infinitive directly
        // in Spanish (necesitas traer) and bare or de-governed in
        // Portuguese (precisa trazer / precisa de trazer).
        if(concept(c.predicate)=="need"&&activity_complement_support&&!controlled_infinitive&&!inherited&&!object_gap&&cl.first.empty()&&c.modality.empty()){
         std::vector<std::size_t> starts{v.end};
         if(l==Language::BrazilianPortuguese)
          for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget))if(pr.form->sense=="de")starts.push_back(pr.end);
         for(auto start:starts)
          for(auto& e:parse_research(l,ts,start,end,budget,false,diagnostics,false,Tense::None,&c,false,nullptr,false,true)){
           if(!e.second.first.controlled_infinitive||!e.second.first.shared_subject)continue;
           auto a=c;a.activity_complement=std::make_shared<const RelativeClause>(RelativeClause{e.second.first,e.second.second,false,false});
           add(a,p,end);
          }
        }
        // A typed interrogative object gap is not a missing argument.
       // An unspecified third person might instead be the wh subject.
       if(relative_object){
        if(p!=Pos::VerbTransitive||m->target_pos!=Pos::VerbTransitive||c.implicit_subject||
           c.shared_subject||c.experiencer_construction||!c.clitic.empty()||!c.modality.empty())continue;
        if(!allows_object(l,c.predicate,*m,relative_object->noun)){
         reject("relative_object_argument_constraint");continue;
        }
        add(c,p,v.end);continue;
       }
       if(object_question&&p==Pos::VerbTransitive){
        if(!question||m->target_pos!=Pos::VerbTransitive||
           c.experiencer_construction||c.subject=="implicit3"||!cl.first.empty()||!(c.modality.empty()||c.modality=="progressive"))continue;
        if(concept(c.predicate).rfind("framet_udctx_",0)==0){reject("contextual_object_gap_unresolved");continue;}
        if(m->objects.empty()&&argument_classes.find({l,c.predicate})==argument_classes.end())continue;
        c.interrogative="what_object";add(c,p,v.end);continue;
       }
       // The reflexive object is bound to the explicit singular subject.
       // Do not infer a third-person antecedent, reciprocal, middle or
       // impersonal reading, or drop another object argument.
       if(p==Pos::VerbTransitive&&c.modality.empty()&&bound_reflexive(l,c,cl.first,c.predicate)){
        Clause x=c;x.reflexive_object=true;add(x,p,v.end);continue;
       }
       if(reflexive_support&&l==Language::BrazilianPortuguese&&p==Pos::VerbTransitive&&cl.first.empty()&&!n.first&&c.modality.empty()&&!frequency(c.temporal)&&v.end<end&&ts[v.end].surface=="-"){
        for(auto attached:analyze(l,ts,v.end+1,end,Pos::Clitic,budget)){
         if(attached.end!=v.end+2)continue;
         auto clitic=attached.form->sense;
         bool bound=bound_reflexive(l,c,clitic,c.predicate);
         // Nonreflexive first-person objects are already independently
         // licensed in the proclitic grammar. Attachment changes only
         // surface position, not grammatical role or predicate valency.
         if(!bound&&(c.implicit_subject||!nonreflexive_clitic(clitic,c,p)))continue;
         Clause x=c;x.clitic=clitic;x.reflexive_object=bound;add(x,p,attached.end);
        }
       }
       if(!cl.first.empty()&&!c.reflexive_object){
        // Dative me/us with a speech theme (me explica isso):
         // the clitic is the addressee, the overt theme is the object.
         if((cl.first=="me"||cl.first=="us")&&concept(c.predicate)=="explain"&&p==Pos::VerbTransitive&&c.subject_features.person!=Person::First&&!c.implicit_subject&&!c.shared_subject){
          for(auto np:nominal(l,ts,v.end,end,budget,true,diagnostics,true,false,true))
           if(np.end==end&&allows_object(l,c.predicate,*m,np.np.noun)){
            Clause x=c;x.has_object=true;x.object=np.np;add(x,p,np.end);
           }
          for(auto q:analyze(l,ts,v.end,end,Pos::Pronoun,budget))
           if(q.end==end&&(deictic_pronoun(q.form->sense)||indefinite_pronoun(q.form->sense))){
            Clause x=c;x.has_object=true;x.object=NounPhrase{q.form->sense,"","",q.form->features};add(x,p,q.end);
           }
         }
         // Impersonal se with a generic third-person subject and a
         // named-language object (se habla portugués): the clitic
         // is the impersonal marker, not a reflexive argument.
         if(cl.first=="refl_3"&&c.subject=="implicit3"&&concept(c.predicate)=="speak_language"&&p==Pos::VerbTransitive&&c.modality.empty())
          for(auto np:nominal(l,ts,v.end,end,budget,true,diagnostics,true,false,true))
           if(np.end==end&&named_language(np.np.noun)&&!np.np.coordinate){
            Clause x=c;x.has_object=true;x.object=np.np;add(x,p,np.end);
           }
         // A third-person accusative must be bound to the unique
        // explicitly licensed discourse object. It is not a guessed
        // translation of the source grammatical gender.
        // Aspectual (telic) reflexive with an overt lexical object
         // under ingestion predicates (me comí una manzana): the
         // clitic is bound to the subject but is not the object;
         // Portuguese drops it in generation.
         bool aspectual=(activity_complement_support&&p==Pos::VerbTransitive&&(concept(c.predicate)=="eat"||concept(c.predicate)=="drink")&&c.modality.empty()&&!c.shared_subject&&!c.passive&&
          ((c.subject=="i"&&cl.first=="me")||(c.subject=="we"&&cl.first=="us")||
           (c.subject=="you"&&l==Language::Spanish&&(cl.first=="refl_2"||cl.first=="object_you"))||
           ((c.subject=="he"||c.subject=="she")&&cl.first=="refl_3")||
           (c.nominal_subject&&cl.first=="refl_3"&&human_object(l,c.subject_np.noun))));
         if(aspectual){
          for(auto np:nominal(l,ts,v.end,end,budget,true,diagnostics,true,false,true))
           if(np.end==end&&allows_object(l,c.predicate,*m,np.np.noun)&&!np.np.coordinate){
            Clause x=c;x.aspectual_clitic=true;x.has_object=true;x.object=np.np;add(x,p,np.end);
           }
         }else if(discourse_clitic_support&&discourse_object&&p==Pos::VerbTransitive&&m->target_pos==Pos::VerbTransitive&&
           cl.first==accusative_identity(discourse_object->source_features)&&!c.implicit_subject&&!c.shared_subject&&
           !question&&!object_gap&&!location_question&&!complement_head&&c.modality.empty()&&c.temporal.empty()&&
           !personal_a(l,c.predicate,discourse_object->noun)&&allows_object(l,c.predicate,*m,discourse_object->noun)){
         auto x=c;x.clitic_antecedent=*discourse_object;add(x,p,v.end);
        }else if(nonreflexive_clitic(cl.first,c,p))add(c,p,v.end);
        else reject("unsupported_or_reflexive_clitic");
        continue;
       }
       if(p==Pos::VerbIntransitive){
        auto verb=concept(c.predicate);
        add(c,p,v.end);
        if(path_support){
         const std::set<std::string> destination_verbs={"go_path","arrive","return","travel"};
         const std::set<std::string> origin_verbs={"leave","return","arrive"};
         for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget)){
          auto k=pr.form->sense;
          bool destination=(k=="to"||k=="to_m"||(l==Language::BrazilianPortuguese&&(k=="to_f"||k=="to_mp"||k=="to_fp"||k=="destination"||(demonstrative_composition_support&&fused_demo_for(k,"to")))));
          bool origin=(k=="de"||k=="de_m"||(l==Language::BrazilianPortuguese&&(k=="de_f"||k=="de_mp"||k=="de_fp"||(demonstrative_composition_support&&fused_demo_for(k,"de")))));
          if(destination&&(!destination_verbs.count(verb)||(verb=="arrive"&&k=="destination")))continue;
          if(origin&&!origin_verbs.count(verb))continue;
          if(!destination&&!origin)continue;
          for(auto np:path_nominal(l,ts,pr.end,end,budget,k,diagnostics)){
           Clause path=c;path.path_role=destination?"destination":"origin";path.path_place=np.np;
           add(path,p,np.end);
          }
          }
          // Medial temporal adjunct before the path PP (llegó tarde
          // a la escuela): the adverb keeps its position before the
          // destination in both languages.
          if(c.temporal.empty())for(auto adv:analyze(l,ts,v.end,end,Pos::Adverb,budget)){
           if(!temporal_adjunct(adv.form->sense)||!adjunct_frame(adv.form->sense,c.predicate,p))continue;
           if(adv.form->sense=="time_recently"&&c.verb_features.tense!=Tense::Past&&c.verb_features.tense!=Tense::Imperfect)continue;
           for(auto pr:analyze(l,ts,adv.end,end,Pos::Preposition,budget)){
            auto k=pr.form->sense;
            bool destination=(k=="to"||k=="to_m"||(l==Language::BrazilianPortuguese&&(k=="to_f"||k=="to_mp"||k=="to_fp"||k=="destination"||(demonstrative_composition_support&&fused_demo_for(k,"to")))));
            bool origin=(k=="de"||k=="de_m"||(l==Language::BrazilianPortuguese&&(k=="de_f"||k=="de_mp"||k=="de_fp"||(demonstrative_composition_support&&fused_demo_for(k,"de")))));
            if(destination&&(!destination_verbs.count(verb)||(verb=="arrive"&&k=="destination")))continue;
            if(origin&&!origin_verbs.count(verb))continue;
            if(!destination&&!origin)continue;
            for(auto np:path_nominal(l,ts,pr.end,end,budget,k,diagnostics)){
             Clause path=c;path.path_role=destination?"destination":"origin";path.path_place=np.np;
             path.temporal=adv.form->sense;path.temporal_before_path=true;
             add(path,p,np.end);
            }
           }
          }
        }
        // Become chain: arrive plus a plus a copular infinitive
        // with a bare predicate nominal (llegue a ser médico).
        if(activity_complement_support&&verb=="arrive"&&!c.activity_complement&&c.modality.empty()&&!c.shared_subject&&!c.has_object)
         for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget))
          if(pr.form->sense=="to"){
           auto subs=parse_research(l,ts,pr.end,end,budget,false,diagnostics,false,Tense::None,&c,false,nullptr,false,true);
           if(subs.size()!=1)continue;
           auto rel=subs.begin()->second;
           if(!rel.first.controlled_infinitive||!rel.first.shared_subject||concept(rel.first.predicate)!="be_identity"||!rel.first.has_nominal_complement)continue;
           auto composed=c;composed.activity_complement=std::make_shared<const RelativeClause>(RelativeClause{rel.first,rel.second,false,false});
           add(composed,p,end);
          }
        const std::set<std::string> locative_verbs={"live","work","sleep","study","walk","run","swim","sing","dance"};
        const std::set<std::string> place_nouns={"house","room","city","school","hospital","country","park","university","restaurant","hotel","library","garden","store"};
        if(locative_verbs.count(concept(c.predicate)))for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget)){
         auto key=pr.form->sense;std::vector<NPMatch> nps;
         if(key=="in"){
          nps=nominal(l,ts,pr.end,end,budget,false,diagnostics);
          if(l==Language::BrazilianPortuguese)nps.erase(std::remove_if(nps.begin(),nps.end(),[&](const auto& np){return np.np.determiner=="def"||(demonstrative_composition_support&&requires_demonstrative_fusion("in",np.np.determiner));}),nps.end());
         }else if(l==Language::BrazilianPortuguese&&(key=="in_m"||key=="in_f"||key=="in_mp"||key=="in_fp"||(demonstrative_composition_support&&fused_demo_for(key,"in")))){
          nps=contracted_nominal(l,ts,pr.end,end,budget,key);
         }
         if(key=="in"||key=="in_m"||key=="in_f"){
          auto geographical=geographical_nominal(l,ts,pr.end,end,budget,key);
          nps.insert(nps.end(),geographical.begin(),geographical.end());
         }
         for(auto& np:nps)if(np.np.proper_place||place_nouns.count(concept(np.np.noun))||(path_support&&path_place_allowed(np.np.noun))){
          Clause loc=c;loc.has_location=true;loc.location=np.np;add(loc,p,np.end);
         }
        }
        continue;
       }
       if(p==Pos::VerbCopular){
        bool perfect_copula=c.modality=="perfect"&&perfect_copular.count({l,c.predicate})&&
          (vf.tense==Tense::Imperfect||vf.tense==Tense::Conditional)&&
          !c.implicit_subject&&!c.shared_subject&&c.clitic.empty();
        if(c.modality=="perfect"&&!perfect_copula){reject("perfect_copular_scope_unresolved");continue;}
        // Deictic place is a locative complement of estar, not an
        // optional adjective or a statement with a missing predicate.
        // First-person finite inflection identifies the discourse
        // participant without a gender guess. Reject syncretic forms,
        // including another tense/person/verb identity at this span.
        bool inflected_locative=false;
        if(inflected_locative_subject_support&&c.implicit_subject&&sf.person==Person::First&&
           c.modality.empty()&&c.clitic.empty()&&!c.shared_subject&&!controlled_infinitive&&
           (vf.tense==Tense::Present||vf.tense==Tense::Past||vf.tense==Tense::Future)&&
           v.end==cl.second+1&&!imperative_homographs.count({l,ts[cl.second].key})){
         inflected_locative=true;
         // An auxiliary token alone is not an alternative predicate.
         // Its governed nonfinite complement must actually be present.
         for(auto pp:{Pos::VerbCopular,Pos::VerbIntransitive,Pos::VerbTransitive,Pos::VerbPrepositional,Pos::VerbComplement})
          for(auto alt:finite_verbs(l,ts,cl.second,end,pp,budget))
           if(alt.end==v.end&&(pp!=p||alt.form->sense!=v.form->sense||
              alt.finite_features.person!=vf.person||alt.finite_features.number!=vf.number||
              alt.finite_features.tense!=vf.tense))inflected_locative=false;
        }
        if(concept(c.predicate)=="be_state"&&(c.modality.empty()||perfect_copula)&&(!c.implicit_subject||inflected_locative)){
         if(deictic_place(c.temporal))add(c,p,v.end);
         else if(c.temporal.empty()||phase_operator(c.temporal))for(auto adv:analyze(l,ts,v.end,end,Pos::Adverb,budget))
          if(deictic_place(adv.form->sense)){auto loc=c;if(c.temporal.empty())loc.temporal=adv.form->sense;else loc.trailing_place=adv.form->sense;add(loc,p,adv.end);}
        }
        // A where-question binds the locative complement. Keep this
        // gap distinct from ordinary incomplete copular clauses.
        if(location_question&&question&&(concept(c.predicate)=="be_state"||(concept(c.predicate)=="be_identity"&&l==Language::BrazilianPortuguese&&c.nominal_subject&&!human_object(l,c.subject_np.noun)))&&
           c.modality.empty()&&c.clitic.empty()&&!c.negative&&
           (!c.implicit_subject||c.subject_features.person==Person::Second)&&!c.shared_subject){
         auto loc=c;loc.interrogative="where";add(loc,p,v.end);
        }
        // Eventive ser-passive. The overt grammatical subject is the
        // patient of an independently admitted lexical transitive frame.
        bool modal_passive=composed_passive_support&&(c.modality=="ability"||c.modality=="obligation"||c.modality=="prospective")&&
           v.form->features.tense==Tense::Infinitive&&
           (vf.tense==Tense::Present||vf.tense==Tense::Past||vf.tense==Tense::Future||vf.tense==Tense::Imperfect||vf.tense==Tense::Conditional);
        if(concept(c.predicate)=="be_identity"&&c.nominal_subject&&
           !c.subject_np.coordinate&&c.clitic.empty()&&
           (modal_passive||perfect_copula||(c.modality.empty()&&(vf.tense==Tense::Past||(passive_agent_support&&
            (vf.tense==Tense::Present||vf.tense==Tense::Future||vf.tense==Tense::Imperfect||vf.tense==Tense::Conditional)))))){
         for(auto part:analyze(l,ts,v.end,end,Pos::VerbTransitive,budget)){
          const auto& f=part.form->features;
          if(f.tense!=Tense::PassiveParticiple)continue;
          if(f.gender!=sf.gender||f.number!=sf.number){reject("passive_patient_agreement");continue;}
          auto lexical=mapping(l,part.form->sense);
          if(!lexical||lexical->target_pos!=Pos::VerbTransitive||
             !allows_object(l,part.form->sense,*lexical,c.subject_np.noun)){
           reject("passive_patient_valency");continue;
          }
          Clause passive=c;passive.passive=true;passive.predicate=part.form->sense;
          if(modal_passive||perfect_copula||vf.tense==Tense::Past)add(passive,Pos::VerbTransitive,part.end);
          if(passive_agent_support)for(auto pr:analyze(l,ts,part.end,end,Pos::Preposition,budget)){
           const auto& key=pr.form->sense;
           bool fused=key=="agent_m"||key=="agent_f"||key=="agent_mp"||key=="agent_fp";
           if(key!="agent"&&!fused)continue;
           auto agents=fused?contracted_nominal(l,ts,pr.end,end,budget,key):
             nominal(l,ts,pr.end,end,budget,false,diagnostics,false);
           for(auto& agent:agents){
            const auto& np=agent.np;
            if(np.determiner!="def"&&np.determiner!="indef")continue;
            if(l==Language::BrazilianPortuguese&&np.determiner=="def"&&!fused)continue;
            if(!human_object(l,np.noun)||np.coordinate||np.possessor||has_scoped_noun(l,np))continue;
            auto with_agent=passive;with_agent.passive_agent=np;
            add(with_agent,Pos::VerbTransitive,agent.end);
           }
          }
         }
        }
        // Stative location is a distinct complement, not an adjective or
        // identity. Restrict to explicit places and the estar frame.
        if(path_support&&concept(c.predicate)=="be_state")for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget)){
         auto k=pr.form->sense;
         if(k!="in"&&!(l==Language::BrazilianPortuguese&&(k=="in_m"||k=="in_f"||k=="in_mp"||k=="in_fp"||(demonstrative_composition_support&&fused_demo_for(k,"in")))))continue;
         for(auto np:path_nominal(l,ts,pr.end,end,budget,k,diagnostics)){
          Clause loc=c;loc.has_location=true;loc.location=np.np;add(loc,p,np.end);
         }
        }
        // Stative de-complement for return state (estar de volta /
        // de vuelta): de plus a bare return nominal.
        if(concept(c.predicate)=="be_state"&&c.modality.empty())
         for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget))
          if(pr.form->sense=="de")
           for(auto n:analyze(l,ts,pr.end,end,Pos::Noun,budget))
            if(concept(n.form->sense)=="return_noun"&&mapping(l,n.form->sense)){
             Clause x=c;x.predicate_pp=NounPhrase{n.form->sense,"","",n.form->features};add(x,p,n.end);
             for(auto m:temporal_phrases(l,ts,n.end,end,budget,diagnostics))
              if(m.end==end&&m.relation=="in_future"){
               auto timed=x;timed.temporal_relation=m.relation;timed.temporal_interval=std::move(m.landmark);add(timed,p,end);
              }
            }
        // Stative com-complement for hunger (estar com fome):
        // with plus a bare hunger nominal.
        if(concept(c.predicate)=="be_state"&&c.modality.empty())
         for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget))
          if(pr.form->sense=="with")
           for(auto n:analyze(l,ts,pr.end,end,Pos::Noun,budget))
            if(concept(n.form->sense)=="hunger"&&mapping(l,n.form->sense)&&n.end==end){
             Clause x=c;x.predicate_pp=NounPhrase{n.form->sense,"","",n.form->features};x.predicate_pp_prep="with";add(x,p,n.end);
            }
        // In-favor predicate PP (a favor de la reforma): a plus
        // the authored favor noun plus de plus a complete nominal.
        if((concept(c.predicate)=="be_state"||concept(c.predicate)=="be_identity")&&c.modality.empty())
         for(auto pr1:analyze(l,ts,v.end,end,Pos::Preposition,budget))
          if(pr1.form->sense=="to")
           for(auto fn:analyze(l,ts,pr1.end,end,Pos::Noun,budget))
            if(fn.form->sense==(l==Language::Spanish?"es_favor":"pt_favor"))
             for(auto pr2:analyze(l,ts,fn.end,end,Pos::Preposition,budget))
              if(pr2.form->sense=="de"||(l==Language::BrazilianPortuguese&&pr2.form->sense=="de_f"))
               for(auto np:nominal(l,ts,pr2.end,end,budget,false,diagnostics,false))
                if(np.end==end&&!np.np.coordinate){
                 Clause x=c;x.predicate_pp=np.np;x.predicate_pp_favor=fn.form->sense;add(x,p,np.end);
                }
        // Identity de-predicate with a quantity nominal
        // (é de mais chuva): de plus a quantity_more nominal.
        if(concept(c.predicate)=="be_identity"&&c.modality.empty())
         for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget))
          if(pr.form->sense=="de"||pr.form->sense=="de_f"||pr.form->sense=="de_m"||pr.form->sense=="de_mp"||pr.form->sense=="de_fp"){
           std::vector<NPMatch> cand=pr.form->sense=="de"?nominal(l,ts,pr.end,end,budget,false,diagnostics,false):contracted_nominal(l,ts,pr.end,end,budget,pr.form->sense);
           for(auto& np:cand)
            if(np.end==end&&(np.np.determiner=="quantity_more"||(np.np.determiner=="indef"&&(concept(np.np.noun)=="hour"||concept(np.np.noun)=="minute"||concept(np.np.noun)=="day"||concept(np.np.noun)=="week"||concept(np.np.noun)=="month"||concept(np.np.noun)=="year")))&&!np.np.coordinate){
             Clause x=c;x.predicate_pp=np.np;add(x,p,np.end);
            }
          }
        // Purpose predicate PP (es para mí): para plus a pronoun
         // or nominal with no other complement present.
         if(activity_complement_support&&(concept(c.predicate)=="be_identity"||concept(c.predicate)=="be_state")&&c.modality.empty()&&!c.has_nominal_complement&&c.complement_adjective.empty())
          for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget))
           if(pr.form->sense=="purpose"){
            for(auto q:analyze(l,ts,pr.end,end,Pos::Pronoun,budget))
             if(q.end==end&&(q.form->sense=="he"||q.form->sense=="she"||q.form->sense=="they_m"||q.form->sense=="they_f"||q.form->sense=="i"||q.form->sense=="we"||q.form->sense=="i_oblique"||q.form->sense=="you"||q.form->sense=="you_pl")){
              Clause x=c;x.predicate_pp=NounPhrase{q.form->sense,"","",q.form->features};x.predicate_pp_prep="purpose";add(x,p,q.end);
             }
            for(auto np:nominal(l,ts,pr.end,end,budget,false,diagnostics,false))
             if(np.end==end&&!np.np.coordinate&&!np.np.possessor){
              Clause x=c;x.predicate_pp=np.np;x.predicate_pp_prep="purpose";add(x,p,np.end);
             }
           }
         if(spatial_relation_support&&concept(c.predicate)=="be_state"&&c.modality.empty()&&
           !location_question&&(!c.implicit_subject||inflected_locative)){
         for(auto m:spatial_phrases(l,ts,v.end,end,budget,diagnostics)){
          auto loc=c;loc.has_location=true;loc.location=std::move(m.ground);
          loc.spatial_relation=m.relation;loc.second_landmark=std::move(m.second);add(loc,p,m.end);
         }
        }
        // Nominal classification/identity is distinct from adjectival
        // predication. No inference of an unexpressed subject or article.
        if(extended&&concept(c.predicate)=="be_identity"&&(c.modality.empty()||perfect_copula||
            c.modality=="desire"||c.modality=="ability"||c.modality=="prospective"||
            c.modality=="obligation"||c.modality=="know_how"))
         for(auto np:nominal(l,ts,v.end,end,budget,false,diagnostics)){
          if(np.np.source_features.number!=sf.number){reject("nominal_predicate_number");continue;}
          Clause x=c;x.has_nominal_complement=true;x.nominal_complement=np.np;add(x,p,np.end);
         }
        // Free-relative predicate nominals (lo que quiero saber /
        // o que pensamos / todo lo que tengo): a pronominal head
        // plus que plus a finite clause with the head as gap.
        if(concept(c.predicate)=="be_identity"&&c.modality.empty()){
         struct FreeHead{std::string kind;std::size_t end;};
         std::vector<FreeHead> heads;
         if(v.end<end&&((l==Language::Spanish&&ts[v.end].key=="lo")||(l==Language::BrazilianPortuguese&&ts[v.end].key=="o")))
          heads.push_back({"lo",v.end+1});
         if(v.end<end&&(ts[v.end].key=="todo"||ts[v.end].key=="tudo")&&v.end+1<end&&
            ((l==Language::Spanish&&ts[v.end+1].key=="lo")||(l==Language::BrazilianPortuguese&&ts[v.end+1].key=="o")))
          heads.push_back({"todo",v.end+2});
         if(l==Language::BrazilianPortuguese&&v.end+1<end&&ts[v.end].key=="tudo"&&ts[v.end+1].key=="do")
          heads.push_back({"todo_do",v.end+2});
         if(l==Language::BrazilianPortuguese)
          for(auto prn:analyze(l,ts,v.end,end,Pos::Pronoun,budget))
           if(prn.form->sense.rfind("deictic_",0)==0||prn.form->sense.rfind("dem_",0)==0)
            heads.push_back({"isso",prn.end});
         for(auto& head:heads){
          if(head.end>=end||ts[head.end].key!="que")continue;
          auto rels=parse_research(l,ts,head.end+1,end,budget,false,diagnostics,false,Tense::None,nullptr,false,nullptr,false);
          if(rels.empty())rels=parse_research(l,ts,head.end+1,end,budget,true,diagnostics,false,Tense::None,nullptr,true,nullptr,false);
          if(rels.size()>1){
           // Homophonous verb senses (pensamos: think/think-about)
           // collapse to the plain intransitive reading when unique.
           std::map<std::string,std::pair<Clause,Pos>> vi_rels;
           for(auto& kv:rels)if(kv.second.second==Pos::VerbIntransitive)vi_rels.emplace(kv.first,kv.second);
           if(vi_rels.size()==1)rels=std::move(vi_rels);
          }
          if(rels.size()>1){
           // Present/past syncretism (pensamos) realizes identically
           // in both languages; prefer the present reading.
           std::map<std::string,std::pair<Clause,Pos>> pres_rels;
           for(auto& kv:rels)if(kv.second.first.verb_features.tense==Tense::Present)pres_rels.emplace(kv.first,kv.second);
           if(pres_rels.size()==1)rels=std::move(pres_rels);
          }
          if(rels.size()!=1)continue;
          Clause x=c;x.has_nominal_complement=true;
          x.nominal_complement=NounPhrase{"indef_everything","","",c.subject_features};
          x.free_relative_head=head.kind;
          x.object_relative_clause=std::make_shared<const RelativeClause>(RelativeClause{rels.begin()->second.first,rels.begin()->second.second,false,true});
          add(x,p,end);
         }
        }
        // Bare predicate nominals are licensed only in this copular
         // Comparative like-as complements (son como yo) bind a pronoun
         // after the like_as particle.
         if(extended&&concept(c.predicate)=="be_identity"&&c.modality.empty())
          for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget))
           if(pr.form->sense=="like_as")
            for(auto q:analyze(l,ts,pr.end,end,Pos::Pronoun,budget)){
             if(q.end!=end)continue;
             Clause x=c;x.has_nominal_complement=true;
             x.nominal_complement=NounPhrase{q.form->sense,"","",q.form->features};
             x.nominal_complement.pronoun_possessor="like_as";add(x,p,q.end);
            }
         // complement slot, where both languages omit the article for
         // role/class predication (es estudiante, ser amigos).
         if(extended&&concept(c.predicate)=="be_identity"&&(c.modality.empty()||perfect_copula||
            c.modality=="desire"||c.modality=="ability"||c.modality=="prospective"||
            c.modality=="obligation"||c.modality=="know_how"))
          { bool adj_route=false;
          for(auto a:analyze(l,ts,v.end,end,Pos::Adjective,budget))if(copular.find({l,a.form->sense})!=copular.end()&&mapping(l,a.form->sense))adj_route=true;
          if(!adj_route)for(auto bp:nominal(l,ts,v.end,end,budget,true,diagnostics,true,true)){
           if(!bp.np.determiner.empty()||(bp.np.possessor&&bp.np.genitive_relation!="lexical_de")||bp.np.coordinate)continue;
           if(!agrees(bp.np.source_features.gender,sf.gender))continue;
           if(bp.np.source_features.number!=sf.number){reject("nominal_predicate_number");continue;}
           Clause bx=c;bx.has_nominal_complement=true;bx.nominal_complement=bp.np;add(bx,p,bp.end);
           }
          }
         // Participle adjectives under estar (está cerrada / dormido):
         // passive participles of licensed verbs and plain
         // participles agree with the subject in gender and number.
         if(concept(c.predicate)=="be_state"&&c.modality.empty()&&![&]{
           for(auto a0:analyze(l,ts,v.end,end,Pos::Adjective,budget))
            if(copular.find({l,a0.form->sense})!=copular.end()&&mapping(l,a0.form->sense))return true;
           return false;
          }())
          for(auto pp:{Pos::VerbTransitive,Pos::VerbIntransitive})
           for(auto a:analyze(l,ts,v.end,end,pp,budget)){
            if(a.form->features.tense!=Tense::PassiveParticiple&&a.form->features.tense!=Tense::Participle)continue;
            if(!agrees(a.form->features.gender,sf.gender)||!agrees(a.form->features.number,sf.number)){reject("copular_agreement");continue;}
            auto pm=mapping(l,a.form->sense);if(!pm||pm->source_pos!=pp)continue;
            Clause x=c;x.complement_adjective=a.form->sense;
            x.complement_features=a.form->features;
            add(x,p,a.end);
           }
         std::vector<std::pair<std::string,std::size_t>> degree_starts{{"",v.end}};
        for(auto d:analyze(l,ts,v.end,end,Pos::Adverb,budget))if(degree(d.form->sense))degree_starts.emplace_back(d.form->sense,d.end);
        for(auto& d:degree_starts)for(auto a:analyze(l,ts,d.second,end,Pos::Adjective,budget)){
         auto af=a.form->features;auto it=copular.find({l,a.form->sense});
         if(it==copular.end()||!mapping(l,a.form->sense)){reject("missing_copular_mapping");continue;}
         if(!agrees(af.gender,sf.gender)||!agrees(af.number,sf.number)){reject("copular_agreement");continue;}
         if((it->second=="state"&&concept(c.predicate)!="be_state")||(it->second=="identity"&&concept(c.predicate)!="be_identity"))continue;
         // Degree requires a scalar adjective and unambiguous scope.
         static const std::set<std::string> scalar={"small","large","beautiful","happy","sad","tired","sick","cold","expensive","cheap","interesting","easy","difficult","important","necessary","different","clean_adj","dirty","long","short","young","busy","better","proud"};
         if(!d.first.empty()&&(!scalar.count(concept(a.form->sense))||(!c.modality.empty()&&!perfect_copula)))continue;
         c.adjective_degree=d.first;
         c.complement_adjective=a.form->sense;c.complement_features=af;
         if(sf.gender==Gender::None){
          // An invariant adjective may carry two source gender readings
          // without specifying gender. Collapse only if BOTH source and
          // BOTH target gender realizations are identical and attested.
          Features m=af,f=af;m.gender=Gender::Masculine;f.gender=Gender::Feminine;
          auto other=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
          auto map=mapping(l,a.form->sense);
          auto same=[&](Language lang,const std::string& id){
           auto ms=realize(lang,id,Pos::Adjective,m),fs=realize(lang,id,Pos::Adjective,f);
           return ms.size()==1&&fs.size()==1&&ms[0]->surface==fs[0]->surface;
          };
          if(map&&same(l,a.form->sense)&&same(other,map->target))c.complement_features.gender=Gender::None;
         }
         add(c,p,a.end);
          // Predicative adjective PP complement (orgulloso de mis
          // padres): explicit de plus a complete nominal phrase.
          if(static_cast<int>(concept(a.form->sense).size())>0&&a.end<end)
           for(auto pr:analyze(l,ts,a.end,end,Pos::Preposition,budget))
            if(pr.form->sense=="de"||pr.form->sense=="de_m"||pr.form->sense=="de_f"||pr.form->sense=="de_mp"||pr.form->sense=="de_fp")
             for(auto np2:nominal(l,ts,pr.end,end,budget,false,diagnostics,false))
              if(np2.end==end&&concept(a.form->sense)=="proud"){
               auto with_pp=c;with_pp.adjective_complement=np2.np;add(with_pp,p,np2.end);
              }
         // Impersonal evaluative with an infinitival subject clause:
         // the matrix subject is the dummy third person and the
         // embedded predicate is a subject-controlled generic clause.
         if(a.end<end&&concept(c.predicate)=="be_identity"&&c.implicit_subject&&!c.shared_subject&&!object_gap){
          static const std::set<std::string> evaluative={"important","necessary","needed","possible","impossible","easy","difficult","interesting","different","expensive","cheap","large","small","beautiful","long","short"};
          if(evaluative.count(concept(a.form->sense))){
           auto subordinate=parse_research(l,ts,a.end,end,budget,false,diagnostics,false,Tense::None,&c,false,nullptr,false,true);
           if(subordinate.size()==1){
            auto rel=subordinate.begin()->second;
            if(rel.first.controlled_infinitive&&rel.first.shared_subject&&!rel.first.recipient&&
               !rel.first.passive&&!rel.first.experiencer_construction&&!rel.first.subject_infinitive){
             auto with_infinitive=c;
             with_infinitive.subject_infinitive=std::make_shared<const RelativeClause>(RelativeClause{rel.first,rel.second,false,false});
             add(with_infinitive,p,end);
            }
           }
          }
         }
         // Impersonal evaluative with a finite subjunctive subject
         // clause (es imposible que él llegue): que plus a complete
         // finite clause in the subjunctive mood.
                   if(activity_complement_support&&a.end<end&&concept(c.predicate)=="be_identity"&&c.implicit_subject&&!c.shared_subject&&!object_gap){
                     static const std::set<std::string> evaluative={"important","necessary","needed","possible","impossible","easy","difficult","interesting","different","expensive","cheap","large","small","beautiful","long","short"};
          if(evaluative.count(concept(a.form->sense)))
           for(auto cj:analyze(l,ts,a.end,end,Pos::Conjunction,budget))
            if(cj.form->sense=="that"&&cj.end<end){
                          auto subordinate=parse_research(l,ts,cj.end,end,budget,false,diagnostics,false,Tense::SubjunctivePresent,nullptr,false,nullptr,false);
                          std::vector<std::pair<Clause,Pos>> finite;
             for(auto& kv:subordinate){
              auto& rel=kv.second;
              if(!rel.first.controlled_infinitive&&!rel.first.shared_subject&&(!rel.first.implicit_subject||(rel.first.subject=="implicit3"&&concept(rel.first.predicate)=="snow"))&&rel.first.verb_features.tense==Tense::SubjunctivePresent&&!rel.first.passive&&!rel.first.experiencer_construction&&!rel.first.subject_infinitive&&!rel.first.finite_subject_clause&&!rel.first.existential)
               finite.push_back(rel);
             }
             {
              std::vector<std::pair<Clause,Pos>> explicit_pronoun;
              for(auto& rel:finite)if(!rel.first.nominal_subject)explicit_pronoun.push_back(rel);
              if(!explicit_pronoun.empty())finite=std::move(explicit_pronoun);
             }
                          if(finite.size()==1){
              auto with_clause=c;
              with_clause.finite_subject_clause=std::make_shared<const RelativeClause>(RelativeClause{finite.front().first,finite.front().second,false,false});
                             add(with_clause,p,end);
                            }
            }
         }
         if(!predicate_coordination_support||(!c.modality.empty()&&!perfect_copula)||c.negative||!c.clitic.empty())continue;
         // One copula and subject, multiple independently licensed
         // predicates. Associate only homogeneous conjunctions; never
         // discard an independently viable finite-clause interpretation.
         std::function<void(Clause,std::size_t,Gender)> extend;
         extend=[&](Clause x,std::size_t stop,Gender required_gender){
          if(x.additional_adjectives.size()>=3)return;
          for(auto join:analyze(l,ts,stop,end,Pos::Conjunction,budget)){
           auto link=join.form->sense;
           if(join.end>=end)continue;
           if(link=="or"||link=="or_u"){
            if(l==Language::Spanish&&(link=="or_u")!=spanish_or_before_o(ts[join.end].key))continue;
            link="or";
           }
           if(link!="and"&&link!="or")continue;
           if(!x.adjective_coordination.empty()&&x.adjective_coordination!=link)continue;
           std::vector<std::pair<std::string,std::size_t>> degrees{{"",join.end}};
           for(auto adv:analyze(l,ts,join.end,end,Pos::Adverb,budget))
            if(degree(adv.form->sense))degrees.emplace_back(adv.form->sense,adv.end);
           for(const auto& deg:degrees)for(auto adj:analyze(l,ts,deg.second,end,Pos::Adjective,budget)){
            const auto id=adj.form->sense;auto f=adj.form->features;
            auto mode=copular.find({l,id});auto map=mapping(l,id);
            if(mode==copular.end()||!map||
               (mode->second=="state"&&concept(x.predicate)!="be_state")||
               (mode->second=="identity"&&concept(x.predicate)!="be_identity")||
               !agrees(f.number,sf.number)||!agrees(f.gender,required_gender)||
               (!deg.first.empty()&&!scalar.count(concept(id))))continue;
            if(sf.gender==Gender::None){
             auto m=f,ff=f;m.gender=Gender::Masculine;ff.gender=Gender::Feminine;
             auto other=l==Language::Spanish?Language::BrazilianPortuguese:Language::Spanish;
             auto invariant=[&](Language lang,const std::string& key){
              auto a=realize(lang,key,Pos::Adjective,m),b=realize(lang,key,Pos::Adjective,ff);
              return a.size()==1&&b.size()==1&&a.front()->surface==b.front()->surface;
             };
             if(invariant(l,id)&&invariant(other,map->target))f.gender=Gender::None;
            }
            if(id==x.complement_adjective||std::any_of(x.additional_adjectives.begin(),x.additional_adjectives.end(),[&](const auto& previous){return previous.sense==id;}))continue;
            auto next=x;next.adjective_coordination=link;
            next.additional_adjectives.push_back({id,deg.first,f});
            add(next,p,adj.end);
            extend(std::move(next),adj.end,required_gender==Gender::None?f.gender:required_gender);
           }
          }
         };
         extend(c,a.end,sf.gender==Gender::None?c.complement_features.gender:sf.gender);
        }
        continue;
       }
       // Objectless desire infinitives (quiere trabajar) store
        // directly: the embedded intransitive needs no object.
        if(c.modality=="desire"&&p==Pos::VerbIntransitive&&v.end==end){
         Clause bare=c;bare.has_object=false;add(bare,p,v.end);continue;
        }
        // Resolve the lexical frame before admitting its selected preposition.
       std::vector<std::tuple<std::string,std::string,std::size_t>> objects{{"", "",v.end}};
       // Bare little-amount quantity objects (bebio un poco) are
       // determiner-headed nominals without a noun head.
       if(p==Pos::VerbTransitive)
        for(auto d:analyze(l,ts,v.end,end,Pos::Determiner,budget))
         if(d.form->sense=="little_amount"&&d.end==end&&c.clitic.empty()){
          auto quantified=c;quantified.has_object=true;
          quantified.object=NounPhrase{"","little_amount","",d.form->features};
          quantified.object.quantity_bound="partitive_bare";
          add(quantified,p,d.end);
         }
       if(p==Pos::VerbPrepositional){
        objects.clear();
        for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget)){
         auto k=pr.form->sense;
         if(k==m->source_prep||k.rfind(m->source_prep+"_",0)==0)objects.emplace_back(k,"",pr.end);
         // Portuguese falar governs de as a second topic
         // preposition beside sobre (falaram de vários temas).
         else if(l==Language::BrazilianPortuguese&&concept(c.predicate)=="speak_topic"&&k=="de")objects.emplace_back(k,"",pr.end);
          // Pensar governs de beside en (qué piensas de...).
          else if(concept(c.predicate)=="think_about"&&k=="de")objects.emplace_back(k,"",pr.end);
        }
       }
       if(extended&&p==Pos::VerbTransitive&&(l==Language::Spanish||l==Language::BrazilianPortuguese))
        for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget)){
         if(pr.form->sense!="to"&&pr.form->sense!="to_m")continue;
         if(l==Language::BrazilianPortuguese){
          bool oblique=false;
          for(auto q:analyze(l,ts,pr.end,end,Pos::Pronoun,budget))if(q.end==pr.end+1&&q.form->sense=="i_oblique")oblique=true;
          if(!oblique)continue;
         }
         objects.emplace_back(pr.form->sense,"",pr.end);
        }
       // A manner adverb may intervene between the finite verb and its
       // object. Admission reuses the closed manner inventory and the
       // same predicate frame gate as trailing manner adjuncts.
       if(p==Pos::VerbTransitive)
        for(auto adv:analyze(l,ts,v.end,end,Pos::Adverb,budget))
         if(manner(adv.form->sense)&&adjunct_frame(adv.form->sense,c.predicate,p))
          objects.emplace_back("",""+adv.form->sense,adv.end);
       for(auto& obj:objects){
        bool marked=std::get<0>(obj)=="to"||std::get<0>(obj)=="to_m";
        if(indefinite_pronoun_support&&(p==Pos::VerbTransitive||p==Pos::VerbPrepositional||concept(c.predicate)=="speak")&&!object_gap&&(c.modality.empty()||c.modality=="progressive"||c.modality=="ability")&&c.clitic.empty()){
          if(p==Pos::VerbPrepositional)observe("vp_quantified_entered");
         static const std::set<std::string> human_frames={"see","hear","find","search","visit","call","assist","love","hate","know_person"};
         static const std::set<std::string> thing_frames={"see","hear","find","read","write","buy","eat","drink","sell","prepare","carry","learn","know_answer","do","repeat","know_person","speak","speak_topic","trust_in","have","want"};
         for(auto q:analyze(l,ts,std::get<2>(obj),end,Pos::Pronoun,budget)){
           if(p==Pos::VerbPrepositional)observe("vp_pronoun_seen");
          const auto id=q.form->sense;
          if(!indefinite_pronoun(id)&&!(demonstrative_composition_support&&deictic_pronoun(id))&&!(p==Pos::VerbPrepositional&&(id=="he"||id=="she"||id=="they_m"||id=="they_f"||id=="i"||id=="we"||id=="i_oblique"))&&!(id=="i_oblique"&&marked)){if(p==Pos::VerbPrepositional)observe("vp_pronoun_filtered");continue;}
          bool human=person_pronoun(id)||(id=="i_oblique"&&p==Pos::VerbTransitive);
          if(human?!human_frames.count(concept(c.predicate)):!(thing_frames.count(concept(c.predicate))||concept(c.predicate).rfind("framet_",0)==0)){reject("vp_deictic_frame_unresolved");continue;}
          if(l==Language::Spanish?(human?std::get<0>(obj)!="to":!(std::get<0>(obj).empty()||p==Pos::VerbPrepositional||concept(c.predicate)=="speak")):(!(std::get<0>(obj).empty()||p==Pos::VerbPrepositional)&&id!="i_oblique")){reject("vp_deictic_preposition_unresolved");continue;}
          auto quantified=c;quantified.has_object=true;quantified.personal_object=human;
          quantified.object=NounPhrase{id,"","",q.form->features};quantified.postverbal_manner=std::get<1>(obj);
          if(p==Pos::VerbPrepositional)observe("vp_quantified_add_reached");
           add(quantified,p,q.end);
          // Indefinite nothing/something under have/want may carry a
          // de+bare-mass complement (nada de pan) or a marker plus
          // shared-subject infinitive with the pronoun as object gap
          // (nada que perder, algo de comer). Bounded to those verbs.
          // Human indefinite objects may carry a similative
          // like_as pronoun suffix (alguien como ella).
          if(q.end<end&&human)
           for(auto pr:analyze(l,ts,q.end,end,Pos::Preposition,budget))
            if(pr.form->sense=="like_as")
             for(auto qq:analyze(l,ts,pr.end,end,Pos::Pronoun,budget))
              if(qq.end==end){
               auto with_like=quantified;with_like.object_like=NounPhrase{qq.form->sense,"","",qq.form->features};add(with_like,p,qq.end);
              }
          if(q.end<end&&!human&&(concept(c.predicate)=="have"||concept(c.predicate)=="want")){
           static const std::set<std::string> mass_nouns={"milk","water","coffee","tea","juice","wine","bread","food","meat","rice","cheese","money","music","help","salt","alcohol","sugar"};
           for(auto pr:analyze(l,ts,q.end,end,Pos::Preposition,budget))
            if(pr.form->sense=="de")
             for(auto n2:analyze(l,ts,pr.end,end,Pos::Noun,budget))
              if(n2.end==end&&mass_nouns.count(concept(n2.form->sense))&&mapping(l,n2.form->sense)){
               auto with_de=quantified;with_de.object_de_noun=NounPhrase{n2.form->sense,"","",n2.form->features};add(with_de,p,n2.end);
              }
           std::vector<std::size_t> inf_starts;
           for(auto mk:analyze(l,ts,q.end,end,Pos::Conjunction,budget))if(mk.form->sense=="that")inf_starts.push_back(mk.end);
           for(auto mk:analyze(l,ts,q.end,end,Pos::Preposition,budget))if(mk.form->sense=="to"||mk.form->sense=="purpose"||mk.form->sense=="de")inf_starts.push_back(mk.end);
           {
            std::vector<Clause> embedded;
            for(auto start:inf_starts)
             for(auto v:analyze(l,ts,start,end,Pos::VerbTransitive,budget)){
              if(v.form->features.tense!=Tense::Infinitive)continue;
              auto em=mapping(l,v.form->sense);
              if(!em||em->target_pos!=Pos::VerbTransitive||em->objects.empty())continue;
              auto make_sub=[&](){
               Clause sub;sub.subject=quantified.subject;sub.subject_features=quantified.subject_features;
               sub.nominal_subject=quantified.nominal_subject;sub.subject_np=quantified.subject_np;
               sub.implicit_subject=quantified.implicit_subject;sub.shared_subject=true;sub.controlled_infinitive=true;
               sub.predicate=v.form->sense;sub.verb_features=v.form->features;return sub;
              };
              if(v.end==end){embedded.push_back(make_sub());continue;}
              // Idiomatic bare-infinitive plus comitative pronoun
              // (nada que ver con ellos / nada a ver com eles).
              for(auto pr:analyze(l,ts,v.end,end,Pos::Preposition,budget))
               if(pr.form->sense=="with")
                for(auto q:analyze(l,ts,pr.end,end,Pos::Pronoun,budget))
                 if(q.end==end&&(q.form->sense=="i"||q.form->sense=="you"||q.form->sense=="he"||q.form->sense=="she"||q.form->sense=="we"||q.form->sense=="they_m"||q.form->sense=="they_f"||q.form->sense=="you_pl")){
                  auto sub=make_sub();sub.comitative=NounPhrase{q.form->sense,"","",q.form->features};embedded.push_back(std::move(sub));
                 }
             }
            if(embedded.size()==1){
             auto with_inf=quantified;
             with_inf.object_infinitive=std::make_shared<const RelativeClause>(RelativeClause{embedded.front(),Pos::VerbTransitive,false,true});
             add(with_inf,p,end);
            }
           }
          }
         }
        }
        auto contraction=std::get<0>(obj).find('_')!=std::string::npos;
        auto candidates=contraction?contracted_nominal(l,ts,std::get<2>(obj),end,budget,std::get<0>(obj)):
          nominal(l,ts,std::get<2>(obj),end,budget,true,diagnostics,true,false,true);
        if(!contraction&&p==Pos::VerbPrepositional){
         candidates.erase(std::remove_if(candidates.begin(),candidates.end(),[&](const auto& np){
          if(l==Language::BrazilianPortuguese&&demonstrative_composition_support&&requires_demonstrative_fusion(m->source_prep,np.np.determiner))return true;
          if(np.np.determiner!="def")return false;
          if(l==Language::BrazilianPortuguese)return m->source_prep=="de"||m->source_prep=="in";
          return m->source_prep=="de"&&np.np.source_features.gender==Gender::Masculine&&
             np.np.source_features.number==Number::Singular;
         }),candidates.end());
        }
        if(p==Pos::VerbTransitive&&std::get<0>(obj).empty()){
         auto coordinated=coordinated_nominal(l,ts,std::get<2>(obj),end,budget,diagnostics,true);
         candidates.insert(candidates.end(),coordinated.begin(),coordinated.end());
        }
        if(((controlled_infinitive&&inherited&&(concept(inherited->predicate)=="want"||concept(inherited->predicate)=="hate"||concept(inherited->predicate)=="love")||c.modality=="desire")||concept(c.predicate)=="have"||(concept(c.predicate)=="break"&&c.nominal_subject))&&p==Pos::VerbTransitive&&candidates.empty()){
         Clause bare=c;bare.has_object=false;add(bare,p,v.end);
        }
        if(candidates.empty())reject("missing_object_phrase");
        for(auto& np:candidates){
         if(!allows_object(l,c.predicate,*m,np.np.noun)&&!((language_domain_support&&named_language(np.np.noun)&&p==Pos::VerbTransitive)||(language_domain_support&&concept(np.np.noun)=="russian"&&p==Pos::VerbTransitive&&(concept(c.predicate)=="speak_language"||concept(c.predicate)=="learn"||concept(c.predicate)=="study_obj"||concept(c.predicate)=="study")))){reject("object_argument_constraint");continue;}
         if(concept(c.predicate).rfind("framet_",0)==0){
          // A shared English frame is not sufficient to infer personal-a
          // or a missing object, and neither pronoun nor noun-class gates
          // are allowed to override a conflicting parse.
          if(marked||human_object(l,np.np.noun)||np.np.determiner.empty()){reject("automatic_transitive_object_unresolved");continue;}
         }
         if(np.np.coordinate&&((!allows_object(l,c.predicate,*m,np.np.coordinate->noun)&&!(language_like(np.np.noun)&&language_like(np.np.coordinate->noun)&&plain_language_object(np.np)&&plain_language_object(*np.np.coordinate)&&(concept(c.predicate)=="speak_language"||concept(c.predicate)=="learn"||concept(c.predicate)=="study_obj"||concept(c.predicate)=="study")))||(human_object(l,np.np.noun)||human_object(l,np.np.coordinate->noun))&&concept(c.predicate)!="have"||p!=Pos::VerbTransitive||marked)){reject("coordinated_object_argument_constraint");continue;}
         bool human=p==Pos::VerbTransitive&&personal_a(l,c.predicate,np.np.noun);
         if(l==Language::Spanish&&human!=marked){reject("personal_a_constraint");continue;}
         if(marked&&std::get<0>(obj)=="to"&&np.np.determiner=="def"&&np.np.source_features.gender==Gender::Masculine&&np.np.source_features.number==Number::Singular){reject("personal_a_contraction");continue;}
         // Specificity is not known for a bare or indefinite Brazilian
         // human object. Do not invent Spanish personal-a marking.
         if(human&&l==Language::BrazilianPortuguese&&(np.np.determiner.empty()||np.np.determiner=="indef")){reject("human_specificity_unresolved");continue;}
         observe("licensed_direct_object");
          if(p==Pos::VerbPrepositional)observe("vp_object_licensed");
         c.personal_object=human;c.has_object=true;c.object=np.np;c.postverbal_manner=std::get<1>(obj);
          if(std::get<0>(obj)=="de"&&concept(c.predicate)=="think_about")c.alternate_de=true;
          if(object_question&&p==Pos::VerbPrepositional&&concept(c.predicate)=="think_about")c.interrogative="what_object";
          add(c,p,np.end);
         if(!marked&&p==Pos::VerbTransitive&&!c.implicit_subject&&!c.object.coordinate&&
            !human_object(l,c.object.noun)&&recipient_frames.count({l,c.predicate})){
          for(auto prep:analyze(l,ts,np.end,end,Pos::Preposition,budget)){
           const auto& key=prep.form->sense;
           if(key!="to"&&key!="to_m"&&key!="to_f"&&key!="to_mp"&&key!="to_fp"&&key!="destination")continue;
           bool fused=key.rfind("to_",0)==0;
           auto recipients=fused?contracted_nominal(l,ts,prep.end,end,budget,key):
               nominal(l,ts,prep.end,end,budget,false,diagnostics,false);
           for(auto& recipient:recipients){
            auto f=recipient.np.source_features;
            if(recipient.np.determiner!="def"||!human_object(l,recipient.np.noun))continue;
            if(key=="to"&&(l==Language::BrazilianPortuguese||
                (f.gender==Gender::Masculine&&f.number==Number::Singular)))continue;
            Clause transfer=c;transfer.recipient=std::move(recipient.np);add(transfer,p,recipient.end);
           }
          }
         }

        }
       }
      }
     }
    }
   }
  }
  return parses;
 }
 std::vector<std::string> realize_np(Language sl,Language tl,const NounPhrase& np,bool prep,Features* features_out=nullptr,bool location=false,bool personal=false,const std::string& path_role="",bool arrival=false,const std::string& governed="de") const{
  // A railway station shares a lexical form with temporal seasons. Require an explicit motion path.
  if(concept(np.noun)=="station"&&path_role.empty())abstain("station_requires_motion_path");
  auto personal_pronoun_id=[&](const std::string& id){return id=="he"||id=="she"||id=="they_m"||id=="they_f"||id=="i"||id=="we"||id=="i_oblique";};
  bool coord_pronoun=np.coordinate&&personal_pronoun_id(np.noun)&&personal_pronoun_id(np.coordinate->noun);
  if(indefinite_pronoun(np.noun)||deictic_pronoun(np.noun)||np.noun=="he"||np.noun=="she"||np.noun=="they_m"||np.noun=="they_f"||np.noun=="i"||np.noun=="we"||np.noun=="i_oblique"){
   if((deictic_pronoun(np.noun)?(!demonstrative_composition_support||personal):!indefinite_pronoun_support)||location||!path_role.empty()||np.possessor||(np.coordinate&&!coord_pronoun)||
      !np.determiner.empty()||!np.adjective.empty()||!np.pronoun_possessor.empty())abstain("indefinite_pronoun_generation_integrity");
   Features f=np.source_features;f.tense=Tense::None;
   const auto& q=one(tl,np.noun,Pos::Pronoun,f);
   if(features_out)*features_out=q.features;
   if(coord_pronoun&&features_out){
    features_out->number=Number::Plural;
    features_out->person=q.features.person==Person::First||np.coordinate->source_features.person==Person::First?Person::First:Person::Third;
    features_out->gender=q.features.gender==Gender::Feminine&&np.coordinate->source_features.gender==Gender::Feminine?Gender::Feminine:Gender::Masculine;
   }
   std::vector<std::string> result;
   if(personal&&tl==Language::Spanish)result.push_back(one(tl,"to",Pos::Preposition,{}).surface);
    if(personal&&tl==Language::BrazilianPortuguese&&np.noun=="i_oblique")result.push_back(one(tl,"to",Pos::Preposition,{}).surface);
    if(prep&&!personal)result.push_back(one(tl,governed,Pos::Preposition,{}).surface);
   result.push_back(q.surface);
   if(coord_pronoun){
    auto second=realize_np(sl,tl,*np.coordinate,false);
    auto conj=one(tl,"and",Pos::Conjunction,{}).surface;
    if(tl==Language::Spanish&&!second.empty()&&second[0].rfind("i",0)==0)conj="e";
    result.push_back(conj);result.insert(result.end(),second.begin(),second.end());
   }
   return result;
  }
  auto nominal_pos=np.proper_person?Pos::ProperPerson:np.proper_place?Pos::ProperPlace:Pos::Noun;
   if(np.quantity_bound=="partitive_bare"){
    auto forms=realize(tl,"little_amount",Pos::Determiner,np.source_features);
    const Form* chosen=nullptr;
    for(auto* f:forms)if(f->surface.find(' ')!=std::string::npos)chosen=f;
    if(!chosen&&forms.size()==1)chosen=forms.front();
    if(!chosen)abstain("ambiguous_target_form");
    return {chosen->surface};
   }
  if(np.proper_place&&(!location&&path_role.empty()))abstain("geographical_location_integrity");
  auto& nounmap=require_mapping(sl,np.noun,nominal_pos);
  // WordNet's unique observed synset is not proof of a monosemous
  // human-role term in real usage. Cross-language gender, occupation,
  // register and historical senses can differ. Require explicitly
  // curated directional human terms; withhold the entire auto-person
  // class, not a sentence-specific exception. Old pack replay is intact.
  auto automatic_human=[&](Language l,const std::string& id){
   return (concept(id).rfind("wn_",0)==0||concept(id).rfind("wnhuman_",0)==0)&&human_object(l,id);
  };
  if(extended&&(automatic_human(sl,np.noun)||automatic_human(tl,nounmap.target))&&
     !qualified_human_roles.count({sl,np.noun}))
   abstain("unqualified_human_role_mapping");
  Features nf;nf.number=np.source_features.number;
  if(common_gender_nouns.count({sl,np.noun}))nf.gender=np.source_features.gender;
  auto& noun=one(tl,nounmap.target,nounmap.target_pos,nf);
  // Identical target noun surfaces can still require different articles
  // or adjective agreement. Do not use the first such gender reading.
  for(auto* candidate:realize(tl,nounmap.target,nounmap.target_pos,nf))
   if(candidate->features.gender!=noun.features.gender)abstain("ambiguous_target_nominal_gender");
  Features af;af.number=noun.features.number;af.gender=noun.features.gender;
   if(np.quantity_bound=="partitive_bare"){
    auto forms=realize(tl,"little_amount",Pos::Determiner,np.source_features);
    const Form* chosen=nullptr;
    for(auto* f:forms)if(f->surface.find(' ')!=std::string::npos)chosen=f;
    if(!chosen&&forms.size()==1)chosen=forms.front();
    if(!chosen)abstain("ambiguous_target_form");
    return {chosen->surface};
   }
  if(features_out)*features_out=af;
  const auto determiner=np.proper_place?(af.gender==Gender::None?"":"def"):np.determiner;
  std::vector<std::string> out;
  bool governed_contraction=false;
  if(prep){
   auto k=governed;
   if(demonstrative_composition_support&&tl==Language::BrazilianPortuguese&&requires_demonstrative_fusion(k,determiner)){
    k+="_"+determiner+agreement_suffix(af);governed_contraction=true;
   }else if(determiner=="def"){
    if(tl==Language::BrazilianPortuguese&&(k=="de"||k=="in"||k=="agent")){
     k+=af.number==Number::Plural?(af.gender==Gender::Feminine?"_fp":"_mp"):(af.gender==Gender::Feminine?"_f":"_m");
     governed_contraction=true;
    }else if(tl==Language::Spanish&&k=="de"&&af.gender==Gender::Masculine&&af.number==Number::Singular){
     k+="_m";governed_contraction=true;
    }
   }
   out.push_back(one(tl,k,Pos::Preposition,{}).surface);
  }
  bool location_contraction=false;
  if(location){
   if(tl==Language::Spanish)out.push_back(one(tl,"in",Pos::Preposition,{}).surface);
   else if(demonstrative_composition_support&&requires_demonstrative_fusion("in",determiner)){
    out.push_back(one(tl,"in_"+determiner+agreement_suffix(af),Pos::Preposition,{}).surface);location_contraction=true;
   }
   else if(determiner=="def"){
    auto k=af.number==Number::Plural?(af.gender==Gender::Feminine?"in_fp":"in_mp"):(af.gender==Gender::Feminine?"in_f":"in_m");
    out.push_back(one(tl,k,Pos::Preposition,{}).surface);
   }else out.push_back(one(tl,"in",Pos::Preposition,{}).surface);
  }
  bool path_contraction=false;
  if(!path_role.empty()){
   std::string k=path_role=="origin"?"de":tl==Language::Spanish||arrival?"to":"destination";
   if(demonstrative_composition_support&&tl==Language::BrazilianPortuguese&&requires_demonstrative_fusion(k,determiner)){
    k+="_"+determiner+agreement_suffix(af);path_contraction=true;
   }else if(determiner=="def"){
    if(tl==Language::Spanish&&af.gender==Gender::Masculine&&af.number==Number::Singular){k+="_m";path_contraction=true;}
    else if(tl==Language::BrazilianPortuguese&&k!="destination"){
     k+=af.number==Number::Plural?(af.gender==Gender::Feminine?"_fp":"_mp"):(af.gender==Gender::Feminine?"_f":"_m");path_contraction=true;
    }
   }
   out.push_back(one(tl,k,Pos::Preposition,{}).surface);
  }
  bool personal_contraction=personal&&tl==Language::Spanish&&determiner=="def"&&af.gender==Gender::Masculine&&af.number==Number::Singular;
  if(personal&&tl==Language::Spanish)out.push_back(one(tl,personal_contraction?"to_m":"to",Pos::Preposition,{}).surface);
  if(np.quantity_bound=="partitive"){
    auto forms=realize(tl,"little_amount",Pos::Determiner,af);
    const Form* chosen=nullptr;
    for(auto* f:forms)if(f->surface.find(' ')!=std::string::npos)chosen=f;
    if(!chosen&&forms.size()==1)chosen=forms.front();
    if(!chosen)abstain("ambiguous_target_form");
    out.push_back(chosen->surface);
    out.push_back(one(tl,"de",Pos::Preposition,{}).surface);
    }
   if(np.quantity_bound=="partitive_bare"){
    auto forms=realize(tl,"little_amount",Pos::Determiner,af);
    const Form* chosen=nullptr;
    for(auto* f:forms)if(f->surface.find(' ')!=std::string::npos)chosen=f;
    if(!chosen&&forms.size()==1)chosen=forms.front();
    if(!chosen)abstain("ambiguous_target_form");
    out.push_back(chosen->surface);
    return out;
   }else if(!np.quantity_bound.empty()&&np.quantity_bound!="partitive"){
   if(!threshold_quantity_support||af.number!=Number::Plural||
      (np.quantity_bound!="quantity_more"&&np.quantity_bound!="quantity_less")||
      (determiner!="cardinal"&&number_id(determiner,"number_")<2))abstain("quantity_bound_generation_integrity");
   out.push_back(one(tl,np.quantity_bound,Pos::Determiner,af).surface);
   out.push_back(one(tl,"de",Pos::Preposition,{}).surface);
  }
  if(determiner=="cardinal"){
   if(!exact_numeric_token(np.cardinal,exact_numeric_support)||af.number!=(np.cardinal=="1"?Number::Singular:Number::Plural))abstain("cardinal_generation_integrity");
   out.push_back(np.cardinal);
  }else if(written_large_cardinal_support&&number_id(determiner,"number_")>=100){
   if(af.number!=Number::Plural)abstain("written_cardinal_generation_integrity");
   out.push_back(render_large_written(tl,number_id(determiner,"number_"),af.gender));
  }else if(!determiner.empty()&&np.quantity_bound!="partitive"&&!path_contraction&&!personal_contraction&&!governed_contraction&&!location_contraction&&!(location&&tl==Language::BrazilianPortuguese&&determiner=="def")){
    if(!np.stacked_dem.empty())out.push_back(one(tl,np.stacked_dem,Pos::Determiner,af).surface);
    if(determiner=="little_amount"){
     auto forms=realize(tl,determiner,Pos::Determiner,af);
     const Form* chosen=nullptr;
     for(auto* f:forms)if(f->surface.find(' ')==std::string::npos)chosen=f;
     if(!chosen&&forms.size()==1)chosen=forms.front();
     if(!chosen)abstain("ambiguous_target_form");
     out.push_back(chosen->surface);
    }else out.push_back(one(tl,determiner,Pos::Determiner,af).surface);
   }
  if(!np.prenominal_modifier.empty()){
   if(!prenominal_modifier(np.prenominal_modifier))abstain("prenominal_generation_integrity");
   out.push_back(one(tl,np.prenominal_modifier,Pos::Adjective,af).surface);
  }
  if(!np.lexical_prenominal.empty()){
   auto& m=require_mapping(sl,np.lexical_prenominal,Pos::Adjective);
   out.push_back(one(tl,m.target,m.target_pos,af).surface);
  }
  out.push_back(noun.surface);
  if(!np.adjective.empty()&&np.lexical_prenominal.empty()){auto& m=require_mapping(sl,np.adjective,Pos::Adjective);out.push_back(one(tl,m.target,m.target_pos,af).surface);}
   if(!np.adjective2.empty()){auto& m2=require_mapping(sl,np.adjective2,Pos::Adjective);out.push_back(one(tl,m2.target,m2.target_pos,af).surface);}
   if(!np.para_temporal.empty()){
    if(np.para_temporal!="tomorrow")abstain("para_temporal_integrity");
    out.push_back(one(tl,"purpose",Pos::Preposition,{}).surface);
    out.push_back(one(tl,"tomorrow",Pos::Adverb,{}).surface);
   }
   if(np.para_nominal){
    out.push_back(one(tl,"purpose",Pos::Preposition,{}).surface);
    auto inner=realize_np(sl,tl,*np.para_nominal,false);out.insert(out.end(),inner.begin(),inner.end());
   }
   if(!np.para_infinitive.empty()){
    auto* pm=mapping(sl,np.para_infinitive);if(!pm)abstain("missing_directional_mapping");
    out.push_back(one(tl,"purpose",Pos::Preposition,{}).surface);
    Features vf;vf.tense=Tense::Infinitive;
    out.push_back(one(tl,pm->target,pm->target_pos,vf).surface);
   }
  if(np.possessor){
   if(np.genitive_relation=="lexical_de"){
    auto mode=np.possessor->determiner.empty()?"bare":np.possessor->determiner=="def"?"def":np.possessor->determiner.rfind("poss_",0)==0?"poss":"";
    if(!nominal_de_frames.count({sl,np.noun,np.possessor->noun,mode}))abstain("nominal_de_generation_integrity");
   }
   auto poss=realize_np(sl,tl,*np.possessor,false,nullptr,false,false,"origin");
   out.insert(out.end(),poss.begin(),poss.end());
  }
  if(!np.pronoun_possessor.empty())out.push_back(one(tl,np.pronoun_possessor,Pos::Preposition,{}).surface);
  if(np.coordinate){
   if(prep||location||personal||!path_role.empty())abstain("unsupported_coordinated_prepositional_phrase");
   Features rhs;auto other=realize_np(sl,tl,*np.coordinate,false,&rhs);
   auto conj=one(tl,"and",Pos::Conjunction,{}).surface;
   if(tl==Language::Spanish&&!other.empty()&&other[0].rfind("i",0)==0)conj="e";
   out.push_back(conj);out.insert(out.end(),other.begin(),other.end());
   if(features_out){features_out->number=Number::Plural;features_out->gender=af.gender==Gender::Feminine&&rhs.gender==Gender::Feminine?Gender::Feminine:Gender::Masculine;}
  }
  return out;
 }
 std::vector<std::string> realize_location(Language sl,Language tl,const Clause& c) const{
  if(c.spatial_relation.empty())return realize_np(sl,tl,c.location,false,nullptr,true);
  if(!spatial_relation_support||!spatial_physical(sl,c.location,true))abstain("spatial_generation_integrity");
  auto k=c.spatial_relation;
  std::vector<std::string> words{one(tl,k,Pos::Preposition,{}).surface};
  bool governed=k!="spatial_between"&&k!="spatial_over";
  auto np=c.location.proper_place?realize_np(sl,tl,c.location,false,nullptr,false,false,"origin"):
      realize_np(sl,tl,c.location,governed,nullptr,false,false,"",false,"de");
  words.insert(words.end(),np.begin(),np.end());
  if(k=="spatial_between"){
   if(!c.second_landmark||!spatial_physical(sl,*c.second_landmark,true))abstain("spatial_generation_integrity");
   auto rhs=realize_np(sl,tl,*c.second_landmark,false);
   if(rhs.empty())abstain("spatial_generation_integrity");
   std::string conj=one(tl,"and",Pos::Conjunction,{}).surface;
   if(tl==Language::Spanish&&u::casefold(rhs.front()).rfind("i",0)==0)conj="e";
   words.push_back(conj);words.insert(words.end(),rhs.begin(),rhs.end());
  }else if(c.second_landmark)abstain("spatial_generation_integrity");
  return words;
 }
 std::vector<std::string> generate_research(Language sl,Language tl,const Clause& c,Pos p) const{
  std::vector<std::string> words;Features sf=c.subject_features;
  if(c.exclamative_fragment){
   std::vector<std::string> result;
   if(!c.fragment_adjective.empty()){
    auto& mm=require_mapping(sl,c.fragment_adjective,Pos::Adjective);
    Features af;af.number=c.subject_features.number;af.gender=c.subject_features.gender;
    result.push_back(one(tl,mm.target,mm.target_pos,af).surface);
    return result;
   }
   if(!c.fragment_adverb.empty()){
     if(c.negative)result.push_back(one(tl,"not",Pos::Negation,{}).surface);
     if(!c.fragment_degree.empty()){
      auto forms=realize(tl,c.fragment_degree,Pos::Adverb,{});
      const Form* chosen=nullptr;
      for(auto* f:forms)if(f->surface==(tl==Language::Spanish?"muy":"muito"))chosen=f;
      if(!chosen&&forms.size()==1)chosen=forms.front();
      if(!chosen)abstain("ambiguous_target_form");
      result.push_back(chosen->surface);
     }
     result.push_back(one(tl,c.fragment_adverb,Pos::Adverb,{}).surface);
     return result;
    }
    result.push_back(tl==Language::Spanish?"qué":"que");
   auto np=realize_np(sl,tl,c.subject_np,false);result.insert(result.end(),np.begin(),np.end());
   return result;
  }
   if(c.imperative&&(!c.implicit_subject||c.question||!c.modality.empty()||(c.verb_features.tense!=Tense::SubjunctivePresent&&c.verb_features.tense!=Tense::Imperative)||
     (!c.negative&&c.subject_features.person==Person::Second&&c.verb_features.tense==Tense::SubjunctivePresent)||
     (!c.negative&&c.subject_features.person==Person::First&&c.subject_features.number==Number::Singular)))abstain("imperative_generation_integrity");
  if(tl==Language::Spanish&&concept(c.predicate)=="break"&&c.nominal_subject&&!c.has_object&&!c.experiencer_construction){
   // Accidental break construction: se (plus me) + verb + theme.
   std::vector<std::string> result;
   result.push_back(one(tl,"refl_3",Pos::Clitic,{}).surface);
   if(!c.accidental_me.empty())result.push_back(one(tl,c.accidental_me,Pos::Clitic,{}).surface);
   auto& vm=require_mapping(sl,c.predicate,p);
   Features vf=c.verb_features;vf.person=Person::Third;vf.number=c.subject_features.number;
   result.push_back(one(tl,vm.target,vm.target_pos,vf).surface);
   auto np=realize_np(sl,tl,c.subject_np,false);result.insert(result.end(),np.begin(),np.end());
   return result;
  }
  if(c.existential){
   if(c.object_infinitive){
    // Spanish hay-que obligation transfers as an impersonal
    // evaluative in Portuguese (é preciso + infinitive).
    if(c.negative||p!=Pos::Auxiliary||c.verb_features.tense!=Tense::Present)abstain("hay_que_integrity");
    const auto& inf=*c.object_infinitive;
    if(!inf.clause.controlled_infinitive||!inf.clause.shared_subject)abstain("hay_que_integrity");
    std::vector<std::string> result;
    if(tl==Language::BrazilianPortuguese){
     Features vf;vf.person=Person::Third;vf.number=Number::Singular;vf.tense=Tense::Present;
     result.push_back(one(tl,"pt_be_identity",Pos::VerbCopular,vf).surface);
     Features af;af.number=Number::Singular;af.gender=Gender::Masculine;
     result.push_back(one(tl,"pt_needed",Pos::Adjective,af).surface);
    }else{
     result.push_back(one(tl,"existential",Pos::Auxiliary,c.verb_features).surface);
     result.push_back(one(tl,"that",Pos::Conjunction,{}).surface);
    }
    auto sub=generate_research(sl,tl,inf.clause,inf.predicate_pos);
    result.insert(result.end(),sub.begin(),sub.end());
    return result;
   }
   if(p!=Pos::Auxiliary||!c.has_object||!c.subject.empty()||c.verb_features.person!=Person::Third||c.verb_features.number!=Number::Singular||!c.modality.empty()||frequency(c.temporal))abstain("existential_integrity");
   if(c.negative)words.push_back(one(tl,"not",Pos::Negation,{}).surface);
   words.push_back(one(tl,"existential",Pos::Auxiliary,c.verb_features).surface);
   auto np=realize_np(sl,tl,c.object,false);words.insert(words.end(),np.begin(),np.end());
   if(c.has_location){
    auto loc=realize_location(sl,tl,c);
    words.insert(words.end(),loc.begin(),loc.end());
   }
   if(!c.temporal.empty()){
    auto t=one(tl,c.temporal,Pos::Adverb,{}).surface;
    if(c.fronted_temporal&&!c.question){words.insert(words.begin(),",");words.insert(words.begin(),t);}
    else words.push_back(t);
    if(!c.temporal_degree.empty()){
     auto forms=realize(tl,c.temporal_degree,Pos::Adverb,{});
     const Form* chosen=nullptr;
     for(auto* f:forms)if(f->surface==(tl==Language::Spanish?"más":"mais"))chosen=f;
     if(!chosen&&forms.size()==1)chosen=forms.front();
     if(!chosen)abstain("ambiguous_target_form");
     words.push_back(chosen->surface);
    }
   }
   return words;
  }
  if(c.experiencer_construction&&tl==Language::Spanish){
   if((!c.has_object&&!c.activity_complement)||(c.has_object&&c.activity_complement)||(c.subject_features.person!=Person::First&&c.subject!="you"))abstain("unsupported_experiencer");
   if(c.negative)words.push_back(one(tl,"not",Pos::Negation,{}).surface);
   words.push_back(one(tl,c.subject=="you"?"object_you":sf.number==Number::Singular?"me":"us",Pos::Clitic,{}).surface);
   auto& vm=require_mapping(sl,c.predicate,p);Features vf=c.verb_features;vf.person=Person::Third;vf.number=c.activity_complement?Number::Singular:c.object.source_features.number;
   if(!c.modality.empty())abstain("unsupported_experiencer_modal");
   words.push_back(one(tl,vm.target,vm.target_pos,vf).surface);
   if(c.activity_complement){
    if(!activity_complement_support||!c.activity_complement->clause.controlled_infinitive||!c.activity_complement->clause.shared_subject)
     abstain("activity_complement_integrity");
    auto a=generate_research(sl,tl,c.activity_complement->clause,c.activity_complement->predicate_pos);
    words.insert(words.end(),a.begin(),a.end());
   }else{
    auto np=realize_np(sl,tl,c.object,false);words.insert(words.end(),np.begin(),np.end());
   }
   if(!c.temporal.empty()){
    auto t=one(tl,c.temporal,Pos::Adverb,{}).surface;
    if(c.fronted_temporal&&!c.question){words.insert(words.begin(),",");words.insert(words.begin(),t);}
    else words.push_back(t);
    if(!c.temporal_degree.empty()){
     auto forms=realize(tl,c.temporal_degree,Pos::Adverb,{});
     const Form* chosen=nullptr;
     for(auto* f:forms)if(f->surface==(tl==Language::Spanish?"más":"mais"))chosen=f;
     if(!chosen&&forms.size()==1)chosen=forms.front();
     if(!chosen)abstain("ambiguous_target_form");
     words.push_back(chosen->surface);
    }
   }
   return words;
  }
  if(c.nominal_subject){
   words=realize_np(sl,tl,c.subject_np,false,&sf);
    if(!(c.subject_np.coordinate&&(c.subject_np.noun=="he"||c.subject_np.noun=="she"||c.subject_np.noun=="they_m"||c.subject_np.noun=="they_f"||c.subject_np.noun=="i"||c.subject_np.noun=="we")))sf.person=Person::Third;
   if(c.shared_subject)words.clear();
   if(c.relative_clause){
    const auto& rel=*c.relative_clause;
    if(c.shared_subject||rel.clause.shared_subject==rel.object_gap||
       (rel.object_gap&&rel.clause.has_object))abstain("relative_gap_integrity");
    if(rel.nonrestrictive)words.push_back(",");
    words.push_back(one(tl,"that",Pos::Conjunction,{}).surface);
    auto modifier=generate_research(sl,tl,rel.clause,rel.predicate_pos);
    words.insert(words.end(),modifier.begin(),modifier.end());
    if(rel.nonrestrictive)words.push_back(",");
   }
  }
  else if(c.subject=="implicit3"){
   if(!c.implicit_subject||sf.person!=Person::Third)abstain("implicit_subject_integrity");
   // Preserve an unexpressed third-person referent rather than
   // choosing él/ella/usted or ele/ela/você. Both written languages
   // permit context-dependent third-person omission.
  }else{
   Features req;req.number=sf.number;req.gender=sf.gender;
   auto& pron=one(tl,c.subject,Pos::Pronoun,req);if(!c.shared_subject)sf=pron.features;
   // Explicit pronoun insertion for first-person Spanish pro-drop is
   // a grammatical realization, not a gender or register inference.
   if(!c.shared_subject&&!c.imperative&&!c.suppress_subject_pronoun&&!(tl==Language::Spanish&&!c.interrogative.empty()&&c.subject=="you"))words.push_back(pron.surface);
  }
  std::vector<std::string> postposed;
  if(c.postposed_subject){
   if(!postposed_subject_support||!c.nominal_subject||c.shared_subject||c.has_object||c.passive||
      p!=Pos::VerbIntransitive||words.empty())abstain("postposed_subject_generation_integrity");
   postposed.swap(words);
  }
  if(frequency(c.temporal)||medial_operator(c.temporal))words.push_back(one(tl,c.temporal,Pos::Adverb,{}).surface);
  if(c.negative)words.push_back(one(tl,"not",Pos::Negation,{}).surface);
  std::string clitic=c.clitic;
  if(c.reflexive_object)
   clitic=c.subject=="i"?"me":tl==Language::Spanish&&c.subject=="you"?"refl_2":"refl_3";
  if(c.clitic_antecedent){
   if(!discourse_clitic_support||c.has_object||c.reflexive_object||c.infinitival_clitic||c.implicit_subject||
      c.clitic!=accusative_identity(c.clitic_antecedent->source_features)||p!=Pos::VerbTransitive)
    abstain("discourse_clitic_generation_integrity");
   auto m=mapping(sl,c.predicate);
   if(!m||m->target_pos!=Pos::VerbTransitive||!allows_object(sl,c.predicate,*m,c.clitic_antecedent->noun))
    abstain("discourse_clitic_argument_integrity");
   Features target_features;
   realize_np(sl,tl,*c.clitic_antecedent,false,&target_features);
   clitic=accusative_identity(target_features);
   if(clitic.empty())abstain("discourse_clitic_target_agreement");
  }
  if(c.aspectual_clitic&&!(concept(c.predicate)=="eat"||concept(c.predicate)=="drink"))abstain("aspectual_clitic_integrity");
   if(c.aspectual_clitic&&tl==Language::BrazilianPortuguese)clitic="";
   if(!clitic.empty())clitic=one(tl,clitic,Pos::Clitic,{}).surface;
  if(!clitic.empty()&&!c.infinitival_clitic)words.push_back(clitic);
  auto& vm=require_mapping(sl,c.predicate,p);Features vf=c.verb_features;vf.person=sf.person;vf.number=sf.number;
   // Spanish tú imperatives realize in Portuguese as você
   // subjunctive imperatives (sal -> saia).
   if(c.imperative&&c.verb_features.tense==Tense::Imperative&&tl==Language::BrazilianPortuguese){vf.tense=Tense::SubjunctivePresent;vf.person=Person::Third;}
  if(c.future_temporal_subordinate)vf.tense=future_temporal_mood(tl);
  if(c.controlled_infinitive&&c.modality=="progressive"){
    if(!c.shared_subject||c.passive||!c.clitic.empty())abstain("controlled_infinitive_integrity");
    Features nonfinite;nonfinite.tense=Tense::Gerund;
    words.push_back(tl==Language::Spanish?"estar":"estar");
    words.push_back(one(tl,vm.target,vm.target_pos,nonfinite).surface);
   }else if(c.controlled_infinitive){
   if(!c.shared_subject||c.passive||!c.modality.empty()||!c.clitic.empty()||vf.tense!=Tense::Infinitive)abstain("controlled_infinitive_integrity");
   Features nonfinite;nonfinite.tense=Tense::Infinitive;
   words.push_back(one(tl,vm.target,vm.target_pos,nonfinite).surface);
  }else if(c.passive){
   bool modal=composed_passive_support&&(c.modality=="ability"||c.modality=="obligation"||c.modality=="prospective");
   auto auxiliary=tl==Language::Spanish?"es_be_identity":"pt_be_identity";
   auto source_aux=sl==Language::Spanish?"es_be_identity":"pt_be_identity";
   bool perfect=c.modality=="perfect"&&perfect_copular.count({sl,source_aux})&&perfect_copular.count({tl,auxiliary})&&
     (vf.tense==Tense::Imperfect||vf.tense==Tense::Conditional);
   if(!c.nominal_subject||p!=Pos::VerbTransitive||vm.target_pos!=Pos::VerbTransitive||
      (!c.modality.empty()&&!modal&&!perfect)||c.has_object||(!modal&&!perfect&&vf.tense!=Tense::Past&&!c.passive_agent))abstain("passive_generation_integrity");
   if(modal||perfect){
    words.push_back(one(tl,c.modality,Pos::Auxiliary,vf).surface);
    Features nonfinite;nonfinite.tense=perfect?Tense::Participle:Tense::Infinitive;
    words.push_back(one(tl,auxiliary,Pos::VerbCopular,nonfinite).surface);
   }else words.push_back(one(tl,auxiliary,Pos::VerbCopular,vf).surface);
   Features participle;participle.tense=Tense::PassiveParticiple;participle.gender=sf.gender;participle.number=sf.number;
   words.push_back(one(tl,vm.target,vm.target_pos,participle).surface);
   if(c.passive_agent){
    auto agent=realize_np(sl,tl,*c.passive_agent,true,nullptr,false,false,"",false,"agent");
    words.insert(words.end(),agent.begin(),agent.end());
   }
  }else if(!c.modality.empty()){
   const Form* auxp=nullptr;
    if(c.modality=="obligation"){
     auto forms=realize(tl,c.modality,Pos::Auxiliary,vf);
     for(auto* f:forms)if(f->surface.size()>4&&f->surface.compare(f->surface.size()-4,4," que")==0)auxp=f;
     if(!auxp&&!forms.empty()){
      bool same=true;for(auto* f:forms)if(f->surface!=forms.front()->surface)same=false;
      if(same)auxp=forms.front();
     }
     if(!auxp)abstain("ambiguous_target_form");
    }else auxp=&one(tl,c.modality,Pos::Auxiliary,vf);
    auto& aux=*auxp;
   Features nonfinite;nonfinite.tense=auxiliary_complement(c.modality);
   auto& main=one(tl,vm.target,vm.target_pos,nonfinite);
   if(aux.features.tense!=vf.tense||main.features.tense!=nonfinite.tense)abstain("modality_generation_integrity");
   words.push_back(aux.surface);
   if(c.infinitival_clitic&&tl==Language::BrazilianPortuguese)words.push_back(clitic);
   words.push_back(c.infinitival_clitic&&tl==Language::Spanish?main.surface+clitic:main.surface);
  }else if(c.elliptical_verb){
   if(!c.has_object||c.implicit_subject||c.shared_subject||c.passive||!c.modality.empty()||!c.clitic.empty())abstain("elliptical_verb_integrity");
  }else words.push_back(one(tl,vm.target,vm.target_pos,vf).surface);
  words.insert(words.end(),postposed.begin(),postposed.end());
   if(c.comitative){
    words.push_back(one(tl,"with",Pos::Preposition,{}).surface);
    auto np=realize_np(sl,tl,*c.comitative,false);words.insert(words.end(),np.begin(),np.end());
   }
  if(!c.postverbal_manner.empty()){
   if(!manner(c.postverbal_manner))abstain("postverbal_manner_integrity");
   words.push_back(one(tl,c.postverbal_manner,Pos::Adverb,{}).surface);
  }
  if(!c.manner_adjective.empty()){
   if(c.manner_degree!="degree_very")abstain("manner_degree_integrity");
   auto forms=realize(tl,"degree_very",Pos::Adverb,{});
   const Form* chosen=nullptr;
   for(auto* f:forms)if(f->surface==(tl==Language::Spanish?"muy":"muito"))chosen=f;
   if(!chosen&&forms.size()==1)chosen=forms.front();
   if(!chosen)abstain("ambiguous_target_form");
   words.push_back(chosen->surface);
   auto& mm=require_mapping(sl,c.manner_adjective,Pos::Adjective);
   Features mf;mf.number=Number::Singular;mf.gender=Gender::Masculine;
   words.push_back(one(tl,mm.target,mm.target_pos,mf).surface);
  }
  if(c.coordinated_infinitive){
   const auto& coord=*c.coordinated_infinitive;
   if(c.modality!="know_how"||!coord.clause.controlled_infinitive||!coord.clause.shared_subject||
      coord.clause.purpose_clause||coord.clause.activity_complement)
    abstain("coordinated_infinitive_integrity");
   words.push_back(one(tl,"and",Pos::Conjunction,{}).surface);
   auto sub=generate_research(sl,tl,coord.clause,coord.predicate_pos);
   words.insert(words.end(),sub.begin(),sub.end());
  }
  if(c.has_object){
   if(c.alternate_de&&concept(c.predicate)!="think_about")abstain("alternate_de_integrity");
   auto np=realize_np(sl,tl,c.object,vm.target_pos==Pos::VerbPrepositional,nullptr,false,c.personal_object,"",false,c.alternate_de?"de":vm.target_prep);
   if(c.elliptical_verb&&tl==Language::BrazilianPortuguese&&c.personal_object)words.push_back("a");
   words.insert(words.end(),np.begin(),np.end());
   if(c.object_de_noun){
    words.push_back(one(tl,"de",Pos::Preposition,{}).surface);
    auto np2=realize_np(sl,tl,*c.object_de_noun,false);words.insert(words.end(),np2.begin(),np2.end());
   }
   if(c.object_infinitive){
    const auto& inf=*c.object_infinitive;
    if(!inf.object_gap||!inf.clause.shared_subject||inf.clause.has_object||inf.clause.passive)abstain("object_infinitive_integrity");
    words.push_back(tl==Language::Spanish?one(tl,"that",Pos::Conjunction,{}).surface:one(tl,"to",Pos::Preposition,{}).surface);
    auto sub2=generate_research(sl,tl,inf.clause,inf.predicate_pos);
    words.insert(words.end(),sub2.begin(),sub2.end());
   }
   if(c.object_like){
    words.push_back(one(tl,"like_as",Pos::Preposition,{}).surface);
    auto np3=realize_np(sl,tl,*c.object_like,false);words.insert(words.end(),np3.begin(),np3.end());
   }
   if(c.object_relative_clause){
    const auto& rel=*c.object_relative_clause;
    if(rel.nonrestrictive||rel.clause.shared_subject==rel.object_gap||
       (rel.object_gap&&rel.clause.has_object))abstain("object_np_relative_integrity");
    words.push_back(one(tl,"that",Pos::Conjunction,{}).surface);
    auto modifier=generate_research(sl,tl,rel.clause,rel.predicate_pos);
    words.insert(words.end(),modifier.begin(),modifier.end());
   }
  }else if(c.object_relative_clause&&c.free_relative_head.empty())abstain("missing_relative_antecedent");
  if(c.activity_complement&&!c.experiencer_construction){
   if(!activity_complement_support||c.has_object||
      !c.activity_complement->clause.controlled_infinitive||!c.activity_complement->clause.shared_subject)
    abstain("infinitive_object_integrity");
   if(concept(c.predicate)=="start"||concept(c.predicate)=="start_obj"||(concept(c.predicate)=="arrive"&&concept(c.activity_complement->clause.predicate)=="be_identity"))words.push_back(one(tl,"to",Pos::Preposition,{}).surface);
   auto a=generate_research(sl,tl,c.activity_complement->clause,c.activity_complement->predicate_pos);
   words.insert(words.end(),a.begin(),a.end());
  }else if(c.activity_complement){
   if(!activity_complement_support||tl!=Language::BrazilianPortuguese||!c.experiencer_construction||
      vm.target_pos!=Pos::VerbPrepositional||vm.target_prep!="de"||c.has_object||
      !c.activity_complement->clause.controlled_infinitive||!c.activity_complement->clause.shared_subject)
    abstain("activity_complement_integrity");
   words.push_back(one(tl,"de",Pos::Preposition,{}).surface);
   auto a=generate_research(sl,tl,c.activity_complement->clause,c.activity_complement->predicate_pos);
   words.insert(words.end(),a.begin(),a.end());
  }
  if(c.recipient){
   auto np=realize_np(sl,tl,*c.recipient,false,nullptr,false,false,"destination",true);
   words.insert(words.end(),np.begin(),np.end());
  }
  if(c.has_nominal_complement){
    if(!c.free_relative_head.empty()&&c.object_relative_clause){
     const auto& frel=*c.object_relative_clause;
     if(frel.nonrestrictive||!frel.object_gap||frel.clause.shared_subject==frel.object_gap)abstain("free_relative_integrity");
     if(c.free_relative_head=="todo_do"){
      words.push_back(tl==Language::Spanish?"todo":"tudo");
      words.push_back(tl==Language::Spanish?"lo":one(tl,"de_m",Pos::Preposition,{}).surface);
     }else words.push_back(c.free_relative_head=="todo"?(tl==Language::Spanish?"todo":"tudo"):c.free_relative_head=="isso"?(tl==Language::Spanish?"lo":"isso"):(tl==Language::Spanish?"lo":"o"));
     words.push_back(one(tl,"that",Pos::Conjunction,{}).surface);
     auto sub=generate_research(sl,tl,frel.clause,frel.predicate_pos);
     words.insert(words.end(),sub.begin(),sub.end());
    }else if(c.nominal_complement.pronoun_possessor=="like_as"){
     words.push_back(one(tl,"like_as",Pos::Preposition,{}).surface);
     Features pf=c.nominal_complement.source_features;
     words.push_back(one(tl,c.nominal_complement.noun,Pos::Pronoun,pf).surface);
    }else{auto np=realize_np(sl,tl,c.nominal_complement,false);words.insert(words.end(),np.begin(),np.end());}
   }
  if(!c.complement_adjective.empty()){
   // Spanish degree_very has two surfaces: muy generally, mucho
   // before comparatives. Select by the modified adjective concept.
   auto degree_form=[&](const std::string& sense,const std::string& adj_id)->const Form*{
    auto forms=realize(tl,sense,Pos::Adverb,{});
    if(forms.size()==1)return forms.front();
    if(tl==Language::Spanish&&sense=="degree_very"){
     const std::string& want=concept(adj_id)=="better"?"mucho":"muy";
      for(auto* f:forms)if(f->surface==want)return f;
     }
     if(tl==Language::BrazilianPortuguese&&sense=="degree_very"){
      for(auto* f:forms)if(f->surface=="muito")return f;
    }
    abstain("ambiguous_target_form");
    return nullptr;
   };
   auto* pm=mapping(sl,c.complement_adjective);
   if(!pm)abstain("missing_directional_mapping");
   Features af=c.complement_features;
   if(sf.gender!=Gender::None)af.gender=sf.gender;
   af.number=sf.number;
   if(!c.adjective_degree.empty())words.push_back(degree_form(c.adjective_degree,c.complement_adjective)->surface);
   if(pm->source_pos==Pos::Adjective){
    words.push_back(one(tl,pm->target,pm->target_pos,af).surface);
   }else{
    Features pf;pf.gender=af.gender;pf.number=af.number;pf.tense=af.tense;
    words.push_back(one(tl,pm->target,pm->target_pos,pf).surface);
   }
   for(const auto& adj:c.additional_adjectives){
    if(c.adjective_coordination!="and"&&c.adjective_coordination!="or")abstain("adjective_coordination_generation_integrity");
    auto& transfer=require_mapping(sl,adj.sense,Pos::Adjective);auto f=adj.features;
    if(sf.gender!=Gender::None)f.gender=sf.gender;
    f.number=sf.number;
    std::vector<std::string> constituent;
    if(!adj.degree.empty())constituent.push_back(degree_form(adj.degree,adj.sense)->surface);
    constituent.push_back(one(tl,transfer.target,transfer.target_pos,f).surface);
    auto conjunction=c.adjective_coordination;
    if(tl==Language::Spanish&&conjunction=="or"&&spanish_or_before_o(u::casefold(constituent.front())))conjunction="or_u";
    auto surface=one(tl,conjunction,Pos::Conjunction,{}).surface;
    if(tl==Language::Spanish&&conjunction=="and"&&u::casefold(constituent.front()).rfind("i",0)==0)surface="e";
    words.push_back(surface);words.insert(words.end(),constituent.begin(),constituent.end());
   }
  }else if(!c.additional_adjectives.empty())abstain("missing_coordinated_predicate_head");
  if(c.predicate_pp){
    if(!c.predicate_pp_favor.empty()){
     words.push_back(one(tl,"to",Pos::Preposition,{}).surface);
     auto& fm=require_mapping(sl,c.predicate_pp_favor,Pos::Noun);
     Features ff;ff.number=Number::Singular;ff.gender=Gender::Masculine;
     words.push_back(one(tl,fm.target,fm.target_pos,ff).surface);
     auto np=realize_np(sl,tl,*c.predicate_pp,true,nullptr,false,false,"",false,"de");words.insert(words.end(),np.begin(),np.end());
    }else if(c.predicate_pp_prep=="purpose"){
     words.push_back(one(tl,"purpose",Pos::Preposition,{}).surface);
     auto np=realize_np(sl,tl,*c.predicate_pp,false);words.insert(words.end(),np.begin(),np.end());
    }else if(c.predicate_pp_prep=="with"){
     words.push_back(one(tl,"with",Pos::Preposition,{}).surface);
     auto np=realize_np(sl,tl,*c.predicate_pp,false);words.insert(words.end(),np.begin(),np.end());
    }else{
     words.push_back(one(tl,"de",Pos::Preposition,{}).surface);
     auto np=realize_np(sl,tl,*c.predicate_pp,false);words.insert(words.end(),np.begin(),np.end());
    }
   }
   if(c.adjective_complement){
    auto np=realize_np(sl,tl,*c.adjective_complement,true,nullptr,false,false,"",false,"de");words.insert(words.end(),np.begin(),np.end());
   }
   if(c.subject_infinitive){
   const auto& subj=*c.subject_infinitive;
   if(concept(c.predicate)!="be_identity"||!c.implicit_subject||!subj.clause.controlled_infinitive||!subj.clause.shared_subject||
      subj.clause.purpose_clause||subj.clause.activity_complement||subj.clause.coordinated_infinitive)
    abstain("subject_infinitive_integrity");
   auto sub=generate_research(sl,tl,subj.clause,subj.predicate_pos);
   words.insert(words.end(),sub.begin(),sub.end());
  }
  if(c.finite_subject_clause){
   const auto& subj=*c.finite_subject_clause;
   if(concept(c.predicate)!="be_identity"||!c.implicit_subject||subj.clause.controlled_infinitive||subj.clause.shared_subject||
      subj.clause.verb_features.tense!=Tense::SubjunctivePresent||subj.clause.passive||subj.clause.experiencer_construction||subj.clause.subject_infinitive||subj.clause.finite_subject_clause)
    abstain("finite_subject_clause_integrity");
   words.push_back(one(tl,"that",Pos::Conjunction,{}).surface);
   auto sub=generate_research(sl,tl,subj.clause,subj.predicate_pos);
   words.insert(words.end(),sub.begin(),sub.end());
  }
  if(c.has_location){
   auto loc=realize_location(sl,tl,c);
   if(c.fronted_location)loc.push_back(",");
   words.insert(c.fronted_location?words.begin():words.end(),loc.begin(),loc.end());
  }
  if(!c.path_role.empty()){
   if(c.temporal_before_path){
    if(!temporal_adjunct(c.temporal))abstain("temporal_before_path_integrity");
    words.push_back(one(tl,c.temporal,Pos::Adverb,{}).surface);
   }
   auto path=realize_np(sl,tl,c.path_place,false,nullptr,false,false,c.path_role,concept(c.predicate)=="arrive");
   words.insert(words.end(),path.begin(),path.end());
  }
  if(c.temporal_interval){
   std::vector<std::string> span;
   if(c.temporal_relation.empty()){
    span.push_back(one(tl,"during",Pos::Preposition,{}).surface);
    auto np=realize_np(sl,tl,*c.temporal_interval,false);span.insert(span.end(),np.begin(),np.end());
   }else{
    if(!temporal_relation_support||(c.temporal_relation!="clock"&&!temporal_landmark(sl,*c.temporal_interval)))abstain("temporal_generation_integrity");
    if(c.temporal_relation=="bare_duration"){
     auto np=realize_np(sl,tl,*c.temporal_interval,false);span.insert(span.end(),np.begin(),np.end());
    }else if(c.temporal_relation=="clock"){
      Features nf=c.temporal_interval->source_features;
      if(tl==Language::BrazilianPortuguese){
       span.push_back(one(tl,nf.number==Number::Plural?(nf.gender==Gender::Feminine?"to_fp":"to_mp"):(nf.gender==Gender::Feminine?"to_f":"to_m"),Pos::Preposition,{}).surface);
      }else{
       span.push_back(one(tl,"to",Pos::Preposition,{}).surface);
       span.push_back(one(tl,"def",Pos::Determiner,nf).surface);
      }
      span.push_back(one(tl,c.temporal_interval->noun,Pos::Determiner,nf).surface);
     }else if(c.temporal_relation=="before"||c.temporal_relation=="after"){
     span.push_back(one(tl,c.temporal_relation+"_marker",Pos::Preposition,{}).surface);
     auto np=realize_np(sl,tl,*c.temporal_interval,true,nullptr,false,false,"",false,"de");
     span.insert(span.end(),np.begin(),np.end());
    }else if(c.temporal_relation=="in_future"){
     span.push_back(one(tl,"in",Pos::Preposition,{}).surface);
     auto np=realize_np(sl,tl,*c.temporal_interval,false);span.insert(span.end(),np.begin(),np.end());
    }else if(c.temporal_relation=="for_duration"){
     span.push_back(one(tl,"per_frequency",Pos::Preposition,{}).surface);
     auto np=realize_np(sl,tl,*c.temporal_interval,false);span.insert(span.end(),np.begin(),np.end());
    }else if(c.temporal_relation=="at_afternoon"){
     if(tl==Language::BrazilianPortuguese){
      span.push_back(one(tl,"to_f",Pos::Preposition,{}).surface);
      auto& m=require_mapping(sl,c.temporal_interval->noun,Pos::Noun);
      span.push_back(one(tl,m.target,m.target_pos,c.temporal_interval->source_features).surface);
     }else{
      auto np=*c.temporal_interval;np.determiner="proximal";
      auto rendered=realize_np(sl,tl,np,false);span.insert(span.end(),rendered.begin(),rendered.end());
     }
    }else if(c.temporal_relation=="since"){
     span.push_back(one(tl,"since_marker",Pos::Preposition,{}).surface);
     auto np=realize_np(sl,tl,*c.temporal_interval,false);span.insert(span.end(),np.begin(),np.end());
    }else abstain("temporal_generation_integrity");
   }
   if(c.fronted_interval){span.push_back(",");words.insert(words.begin(),span.begin(),span.end());}
   else words.insert(words.end(),span.begin(),span.end());
  }
  for(const auto& a:c.event_adjuncts){
   if(!a.nominal){words.push_back(one(tl,a.sense,Pos::Adverb,{}).surface);continue;}
   std::vector<std::string> span;
   if(a.kind=="place"&&a.sense=="in"){
    Clause loc=c;loc.has_location=true;loc.location=*a.nominal;
    span=realize_location(sl,tl,loc);
   }else if(a.kind=="duration"&&a.sense=="during"){
    span.push_back(one(tl,"during",Pos::Preposition,{}).surface);
    auto np=realize_np(sl,tl,*a.nominal,false);span.insert(span.end(),np.begin(),np.end());
   }else if(a.kind=="frequency"){
    span=realize_np(sl,tl,*a.nominal,false);
   }else if(a.kind=="frequency_per"){
    span.push_back(one(tl,"per_frequency",Pos::Preposition,{}).surface);
    auto np=realize_np(sl,tl,*a.nominal,false);span.insert(span.end(),np.begin(),np.end());
   }else if(a.kind=="time"&&(a.sense=="before"||a.sense=="after")){
    span.push_back(one(tl,a.sense+"_marker",Pos::Preposition,{}).surface);
    auto np=realize_np(sl,tl,*a.nominal,true,nullptr,false,false,"",false,"de");
    span.insert(span.end(),np.begin(),np.end());
   }else abstain("event_adjunct_generation_integrity");
   words.insert(words.end(),span.begin(),span.end());
  }
  if(c.purpose_clause){
   const auto& purpose=*c.purpose_clause;
   if(!purpose.clause.controlled_infinitive||!purpose.clause.shared_subject||purpose.clause.purpose_clause)
    abstain("purpose_clause_integrity");
   if(tl==Language::Spanish&&concept(c.predicate)=="go_path")words.push_back("a");
   else words.push_back(one(tl,"purpose",Pos::Preposition,{}).surface);
   auto adjunct=generate_research(sl,tl,purpose.clause,purpose.predicate_pos);
   words.insert(words.end(),adjunct.begin(),adjunct.end());
  }
  if(c.temporal_pp&&!c.temporal.empty()){
    std::vector<std::string> front;
    front.push_back(one(tl,c.temporal,Pos::Adverb,{}).surface);
    front.push_back(tl==Language::Spanish?"a":"pela");
    auto np=realize_np(sl,tl,*c.temporal_pp,false);front.insert(front.end(),np.begin(),np.end());
    words.insert(words.begin(),front.begin(),front.end());
   }else if(!c.temporal.empty()&&!c.temporal_before_path&&!frequency(c.temporal)&&!medial_operator(c.temporal)){
    auto t=one(tl,c.temporal,Pos::Adverb,{}).surface;
    std::string deg;
    if(!c.temporal_degree.empty()){
     auto forms=realize(tl,c.temporal_degree,Pos::Adverb,{});
     const Form* chosen=nullptr;
     for(auto* f:forms)if(f->surface==(tl==Language::Spanish?"más":"mais"))chosen=f;
     if(!chosen&&forms.size()==1)chosen=forms.front();
     if(!chosen)abstain("ambiguous_target_form");
     deg=chosen->surface;
    }
   if(c.fronted_temporal&&!c.question){words.insert(words.begin(),",");if(!deg.empty())words.insert(words.begin(),deg);words.insert(words.begin(),t);}
   else{if(!deg.empty())words.push_back(deg);words.push_back(t);}
  }
  if(c.conditional_clause){
   const auto& cond=*c.conditional_clause;
   Tense want=sl==Language::BrazilianPortuguese?Tense::SubjunctiveFuture:Tense::Present;
   if(cond.clause.verb_features.tense!=want||cond.clause.passive||cond.clause.experiencer_construction||cond.clause.controlled_infinitive)
    abstain("conditional_clause_integrity");
   words.push_back(one(tl,"if_condition",Pos::Conjunction,{}).surface);
   auto sub_clause=cond.clause;
   if(sl==Language::BrazilianPortuguese&&tl==Language::Spanish&&sub_clause.verb_features.tense==Tense::SubjunctiveFuture)sub_clause.verb_features.tense=Tense::SubjunctivePresent;
   auto sub=generate_research(sl,tl,sub_clause,cond.predicate_pos);
   words.insert(words.end(),sub.begin(),sub.end());
  }
  if(!c.trailing_place.empty())words.push_back(one(tl,c.trailing_place,Pos::Adverb,{}).surface);
  if(c.please&&c.please_fronted)words.insert(words.begin(),{"por","favor",","});
  else if(c.please){words.push_back(",");words.push_back("por");words.push_back("favor");}
  return words;
 }
};
Engine::Engine(const std::string& d):impl_(std::make_unique<Impl>(d)){}
Engine::~Engine()=default;Engine::Engine(Engine&&) noexcept=default;Engine& Engine::operator=(Engine&&) noexcept=default;
Result Engine::translate(std::string_view source,std::string_view target,std::string_view input) const{
 Result r;r.resource_id=impl_->id;
 try{
  auto sl=language(source),tl=language(target);if(sl==tl)invalid("same_language");
  if(input.size()<=max_input){
   std::vector<Token> lexical;
   for(std::size_t i=0;i<input.size();){
    auto b=i;auto c=next(input,i);if(!letter(c))continue;
    while(i<input.size()){auto j=i;auto d=next(input,j);if(!letter(d)&&!mark(d))break;i=j;}
    auto raw=input.substr(b,i-b);lexical.push_back({u::normalize_nfc(raw),u::casefold(raw),b,i});
   }
   r.lexical_tokens=lexical.size();
   // For unsupported punctuation count only single-word analyses. Never
   // synthesize adjacency across punctuation for diagnostic MWE coverage.
   std::size_t count_budget=0;
   for(std::size_t i=0;i<lexical.size();++i){
    std::size_t hits=0;for(auto p:{Pos::Pronoun,Pos::Determiner,Pos::Noun,Pos::VerbTransitive,Pos::VerbIntransitive,Pos::Adjective,Pos::Negation,Pos::VerbCopular,Pos::VerbPrepositional,Pos::Adverb,Pos::Clitic,Pos::Preposition,Pos::Conjunction,Pos::Auxiliary,Pos::Interrogative,Pos::ProperPlace,Pos::ProperPerson})hits+=impl_->analyze(sl,lexical,i,i+1,p,count_budget).size();
    if(impl_->complement_support)hits+=impl_->analyze(sl,lexical,i,i+1,Pos::VerbComplement,count_budget).size();
    if(hits){++r.recognized_tokens;++r.morphology_tokens;}if(hits>1)++r.ambiguous_tokens;
   }
  }
  r.tokens=tokenize(input,impl_->extended,impl_->reflexive_support&&sl==Language::BrazilianPortuguese,impl_->cardinal_support,impl_->written_boundary_support,impl_->direct_speech_support,impl_->exact_numeric_support);r.ambiguous_tokens=0;r.stages.push_back("strict_utf8_nfc_casefold_original_byte_offsets");
  auto& ts=r.tokens;std::size_t begin=0,end=ts.size(),budget=0;std::string punct=".";
  if(impl_->direct_speech_support){
   std::vector<std::size_t> quotes;
   for(std::size_t i=0;i<end;++i){
    std::size_t offset=0;
    if(speech_quote(next(ts[i].surface,offset)))quotes.push_back(i);
   }
   if(!quotes.empty()){
    if(quotes.size()!=2)abstain("unbalanced_or_nested_quote");
    auto open=quotes.front(),close=quotes.back();
    auto opening=ts[open].surface,closing=ts[close].surface;
    if(!((opening=="«"&&closing=="»")||(opening=="“"&&closing=="”")||
         (opening=="\""&&closing=="\"")))abstain("unbalanced_or_nested_quote");
    bool outer_period=close+2==end&&ts.back().surface==".";
    if(open<2||ts[open-1].surface!=":"||open+1>=close||
       (close+1!=end&&!outer_period))abstain("unsupported_direct_speech_boundary");
    auto matrix=impl_->parse_research(sl,ts,0,open-1,budget,false,&r.rejected_branches,true);
    if(matrix.size()!=1)abstain("unresolved_direct_speech_reporting_clause");
    auto& head=matrix.begin()->second.first;
    static const std::set<std::string> reporters={"say_clause","assert_clause","announce_clause","report_clause","explain_clause"};
    if(head.implicit_subject||head.negative||!reporters.count(concept(head.predicate)))
     abstain("unlicensed_direct_speech_predicate");
    auto content=input.substr(ts[open+1].begin,ts[close-1].end-ts[open+1].begin);
    bool inner_terminal=ts[close-1].surface=="."||ts[close-1].surface=="?"||ts[close-1].surface=="!";
    if(!inner_terminal&&!outer_period)abstain("unterminated_direct_speech");
    auto body=translate(source,target,content);
    if(body.status!=LEXORA_LINGUISTIC_CANDIDATE){
     ++r.rejected_branches["direct_speech_component:"+body.reason];
     abstain("unresolved_direct_speech_content");
    }
    if(!inner_terminal){
     if(body.text.empty()||body.text.back()!='.')abstain("direct_speech_punctuation_integrity");
     body.text.pop_back();
    }
    auto words=impl_->generate_research(sl,tl,head,Pos::VerbComplement);
    std::string reporting;
    for(const auto& word:words){if(!reporting.empty()&&word!=",")reporting+=' ';reporting+=word;}
    auto result=capitalize(reporting)+": "+opening+body.text+closing+(outer_period?".":"");
    if(result.size()>max_input)abstain("output_integrity");
    r.representation_json="{\"speech_report\":"+extended_json(head,Pos::VerbComplement)+
                          ",\"quoted_content\":"+body.representation_json+"}";
    auto reporting_tokens=std::count_if(ts.begin(),ts.begin()+open-1,[](const Token& token){
     std::size_t offset=0;return letter(next(token.surface,offset));
    });
    r.lexical_tokens=reporting_tokens+body.lexical_tokens;r.recognized_tokens=reporting_tokens+body.recognized_tokens;
    r.morphology_tokens=reporting_tokens+body.morphology_tokens;r.ambiguous_tokens=body.ambiguous_tokens;
    r.resolved_ambiguous_tokens=body.resolved_ambiguous_tokens;r.parse_count=1+body.parse_count;
    for(const auto& kv:body.rejected_branches)r.rejected_branches[kv.first]+=kv.second;
    r.stages.push_back("atomic_quoted_speech_transfer");r.text=std::move(result);
    r.status=LEXORA_LINGUISTIC_CANDIDATE;r.reason="research_pack_unreviewed_candidate";return r;
   }
  }
  if(impl_->written_boundary_support){
   std::vector<std::size_t> boundaries;
   for(std::size_t i=0;i<end;++i)if(ts[i].surface==";"||ts[i].surface==":")boundaries.push_back(i);
   if(!boundaries.empty()){
    const auto separator=ts[boundaries.front()].surface;
    if(boundaries.size()>3||(separator==":"&&boundaries.size()!=1))abstain("unsupported_written_boundary");
    for(auto i:boundaries)if(ts[i].surface!=separator)abstain("mixed_written_boundaries");
    auto last=end;
    if(ts.back().surface==".")--last;
    boundaries.push_back(last);
    Result combined;combined.resource_id=r.resource_id;combined.tokens=r.tokens;
    combined.representation_json="{\"separator\":"+quote(separator)+",\"clauses\":[";
    std::size_t first=0;
    for(auto stop:boundaries){
     if(first>=stop||stop>last)abstain("empty_written_clause");
     for(auto i=first;i<stop;++i)
      if(ts[i].surface=="."||ts[i].surface=="?"||ts[i].surface=="!"||ts[i].surface=="¿"||ts[i].surface=="¡")
       abstain("unsupported_written_boundary");
     auto part=translate(source,target,input.substr(ts[first].begin,ts[stop-1].end-ts[first].begin));
     if(part.status!=LEXORA_LINGUISTIC_CANDIDATE||part.text.empty()||part.text.back()!='.'){
      ++r.rejected_branches["written_component:"+part.reason];
      abstain("unresolved_written_clause");
     }
     part.text.pop_back();
     if(!combined.text.empty()){
      combined.text+=separator+" ";combined.representation_json+=",";
      auto source_chars=u::utf8_to_utf32(ts[first].surface);
      if(!source_chars.empty()&&utf8proc_category(static_cast<int>(source_chars.front()))==UTF8PROC_CATEGORY_LL){
       auto chars=u::utf8_to_utf32(part.text);
       if(!chars.empty())chars.front()=static_cast<char32_t>(utf8proc_tolower(static_cast<int>(chars.front())));
       part.text=u::utf32_to_utf8(chars);
      }
     }
     combined.text+=part.text;combined.representation_json+=part.representation_json;
     combined.lexical_tokens+=part.lexical_tokens;combined.recognized_tokens+=part.recognized_tokens;
     combined.morphology_tokens+=part.morphology_tokens;combined.ambiguous_tokens+=part.ambiguous_tokens;
     combined.resolved_ambiguous_tokens+=part.resolved_ambiguous_tokens;combined.parse_count+=part.parse_count;
     for(const auto& kv:part.rejected_branches)combined.rejected_branches[kv.first]+=kv.second;
     first=stop+1;
    }
    combined.text+=".";combined.representation_json+="]}";
    if(combined.text.size()>max_input)abstain("output_integrity");
    combined.stages=r.stages;combined.stages.push_back("atomic_written_clause_transfer");
    combined.status=LEXORA_LINGUISTIC_CANDIDATE;combined.reason="research_pack_unreviewed_candidate";
    return combined;
   }
  }
  // Atomic multi-sentence composition. Preserve source byte offsets and
  // punctuation, do not infer cross-sentence referents or translate
  // fragments. Every component must independently produce a candidate.
  if(impl_->passage_support){
   std::vector<std::pair<std::size_t,std::size_t>> spans;
   std::size_t first=0;
   for(std::size_t i=0;i+1<ts.size();++i){
    if(ts[i].surface!="."&&ts[i].surface!="?"&&ts[i].surface!="!")continue;
    auto b=ts[i+1].begin;
    if(b<=ts[i].end)abstain("multiple_sentences_or_internal_punctuation");
    auto next_surface=u::utf8_to_utf32(ts[i+1].surface);
    // Accept only an explicit capital or opening Spanish question/exclamation.
    // Abbreviations and punctuation runs cannot silently become boundaries.
    if(next_surface.empty()||!(utf8proc_category(static_cast<int>(next_surface.front()))==UTF8PROC_CATEGORY_LU||ts[i+1].surface=="¿"||ts[i+1].surface=="¡"))
     abstain("multiple_sentences_or_internal_punctuation");
    spans.emplace_back(ts[first].begin,ts[i].end);
    first=i+1;
   }
   if(!spans.empty()){
    spans.emplace_back(ts[first].begin,ts.back().end);
    if(spans.size()>4)abstain("passage_sentence_budget");
    Result combined;combined.resource_id=r.resource_id;
    combined.tokens=r.tokens;
    combined.representation_json="{\"sentences\":[";
    for(auto span:spans){
     auto part=translate(source,target,input.substr(span.first,span.second-span.first));
     if(part.status!=LEXORA_LINGUISTIC_CANDIDATE){
      ++r.rejected_branches["passage_component:"+part.reason];
      abstain("multiple_sentences_or_internal_punctuation");
     }
     if(!combined.text.empty()){combined.text+=" ";combined.representation_json+=",";}
     combined.text+=part.text;
     combined.representation_json+=part.representation_json;
     combined.lexical_tokens+=part.lexical_tokens;
     combined.recognized_tokens+=part.recognized_tokens;
     combined.morphology_tokens+=part.morphology_tokens;
     combined.ambiguous_tokens+=part.ambiguous_tokens;
     combined.resolved_ambiguous_tokens+=part.resolved_ambiguous_tokens;
     combined.parse_count+=part.parse_count;
     for(const auto& kv:part.rejected_branches)combined.rejected_branches[kv.first]+=kv.second;
    }
    combined.representation_json+="]}";
    if(combined.text.size()>max_input)abstain("output_integrity");
    combined.stages={"strict_utf8_nfc_casefold_original_byte_offsets","atomic_sentence_segmentation","independent_complete_sentence_transfer","reconstruction_and_structural_output_validation"};
    combined.status=LEXORA_LINGUISTIC_CANDIDATE;combined.reason="research_pack_unreviewed_candidate";
    return combined;
   }
  }
  bool opening=ts[0].surface=="¿"||ts[0].surface=="¡";if(opening){if(sl!=Language::Spanish)abstain("unexpected_opening_punctuation");begin++;}
  if(end>begin&&(ts[end-1].surface=="."||ts[end-1].surface=="?"||ts[end-1].surface=="!")){punct=ts[end-1].surface;--end;}
  if(opening&&((ts[0].surface=="¿"&&punct!="?")||(ts[0].surface=="¡"&&punct!="!")))abstain("unmatched_punctuation");
  if(begin==end)invalid("empty_sentence");
  std::size_t comma_count=0,hyphen_count=0,cardinal_count=0;
  for(std::size_t i=begin;i<end;++i){
   if(impl_->extended&&ts[i].surface==","){++comma_count;continue;}
   if(impl_->reflexive_support&&sl==Language::BrazilianPortuguese&&ts[i].surface=="-"){
    // Permit only contiguous finite-verb/clitic attachment candidates.
    // Lexicalized compounds, spacing and unrecognized clitics are not
    // normalized into separate words. Preserve source byte offsets.
    if(i==begin||i+1==end||ts[i-1].end!=ts[i].begin||ts[i].end!=ts[i+1].begin)abstain("unsupported_clitic_attachment");
    auto cs=impl_->analyze(sl,ts,i+1,end,Pos::Clitic,budget);
    if(std::none_of(cs.begin(),cs.end(),[&](const auto& x){return x.end==i+2&&(x.form->sense=="me"||x.form->sense=="us"||x.form->sense=="object_you"||x.form->sense=="refl_3");}))abstain("unsupported_clitic_attachment");
    ++hyphen_count;continue;
   }
   if(impl_->cardinal_support&&exact_numeric_token(ts[i].surface,impl_->exact_numeric_support)){++cardinal_count;continue;}
   if(!letter(static_cast<int>(u::utf8_to_utf32(ts[i].key).front())))abstain("multiple_sentences_or_internal_punctuation");
  }
  if(comma_count>2)abstain("unsupported_comma_boundary");
  if(impl_->research)r.stages.push_back("accepted_written_boundary");
  std::set<std::size_t> recognized;
  r.lexical_tokens=end-begin-comma_count-hyphen_count-cardinal_count;
  for(std::size_t i=begin;i<end;++i){
   if(ts[i].surface==","||ts[i].surface=="-"||(impl_->cardinal_support&&exact_numeric_token(ts[i].surface,impl_->exact_numeric_support)))continue;
   std::size_t readings=0;
   for(auto p:{Pos::Pronoun,Pos::Determiner,Pos::Noun,Pos::VerbTransitive,Pos::VerbIntransitive,Pos::Adjective,Pos::Negation,Pos::VerbCopular,Pos::VerbPrepositional,Pos::Adverb,Pos::Clitic,Pos::Preposition,Pos::Conjunction,Pos::Auxiliary,Pos::Interrogative,Pos::ProperPlace,Pos::ProperPerson})
    for(auto m:impl_->analyze(sl,ts,i,end,p,budget)){++readings;for(auto j=i;j<m.end;++j)recognized.insert(j);}
   if(impl_->complement_support)for(auto m:impl_->analyze(sl,ts,i,end,Pos::VerbComplement,budget)){++readings;for(auto j=i;j<m.end;++j)recognized.insert(j);}
   if(impl_->infinitival_clitic_support&&sl==Language::Spanish){
    auto attached=impl_->spanish_infinitival_objects(ts[i],budget);
    if(!attached.empty()){readings+=attached.size();recognized.insert(i);}
   }
   if(readings>1)++r.ambiguous_tokens;
  }
  r.recognized_tokens=recognized.size();r.morphology_tokens=recognized.size();
  if(impl_->research)r.stages.push_back("lexical_morphology_pos_scan_executed");
  if(recognized.size()!=r.lexical_tokens){
   for(std::size_t i=begin;i<end;++i)if(ts[i].surface!=","&&ts[i].surface!="-"&&!(impl_->cardinal_support&&exact_numeric_token(ts[i].surface,impl_->exact_numeric_support))&&!recognized.count(i))r.unknown_tokens.push_back(i);
   abstain("unknown_lexical_form");
  }
  r.stages.push_back("lexical_lattice_including_multiword_forms");
  if(impl_->research)r.stages.push_back("constituent_and_clause_search_started");
  if(impl_->research){
   // One basic finite subordinate clause, or two coordinated finite
   // clauses. Both sides must independently resolve without guessing.
   struct Join{std::size_t first;std::string second;std::size_t end;};
   std::vector<Join> joins;
   std::set<std::size_t> connector_interior;
   auto multiword_link=[&](const std::string& id){
    return impl_->multiword_linkage_support&&(id=="cause_since"||id=="cause_given"||id=="concession_nonasserted");
   };
   std::size_t join_begin=begin+1;
   // A multiword interrogative is one constituent. Its internal que
   // cannot also introduce a finite complement.
   if(impl_->complement_support&&punct=="?"){
    auto leading=impl_->analyze(sl,ts,begin,end,Pos::Interrogative,budget);
    if(leading.size()==1)join_begin=std::max(join_begin,leading.front().end);
   }
   if(impl_->multiword_linkage_support){
    for(auto m:impl_->analyze(sl,ts,begin,end,Pos::Conjunction,budget))if(multiword_link(m.form->sense))
     join_begin=std::max(join_begin,m.end);
   }
   for(std::size_t i=join_begin;i+1<end;++i)for(auto c:impl_->analyze(sl,ts,i,end,Pos::Conjunction,budget))
    if((c.end==i+1||multiword_link(c.form->sense))&&c.end<end&&!connector_interior.count(i)){
    if(c.form->sense=="that"){
     auto aux=impl_->analyze(sl,ts,i-1,i+1,Pos::Auxiliary,budget);
     if(std::any_of(aux.begin(),aux.end(),[&](const Match& a){
      return a.end==i+1&&a.form->sense=="obligation";
     }))continue;
    }
    if(impl_->clause_composition_support&&c.form->sense=="if_condition"&&sl==Language::BrazilianPortuguese){
     // Portuguese se also marks reflexive and other clitic readings.
     // A conditional boundary is admitted only with complete parses on
     // BOTH sides; a clitic position is not a clause boundary. If the
     // unsplit clause is also complete, reject the scope ambiguity.
     auto b=i;if(b>begin&&ts[b-1].surface==",")--b;
     auto left=impl_->parse_research(sl,ts,begin,b,budget,punct=="?",&r.rejected_branches);
     auto right=impl_->parse_research(sl,ts,i+1,end,budget,punct=="?"||(impl_->clause_chart_support&&sl==Language::BrazilianPortuguese),&r.rejected_branches,false,impl_->clause_chart_support&&sl==Language::BrazilianPortuguese?Tense::SubjunctiveFuture:Tense::None,nullptr,impl_->clause_chart_support&&sl==Language::BrazilianPortuguese);
      if(right.empty()&&impl_->clause_chart_support&&sl==Language::BrazilianPortuguese)
       right=impl_->parse_research(sl,ts,i+1,end,budget,punct=="?",&r.rejected_branches);
     if(left.empty()||right.empty())continue;
     if(!impl_->parse_research(sl,ts,begin,end,budget,punct=="?",&r.rejected_branches).empty())abstain("unresolved_clitic_or_condition");
    }
    auto link=c.form->sense;
    // A complete three-token cardinal is a single determiner.
    // Its internal y/e cannot introduce a clause or noun coordination.
    if(link=="and"&&i>begin){
     bool within_large=false;
     if(impl_->written_large_cardinal_support){
      // Only suppress a coordinator when a complete numeral spans it
      // and has an immediately following compatible nominal head.
      for(std::size_t a=begin;a<i&&!within_large;++a)
       for(auto n:impl_->large_written(sl,ts,a,end,budget))if(n.end>i&&n.end<end){
        for(auto head:impl_->analyze(sl,ts,n.end,end,Pos::Noun,budget))
         if(head.form->features.number==Number::Plural&&agrees(n.gender,head.form->features.gender)&&impl_->mapping(sl,head.form->sense)){within_large=true;break;}
        if(within_large)break;
       }
     }
     if(within_large)continue;
     auto nums=impl_->analyze(sl,ts,i-1,end,Pos::Determiner,budget);
     if(std::any_of(nums.begin(),nums.end(),[&](const Match& n){
      return n.end==i+2&&n.form->sense.rfind("number_",0)==0;
     }))continue;
    }
    if(sl==Language::Spanish&&(link=="or"||link=="or_u")){
     if((link=="or_u")!=spanish_or_before_o(ts[c.end].key))abstain("invalid_disjunction_allomorph");
     link="or";
    }
    for(auto j=i+1;j<c.end;++j)connector_interior.insert(j);
    joins.push_back({i,std::move(link),c.end});
   }
   std::vector<std::pair<Clause,Pos>> clauses;std::string connector;bool connector_comma=false;
   std::vector<bool> chain_commas;
   bool fronted_subordinate=false,nested_complement=false;
   auto parse_one=[&](std::size_t a,std::size_t b,bool complement_head=false,Tense required_mood=Tense::None){
    // Single-word exclamative fragments (¡Buenísimo! / Ótimo!):
    // one authored excellent adjective and nothing else.
    if(punct=="!"&&a==begin&&b-a==1){
     std::vector<Clause> frags;
     for(auto adj:impl_->analyze(sl,ts,a,b,Pos::Adjective,budget))
      if(adj.form->sense==(sl==Language::Spanish?"es_excellent":"pt_excellent")){
       Clause x;x.exclamative_fragment=true;x.fragment_adjective=adj.form->sense;
       x.subject_features=adj.form->features;x.subject_features.person=Person::Third;
       frags.push_back(std::move(x));
      }
     if(frags.size()==1){clauses.push_back({frags.front(),Pos::Noun});r.parse_count+=1;return;}
    }
    // Exclamative nominal fragments (¡Qué lindo paisaje!): qué/que
    // plus a pretty-adjective landscape nominal, no verb.
    if(punct=="!"&&a==begin&&a<end&&(ts[a].key=="qué"||ts[a].key=="que")){
     std::vector<Clause> frags;
     for(auto adj:impl_->analyze(sl,ts,a+1,b,Pos::Adjective,budget))
      if(adj.form->sense==(sl==Language::Spanish?"es_pretty":"pt_pretty"))
       for(auto n:impl_->analyze(sl,ts,adj.end,b,Pos::Noun,budget))
        if(n.end==b&&n.form->sense==(sl==Language::Spanish?"es_landscape":"pt_landscape")){
         Clause x;x.exclamative_fragment=true;x.nominal_subject=true;
         x.subject_np=NounPhrase{n.form->sense,"","",n.form->features};
         x.subject_np.lexical_prenominal=adj.form->sense;
         x.subject_features=n.form->features;x.subject_features.person=Person::Third;
         frags.push_back(std::move(x));
        }
     if(frags.size()==1){clauses.push_back({frags.front(),Pos::Noun});r.parse_count+=1;return;}
    }
    // Adverb fragments (No muy bien. / Não muito bem.): optional
    // negation and degree over one manner adverb, nothing else.
    if(punct=="."&&a==begin&&b==end&&b>a){
     std::size_t i=a;bool neg=false;std::string deg;
     for(auto n:impl_->analyze(sl,ts,i,b,Pos::Negation,budget))if(n.form->sense=="not"&&n.end<b){neg=true;i=n.end;}
     for(auto d:impl_->analyze(sl,ts,i,b,Pos::Adverb,budget))if(d.form->sense=="degree_very"&&d.end<b){deg=d.form->sense;i=d.end;}
     std::vector<Clause> frags;
     for(auto adv:impl_->analyze(sl,ts,i,b,Pos::Adverb,budget))
      if(adv.end==b&&manner(adv.form->sense)&&!impl_->realize(tl,adv.form->sense,Pos::Adverb,{}).empty()){
       Clause x;x.exclamative_fragment=true;x.fragment_adverb=adv.form->sense;x.fragment_degree=deg;x.negative=neg;
       x.subject_features=adv.form->features;x.subject_features.person=Person::Third;x.subject_features.number=Number::Singular;
       frags.push_back(std::move(x));
      }
     if(frags.size()==1){clauses.push_back({frags.front(),Pos::Noun});r.parse_count+=1;return;}
    }
    std::string interrogative;
    if(punct=="?"&&a+2<b&&ts[a].key=="a"&&(ts[a+1].key=="qué"||ts[a+1].key=="que")&&(ts[a+2].key=="hora"||ts[a+2].key=="horas")){
     interrogative="when_at";a+=3;
    }else if(punct=="?"){
     auto wh=impl_->analyze(sl,ts,a,b,Pos::Interrogative,budget);
     if(wh.size()>1)abstain("unresolved_interrogative");
     if(wh.size()==1){interrogative=wh.front().form->sense;a=wh.front().end;}
    }
    bool object_question=interrogative=="what_object",location_question=impl_->adjunct_location_support&&interrogative=="where";
    bool how_state=sl==Language::Spanish&&interrogative=="how";
    auto parses=impl_->parse_research(sl,ts,a,b,budget,punct=="?",&r.rejected_branches,complement_head,required_mood,nullptr,object_question,nullptr,location_question);
    // Spanish interrogative inversion with an overt third-person pronoun:
    // normalize subject position for the typed clause parser. Preserve
    // original token offsets and require exactly one complete analysis.
    if((sl==Language::Spanish||(sl==Language::BrazilianPortuguese&&location_question))&&!interrogative.empty()&&(parses.empty()||object_question||location_question)){
     for(std::size_t i=a+1;i<b;++i){
      for(auto p:impl_->analyze(sl,ts,i,b,Pos::Pronoun,budget)){
       if(p.end!=i+1||(!object_question&&p.form->features.person!=Person::Third))continue;
       std::vector<Token> reordered;
       reordered.push_back(ts[i]);
       reordered.insert(reordered.end(),ts.begin()+a,ts.begin()+i);
       reordered.insert(reordered.end(),ts.begin()+i+1,ts.begin()+b);
       auto candidates=impl_->parse_research(sl,reordered,0,reordered.size(),budget,true,&r.rejected_branches,false,Tense::None,nullptr,object_question,nullptr,location_question||how_state);
       for(auto& kv:candidates)if(!kv.second.first.implicit_subject&&kv.second.first.subject==p.form->sense)
        parses.emplace(kv.first,kv.second);
      }
      if(object_question||location_question||how_state){
       // Move only a complete, explicitly parsed nominal constituent.
       for(const auto& np:impl_->nominal(sl,ts,i,b,budget,false,&r.rejected_branches)){
        std::vector<Token> reordered;
        reordered.insert(reordered.end(),ts.begin()+i,ts.begin()+np.end);
        reordered.insert(reordered.end(),ts.begin()+a,ts.begin()+i);
        reordered.insert(reordered.end(),ts.begin()+np.end,ts.begin()+b);
        auto candidates=impl_->parse_research(sl,reordered,0,reordered.size(),budget,true,&r.rejected_branches,false,Tense::None,nullptr,object_question,nullptr,location_question||how_state);
        for(auto& kv:candidates)if(kv.second.first.nominal_subject&&np_json(kv.second.first.subject_np)==np_json(np.np))
         parses.emplace(kv.first,kv.second);
       }
      }
     }
    }
    if(!interrogative.empty()){
     for(auto it=parses.begin();it!=parses.end();){
      auto& c=it->second.first;
      // A locative/temporal gap cannot also be filled by an overt adjunct.
      // Why questions retain the complete proposition and ask for cause.
      bool allowed=(object_question&&c.interrogative=="what_object"&&(!c.has_object&&it->second.second==Pos::VerbTransitive||c.has_object&&it->second.second==Pos::VerbPrepositional))||interrogative=="why"||interrogative=="how"||interrogative=="when_at"||
        (interrogative=="when"&&(c.temporal.empty()||manner(c.temporal)||deictic_place(c.temporal)))||
        (interrogative=="where"&&!c.has_location&&c.path_role.empty()&&!deictic_place(c.temporal)&&
         ((it->second.second==Pos::VerbCopular&&c.interrogative=="where"&&(concept(c.predicate)=="be_state"||concept(c.predicate)=="be_identity")&&!c.has_nominal_complement&&c.complement_adjective.empty())||
          (it->second.second==Pos::VerbIntransitive&&std::set<std::string>{"live","work","sleep","study","walk","run","swim","sing","dance"}.count(concept(c.predicate)))));
      if(!allowed)it=parses.erase(it);
      else{c.interrogative=interrogative;++it;}
     }
    }
    r.parse_count+=parses.size();
    if(parses.empty()){
     if(std::any_of(ts.begin()+a,ts.begin()+b,[](const Token& t){return t.surface==",";}))abstain("unsupported_comma_boundary");
     abstain("unsupported_clause_or_argument_frame");
    }
    if(parses.size()!=1){for(auto& kv:parses){if(r.alternatives.size()==8)break;r.alternatives.push_back(kv.first);}abstain("unresolved_source_ambiguity");}
    clauses.push_back(parses.begin()->second);
   };
   // Resolve a conjunction's constituent level, not merely its position.
   // Enumerate the complete unsplit nominal parse and every bounded
   // partition into fully resolved clauses. Never prefer the first
   // parse. For mixed connectors the previous strict grammar applies.
   bool handled=false;
   auto causal_link=[&](const std::string& s){return s=="because"||(impl_->multiword_linkage_support&&(s=="cause_since"||s=="cause_given"));};
   auto concession_link=[&](const std::string& s){return impl_->multiword_linkage_support&&s=="concession_nonasserted";};
   auto temporal_link=[&](const std::string& s){return s=="when_temporal"||s=="while_temporal"||s=="if_condition"||concession_link(s);};
   auto check_subordinate=[&](Clause& sub,const Clause& main,const std::string& link){
    // Future and counterfactual subordinate morphology differs across
    // these languages. Admit only explicit indicative real-world
    // conditions or temporal relations; never guess subjunctive tense.
    if(sub.implicit_subject||main.implicit_subject)abstain("subordinate_subject_unresolved");
    auto t=sub.verb_features.tense;auto m=main.verb_features.tense;
    if(concession_link(link)){
     // Only explicitly nonasserted concessive mood, identical in
     // both languages. Do not infer factuality from an indicative.
     if(t!=Tense::SubjunctivePresent||(m!=Tense::Present&&m!=Tense::Future))
      abstain("unsupported_concessive_mood");
     return;
    }
    if(impl_->future_temporal_support&&link=="when_temporal"&&m==Tense::Future&&main.modality.empty()){
     if(t!=future_temporal_mood(sl)||!sub.modality.empty()||sub.experiencer_construction)
      abstain("unsupported_future_temporal_scope");
     sub.future_temporal_subordinate=true;return;
    }
    if(link=="if_condition"){
     if(t!=Tense::Present||(m!=Tense::Present&&m!=Tense::Future))abstain("unsupported_conditional_tense_scope");
    }else{
     if(t!=Tense::Present&&t!=Tense::Past&&t!=Tense::Imperfect)abstain("unsupported_temporal_subordinate_mood");
     if((t==Tense::Present&&m!=Tense::Present)||(t!=Tense::Present&&m!=Tense::Past&&m!=Tense::Imperfect))abstain("unsupported_temporal_tense_scope");
    }
   };
   auto temporal_mood=[&](const std::string& link,const Clause& main){
    if(concession_link(link))return Tense::SubjunctivePresent;
    return impl_->future_temporal_support&&link=="when_temporal"&&main.verb_features.tense==Tense::Future&&main.modality.empty()
     ?future_temporal_mood(sl):Tense::None;
   };
   // Purpose infinitives share the explicit matrix agent; no finite
   // subject or new person is invented. The embedded predicate uses
   // the same nominal/valency parser and independently attested
   // infinitive generation as ordinary clauses.
   if(impl_->purpose_clause_support&&punct!="?"&&joins.empty()){
    std::map<std::string,std::pair<Clause,Pos>> purpose_parses;
    for(std::size_t i=begin+1;i+1<end;++i){
     for(auto marker:impl_->analyze(sl,ts,i,end,Pos::Preposition,budget)){
      if(marker.end>=end||!(marker.form->sense=="purpose"||(sl==Language::Spanish&&marker.form->sense=="to"&&ts[i].key=="a")))continue;
      auto matrices=impl_->parse_research(sl,ts,begin,i,budget,false,&r.rejected_branches);
      for(const auto& entry:matrices){
       auto matrix=entry.second;auto& head=matrix.first;
       static const std::set<std::string> agentive={"work","study","travel","walk","run","leave","return","go","arrive","study_obj","sell","save_money","use"};
       bool purpose_agentive=(marker.form->sense=="purpose"&&agentive.count(concept(head.predicate)))||(concept(head.predicate)=="go_path"&&head.path_role=="destination")||(marker.form->sense!="purpose"&&head.imperative&&(concept(head.predicate)=="go_path"||concept(head.predicate)=="come"));
       if(!purpose_agentive||
          (matrix.second!=Pos::VerbIntransitive&&matrix.second!=Pos::VerbTransitive)||
          head.subject=="implicit3"||head.passive||head.experiencer_construction||
          !head.modality.empty()||!head.temporal.empty()||head.recipient||head.temporal_interval||
          (head.nominal_subject&&!impl_->human_object(sl,head.subject_np.noun)&&!head.subject_np.proper_person))continue;
       // A direct-object purpose modifier could modify the noun rather
       // than the agentive event. An objectful purpose infinitive is
       // therefore admitted with an objectful matrix only for sale of
       // a concrete item and study of a subject, where the overt
       // action supplies scope. An objectless purpose infinitive has
       // no nominal attachment site and composes with any agentive
       // matrix, including negated matrices whose scope order is
       // identical in both languages.
       auto subordinate=impl_->parse_research(sl,ts,marker.end,end,budget,false,&r.rejected_branches,false,Tense::None,&head,false,nullptr,false,true);
       if(subordinate.size()>1)abstain("unresolved_purpose_clause");
       if(subordinate.empty())continue;
       auto rel=subordinate.begin()->second;
       if(!rel.first.controlled_infinitive||!rel.first.shared_subject||
          rel.first.recipient||rel.first.passive||rel.first.experiencer_construction)continue;
       if(head.has_object&&concept(head.predicate)!="sell"&&concept(head.predicate)!="study_obj"&&rel.first.has_object)continue;
       head.purpose_clause=std::make_shared<const RelativeClause>(RelativeClause{rel.first,rel.second,false,false});
       purpose_parses.emplace(extended_json(head,matrix.second),std::move(matrix));
      }
     }
    }
    if(!purpose_parses.empty()){
     if(purpose_parses.size()!=1||!impl_->parse_research(sl,ts,begin,end,budget,false,&r.rejected_branches).empty())
      abstain("unresolved_purpose_attachment");
     clauses.push_back(std::move(purpose_parses.begin()->second));r.parse_count+=2;handled=true;
    }
   }
   // Coordinated infinitives under know_how share the matrix subject.
   // The second infinitive parses as a controlled clause. An overt
   // object on the first infinitive would make coordination scope
   // ambiguous and keeps abstaining. The know_how sense is absent
   // from historical packs, so this handler cannot alter replay.
   if(!handled&&punct!="?"&&joins.size()==1&&joins[0].second=="and"){
    std::map<std::string,std::pair<Clause,Pos>> coordination_parses;
    auto matrices=impl_->parse_research(sl,ts,begin,joins[0].first,budget,false,&r.rejected_branches);
    for(const auto& entry:matrices){
     auto matrix=entry.second;auto& head=matrix.first;
     if(head.modality!="know_how"||head.has_object||head.subject=="implicit3"||head.passive||
        head.shared_subject||head.recipient||head.experiencer_construction)continue;
     auto subordinate=impl_->parse_research(sl,ts,joins[0].end,end,budget,false,&r.rejected_branches,false,Tense::None,&head,false,nullptr,false,true);
     if(subordinate.size()>1)abstain("unresolved_coordinated_infinitive");
     if(subordinate.empty())continue;
     auto rel=subordinate.begin()->second;
     if(!rel.first.controlled_infinitive||!rel.first.shared_subject||
        rel.first.recipient||rel.first.passive||rel.first.experiencer_construction)continue;
     head.coordinated_infinitive=std::make_shared<const RelativeClause>(RelativeClause{rel.first,rel.second,false,false});
     coordination_parses.emplace(extended_json(head,matrix.second),std::move(matrix));
    }
    if(!coordination_parses.empty()){
     if(coordination_parses.size()!=1||!impl_->parse_research(sl,ts,begin,end,budget,false,&r.rejected_branches).empty())
      abstain("unresolved_infinitive_coordination");
     clauses.push_back(std::move(coordination_parses.begin()->second));r.parse_count+=2;handled=true;
    }
   }
   if(!handled&&punct!="?"&&joins.size()==1&&joins[0].second=="that"){
     // An indefinite-pronoun object infinitive (nada que perder) is a
     // single full-range clause, not a that-complement split. Accept
     // it only when the full parse yields exactly one such clause.
     auto full=impl_->parse_research(sl,ts,begin,end,budget,false,&r.rejected_branches);
     std::map<std::string,std::pair<Clause,Pos>> picked,free_picked,finite_picked;
     for(auto& kv:full){
      if(kv.second.first.object_infinitive)picked.emplace(kv.first,kv.second);
      if(!kv.second.first.free_relative_head.empty())free_picked.emplace(kv.first,kv.second);
       if(kv.second.first.finite_subject_clause)finite_picked.emplace(kv.first,kv.second);
     }
     if(free_picked.size()==1){clauses.push_back(std::move(free_picked.begin()->second));r.parse_count+=1;handled=true;}
     else if(picked.size()==1){clauses.push_back(std::move(picked.begin()->second));r.parse_count+=1;handled=true;}
      else if(finite_picked.size()==1&&picked.empty()&&free_picked.empty()){clauses.push_back(std::move(finite_picked.begin()->second));r.parse_count+=1;handled=true;}
    }
    if(!handled&&impl_->subject_relative_support&&punct!="?"&&joins.size()==1&&joins[0].second=="that"){
    auto boundary=joins[0].first;
    bool nonrestrictive=boundary>begin&&ts[boundary-1].surface==",";
    auto head_end=boundary-(nonrestrictive?1:0);
    auto heads=impl_->nominal(sl,ts,begin,head_end,budget,false,&r.rejected_branches);
    std::map<std::string,std::pair<Clause,Pos>> relatives;
    for(const auto& head:heads){
     if(head.end!=head_end||head.np.determiner!="def"||head.np.coordinate||
        impl_->has_scoped_noun(sl,head.np))continue;
     bool object_gap=!impl_->human_object(sl,head.np.noun);
     if(object_gap&&!impl_->object_relative_support)continue;
     Clause antecedent;antecedent.nominal_subject=true;antecedent.subject_np=head.np;
     antecedent.subject_features=head.np.source_features;antecedent.subject_features.person=Person::Third;
     for(auto split=boundary+2;split<end;++split){
      if((ts[split].surface==",")!=nonrestrictive)continue;
      auto main_start=split+(nonrestrictive?1:0);
      if(main_start==end)continue;
      auto relative=impl_->parse_research(sl,ts,boundary+1,split,budget,false,
                                         &r.rejected_branches,false,Tense::None,
                                         object_gap?nullptr:&antecedent,false,object_gap?&head.np:nullptr);
      if(relative.empty())continue;
      auto main=impl_->parse_research(sl,ts,main_start,end,budget,false,
                                     &r.rejected_branches,false,Tense::None,&antecedent);
      if(main.empty())continue;
      if(relative.size()!=1||main.size()!=1)abstain("unresolved_subject_relative");
      auto relative_parse=relative.begin()->second;
      auto clause=main.begin()->second;
      clause.first.shared_subject=false;
      clause.first.relative_clause=std::make_shared<const RelativeClause>(
       RelativeClause{std::move(relative_parse.first),relative_parse.second,nonrestrictive,object_gap});
      relatives.emplace(extended_json(clause.first,clause.second),std::move(clause));
     }
    }
    if(!relatives.empty()){
     if(relatives.size()!=1||(!nonrestrictive&&!impl_->parse_research(
       sl,ts,begin,boundary,budget,false,&r.rejected_branches,true).empty()))
      abstain("unresolved_subject_relative");
     clauses.push_back(std::move(relatives.begin()->second));r.parse_count+=2;handled=true;
    }
   }
   // An overt matrix direct object may itself carry a restrictive
   // relative. Resolve the entire matrix, antecedent and gap before
   // selecting it; a verb-selected clausal complement is a competing
   // structural interpretation, never a fallback translation.
   if(impl_->object_np_relative_support&&!handled&&punct!="?"&&joins.size()==1&&joins[0].second=="that"){
    auto boundary=joins[0].first;
    if(ts[boundary-1].surface!=","){
     auto matrix=impl_->parse_research(sl,ts,begin,boundary,budget,false,&r.rejected_branches);
     std::map<std::string,std::pair<Clause,Pos>> relatives;
     for(const auto& entry:matrix){
      auto candidate=entry.second;
      auto& c=candidate.first;
      if(candidate.second!=Pos::VerbTransitive||!c.has_object||c.object.coordinate||
         (c.object.determiner!="def"&&c.object.determiner!="indef")||
         c.recipient||c.has_location||!c.path_role.empty()||!c.temporal.empty()||
         c.temporal_interval||c.experiencer_construction||c.passive||
         !c.modality.empty()||impl_->has_scoped_noun(sl,c.object))continue;
      bool object_gap=!impl_->human_object(sl,c.object.noun);
      Clause antecedent;antecedent.nominal_subject=true;antecedent.subject_np=c.object;
      antecedent.subject_features=c.object.source_features;antecedent.subject_features.person=Person::Third;
      auto relative=impl_->parse_research(sl,ts,boundary+1,end,budget,false,
          &r.rejected_branches,false,Tense::None,object_gap?nullptr:&antecedent,false,object_gap?&c.object:nullptr);
      if(relative.empty())continue;
      if(relative.size()!=1)abstain("unresolved_object_np_relative");
      const auto& rel=relative.begin()->second;
      c.object_relative_clause=std::make_shared<const RelativeClause>(RelativeClause{rel.first,rel.second,false,object_gap});
      relatives.emplace(extended_json(c,candidate.second),std::move(candidate));
     }
     if(!relatives.empty()){
      if(relatives.size()!=1||!impl_->parse_research(sl,ts,begin,boundary,budget,false,&r.rejected_branches,true).empty())
       abstain("unresolved_object_np_relative");
      clauses.push_back(std::move(relatives.begin()->second));r.parse_count+=2;handled=true;
     }
    }
   }
   // Trailing conditional clause (no tienes que ir si no quieres):
   // a complete matrix plus a finite si/se clause whose subject
   // person agrees with the matrix when either side is implicit.
   if(!handled&&impl_->clause_chart_support&&punct!="?"&&joins.size()==1&&joins[0].second=="if_condition"){
    auto matrices=impl_->parse_research(sl,ts,begin,joins[0].first,budget,false,&r.rejected_branches);
    auto subs=impl_->parse_research(sl,ts,joins[0].end,end,budget,true,&r.rejected_branches,false,sl==Language::BrazilianPortuguese?Tense::SubjunctiveFuture:Tense::None,nullptr,true,nullptr,false);
    std::vector<std::pair<Clause,Pos>> matrix_ok,sub_ok;
    for(auto& kv:matrices){
     auto& m=kv.second.first;
     if(m.passive||m.existential||m.experiencer_construction)continue;
     if(m.verb_features.tense!=Tense::Present&&m.verb_features.tense!=Tense::Future)continue;
     matrix_ok.push_back(kv.second);
    }
    for(auto& kv:subs){
     auto& s=kv.second.first;
     Tense want=sl==Language::BrazilianPortuguese?Tense::SubjunctiveFuture:Tense::Present;
     if(s.verb_features.tense!=want||s.passive||s.experiencer_construction||s.existential||s.controlled_infinitive||s.shared_subject)continue;
     sub_ok.push_back(kv.second);
    }
    std::map<std::string,std::pair<Clause,Pos>> sub_dedup;
    for(auto& s:sub_ok){
     auto key=std::to_string(static_cast<int>(s.first.subject_features.person))+"/"+std::to_string(static_cast<int>(s.first.subject_features.number))+"/"+s.first.predicate+"/"+(s.first.negative?"neg":"pos")+"/"+(s.first.has_object?"obj":"noobj");
     auto it=sub_dedup.find(key);
     if(it==sub_dedup.end())sub_dedup.emplace(key,s);
     else if(it->second.first.subject!="implicit3"&&s.first.subject=="implicit3")it->second=s;
    }
    if(matrix_ok.size()==1){
     auto& matrix=matrix_ok.front();
     std::pair<Clause,Pos> chosen;bool have=false;
     if(sub_dedup.size()==1){
      auto& sub=sub_dedup.begin()->second;
      bool agree=true;
      if(matrix.first.implicit_subject||sub.first.implicit_subject)
       agree=matrix.first.subject_features.person==sub.first.subject_features.person&&matrix.first.subject_features.number==sub.first.subject_features.number;
      if(agree){chosen=sub;have=true;}
     }
     if(!have){
      // Fallback: parse the subordinate with the matrix subject
      // inherited, for objectless predicates whose implicit
      // subject readings are otherwise person-ambiguous.
      Tense want=sl==Language::BrazilianPortuguese?Tense::SubjunctiveFuture:Tense::Present;
      auto subs2=impl_->parse_research(sl,ts,joins[0].end,end,budget,true,&r.rejected_branches,false,want,&matrix.first,true,nullptr,false);
      std::vector<std::pair<Clause,Pos>> inh;
      for(auto& kv:subs2){
       auto& s=kv.second.first;
       if(s.shared_subject&&s.verb_features.tense==want&&!s.passive&&!s.experiencer_construction&&!s.existential&&!s.controlled_infinitive)
        inh.push_back(kv.second);
      }
      if(inh.size()==1){chosen=inh.front();have=true;}
     }
     if(have&&impl_->parse_research(sl,ts,begin,end,budget,false,&r.rejected_branches).empty()){
      Clause x=matrix.first;
      auto sub_clause=chosen.first;
      if(sub_clause.implicit_subject)sub_clause.suppress_subject_pronoun=true;
      x.conditional_clause=std::make_shared<const RelativeClause>(RelativeClause{sub_clause,chosen.second,false,false});
      clauses.push_back({x,matrix.second});r.parse_count+=2;handled=true;
     }
    }
   }
   if(impl_->clause_composition_support&&punct!="?"&&joins.empty()){
    auto leads=impl_->analyze(sl,ts,begin,end,Pos::Conjunction,budget);
    std::vector<std::pair<std::string,std::size_t>> links;
    for(auto l:leads)if(temporal_link(l.form->sense)||causal_link(l.form->sense))links.emplace_back(l.form->sense,l.end);
    if(links.size()>1)abstain("unresolved_fronted_subordinate");
    if(links.size()==1){
     std::vector<std::size_t> commas;for(auto i=links[0].second;i<end;++i)if(ts[i].surface==",")commas.push_back(i);
     if(commas.size()!=1)abstain("unsupported_fronted_subordinate_boundary");
     connector=links[0].first;
     if((impl_->future_temporal_support&&connector=="when_temporal")||concession_link(connector)){
      parse_one(commas[0]+1,end);
      parse_one(links[0].second,commas[0],false,temporal_mood(connector,clauses.front().first));
      std::swap(clauses[0],clauses[1]);
     }else{
      parse_one(links[0].second,commas[0]);parse_one(commas[0]+1,end);
     }
     if(temporal_link(connector))check_subordinate(clauses[0].first,clauses[1].first,connector);
     else if(clauses[0].first.implicit_subject||clauses[1].first.implicit_subject)abstain("subordinate_subject_unresolved");
     fronted_subordinate=true;handled=true;
    }
   }
   if(!handled&&impl_->clause_composition_support&&punct!="?"&&joins.size()>=2&&joins.size()<=3&&
      std::all_of(joins.begin(),joins.end(),[](const auto& j){return j.second=="that";})){
    // A chain of selected clausal arguments is right-nested, never a
    // flat list of independent clauses. Every matrix must select an
    // indicative complement, with explicit embedded subjects.
    connector="that";auto a=begin;
    for(const auto& j:joins){
     if(j.first<=a||ts[j.first-1].surface==",")abstain("unsupported_complement_boundary");
     parse_one(a,j.first,true);
     auto& c=clauses.back().first;
     if(clauses.back().second!=Pos::VerbComplement||c.negative||impl_->subjunctive_matrix.count({sl,c.predicate}))abstain("unsupported_nested_complement_mood");
     if(clauses.size()>1&&c.implicit_subject)abstain("embedded_subject_unresolved");
     a=j.end;
    }
    parse_one(a,end);
    if(clauses.back().first.implicit_subject)abstain("embedded_subject_unresolved");
    nested_complement=true;handled=true;
   }
   // A complete coordinated adjective constituent can also appear in
   // an alternative question or a disjunction. Check independent
   // clause partitions before accepting that constituent analysis.
   if(!handled&&impl_->predicate_coordination_support&&!joins.empty()&&joins.size()<=3&&
      (punct=="?"||joins.front().second=="or")&&
      std::all_of(joins.begin(),joins.end(),[&](const auto& j){return j.second==joins.front().second&&(j.second=="or"||j.second=="and");})){
    auto whole=impl_->parse_research(sl,ts,begin,end,budget,punct=="?",&r.rejected_branches);
    bool predication=std::any_of(whole.begin(),whole.end(),[](const auto& kv){return !kv.second.first.additional_adjectives.empty();});
    if(predication){
     if(whole.size()!=1)abstain("unresolved_predicate_coordination");
     for(const auto& j:joins){
      auto stop=j.first;if(stop>begin&&ts[stop-1].surface==",")--stop;
      if(!impl_->parse_research(sl,ts,begin,stop,budget,punct=="?",&r.rejected_branches).empty()&&
         !impl_->parse_research(sl,ts,j.end,end,budget,punct=="?",&r.rejected_branches).empty())abstain("unresolved_predicate_coordination");
     }
     clauses.push_back(whole.begin()->second);r.parse_count+=1;handled=true;
    }
   }
   if(!handled&&impl_->nominal_coordination_support&&punct!="?"&&!joins.empty()&&joins.size()<=3&&
      std::all_of(joins.begin(),joins.end(),[](const auto& j){return j.second=="and";})){
    struct CandidateChain{std::vector<std::pair<Clause,Pos>> clauses;std::vector<bool> commas;};
    std::vector<CandidateChain> complete;
    bool unresolved=false;
    for(unsigned mask=0;mask<(1u<<joins.size());++mask){
     CandidateChain candidate;auto a=begin;bool valid=true,ambiguous=false;
     auto take=[&](std::size_t b){
      auto p=impl_->parse_research(sl,ts,a,b,budget,false,&r.rejected_branches);
      if(impl_->discourse_clitic_support&&joins.size()==1&&!ambiguous&&candidate.clauses.size()==1&&
         !candidate.commas.empty()&&!candidate.commas.back()){
       const auto& previous=candidate.clauses.back();
       if(impl_->discourse_antecedent(sl,previous.first,previous.second)){
        auto bound=impl_->parse_research(sl,ts,a,b,budget,false,&r.rejected_branches,false,Tense::None,nullptr,false,nullptr,false,false,&previous.first.object);
        for(auto& kv:bound)if(kv.second.first.clitic_antecedent)p.emplace(kv.first,std::move(kv.second));
       }
      }
      // A contiguous and-conjunct may share the explicit subject of the
      // preceding complete proposition. Do not replace an already
      // admitted independent clause, cross a comma, inherit an implicit
      // referent or manufacture a subject for existential constructions.
      if(p.empty()&&impl_->shared_subject_support&&!ambiguous&&!candidate.clauses.empty()&&
         !candidate.commas.empty()&&!candidate.commas.back()){
       const auto& previous=candidate.clauses.back().first;
       if(!previous.implicit_subject&&!previous.existential&&!previous.experiencer_construction&&
          (previous.nominal_subject||!previous.subject.empty()))
        p=impl_->parse_research(sl,ts,a,b,budget,false,&r.rejected_branches,false,Tense::None,&previous);
      }
      if(p.empty()&&impl_->activity_complement_support&&!candidate.clauses.empty()&&candidate.commas.back()){
        const auto& prev=candidate.clauses.back();
        static const std::set<std::string> personal_frames={"love","hate","see","hear","find","visit","call","assist","know_person","understand"};
        auto personal_id=[](const std::string& id){return id=="i"||id=="you"||id=="he"||id=="she"||id=="we"||id=="they_m"||id=="they_f"||id=="you_pl"||id=="i_oblique";};
        if(prev.second==Pos::VerbTransitive&&prev.first.modality.empty()&&!prev.first.passive&&!prev.first.experiencer_construction&&!prev.first.existential&&!prev.first.implicit_subject&&personal_frames.count(concept(prev.first.predicate)))
         for(auto sp:impl_->analyze(sl,ts,a,b,Pos::Pronoun,budget)){
          if(sp.end>=b||!personal_id(sp.form->sense))continue;
          for(auto pr:impl_->analyze(sl,ts,sp.end,b,Pos::Preposition,budget)){
           if(pr.form->sense!="to")continue;
           std::vector<NounPhrase> objs;
           for(auto op:impl_->analyze(sl,ts,pr.end,b,Pos::Pronoun,budget))if(op.end==b&&personal_id(op.form->sense))objs.push_back(NounPhrase{op.form->sense,"","",op.form->features});
           for(auto onp:impl_->nominal(sl,ts,pr.end,b,budget,false,&r.rejected_branches))if(onp.end==b&&(impl_->human_object(sl,onp.np.noun)||impl_->personal_a(sl,prev.first.predicate,onp.np.noun)))objs.push_back(onp.np);
           for(auto& obj:objs){
            Clause x=prev.first;
            x.nominal_subject=false;x.subject=sp.form->sense;x.subject_features=sp.form->features;x.subject_np=NounPhrase{};
            x.implicit_subject=false;x.shared_subject=false;x.negative=false;x.clitic="";x.reflexive_object=false;x.aspectual_clitic=false;x.clitic_antecedent.reset();
            x.temporal="";x.temporal_degree="";x.fronted_temporal=false;x.temporal_interval.reset();x.temporal_relation="";
            x.has_object=true;x.object=obj;x.personal_object=true;
            x.verb_features=prev.first.verb_features;x.verb_features.person=sp.form->features.person;x.verb_features.number=sp.form->features.number;
            x.recipient.reset();x.comitative.reset();x.object_like.reset();x.object_de_noun.reset();x.object_infinitive.reset();
            x.elliptical_verb=true;
            p.emplace(extended_json(x,prev.second),std::make_pair(x,prev.second));
           }
          }
         }
       }
       if(p.empty()){valid=false;return;}
      if(p.size()!=1)ambiguous=true;
      candidate.clauses.push_back(p.begin()->second);
     };
     for(std::size_t j=0;j<joins.size()&&valid;++j)if(mask&(1u<<j)){
      auto b=joins[j].first;bool comma=b>a&&ts[b-1].surface==",";
      take(comma?b-1:b);candidate.commas.push_back(comma);a=joins[j].end;
     }
     if(valid)take(end);
     if(!valid)continue;
     if(candidate.clauses.size()>2&&std::any_of(candidate.clauses.begin(),candidate.clauses.end(),[](const auto& c){return c.first.implicit_subject;}))continue;
     if(ambiguous){unresolved=true;continue;}
     complete.push_back(std::move(candidate));
    }
    if(unresolved||complete.size()>1)abstain("unresolved_coordination_scope");
    if(complete.size()==1){
     clauses=std::move(complete[0].clauses);chain_commas=std::move(complete[0].commas);
     r.parse_count+=clauses.size();connector=clauses.size()>1?"and":"";handled=true;
    }
   }
   // Mixed finite linkage is a constituent problem, not a flat list
   // of separators. Enumerate complete typed scope trees over bounded
   // spans. The existing grammar remains authoritative for its already
   // supported constructions; the chart only handles mixed linkage or
   // a fronted subordinate whose matrix contains a further connector.
   std::vector<std::string> chart_words;std::string chart_representation;
   auto first_links=impl_->analyze(sl,ts,begin,end,Pos::Conjunction,budget);
   bool fronted_mixed=!joins.empty()&&std::any_of(first_links.begin(),first_links.end(),[&](const Match& m){
    return temporal_link(m.form->sense)||causal_link(m.form->sense);
   });
   bool mixed=joins.size()>1&&std::any_of(joins.begin(),joins.end(),[&](const auto& j){return j.second!=joins.front().second;});
   if(!handled&&impl_->clause_chart_support&&punct!="?"&&(mixed||fronted_mixed)&&joins.size()<=4){
    struct Node {
     std::pair<Clause,Pos> leaf;std::string link,json;
     std::shared_ptr<const Node> left,right;
     bool fronted=false,comma=false;
     std::size_t leaves=1;
    };
    using Ptr=std::shared_ptr<const Node>;
    using Forest=std::map<std::string,Ptr>;
    std::map<std::tuple<std::size_t,std::size_t,Tense>,Forest> memo;
    std::size_t chart_items=0;
    auto leaf_node=[&](const std::pair<Clause,Pos>& p)->Ptr{
     auto n=std::make_shared<Node>();n->leaf=p;n->json=extended_json(p.first,p.second);return n;
    };
    auto head=[&](Ptr n)->Ptr{
     while(n&&!n->link.empty()){
      if(n->link=="and"||n->link=="or"||n->link=="but")return {};
      n=n->fronted?n->right:n->left;
     }
     return n;
    };
    auto add_tree=[&](Forest& out,Ptr l,Ptr r,const std::string& link,bool fronted,bool comma){
     if(!l||!r||l->leaves+r->leaves>5)return;
     auto n=std::make_shared<Node>();n->left=l;n->right=r;n->link=link;n->fronted=fronted;n->comma=comma;
     n->leaves=l->leaves+r->leaves;
     n->json="{\"connector\":"+quote(link)+",\"scope\":"+quote(fronted?"fronted_subordinate":link=="that"?"selected_complement":"binary_linkage")+
       ",\"comma\":"+(comma?"true":"false")+",\"left\":"+l->json+",\"right\":"+r->json+"}";
     if(out.emplace(n->json,n).second&&++chart_items>256)abstain("clause_chart_budget");
     if(out.size()>32)abstain("clause_chart_ambiguity_budget");
    };
    // The leaf parser supplies all complete source analyses. No target
    // generation score or first-match heuristic is used for selection.
    std::function<const Forest&(std::size_t,std::size_t,Tense)> chart;
    chart=[&](std::size_t a,std::size_t b,Tense mood)->const Forest&{
     auto key=std::make_tuple(a,b,mood);auto [it,fresh]=memo.try_emplace(key);
     auto& out=it->second;if(!fresh||a>=b)return out;
     for(const auto& p:impl_->parse_research(sl,ts,a,b,budget,false,&r.rejected_branches,false,mood)){
      if(p.second.first.implicit_subject)continue;
      auto n=leaf_node(p.second);out.emplace(n->json,n);
      if(++chart_items>256)abstain("clause_chart_budget");
     }
     for(std::size_t i=a+1;i+1<b;++i){
      for(auto m:impl_->analyze(sl,ts,i,b,Pos::Conjunction,budget)){
       if(m.end>=b)continue;
       std::string link=m.form->sense;
       bool comma=i>a&&ts[i-1].surface==",";auto stop=comma?i-1:i;
       if(stop<=a)continue;
       if(sl==Language::Spanish&&(link=="or"||link=="or_u")){
        if((link=="or_u")!=spanish_or_before_o(ts[m.end].key))continue;
        link="or";
       }
       if(link=="that"){
        if(comma||!impl_->complement_support)continue;
        for(const auto& matrix:impl_->parse_research(sl,ts,a,stop,budget,false,&r.rejected_branches,true,mood)){
         const auto& c=matrix.second.first;
         if(matrix.second.second!=Pos::VerbComplement||c.implicit_subject)continue;
         bool subj=c.negative?impl_->negative_subjunctive_matrix.count({sl,c.predicate}):impl_->subjunctive_matrix.count({sl,c.predicate});
         if(subj&&c.verb_features.tense!=Tense::Present)continue;
         for(const auto& child:chart(m.end,b,subj?Tense::SubjunctivePresent:Tense::None))
          add_tree(out,leaf_node(matrix.second),child.second,link,false,false);
        }
       }else if(link=="and"||link=="or"||link=="but"){
        const auto& lhs=chart(a,stop,mood);const auto& rhs=chart(m.end,b,mood);
        for(const auto& l:lhs)for(const auto& r:rhs)add_tree(out,l.second,r.second,link,false,comma);
       }else if(temporal_link(link)||causal_link(link)){
        for(const auto& l:chart(a,stop,mood)){
         auto matrix=head(l.second);
         if(!matrix&&!causal_link(link)){
          if(!chart(m.end,b,Tense::None).empty())abstain("unresolved_coordinated_temporal_scope");
          continue;
         }
         auto required=matrix?temporal_mood(link,matrix->leaf.first):Tense::None;
         for(const auto& r:chart(m.end,b,required)){
          auto sub=head(r.second);
          if(!sub&&!causal_link(link))abstain("unresolved_coordinated_temporal_scope");
          // Future temporal morphology is an explicit transformation
          // on a single subordinate predicate. Do not rewrite a
          // complex tree's head without preserving its embedded scope.
          Ptr right=r.second;
          if(temporal_link(link)){
           auto clause=sub->leaf.first;
           try{check_subordinate(clause,matrix->leaf.first,link);}
           catch(const Rejected& error){if(error.status!=LEXORA_LINGUISTIC_ABSTAIN)throw;continue;}
           if(clause.future_temporal_subordinate){
            if(!right->link.empty())continue;
            right=leaf_node({clause,sub->leaf.second});
           }
          }
          add_tree(out,l.second,right,link,false,comma);
         }
        }
       }
      }
     }
     // An overt fronted subordinate marker and a comma constrain the
     // relation between the complete subordinate and matrix spans.
     for(auto m:impl_->analyze(sl,ts,a,b,Pos::Conjunction,budget)){
      auto link=m.form->sense;
      if(!temporal_link(link)&&!causal_link(link))continue;
      for(std::size_t i=m.end+1;i+1<b;++i)if(ts[i].surface==","){
       for(const auto& r:chart(i+1,b,mood)){
        auto matrix=head(r.second);
        if(!matrix&&!causal_link(link)){
         if(!chart(m.end,i,Tense::None).empty())abstain("unresolved_coordinated_temporal_scope");
         continue;
        }
        auto required=matrix?temporal_mood(link,matrix->leaf.first):Tense::None;
        for(const auto& l:chart(m.end,i,required)){
         auto sub=head(l.second);
         if(!sub&&!causal_link(link))abstain("unresolved_coordinated_temporal_scope");
         Ptr left=l.second;
         if(temporal_link(link)){
          auto clause=sub->leaf.first;
          try{check_subordinate(clause,matrix->leaf.first,link);}
          catch(const Rejected& error){if(error.status!=LEXORA_LINGUISTIC_ABSTAIN)throw;continue;}
          if(clause.future_temporal_subordinate){
           if(!left->link.empty())continue;
           left=leaf_node({clause,sub->leaf.second});
          }
         }
         add_tree(out,left,r.second,link,true,true);
        }
       }
      }
     }
     return out;
    };
    const auto& complete=chart(begin,end,Tense::None);
    if(complete.size()>1){
     for(const auto& c:complete){if(r.alternatives.size()==8)break;r.alternatives.push_back(c.first);}
     abstain("unresolved_clause_chart_scope");
    }
    if(complete.size()==1&&complete.begin()->second->leaves>1){
     auto root=complete.begin()->second;
     std::function<std::vector<std::string>(Ptr)> generate=[&](Ptr n){
      if(n->link.empty())return impl_->generate_research(sl,tl,n->leaf.first,n->leaf.second);
      auto l=generate(n->left),rr=generate(n->right);
      auto conj=impl_->one(tl,n->link,Pos::Conjunction,{}).surface;
      if(n->fronted){l.insert(l.begin(),conj);l.push_back(",");}
      else{
       if(n->comma)l.push_back(",");
       if(tl==Language::Spanish&&n->link=="and"&&!rr.empty()&&rr[0].rfind("i",0)==0)conj="e";
       if(tl==Language::Spanish&&n->link=="or"&&!rr.empty()&&spanish_or_before_o(u::casefold(rr[0])))
        conj=impl_->one(tl,"or_u",Pos::Conjunction,{}).surface;
       l.push_back(conj);
      }
      l.insert(l.end(),rr.begin(),rr.end());return l;
     };
     chart_representation=root->json;r.parse_count=root->leaves;
     r.representation_json=chart_representation;
     r.stages.push_back("complete_clause_chart_analysis");
     r.stages.push_back("target_generation_started");
     chart_words=generate(root);handled=true;
    }
   }
   if(handled){}
   else if(joins.empty())parse_one(begin,end);
   else if(joins.size()==1&&punct!="?"){
    connector=joins[0].second;auto boundary=joins[0].first;
    if(impl_->extended&&boundary>begin&&ts[boundary-1].surface==","){connector_comma=true;--boundary;}
    if(connector=="that"){
     if(!impl_->complement_support||connector_comma)abstain("unsupported_complement_boundary");
     parse_one(begin,boundary,true);
     if(clauses.front().second!=Pos::VerbComplement)abstain("missing_matrix_complement_frame");
     auto& matrix=clauses.front().first;
     bool subj=matrix.negative?impl_->negative_subjunctive_matrix.count({sl,matrix.predicate}):
               impl_->subjunctive_matrix.count({sl,matrix.predicate});
     // This pilot only licenses present matrix + present subjunctive.
     // Sequence-of-tense past subjunctive is a separate grammar.
     if(subj&&matrix.verb_features.tense!=Tense::Present)abstain("unsupported_subjunctive_sequence_of_tense");
     parse_one(joins[0].end,end,false,subj?Tense::SubjunctivePresent:Tense::None);
     // Do not assume an omitted embedded subject is the matrix subject.
     // This bounded construction accepts overt embedded subjects only.
     if(clauses[1].first.implicit_subject)abstain("embedded_subject_unresolved");
    }else{
     parse_one(begin,boundary);
     parse_one(joins[0].end,end,false,temporal_mood(connector,clauses.front().first));
     if(connector=="or"&&(clauses[0].first.implicit_subject||clauses[1].first.implicit_subject))
      abstain("disjoined_subject_unresolved");
     if(temporal_link(connector)){
      if(!impl_->clause_composition_support)abstain("unsupported_clause_linkage");
      check_subordinate(clauses[1].first,clauses[0].first,connector);
     }
    }
   }
   else if(impl_->nominal_modifier_support&&punct!="?"&&joins.size()>=2&&joins.size()<=3&&
       std::all_of(joins.begin(),joins.end(),[](const auto& j){return j.second=="and";})){
    // Associative conjunction of 3–4 fully resolved finite propositions.
    // Do not flatten mixed causal/adversative/complement scope. Require
    // overt subjects: no implicit subject coreference across clauses.
    connector="and";auto a=begin;
    for(auto j:joins){
     auto b=j.first;bool comma=b>a&&ts[b-1].surface==",";
     if(comma)--b;
     parse_one(a,b);chain_commas.push_back(comma);a=j.end;
    }
    parse_one(a,end);
    for(const auto& c:clauses)if(c.first.implicit_subject)abstain("coordinated_subject_unresolved");
   }
   else abstain("unsupported_clause_linkage");
   r.resolved_ambiguous_tokens=r.ambiguous_tokens;
   r.stages.push_back("contextual_constraints_subject_verb_argument_and_nominal_agreement");
   if(!chart_representation.empty())r.representation_json=chart_representation;
   else if(clauses.size()==1)r.representation_json=extended_json(clauses[0].first,clauses[0].second);
   else {
    r.representation_json="{\"connector\":"+quote(connector)+(fronted_subordinate?",\"scope\":\"fronted_subordinate\"":nested_complement?",\"scope\":\"right_nested_complements\"":"")+",\"clauses\":[";
    for(std::size_t i=0;i<clauses.size();++i){if(i)r.representation_json+=",";r.representation_json+=extended_json(clauses[i].first,clauses[i].second);}
    r.representation_json+="]}";
   }
   r.stages.push_back("typed_clause_representation");
   if(std::find(r.stages.begin(),r.stages.end(),"target_generation_started")==r.stages.end())r.stages.push_back("target_generation_started");
   std::vector<std::string> words=std::move(chart_words);
   for(std::size_t i=0;i<clauses.size();++i){
    auto w=impl_->generate_research(sl,tl,clauses[i].first,clauses[i].second);
    if(!clauses[i].first.interrogative.empty()){
     auto& c=clauses[i].first;
     // For simple Spanish content questions with explicit third-person
     // subjects, use wh + finite predicate + subject + complement.
     if(tl==Language::Spanish&&!c.experiencer_construction&&c.subject!="implicit3"&&
        c.subject!="you"&&c.subject!="you_pl"&&c.modality.empty()&&
        (c.interrogative=="what_object"||(c.interrogative=="where"&&c.nominal_subject&&(concept(c.predicate)=="be_state"||concept(c.predicate)=="be_identity"))||(!c.nominal_subject&&!c.implicit_subject&&c.subject_features.person==Person::Third))){
      std::size_t subject_words=c.nominal_subject?impl_->realize_np(sl,tl,c.subject_np,false).size():1;
      std::size_t verb_end=subject_words+(c.negative?1:0)+(c.clitic.empty()?0:1)+1;
      if(w.size()<verb_end)abstain("question_generation_integrity");
      std::rotate(w.begin(),w.begin()+subject_words,w.begin()+verb_end);
     }
     w.insert(w.begin(),impl_->one(tl,c.interrogative,Pos::Interrogative,{}).surface);
    }
    if(fronted_subordinate){if(i==0)words.push_back(impl_->one(tl,connector,Pos::Conjunction,{}).surface);else words.push_back(",");}
    else if(i){if(chain_commas.empty()?connector_comma:chain_commas[i-1])words.push_back(",");auto conjunction=impl_->one(tl,connector,Pos::Conjunction,{}).surface;
     // Before initial i/hi sound Spanish y changes to e; Portuguese e
     // is unchanged. Restrict to unambiguous written initial i.
     if(tl==Language::Spanish&&connector=="and"&&!w.empty()&&w[0].rfind("i",0)==0)conjunction="e";
     if(tl==Language::Spanish&&connector=="or"&&!w.empty()&&spanish_or_before_o(u::casefold(w[0])))
      conjunction=impl_->one(tl,"or_u",Pos::Conjunction,{}).surface;
     words.push_back(conjunction);
    }
    words.insert(words.end(),w.begin(),w.end());
   }
   r.stages.push_back("directional_lexical_transfer_and_target_morphology");
   std::string output;for(auto& w:words){if(!output.empty()&&w!=",")output+=' ';output+=w;}
   output=capitalize(output);if(tl==Language::Spanish){if(punct=="?")output="¿"+output;else if(punct=="!")output="¡"+output;}output+=punct;
   r.stages.push_back("target_word_order_reconstructed");
   r.stages.push_back("candidate_validation_started");
   if(output.size()>max_input||tokenize(output,impl_->extended,false,impl_->cardinal_support,false,false,impl_->exact_numeric_support).empty())abstain("output_integrity");
   r.stages.push_back("reconstruction_and_structural_output_validation");
   r.status=LEXORA_LINGUISTIC_CANDIDATE;r.reason="research_pack_unreviewed_candidate";r.text=std::move(output);return r;
  }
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
  r.resolved_ambiguous_tokens=r.ambiguous_tokens;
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
 std::string s="{\"abi\":1,\"status\":"+std::to_string(static_cast<int>(status))+",\"resource_id\":"+quote(resource_id)+",\"quality\":\"UNREVIEWED\",\"reason\":"+quote(reason)+",\"text\":"+quote(text)+",\"stages\":"+array(stages)+",\"representation\":"+representation_json+",\"parse_count\":"+std::to_string(parse_count)+",\"lexical_tokens\":"+std::to_string(lexical_tokens)+",\"recognized_tokens\":"+std::to_string(recognized_tokens)+",\"morphology_tokens\":"+std::to_string(morphology_tokens)+",\"ambiguous_tokens\":"+std::to_string(ambiguous_tokens)+",\"resolved_ambiguous_tokens\":"+std::to_string(resolved_ambiguous_tokens)+",\"alternatives\":"+array(alternatives)+",\"unknown_token_indices\":[";
 bool unknown_first=true;for(auto i:unknown_tokens){if(!unknown_first)s+=",";unknown_first=false;s+=std::to_string(i);}
 s+="],\"rejected_branches\":{";bool rejection_first=true;
 for(auto& kv:rejected_branches){if(kv.first.rfind("@trace/",0)==0)continue;if(!rejection_first)s+=",";rejection_first=false;s+=quote(kv.first)+":"+std::to_string(kv.second);}
 s+="},\"pipeline_events\":{";
 bool event_first=true;for(auto& kv:rejected_branches){if(kv.first.rfind("@trace/",0)!=0)continue;if(!event_first)s+=",";event_first=false;s+=quote(kv.first.substr(7))+":"+std::to_string(kv.second);}
 s+="},\"tokens\":[";
 bool first=true;for(auto& t:tokens){if(!first)s+=",";first=false;s+="{\"surface\":"+quote(t.surface)+",\"key\":"+quote(t.key)+",\"begin\":"+std::to_string(t.begin)+",\"end\":"+std::to_string(t.end)+"}";}return s+"]}";
}
}

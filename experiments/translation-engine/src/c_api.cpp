#include "lexora/engine.hpp"
#include <algorithm>
#include <cstring>
#include <exception>
#include <memory>
struct lexora_linguistic_engine { lexora::linguistic::Engine impl; explicit lexora_linguistic_engine(const char* p):impl(p){} };
struct lexora_linguistic_result { lexora_linguistic_status status; std::string text,json; };
namespace {
void message(char* p,size_t n,const char* s) noexcept {if(p&&n){auto count=std::min(n-1,std::strlen(s));std::memcpy(p,s,count);p[count]=0;}}
lexora_linguistic_result* wrap(lexora::linguistic::Result r){auto p=std::make_unique<lexora_linguistic_result>();p->status=r.status;p->text=std::move(r.text);r.text=p->text;p->json=r.json();return p.release();}
lexora_linguistic_result* error(lexora_linguistic_status status,const char* reason) noexcept {try{lexora::linguistic::Result r;r.status=status;r.reason=reason;return wrap(std::move(r));}catch(...){return nullptr;}}
}
extern "C" {
unsigned lexora_linguistic_abi_version(void){return LEXORA_LINGUISTIC_ABI_VERSION;}
lexora_linguistic_engine* lexora_linguistic_open(const char* path,char* e,size_t n){
 message(e,n,"");if(!path||!*path){message(e,n,"missing_directory");return nullptr;}
 try{return new lexora_linguistic_engine(path);}catch(const std::exception& x){message(e,n,x.what());}catch(...){message(e,n,"resource_error");}return nullptr;
}
void lexora_linguistic_close(lexora_linguistic_engine* p){delete p;}
lexora_linguistic_result* lexora_linguistic_translate(const lexora_linguistic_engine* p,const char* s,const char* t,const char* x,size_t n){
 if(!p)return error(LEXORA_LINGUISTIC_RESOURCE_ERROR,"engine_not_open");
 if(!s||!t||!x||n>4096)return error(LEXORA_LINGUISTIC_INVALID_INPUT,"invalid_arguments_or_input_length");
 try{return wrap(p->impl.translate(s,t,std::string_view(x,n)));}catch(...){return error(LEXORA_LINGUISTIC_INTERNAL_ERROR,"internal_error");}
}
lexora_linguistic_status lexora_linguistic_result_status(const lexora_linguistic_result* p){return p?p->status:LEXORA_LINGUISTIC_INTERNAL_ERROR;}
const char* lexora_linguistic_result_text(const lexora_linguistic_result* p){return p?p->text.c_str():"";}
const char* lexora_linguistic_result_json(const lexora_linguistic_result* p){return p?p->json.c_str():"{}";}
void lexora_linguistic_result_free(lexora_linguistic_result* p){delete p;}
}

#include "lexora/linguistic.h"
#include <cstring>
#include <iostream>
#include <memory>
int main(int argc,char** argv){
 if(argc!=5){std::cerr<<"usage: lexora_translate RESOURCE_DIR es pt-BR 'sentence' (or reverse)\n";return 2;}
 char err[256];std::unique_ptr<lexora_linguistic_engine,decltype(&lexora_linguistic_close)> engine(lexora_linguistic_open(argv[1],err,sizeof(err)),lexora_linguistic_close);
 if(!engine){std::cerr<<err<<"\n";return 2;}
 if(std::strcmp(argv[4],"--batch")==0){
  std::string line;
  while(std::getline(std::cin,line)){
   std::unique_ptr<lexora_linguistic_result,decltype(&lexora_linguistic_result_free)> result(lexora_linguistic_translate(engine.get(),argv[2],argv[3],line.data(),line.size()),lexora_linguistic_result_free);
   if(!result)return 2;
   std::cout<<lexora_linguistic_result_json(result.get())<<std::endl;
  }
  return 0;
 }
 std::unique_ptr<lexora_linguistic_result,decltype(&lexora_linguistic_result_free)> r(lexora_linguistic_translate(engine.get(),argv[2],argv[3],argv[4],std::strlen(argv[4])),lexora_linguistic_result_free);
 if(!r)return 2;
 std::cout<<lexora_linguistic_result_json(r.get())<<"\n";
 auto status=lexora_linguistic_result_status(r.get());return status==LEXORA_LINGUISTIC_CANDIDATE?0:status==LEXORA_LINGUISTIC_ABSTAIN?3:2;
}

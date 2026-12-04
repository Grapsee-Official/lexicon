#include "lexora/linguistic.h"
#include <stdio.h>
#include <string.h>
#define CHECK(x) do { if(!(x)){fprintf(stderr,"FAIL line %d\n",__LINE__);return 1;} } while(0)
int main(int argc,char** argv){
 CHECK(argc==2);CHECK(lexora_linguistic_abi_version()==1);
 char error[128];lexora_linguistic_engine* e=lexora_linguistic_open(argv[1],error,sizeof(error));CHECK(e);CHECK(!error[0]);
 const char* in="Yo leo el libro.";
 lexora_linguistic_result* r=lexora_linguistic_translate(e,"es","pt-BR",in,strlen(in));
 CHECK(r);CHECK(lexora_linguistic_result_status(r)==LEXORA_LINGUISTIC_CANDIDATE);
 CHECK(strcmp(lexora_linguistic_result_text(r),"Eu leio o livro.")==0);
 CHECK(strstr(lexora_linguistic_result_json(r),"UNREVIEWED"));
 lexora_linguistic_close(e);CHECK(strcmp(lexora_linguistic_result_text(r),"Eu leio o livro.")==0);
 lexora_linguistic_result_free(r);
 r=lexora_linguistic_translate(NULL,"es","pt-BR",in,strlen(in));
 CHECK(r);CHECK(lexora_linguistic_result_status(r)==LEXORA_LINGUISTIC_RESOURCE_ERROR);lexora_linguistic_result_free(r);
 CHECK(!lexora_linguistic_open(NULL,error,sizeof(error)));CHECK(error[0]);
 puts("C_ABI_CONTRACT PASS");return 0;
}

#include "translate.h"
#include <iostream>
int main(int argc, char **argv) {
  if (argc != 3) return 1;
  char *value = lexora_translate(argv[1], argv[2]);
  if (!value) return 2;
  std::cout << value << std::endl;
  lexora_release(value);
}

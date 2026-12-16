#include "translate.h"
#include <iostream>
#include <string>
int main(int argc, char **argv) {
  if (argc != 2) return 1;
  auto text = lexora_translate(argv[1], "Buenos días, ¿cómo estás?");
  if (!text) return 2;
  std::string result(text);
  lexora_release(text);
  std::cout << result << std::endl;
  return result.find("Bom dia") == std::string::npos;
}

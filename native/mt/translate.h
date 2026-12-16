#pragma once
#ifdef __cplusplus
extern "C" {
#endif
// Caller owns the UTF-8 return value. A null result means no translation.
const char *lexora_catalog(void);
char *lexora_translate(const char *directory, const char *text);
void lexora_release(char *text);
#ifdef __cplusplus
}
#endif

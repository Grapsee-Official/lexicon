#ifndef LEXORA_LINGUISTIC_H
#define LEXORA_LINGUISTIC_H
#include <stddef.h>
#ifdef __cplusplus
extern "C" {
#endif
#define LEXORA_LINGUISTIC_ABI_VERSION 1u
typedef struct lexora_linguistic_engine lexora_linguistic_engine;
typedef struct lexora_linguistic_result lexora_linguistic_result;
typedef enum {
    LEXORA_LINGUISTIC_CANDIDATE = 0,
    LEXORA_LINGUISTIC_ABSTAIN = 1,
    LEXORA_LINGUISTIC_INVALID_INPUT = 2,
    LEXORA_LINGUISTIC_RESOURCE_ERROR = 3,
    LEXORA_LINGUISTIC_INTERNAL_ERROR = 4
} lexora_linguistic_status;
unsigned lexora_linguistic_abi_version(void);
/* Open an immutable resource directory. Returns NULL on error. Optional error
 * buffer is caller-owned, UTF-8, always NUL-terminated if capacity > 0.
 * Stage A accepts ONLY explicitly labelled development fixtures. */
lexora_linguistic_engine* lexora_linguistic_open(const char* directory, char* error, size_t capacity);
void lexora_linguistic_close(lexora_linguistic_engine* engine);
/* Input is length-delimited, strict UTF-8. Embedded NUL is rejected.
 * Engine is immutable; concurrent calls allowed if close is externally serialized.
 * Source/target must be "es" or "pt-BR". Result owns all returned strings.
 * NULL only on allocation failure. No C++ exception crosses the ABI. */
lexora_linguistic_result* lexora_linguistic_translate(const lexora_linguistic_engine* engine,
  const char* source, const char* target, const char* input, size_t input_bytes);
lexora_linguistic_status lexora_linguistic_result_status(const lexora_linguistic_result* result);
const char* lexora_linguistic_result_text(const lexora_linguistic_result* result);
const char* lexora_linguistic_result_json(const lexora_linguistic_result* result);
void lexora_linguistic_result_free(lexora_linguistic_result* result);
#ifdef __cplusplus
}
#endif
#endif

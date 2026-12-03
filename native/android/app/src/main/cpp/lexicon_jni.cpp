// lexicon_jni.cpp — JNI bridge between Kotlin (LexiconEngine.android.kt) and C++ engine
// Per spec: "KMM wrapper. Hard gate: Kotlin/Swift can call C++ and receive strings."
#include "lexicon/c_api.h"
#include "lexicon/engine.hpp"
#include "lexicon/unicode.hpp"
#include <optional>
#include <jni.h>
#include <string>
#include <vector>
#include <cstring>

// Store engine handles in a map (handle → LexiconEngineHandle*)
// The Kotlin side passes a jlong that's a pointer cast
#define CAST_HANDLE(ptr) reinterpret_cast<LexiconEngineHandle*>(ptr)
#define CAST_PTR(handle) reinterpret_cast<jlong>(handle)

namespace {
// JNI's GetStringUTFChars/NewStringUTF use modified UTF-8 (CESU-8 for
// supplementary characters), not the canonical UTF-8 stored in SQLite.
// Convert explicitly at the UTF-16 boundary; reject NUL for the C-string ABI.
std::optional<std::string> standard_utf8(JNIEnv* env,jstring value) {
    if (!value) return std::nullopt;
    jsize n=env->GetStringLength(value);
    const jchar* units=env->GetStringChars(value,nullptr);
    if(!units)return std::nullopt;
    std::u32string scalars;
    scalars.reserve(static_cast<size_t>(n));
    bool embedded_nul=false;
    for(jsize i=0;i<n;++i){
        char32_t c=units[i];
        if(c==0){embedded_nul=true;break;}
        if(c>=0xD800 && c<=0xDBFF && i+1<n && units[i+1]>=0xDC00 && units[i+1]<=0xDFFF){
            c=0x10000+((c-0xD800)<<10)+(units[++i]-0xDC00);
        } else if(c>=0xD800 && c<=0xDFFF)c=0xFFFD;
        scalars.push_back(c);
    }
    env->ReleaseStringChars(value,units);
    if(embedded_nul)return std::nullopt;
    return lexicon::unicode::utf32_to_utf8(scalars);
}
jstring java_string(JNIEnv* env,const char* value){
    auto scalars=lexicon::unicode::utf8_to_utf32(value?value:"");
    std::vector<jchar> units;
    for(auto c:scalars){
        if(c<=0xFFFF)units.push_back(static_cast<jchar>(c));
        else{c-=0x10000;units.push_back(static_cast<jchar>(0xD800+(c>>10)));units.push_back(static_cast<jchar>(0xDC00+(c&0x3FF)));}
    }
    const jchar empty=0;
    return env->NewString(units.empty()?&empty:units.data(),static_cast<jsize>(units.size()));
}
void set_string(JNIEnv* env,jobjectArray array,jsize index,const char* value) {
    jstring item=java_string(env,value);
    if(item){env->SetObjectArrayElement(array,index,item);env->DeleteLocalRef(item);}
}
}
extern "C" {

JNIEXPORT jlong JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeCreate(JNIEnv* env, jobject thiz) {
    auto* handle = lexicon_engine_create();
    return CAST_PTR(handle);
}

JNIEXPORT jboolean JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeLoad(JNIEnv* env, jobject thiz, jlong handle, jstring db_dir) {
    if (!handle || !db_dir) return JNI_FALSE;
    auto dir = standard_utf8(env,db_dir);
    if(!dir) return JNI_FALSE;
    bool result = lexicon_engine_load(CAST_HANDLE(handle), dir->c_str()) == 0;
    return result ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jlong JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeLookup(JNIEnv* env, jobject thiz, jlong handle, jstring word) {
    if (!handle || !word) return 0;
    auto word_str = standard_utf8(env,word);
    if(!word_str)return 0;
    auto* entry = lexicon_engine_lookup(CAST_HANDLE(handle), word_str->c_str());
    return reinterpret_cast<jlong>(entry);
}

JNIEXPORT jlong JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetWordById(JNIEnv* env, jobject thiz, jlong handle, jstring id) {
    if (!handle || !id) return 0;
    auto value = standard_utf8(env,id);
    if(!value)return 0;
    auto* entry = lexicon_engine_get_word_by_id(CAST_HANDLE(handle), value->c_str());
    return reinterpret_cast<jlong>(entry);
}

JNIEXPORT jlong JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeFuzzySearch(JNIEnv* env, jobject thiz, jlong handle, jstring query, jint max_dist, jint limit) {
    if (!handle || !query) return 0;
    auto query_str = standard_utf8(env,query);
    if(!query_str||limit<=0||max_dist<0)return 0;
    auto* results = lexicon_engine_fuzzy_search(CAST_HANDLE(handle), query_str->c_str(), max_dist, static_cast<uint32_t>(limit));
    return reinterpret_cast<jlong>(results);
}

JNIEXPORT void JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeFreeEntry(JNIEnv* env, jobject thiz, jlong entry_ptr) {
    auto* entry = reinterpret_cast<LexiconWordEntry*>(entry_ptr);
    lexicon_engine_free_entry(entry);
}

JNIEXPORT void JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeFreeResults(JNIEnv* env, jobject thiz, jlong results_ptr) {
    auto* results = reinterpret_cast<LexiconSearchResults*>(results_ptr);
    lexicon_engine_free_results(results);
}

JNIEXPORT void JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeEnableDawg(JNIEnv* env, jobject thiz, jlong handle, jboolean enabled) {
    lexicon_engine_enable_dawg(CAST_HANDLE(handle), enabled ? 1 : 0);
}

JNIEXPORT jboolean JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeIsDawgEnabled(JNIEnv* env, jobject thiz, jlong handle) {
    return lexicon_engine_is_dawg_enabled(CAST_HANDLE(handle)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jlongArray JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetMemoryUsage(JNIEnv* env, jobject thiz, jlong handle) {
    auto info = lexicon_engine_get_memory_usage(CAST_HANDLE(handle));
    jlongArray result = env->NewLongArray(3);
    jlong arr[3] = {
        static_cast<jlong>(info.hash_table_bytes),
        static_cast<jlong>(info.dawg_bytes),
        static_cast<jlong>(info.total_bytes)
    };
    env->SetLongArrayRegion(result, 0, 3, arr);
    return result;
}

JNIEXPORT void JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeClose(JNIEnv* env, jobject thiz, jlong handle) {
    lexicon_engine_close(CAST_HANDLE(handle));
}

// ─── Entry field accessors ──────────────────────────────────────────────────

JNIEXPORT jobjectArray JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetEntryFields(JNIEnv* env, jobject thiz, jlong entry_ptr) {
    auto* entry = reinterpret_cast<LexiconWordEntry*>(entry_ptr);
    jclass strClass = env->FindClass("java/lang/String");
    jobjectArray result = env->NewObjectArray(6, strClass, nullptr);
    if (!entry) return result;

    set_string(env,result,0,entry->id ? entry->id : "");
    set_string(env,result,1,entry->word ? entry->word : "");
    set_string(env,result,2,entry->phonetic ? entry->phonetic : "");
    set_string(env,result,3,entry->part_of_speech ? entry->part_of_speech : "");
    set_string(env,result,4,entry->etymology ? entry->etymology : "");
    set_string(env,result,5,entry->language ? entry->language : "");

    return result;
}

JNIEXPORT jobjectArray JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetEntryDefinitions(JNIEnv* env, jobject thiz, jlong entry_ptr) {
    auto* entry = reinterpret_cast<LexiconWordEntry*>(entry_ptr);
    jclass strClass = env->FindClass("java/lang/String");
    uint32_t n = entry ? entry->definition_count : 0;
    jobjectArray result = env->NewObjectArray(n, strClass, nullptr);

    for (uint32_t i = 0; i < n; ++i) {
        set_string(env,result,i,entry->definitions[i] ? entry->definitions[i] : "");
    }
    return result;
}

JNIEXPORT jobjectArray JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetEntrySynonyms(JNIEnv* env, jobject thiz, jlong entry_ptr) {
    auto* entry = reinterpret_cast<LexiconWordEntry*>(entry_ptr);
    jclass strClass = env->FindClass("java/lang/String");
    uint32_t n = entry ? entry->synonym_count : 0;
    jobjectArray result = env->NewObjectArray(n, strClass, nullptr);

    for (uint32_t i = 0; i < n; ++i) {
        set_string(env,result,i,entry->synonyms[i] ? entry->synonyms[i] : "");
    }
    return result;
}

JNIEXPORT jobjectArray JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetEntryAntonyms(JNIEnv* env, jobject thiz, jlong entry_ptr) {
    auto* entry = reinterpret_cast<LexiconWordEntry*>(entry_ptr);
    jclass strClass = env->FindClass("java/lang/String");
    uint32_t n = entry ? entry->antonym_count : 0;
    jobjectArray result = env->NewObjectArray(n, strClass, nullptr);

    for (uint32_t i = 0; i < n; ++i) {
        set_string(env,result,i,entry->antonyms[i] ? entry->antonyms[i] : "");
    }
    return result;
}

JNIEXPORT jobjectArray JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetEntryExamples(JNIEnv* env, jobject thiz, jlong entry_ptr) {
    auto* entry = reinterpret_cast<LexiconWordEntry*>(entry_ptr);
    jclass strClass = env->FindClass("java/lang/String");
    uint32_t n = entry ? entry->example_count : 0;
    jobjectArray result = env->NewObjectArray(n, strClass, nullptr);

    for (uint32_t i = 0; i < n; ++i) {
        set_string(env,result,i,entry->examples[i] ? entry->examples[i] : "");
    }
    return result;
}

// ─── Result array accessors ─────────────────────────────────────────────────

JNIEXPORT jint JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetResultCount(JNIEnv* env, jobject thiz, jlong results_ptr) {
    auto* results = reinterpret_cast<LexiconSearchResults*>(results_ptr);
    return static_cast<jint>(results->count);
}

JNIEXPORT jlong JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetResultEntry(JNIEnv* env, jobject thiz, jlong results_ptr, jint index) {
    auto* results = reinterpret_cast<LexiconSearchResults*>(results_ptr);
    return reinterpret_cast<jlong>(&results->results[index].entry);
}

JNIEXPORT jint JNICALL
Java_com_lexicon_engine_LexiconEngine_nativeGetResultDistance(JNIEnv* env, jobject thiz, jlong results_ptr, jint index) {
    auto* results = reinterpret_cast<LexiconSearchResults*>(results_ptr);
    return results->results[index].edit_distance;
}

} // extern "C"

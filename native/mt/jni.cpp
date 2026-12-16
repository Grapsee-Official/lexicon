#include <jni.h>
#include <string>
#include <cstring>
#include "translate.h"

static std::string bytes(JNIEnv *env, jbyteArray input) {
  std::string s(env->GetArrayLength(input), '\0');
  env->GetByteArrayRegion(input, 0, s.size(), reinterpret_cast<jbyte*>(s.data()));
  return s;
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_lexicon_ui_screens_Argos_translateNative(JNIEnv *env, jobject, jbyteArray path, jbyteArray text) {
  char *value = lexora_translate(bytes(env,path).c_str(), bytes(env,text).c_str());
  if (!value) return nullptr;
  const auto size = static_cast<jsize>(strlen(value));
  auto result = env->NewByteArray(size);
  if (result) env->SetByteArrayRegion(result,0,size,reinterpret_cast<jbyte*>(value));
  lexora_release(value);
  return result;
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_lexicon_ui_screens_Argos_catalogNative(JNIEnv *env, jobject) {
  return env->NewStringUTF(lexora_catalog());
}
